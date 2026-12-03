'use strict';
/**
 * پنل مدیریت — کاملاً جدا از کاربران عادی.
 *
 * نشست مدیر نوع توکن جداگانه دارد (kind = admin)، پس هیچ کاربر عادی —
 * حتی با توکن معتبر خودش — نمی‌تواند به این مسیرها برسد.
 */
const express = require('express');
const { randomBytes } = require('node:crypto');
const { query, one, many, newId, now, tx } = require('../db');
const config = require('../config');
const v = require('../lib/validate');
const pw = require('../lib/password');
const tokens = require('../lib/tokens');
const audit = require('../lib/audit');
const dossier = require('../lib/admin-dossier');
const subs = require('../lib/subscriptions');
const idempotency = require('../lib/idempotency');
const plans = require('../lib/plans');
const smsSettings = require('../lib/sms-settings');
const otp = require('../lib/otp');
const { entitlementOf } = require('../lib/entitlement');
const { FEATURES, sanitizeFeatures } = require('../lib/features');
const { requireAdmin, requireSuperAdmin } = require('../middleware/auth');
const { checkSecondFactor } = require('../lib/admin-2fa');
const guard = require('../lib/admin-guard');
const reauth = require('../lib/reauth');
const hardening = require('../lib/auth-session-hardening');
const { reasonOf } = require('../lib/admin-access');
const { rateLimit, clientIp } = require('../middleware/ratelimit');
const { badRequest, unauthorized, notFound } = require('../middleware/errors');

const router = express.Router();
const adminLimit = rateLimit({ max: config.rateLimit.authMax, keyPrefix: 'admin-auth' });

// ---------- ورود مدیر ----------
router.post('/login', adminLimit, async (req, res, next) => {
  const username = v.text(req.body?.username, { max: 60, required: true, field: 'نام کاربری' }).toLowerCase();
  const password = typeof req.body?.password === 'string' ? req.body.password : '';

  /*
   *  SEC-AUTH-03 (S17ِ ممیزی، نیمهٔ «قفلِ سراسری»): تا ۲.۱۴.۴ هر هشت رمزِ غلط برای
   *  یک نامِ کاربری، **از هر جا**، همان مدیر را یک ربع می‌بست — هر کسی که نامِ
   *  مدیرِ ارشد را می‌دانست، صاحبِ سامانه را از پنل بیرون نگه می‌داشت. حالا همان
   *  دو شمارندهٔ ورودِ کاربران: «نام + IP» (هشت) فقط حدس‌زننده را می‌بندد و
   *  «نام، از همه‌جا» (`lockoutGlobalTries`، چهل) فقط حملهٔ پخش‌شده را.
   */
  const ip = clientIp(req);
  await require('./auth').assertNotLocked('admin', username, ip);

  const admin = await one('SELECT * FROM admins WHERE username=$1', [username]);
  //  SEC-AUTH-04: نامِ ناموجود یا مدیرِ غیرفعال همان‌قدر وقت بگیرد (شمارش‌پذیریِ نامِ مدیر)
  const usable = !!(admin && admin.status === 'active');
  const passOk = usable && await pw.verifyPassword(password, admin.password_hash);
  if (!usable) await pw.burnTime(password);
  else if (!passOk && pw.needsRehash(admin.password_hash)) await pw.burnTime(password);

  //  F0-15: مرحلهٔ دوم فقط برای مدیری که خودش روشنش کرده (اجباری نیست).
  //  رمزِ درست بی کد = گامِ اولِ ورود، نه شکست؛ کدِ نادرست = شکست (در قفل
  //  حساب می‌شود). ⛔ بی مرحلهٔ دوم هیچ توکنی ساخته نمی‌شود.
  const totpCode = typeof req.body?.totp === 'string' ? req.body.totp.trim() : '';
  const recoveryCode = typeof req.body?.recovery_code === 'string' ? req.body.recovery_code.trim() : '';
  const twoStep = !!(passOk && admin.totp_enabled_at);
  if (twoStep && !totpCode && !recoveryCode) {
    return next(unauthorized('کدِ برنامهٔ تأیید (یا یک کدِ بازیابی) را بنویسید', 'totp_required'));
  }
  const second = twoStep ? await checkSecondFactor(admin, { code: totpCode, recovery: recoveryCode }) : null;
  const ok = passOk && (!twoStep || !!second);
  await query(
    `INSERT INTO login_attempts (scope, identifier, ip, ok, created_at) VALUES ('admin',$1,$2,$3,$4)`,
    [username, ip, !!ok, now()]
  );
  if (!passOk) return next(unauthorized('نام کاربری یا رمز درست نیست', 'bad_credentials'));
  if (!ok) return next(unauthorized('کدِ تأیید درست نیست', 'totp_invalid'));
  //  SEC-AUTH-01: هشِ کهنهٔ مدیر هم پس از ورودِ درست به هزینهٔ امروز می‌رسد
  await hardening.upgradeHash('admins', admin, password);

  const t = await tokens.issue({ kind: 'admin', subjectId: admin.id, ttlMs: config.tokens.adminTtlMs });
  await query('UPDATE admins SET last_login_at=$2 WHERE id=$1', [admin.id, now()]);
  //  SEC-AUTH-13: ورود خودش احراز است — تا چند دقیقه کارِ حساسِ ارشد بی پرسشِ دوباره
  await reauth.markFresh({ accessToken: t.token, ip });
  await audit.log({
    actorType: 'admin', userId: admin.id, action: 'admin.login', ip: clientIp(req),
    ...(second ? { detail: { second_factor: second } } : {}),
  });
  res.json({
    token: t.token, expiresAt: t.expiresAt,
    admin: { id: admin.id, username: admin.username, name: admin.name, role: admin.role },
    //  SEC-AUTH-12: پنل از روی این، مدیرِ بی TOTP را (وقتی اجباری است) یک‌راست به «روشن کردن» می‌برد
    twoFactor: { enabled: !!admin.totp_enabled_at, required: guard.twoFactorRequired() },
  });
});

//  OPS-09: «مصرفِ پیام» چند جدول را می‌شمارد ⇒ سطلِ IP ِ خودش پیش از احراز (CodeQL ِ js/missing-rate-limiting)
router.use('/system/notify-usage', rateLimit({ max: 30, windowMs: 60 * 1000, keyPrefix: 'admin-notify-usage-ip' }));
//  دو درِ قراردادِ پل (`routes/admin-bridge.js`، S15 و S18) — سقفِ IP پیش از احراز؛ پل همه از یک IP است، پس گشاد
router.use('/contract', rateLimit({ max: 60, windowMs: 60 * 1000, keyPrefix: 'admin-contract-ip' }));
router.use('/subscriptions/period-end', rateLimit({ max: 240, windowMs: 60 * 1000, keyPrefix: 'admin-period-end-ip' }));
router.use('/shops/:id/staff-perms/devices', rateLimit({ max: 60, windowMs: 60 * 1000, keyPrefix: 'admin-device-state-ip' }));
router.use('/calendar', rateLimit({ max: 60, windowMs: 60 * 1000, keyPrefix: 'admin-calendar-ip' }));   //  سقفِ IP پیش از `requireAdmin`: LOC-04 (`admin-calendar.js`)
router.use('/search/synonyms', rateLimit({ max: 60, windowMs: 60 * 1000, keyPrefix: 'admin-synonyms-ip' }));   //  ۴-۱ «ب» (`admin-synonyms.js`)
router.use('/shops/:id/access-grants', rateLimit({ max: 60, windowMs: 60 * 1000, keyPrefix: 'admin-access-grants-ip' }));   //  ۲-۹ (`admin-access-grants.js`)
router.use('/shops/:id/images/changes', rateLimit({ max: 60, windowMs: 60 * 1000, keyPrefix: 'admin-image-changes-ip' }));   //  IMG-PRO-17 (`admin-image-changes.js`)
router.use('/support-requests', rateLimit({ max: 120, windowMs: 60 * 1000, keyPrefix: 'admin-support-requests-ip' }));   //  «از پشتیبانی بخواه» (`admin-support-requests.js`)

router.use(requireAdmin);

//  SEC-AUTH-13: تأییدِ دوبارهٔ نشستِ مدیر — بدنه در `lib/auth-session-hardening.js`
router.post('/reauth', adminLimit, hardening.adminReauth);

router.post('/logout', async (req, res) => {
  const token = (req.headers.authorization || '').replace(/^Bearer\s+/i, '').trim();
  if (token) await tokens.revoke(token, 'admin');
  res.json({ ok: true });
});

router.get('/me', (req, res) => {
  res.json({
    admin: { id: req.admin.id, username: req.admin.username, name: req.admin.name, role: req.admin.role, isOwner: req.admin.is_owner === true },
    //  فاز ۳: درخواستِ پلِ پنل با کلیدِ سرویس ⇒ «انجام‌دهنده» و نقشِ مؤثرش (نه خودِ کلید)
    ...(req.actor ? { actor: req.actor, service: { keyId: req.service.keyId, name: req.service.keyName, roleCap: req.service.roleCap } } : {}),
    capabilities: require('../lib/admin-capabilities').CAPABILITIES,
    serverTime: now(),
  });
});

router.get('/features', (req, res) => res.json({ features: FEATURES }));
router.use(require('./admin-bridge'));

//  F0-15: تأییدِ دومرحله‌ایِ اختیاری — هر مدیر برای خودش
router.use('/2fa', require('./admin-2fa'));

// ---------- آمار ----------
router.get('/stats', async (req, res) => {
  await subs.expireDue();
  const [users, shops, members, active, expired, pending] = await Promise.all([
    one('SELECT COUNT(*)::int n FROM users'),
    one('SELECT COUNT(*)::int n FROM shops'),
    one(`SELECT COUNT(*)::int n FROM shop_members WHERE status='active'`),
    one(`SELECT COUNT(*)::int n FROM subscriptions WHERE status='active'`),
    one(`SELECT COUNT(*)::int n FROM subscriptions WHERE status='expired'`),
    one(`SELECT COUNT(*)::int n FROM purchase_requests WHERE status='pending'`),
  ]);
  res.json({
    users: users.n, shops: shops.n, members: members.n,
    activeSubscriptions: active.n, expiredSubscriptions: expired.n,
    pendingRequests: pending.n, serverTime: now(),
  });
});

// ---------- کاربران ----------
router.get('/users', async (req, res) => {
  const limit = v.integer(req.query?.limit, { min: 1, max: 200, def: 50 });
  const offset = v.integer(req.query?.offset, { min: 0, max: 1e6, def: 0 });
  const q = v.text(req.query?.q, { max: 60 });
  const like = `%${q.toLowerCase()}%`;
  const rows = await many(
    `SELECT u.id, u.name, u.email, u.phone, u.status, u.created_at, u.last_login_at,
            m.shop_id, m.role, s.name AS shop_name
       FROM users u
       LEFT JOIN shop_members m ON m.user_id = u.id AND m.status='active'
       LEFT JOIN shops s ON s.id = m.shop_id
      WHERE ($1 = '' OR lower(u.name) LIKE $2 OR lower(coalesce(u.email,'')) LIKE $2 OR coalesce(u.phone,'') LIKE $2)
      ORDER BY u.created_at DESC LIMIT $3 OFFSET $4`,
    [q, like, limit, offset]
  );
  const total = await one(
    `SELECT COUNT(*)::int n FROM users u
      WHERE ($1 = '' OR lower(u.name) LIKE $2 OR lower(coalesce(u.email,'')) LIKE $2 OR coalesce(u.phone,'') LIKE $2)`,
    [q, like]
  );
  res.json({ users: rows, total: total.n, limit, offset });
});

router.get('/users/:id', async (req, res, next) => {
  const id = v.id(req.params.id);
  const user = await one('SELECT * FROM users WHERE id=$1', [id]);
  if (!user) return next(notFound('کاربر پیدا نشد'));
  const memberships = await many(
    `SELECT m.*, s.name AS shop_name FROM shop_members m JOIN shops s ON s.id=m.shop_id WHERE m.user_id=$1`,
    [id]
  );
  //  دستگاه‌ها و لوکیشنِ دقیق: پرچمِ `security / admin.support_grant` ⇒ فقط با اجازهٔ یکی از دکان‌هایش (TEN-04، `lib/admin-dossier.js`)
  const view = await dossier.user(req, user, memberships);
  //  پروندهٔ کاربر لوکیشنِ دقیق و دستگاه‌هایش را دارد ⇒ هر بار دیدنش سابقه دارد
  //  (ADMIN-CONTROL-PLANE.md، v3 ۲۹.۴ بندِ ۴ و ۵)
  await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.user_viewed', targetType: 'user', targetId: id, ip: clientIp(req), ...view.audit });
  res.json({
    user: {
      id: user.id, name: user.name, email: user.email, phone: user.phone,
      status: user.status, createdAt: Number(user.created_at),
      lastLoginAt: user.last_login_at ? Number(user.last_login_at) : null,
      termsVersion: user.terms_version || '',
      termsAcceptedAt: user.terms_accepted_at ? Number(user.terms_accepted_at) : null,
      lastLocation: view.lastLocation,
    },
    memberships, devices: view.devices, locations: view.locations, restricted: view.restricted,
  });
});

router.post('/users/:id/status', async (req, res, next) => {
  const id = v.id(req.params.id);
  const status = v.oneOf(req.body?.status, ['active', 'disabled'], { field: 'وضعیت' });
  const user = await one('UPDATE users SET status=$2, updated_at=$3 WHERE id=$1 RETURNING id, status', [id, status, now()]);
  if (!user) return next(notFound('کاربر پیدا نشد'));
  if (status === 'disabled') await tokens.revokeAllForSubject(id);
  const reason = reasonOf(req);   // اختیاری — فقط در سابقه (ADMIN-CONTROL-PLANE.md G2)
  await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.user_status', targetType: 'user', targetId: id, detail: { status, ...(reason ? { reason } : {}) } });
  res.json({ user });
});

/*
 *  ⛔ **حذفِ کامل — «از ریشه»** (۱۴۰۵/۰۷/۱۳). شرحِ آن‌چه می‌رود و نمی‌رود:
 *  `lib/user-delete.js`. پیش‌نمایش برای هر مدیر؛ خودِ حذف فقط مدیرِ ارشد و
 *  فقط با تایپِ دقیقِ ایمیلِ همان حساب.
 */
router.get('/users/:id/delete-preview', async (req, res, next) => {
  const id = v.id(req.params.id);
  const out = await require('../lib/user-delete').preview(id);
  if (!out) return next(notFound('کاربر پیدا نشد'));
  //  TEN-04: پیش‌نمایش همهٔ دادهٔ یک حساب را می‌شمارد — مثلِ پروندهٔ کاربر، سابقه دارد
  await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.user_delete_previewed', targetType: 'user', targetId: id, ip: clientIp(req) });
  res.json(out);
});

router.delete('/users/:id', requireSuperAdmin, async (req, res, next) => {
  const id = v.id(req.params.id);
  //  `confirm` = ایمیل، شماره یا شناسهٔ همان حساب (`confirmWith`ِ پیش‌نمایش)؛ `confirmEmail` نامِ دیروز
  const confirm = v.text(req.body?.confirm ?? req.query?.confirm, { max: 200 });
  const confirmEmail = v.text(req.body?.confirmEmail ?? req.query?.confirmEmail, { max: 200 });
  const out = await require('../lib/user-delete').remove(id, { confirm, confirmEmail });
  if (!out.ok && out.code === 'not_found') return next(notFound('کاربر پیدا نشد'));
  if (!out.ok) {
    const what = { email: 'ایمیلِ', phone: 'شمارهٔ', id: 'شناسهٔ' }[out.confirmWith] || 'ایمیلِ';
    return next(badRequest(`برای حذف، ${what} همین حساب را دقیق بنویسید`, 'confirm_mismatch'));
  }
  await audit.log({
    actorType: 'admin', userId: req.admin.id, action: 'admin.user_deleted', targetType: 'user', targetId: id,
    detail: { email: out.user.email, stations: out.stations, shops: out.shops, rows: out.rows },
  });
  res.json(out);
});

// ---------- دکان‌ها ----------
router.get('/shops', async (req, res) => {
  await subs.expireDue();
  const limit = v.integer(req.query?.limit, { min: 1, max: 200, def: 50 });
  const offset = v.integer(req.query?.offset, { min: 0, max: 1e6, def: 0 });
  const q = v.text(req.query?.q, { max: 60 });
  const like = `%${q.toLowerCase()}%`;
  //  فاز ۳: حالت‌های مدیریتیِ باز (`lib/shop-holds.js`) کنارِ هر دکان، و پالایشِ سمتِ سرور با `?hold=`
  const hold = req.query?.hold ? v.oneOf(req.query.hold, [...require('../lib/shop-holds').KINDS, 'none'], { field: 'حالت' }) : '';
  const where = require('../lib/admin-capabilities').SHOP_WHERE;   //  یک WHERE برای ردیف‌ها و `total` (بندِ ۱۲.۶)
  const rows = await many(
    `SELECT s.id, s.name, s.status, s.created_at, s.trial_started_at, s.owner_user_id,
            u.name AS owner_name, u.phone AS owner_phone, u.email AS owner_email,
            (SELECT COUNT(*)::int FROM shop_members m WHERE m.shop_id=s.id AND m.status='active') AS members,
            sub.id AS subscription_id, sub.plan, sub.status AS sub_status, sub.starts_at, sub.ends_at,
            COALESCE((SELECT array_agg(DISTINCT h.kind) FROM shop_holds h WHERE h.shop_id=s.id AND h.lifted_at IS NULL),
                     ARRAY[]::text[]) AS holds
       FROM shops s
       JOIN users u ON u.id = s.owner_user_id
       LEFT JOIN LATERAL (
         SELECT * FROM subscriptions x WHERE x.shop_id = s.id
          ORDER BY (x.status IN ('active','suspended','pending')) DESC, x.created_at DESC LIMIT 1
       ) sub ON true
      ${where}
      ORDER BY s.created_at DESC LIMIT $4 OFFSET $5`,
    [q, like, hold, limit, offset]
  );
  const total = await one(`SELECT COUNT(*)::int n FROM shops s JOIN users u ON u.id = s.owner_user_id ${where}`, [q, like, hold]);
  // دکانی که هنوز اشتراک نخریده ولی در دوره‌ی آزمایشی است، «آزمایشی» نشان داده شود
  const trialDays = await plans.trialDaysOf('shop');
  const t = now();
  const shops = rows.map(r => {
    if (r.sub_status) return r;
    const trialEnds = Math.min(Number(r.created_at), Number(r.trial_started_at ?? r.created_at)) + trialDays * 24 * 3600 * 1000;
    return trialEnds > t ? { ...r, sub_status: 'trial', ends_at: trialEnds } : r;
  });
  res.json({ shops, total: total.n, limit, offset });
});

router.get('/shops/:id', async (req, res, next) => {
  const id = v.id(req.params.id);
  const shop = await one('SELECT * FROM shops WHERE id=$1', [id]);
  if (!shop) return next(notFound('دکان پیدا نشد'));
  const members = await many(
    `SELECT m.id, m.role, m.status, m.created_at, u.id AS user_id, u.name, u.phone, u.email
       FROM shop_members m JOIN users u ON u.id=m.user_id WHERE m.shop_id=$1 ORDER BY m.created_at`,
    [id]
  );
  const ent = await entitlementOf(id);
  const history = await subs.historyOf(id);
  /*
   *  شمارِ «اطلاعاتِ ثبت‌شده»: ردیف‌های زندهٔ یکتا از **هر دو** دفتر — راهِ قدیم (`lib/sync.js`)
   *  و Sync v1 (`sync_rows`، همان‌جا که برنامه‌های اندروید و کامپیوتر می‌نویسند). پیش‌تر فقط
   *  راهِ قدیم شمرده می‌شد و دکانِ برنامه‌ای در پنل «محصولات: ۰، فروش‌ها: ۰» داشت.
   *  UNION بر شناسه: ردیفی که در هر دو دفتر هست (کوچ) یک بار شمرده می‌شود.
   */
  const counts = {};
  //  مجموعه‌های فقط‌v1 (گاوصندوق، `V1_ONLY`) این‌جا شمرده نمی‌شوند — همان فهرستِ راهِ قدیم
  const { TABLES, LEGACY_COLLECTIONS } = require('../lib/sync');
  for (const col of LEGACY_COLLECTIONS) {
    const table = TABLES[col];
    const r = await one(
      `SELECT COUNT(*)::int n FROM (
         SELECT id FROM ${table} WHERE shop_id=$1 AND deleted=false
         UNION
         SELECT row_id FROM sync_rows
          WHERE app='shop' AND account_kind='shop' AND account_id=$1 AND table_name=$2 AND deleted_at IS NULL
       ) x`,
      [id, col]
    );
    counts[col] = r.n;
  }
  //  جای دکان (آخرین نقطهٔ صاحبش): پرچمِ `security / admin.support_grant` ⇒ فقط با اجازهٔ همین دکان (TEN-04، `lib/admin-dossier.js`)
  const view = await dossier.shop(req, shop);
  //  تماسِ اعضا و جای دکان ⇒ دیدنش سابقه دارد (ADMIN-CONTROL-PLANE.md)
  await audit.log({ shopId: id, actorType: 'admin', userId: req.admin.id, action: 'admin.shop_viewed', targetType: 'shop', targetId: id, ip: clientIp(req), ...view.audit });
  res.json({
    shop: { id: shop.id, name: shop.name, status: shop.status, createdAt: Number(shop.created_at), ownerUserId: shop.owner_user_id },
    location: view.location,
    members, entitlement: ent, subscriptions: history, counts, restricted: view.restricted,
  });
});

/**
 * دفتر تغییرهای اشتراک یک دکان.
 *
 * جدول subscriptions فقط «حالا» را نشان می‌دهد؛ این می‌گوید چه کسی کِی
 * چه تمدیدی داد و تاریخ پایان از چه به چه رسید.
 */
router.get('/shops/:id/history', async (req, res) => {
  const id = v.id(req.params.id);
  const limit = v.integer(req.query?.limit, { min: 1, max: 200, def: 50 });
  res.json({ history: await subs.changeLog(id, limit) });
});

// ---------- اشتراک‌ها ----------
router.get('/subscriptions', async (req, res) => {
  await subs.expireDue();
  const limit = v.integer(req.query?.limit, { min: 1, max: 200, def: 50 });
  const status = v.text(req.query?.status, { max: 20 });
  const rows = await many(
    `SELECT sub.*, s.name AS shop_name, u.name AS owner_name, u.phone AS owner_phone
       FROM subscriptions sub
       JOIN shops s ON s.id = sub.shop_id
       JOIN users u ON u.id = s.owner_user_id
      WHERE ($1 = '' OR sub.status = $1)
      ORDER BY sub.updated_at DESC LIMIT $2`,
    [status, limit]
  );
  res.json({ subscriptions: rows.map(r => ({ ...r, state: subs.stateOf(r) })) });
});

/** صدور یا تمدید اشتراک یک دکان. */
router.post('/subscriptions', async (req, res, next) => {
  const shopId = v.id(req.body?.shopId, { field: 'شناسه دکان' });
  const plan = v.text(req.body?.plan, { max: 20 }) || 'custom';
  const days = req.body?.days === undefined || req.body?.days === null || req.body?.days === ''
    ? null : v.integer(req.body.days, { field: 'روزها', min: 1, max: 3650 });
  const features = sanitizeFeatures(req.body?.features);
  const maxDevices = v.integer(req.body?.maxDevices, { field: 'تعداد دستگاه', min: 1, max: 100, def: 10 });
  const graceDays = v.integer(req.body?.graceDays, { field: 'مهلت', min: 0, max: 90, def: 0 });
  const note = require('../lib/ops-errors').maskCards(v.text(req.body?.note, { max: 300 }));   //  S117: بی شمارهٔ کاملِ کارت

  /*
   *  ⛔ F0-14 — کلیدِ یکتایی. پنل برای هر ثبت یک `Idempotency-Key`
   *  می‌فرستد؛ تکرارِ همان ثبت (دو بار کلیک، قطعِ شبکه) پاسخِ اول را
   *  پس می‌گیرد و دورهٔ دوم نمی‌سازد. بی‌کلید ⇒ رفتارِ قبلی (سازگاری).
   *  ‎lib/idempotency.js‎
   */
  const idem = idempotency.fromRequest(req, `sub-grant:shop:${req.admin.id}`);
  const replay = (response) => {
    const sub = response.subscription;
    res.set('Idempotent-Replayed', 'true');
    return res.status(201).json({ subscription: sub, state: subs.stateOf(sub), discount: response.discount ?? null });
  };
  if (idem) {
    const prior = await idempotency.find(idem);
    if (prior) return replay(prior.response);
  }

  /*
   *  قیمت و کدِ تخفیف — اختیاری. کدِ تخفیف اول سنجیده می‌شود (مهلت،
   *  سقف، یک‌بار برای هر مشتری) و قیمتِ نهایی‌اش روی خودِ اشتراک
   *  می‌نشیند؛ بعد از صدور، خرجِ کد ثبت می‌شود.
   */
  const discounts = require('../lib/discounts');
  let price = req.body?.price === undefined || req.body?.price === null || req.body?.price === ''
    ? null : v.integer(req.body.price, { field: 'قیمت', min: 0, max: 1e9 });
  let quoted = null;
  if (req.body?.discountCode) {
    const shop = await one('SELECT owner_user_id FROM shops WHERE id=$1', [shopId]);
    try {
      quoted = await discounts.quote(req.body.discountCode, { app: 'shop', plan, userId: shop ? shop.owner_user_id : '' });
    } catch (err) {
      //  تکرارِ هم‌زمان: درخواستِ اول کد را خرج کرده و کلید را ثبت کرده است
      const prior = idem ? await idempotency.find(idem) : null;
      if (prior) return replay(prior.response);
      throw err;
    }
    if (quoted.finalPrice !== null) price = quoted.finalPrice;
  }

  const granted = await subs.grantOnce(shopId, {
    plan, days, features, maxDevices, graceDays, note, createdBy: req.admin.id, price,
    startsAt: v.timestamp(req.body?.startsAt), endsAt: v.timestamp(req.body?.endsAt),
    allowUnsuspend: true,
  }, idem, { discount: quoted });
  if (granted.replayed) return replay(granted.response);
  const sub = granted.row;
  if (quoted) {
    await discounts.useCode(quoted.code.id, {
      app: 'shop', userId: (await one('SELECT owner_user_id FROM shops WHERE id=$1', [shopId]))?.owner_user_id || '',
      tenantId: shopId, subscriptionId: sub.id, price: quoted.price || 0, finalPrice: quoted.finalPrice || 0,
    });
  }
  const reason = reasonOf(req);   // اختیاری — فقط در سابقه (ADMIN-CONTROL-PLANE.md G2)
  await audit.log({ shopId, actorType: 'admin', userId: req.admin.id, action: 'admin.subscription_granted', targetType: 'subscription', targetId: sub.id, detail: { plan, days, price, ...(reason ? { reason } : {}) } });
  res.status(201).json({ subscription: sub, state: subs.stateOf(sub), discount: quoted });
});

/** ویرایش اشتراک (تاریخ پایان، قابلیت‌ها، یادداشت). */
router.put('/subscriptions/:id', async (req, res, next) => {
  const id = v.id(req.params.id);
  const current = await one('SELECT * FROM subscriptions WHERE id=$1', [id]);
  if (!current) return next(notFound('اشتراک پیدا نشد'));

  const endsAt = v.timestamp(req.body?.endsAt, { def: Number(current.ends_at) });
  const startsAt = v.timestamp(req.body?.startsAt, { def: Number(current.starts_at) });
  if (endsAt <= startsAt) return next(badRequest('تاریخ پایان باید بعد از شروع باشد'));
  const features = req.body?.features ? sanitizeFeatures(req.body.features) : current.features;
  const plan = v.text(req.body?.plan, { max: 20 }) || current.plan;
  const note = req.body?.note === undefined ? current.note : require('../lib/ops-errors').maskCards(v.text(req.body.note, { max: 300 }));
  const graceDays = v.integer(req.body?.graceDays, { min: 0, max: 90, def: current.grace_days });
  const maxDevices = v.integer(req.body?.maxDevices, { min: 1, max: 100, def: current.max_devices });

  const row = await one(
    `UPDATE subscriptions SET plan=$2, starts_at=$3, ends_at=$4, features=$5::jsonb,
            grace_days=$6, max_devices=$7, note=$8, updated_at=$9 WHERE id=$1 RETURNING *`,
    [id, plan, startsAt, endsAt, JSON.stringify(features), graceDays, maxDevices, note, now()]
  );
  const reason = reasonOf(req);   // اختیاری — فقط در سابقه (ADMIN-CONTROL-PLANE.md G2)
  await audit.log({ shopId: row.shop_id, actorType: 'admin', userId: req.admin.id, action: 'admin.subscription_updated', targetType: 'subscription', targetId: id, detail: reason ? { reason } : {} });
  res.json({ subscription: row, state: subs.stateOf(row) });
});

router.post('/subscriptions/:id/status', async (req, res) => {
  const id = v.id(req.params.id);
  const status = v.oneOf(req.body?.status, ['active', 'suspended', 'cancelled', 'expired'], { field: 'وضعیت' });
  const row = await subs.setStatus(id, status, req.admin.id);
  const reason = reasonOf(req);   // اختیاری — فقط در سابقه (ADMIN-CONTROL-PLANE.md G2)
  await audit.log({ shopId: row.shop_id, actorType: 'admin', userId: req.admin.id, action: 'admin.subscription_status', targetType: 'subscription', targetId: id, detail: { status, ...(reason ? { reason } : {}) } });
  res.json({ subscription: row, state: subs.stateOf(row) });
});

// ---------- سرویس پیامک ----------
/**
 * تنظیمات سرویس پیامک، برای برنامه‌ی مدیریت.
 *
 * کلید سرویس هرگز کامل برنمی‌گردد — فقط چهار رقم آخرش. اگر کامل
 * برمی‌گشت، هر کسی که یک بار به آن گوشی دست پیدا می‌کرد کلید را داشت
 * و می‌توانست با اعتبار صاحب سامانه پیامک بفرستد.
 */
router.get('/sms', async (req, res) => {
  res.json({ sms: await smsSettings.masked() });
});

/**
 * ذخیره‌ی تنظیمات.
 *
 * `key` اگر خالی یا نیامده باشد، دست نمی‌خورد: برنامه‌ی مدیریت کلید را
 * نمی‌بیند، پس نباید بتواند ندانسته پاکش کند. برای پاک کردن عمدی،
 * `key` را با یک فاصله یا `-` بفرستید… نه: صریح‌تر، `clearKey: true`.
 */
//  تنظیمِ پیامک فقط با مدیرِ ارشد: کسی که نشانیِ ارسال را عوض کند، هر کدِ
//  ورودِ پیامکی و کلیدِ API را به سرورِ خودش می‌فرستد — یعنی دورزدنِ همان
//  قاعده‌ای که دیدنِ کدها را به مدیرِ ارشد سپرده است.
router.put('/sms', requireSuperAdmin, async (req, res, next) => {
  const body = req.body || {};
  const patch = {};

  if (body.provider !== undefined) {
    patch.provider = v.oneOf(body.provider, ['log', 'sms', 'webhook', 'whatsapp'], { field: 'راه ارسال' });
  }
  if (body.method !== undefined) {
    patch.method = v.oneOf(String(body.method).toUpperCase(), ['POST', 'GET'], { field: 'روش' });
  }
  for (const name of ['url', 'sender', 'headers', 'body', 'template']) {
    if (body[name] !== undefined) patch[name] = v.text(body[name], { max: 2000, field: name });
  }

  //  کلید فقط وقتی عوض می‌شود که مدیر واقعاً چیزی نوشته باشد
  if (body.clearKey === true) patch.key = '';
  else if (typeof body.key === 'string' && body.key.trim()) patch.key = body.key.trim();

  //  JSONهای شکل درخواست پیش از ذخیره سنجیده می‌شوند، وگرنه خرابی‌اش
  //  وقتی معلوم می‌شد که کاربری منتظر کد مانده بود
  for (const name of ['headers', 'body']) {
    const value = patch[name];
    if (!value) continue;
    const isJsonish = value.trim().startsWith('{');
    if (name === 'headers' || isJsonish) {
      try { JSON.parse(value); } catch { return next(badRequest(`${name} یک JSON درست نیست`, 'bad_json')); }
    }
  }

  const saved = await smsSettings.save(patch);
  await audit.log({
    actorType: 'admin', userId: req.admin.id, action: 'admin.sms_settings',
    detail: { provider: saved.provider, url: saved.url, keyChanged: patch.key !== undefined },
  });
  res.json({ sms: await smsSettings.masked() });
});

/**
 * آزمایش واقعی: یک کد ساختگی به شماره‌ی خود مدیر.
 *
 * هیچ چیزی در otp_codes ثبت نمی‌شود و این کد جایی کار نمی‌کند — فقط
 * می‌سنجد که سرویس پیامک راه افتاده یا نه. پاسخ خام سرویس هم برمی‌گردد
 * تا اگر نرفت، دلیلش روی همان صفحه دیده شود.
 */
router.post('/sms/test', requireSuperAdmin, rateLimit({ max: 10, keyPrefix: 'admin-sms-test' }), async (req, res, next) => {
  const to = v.phone(req.body?.to, { required: true });
  const cfg = await smsSettings.current();
  const send = otp.senders[cfg.provider] || otp.senders.log;

  const code = String(Math.floor(100000 + Math.random() * 900000));
  const message = cfg.template ? cfg.template.replace(/\{code\}/g, code) : `کد آزمایشی Daily Shop: ${code}`;

  try {
    const out = await send(to, code, message);
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.sms_test', detail: { to, via: cfg.provider } });
    res.json({ ok: true, via: out.via || cfg.provider, response: out.response || '' });
  } catch (err) {
    //  خطای سرویس، خطای سرور ما نیست: ۲۰۰ با ok:false تا برنامه‌ی
    //  مدیریت بتواند متنش را نشان دهد نه یک «خطای ۵۰۰».
    res.json({ ok: false, error: String(err.message || err).slice(0, 400) });
  }
});

// ---------- پلن‌ها و تنظیمات ----------
/**
 * پلن‌های یک بخش.
 *
 * `?app=pump` پلن‌های پمپ را می‌دهد. نیامدنش یعنی دکان، پس پنلِ فعلی
 * دست‌نخورده کار می‌کند.
 */
const { sectionOf } = require('../lib/tenancy');
function appOf(req) {
  return sectionOf(req.query?.app) || sectionOf(req.body?.app) || 'shop';
}

router.get('/plans', async (req, res) => {
  res.json({
    plans: await plans.listPlans({ activeOnly: false, app: appOf(req) }),
    app: appOf(req),
    config: await plans.publicConfig(),
  });
});

router.post('/plans', requireSuperAdmin, async (req, res) => {
  if (appOf(req) !== 'shop') throw badRequest('ساخت پلن تازه در بخش فروشگاه انجام می‌شود');
  const input = req.body || {};
  const title = v.text(input.title, { max: 60, field: 'عنوان پلن', required: true });
  const amount = v.integer(input.amount, { min: 1, max: 120, field: 'مدت', def: null });
  const unit = v.oneOf(input.unit, ['day', 'week', 'month', 'year'], { field: 'واحد' });
  if (amount === null) throw badRequest('مدت پلن لازم است');
  if (!Number.isInteger(input.price)) throw badRequest('قیمت پلن را به عدد صحیح بنویسید');
  const price = v.integer(input.price, { min: 0, max: 1e7, field: 'قیمت' });
  const maxDevices = v.integer(input.maxDevices, { min: 1, max: 100, field: 'بیشینهٔ دستگاه', def: 10 });
  const badge = v.text(input.badge, { max: 30 });
  const active = v.bool(input.active, true);
  const idem = idempotency.fromRequest(req, `plan-create:shop:${req.admin.id}:${req.actor?.id || ''}`);
  if (!idem) throw badRequest('کلید یکتایی لازم است', 'idempotency_key_required');

  const out = await tx(async (client) => {
    await idempotency.lock(client, idem);
    const prior = await idempotency.find(idem, idempotency.viaClient(client));
    if (prior) return { response: prior.response, replayed: true };

    const code = `p-${randomBytes(8).toString('hex')}`;
    const row = (await client.query(
      `INSERT INTO plans (id, app, code, title, amount, unit, price_afn, max_devices, badge, active,
                          sort_order, created_at, updated_at)
       VALUES ($1,'shop',$2,$3,$4,$5,$6,$7,$8,$9,999,$10,$10) RETURNING *`,
      [newId('plan'), code, title, amount, unit, price, maxDevices, badge, active, now()]
    )).rows[0];
    await require('../lib/discounts').recordPrice({ app: 'shop', plan: code, price, changedBy: req.admin.id }, client);
    const logged = await audit.logIn(client, {
      actorType: 'admin', userId: req.admin.id, action: 'admin.plan_created',
      targetType: 'plan', targetId: `shop:${code}`, detail: { price, active },
    });
    const response = { plan: plans.shapePlan(row) };
    await idempotency.save(client, idem, { resultId: code, response });
    return { response, logged };
  });
  if (out.replayed) res.set('Idempotent-Replayed', 'true');
  else await out.logged.afterCommit();
  res.status(201).json(out.response);
});

router.patch('/plans/:code', requireSuperAdmin, async (req, res, next) => {
  const code = v.text(req.params.code, { max: 20, required: true, field: 'کد پلن' });
  const app = appOf(req);
  const p = await plans.getPlan(code, app);
  if (!p) return next(notFound('پلن پیدا نشد'));
  /*
   *  ⚠️ `AND app=$13` — و این تازه اضافه شده.
   *
   *  تا دیروز شرط فقط `WHERE code=$1` بود، یعنی عوض کردنِ قیمتِ «m1»ی
   *  دکان، قیمتِ «m1»ی پمپ را هم عوض می‌کرد. دو بخش یک جدول داشتند و
   *  همین یک خط، قیمتشان را به هم گره زده بود — بدترین جای ممکن برای
   *  قاطی شدن، چون مستقیم روی پول است.
   */
  const row = await one(
    `UPDATE plans SET title=$2, amount=$3, unit=$4, price_afn=$5, negotiable=$6,
            badge=$7, sort_order=$8, active=$9, max_devices=$10, features=$11::jsonb, updated_at=$12
      WHERE code=$1 AND app=$13 RETURNING *`,
    [code,
      v.text(req.body?.title, { max: 60 }) || p.title,
      req.body?.amount === undefined ? p.amount : v.integer(req.body.amount, { min: 1, max: 120 }),
      req.body?.unit === undefined ? p.unit : v.oneOf(req.body.unit, ['day', 'week', 'month', 'year'], { field: 'واحد' }),
      req.body?.price === undefined ? p.price_afn : v.integer(req.body.price, { min: 0, max: 1e7 }),
      v.bool(req.body?.negotiable, p.negotiable),
      req.body?.badge === undefined ? p.badge : v.text(req.body.badge, { max: 30 }),
      req.body?.sortOrder === undefined ? p.sort_order : v.integer(req.body.sortOrder, { min: 0, max: 999 }),
      v.bool(req.body?.active, p.active),
      req.body?.maxDevices === undefined ? p.max_devices : v.integer(req.body.maxDevices, { min: 1, max: 100 }),
      JSON.stringify(req.body?.features ? sanitizeFeatures(req.body.features, app) : p.features),
      now(), app]
  );
  //  تاریخچهٔ قیمت — هر بار که عدد واقعاً عوض شد یک ردیف. اشتراک‌های
  //  قبلی قیمتِ خودشان را دارند و از این تغییر اثر نمی‌گیرند.
  if (row && Number(row.price_afn) !== Number(p.price_afn)) {
    await require('../lib/discounts').recordPrice({
      app, plan: code, prevPrice: Number(p.price_afn), price: Number(row.price_afn), changedBy: req.admin.id,
    });
  }
  await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.plan_updated', targetType: 'plan', targetId: `${app}:${code}`, detail: { prevPrice: Number(p.price_afn), price: Number(row?.price_afn) } });
  res.json({ plan: row });
});

router.patch('/config', requireSuperAdmin, async (req, res) => {
  /*
   *  ⚠️ بخشِ پمپ کلیدهای خودش را دارد و باید داشته باشد: قیمتِ پلن‌های
   *  پمپ دالری است و دورهٔ آزمایشی‌اش هم جدا (`entitlement.js` از
   *  `pump_trial_days` می‌خواند). بی این دو، پنل نمی‌توانست عوضشان کند
   *  و «۱۲۰» با واحدِ افغانیِ دکان نشان داده می‌شد.
   */
  const allowed = [
    'trial_days', 'whatsapp_number', 'whatsapp_message', 'currency',
    'pump_trial_days', 'pump_currency',
  ];
  //  پوستهٔ کنسول (۴.۱۲): سابقه «پیشین ⇒ تازه» و دلیل را هم دارد — بی آن «تاریخچهٔ تنظیمات» فقط می‌گفت «چیزی عوض شد»
  const before = await plans.allConfig();
  const changes = {};
  for (const key of allowed) {
    if (req.body?.[key] === undefined) continue;
    const next = v.text(req.body[key], { max: 300 });
    await plans.setConfig(key, next);
    if (String(before?.[key] ?? '') !== next) changes[key] = { from: before?.[key] ?? null, to: next };
  }
  const reason = reasonOf(req);
  await audit.log({
    actorType: 'admin', userId: req.admin.id, action: 'admin.config_updated',
    detail: { changes, ...(reason ? { reason } : {}) },
  });
  res.json({ config: await plans.publicConfig() });
});

// ---------- درخواست‌های خرید ----------
router.get('/purchase-requests', async (req, res) => {
  const status = v.text(req.query?.status, { max: 20 }) || 'pending';
  const rows = await many(
    `SELECT p.*, s.name AS shop_name, u.name AS user_name, u.phone
       FROM purchase_requests p
       JOIN shops s ON s.id=p.shop_id
       JOIN users u ON u.id=p.user_id
      WHERE p.status=$1 ORDER BY p.created_at DESC LIMIT 200`,
    [status]
  );
  res.json({ requests: rows });
});

/*
 *  ⛔ SUB-06: گرفتنِ درخواست (`pending ⇒ approved`) و اعطا یک تراکنش‌اند (`subs.grantClaimed`).
 *  تا ۲.۱۴.۴ این‌جا اول `pending` خوانده، بعد اعطا و بعد بی شرط `approved` نوشته می‌شد؛ دو کلیک یا تکرار
 *  پس از قطعِ شبکه در فاصلهٔ خبرِ «تمدید شد» (SMTP) هر دو `pending` می‌دیدند و یک پرداخت دو دوره می‌نشاند.
 *  تکرار همان ۴۰۴ ِ پیشین را می‌گیرد؛ شکستِ اعطا درخواست را `pending` نگه می‌دارد.
 */
router.post('/purchase-requests/:id/approve', async (req, res, next) => {
  const id = v.id(req.params.id);
  const reqRow = await one(`SELECT * FROM purchase_requests WHERE id=$1 AND status='pending'`, [id]);
  if (!reqRow) return next(notFound('درخواست پیدا نشد'));
  const days = req.body?.days ? v.integer(req.body.days, { min: 1, max: 3650 }) : null;
  const { row: sub, claimed } = await subs.grantClaimed(reqRow.shop_id, {
    plan: reqRow.plan_code, days, createdBy: req.admin.id, note: reqRow.note, allowUnsuspend: true,
  }, async (c) => (await c.query(
    `UPDATE purchase_requests SET status='approved', handled_at=$2, handled_by=$3
      WHERE id=$1 AND status='pending' RETURNING id`, [id, now(), req.admin.id])).rows.length > 0);
  if (!claimed) return next(notFound('درخواست پیدا نشد'));
  const reason = reasonOf(req);   // اختیاری — فقط در سابقه (ADMIN-CONTROL-PLANE.md G2)
  await audit.log({ shopId: reqRow.shop_id, actorType: 'admin', userId: req.admin.id, action: 'admin.request_approved', targetId: id, detail: reason ? { reason } : {} });
  res.json({ subscription: sub, state: subs.stateOf(sub) });
});

router.post('/purchase-requests/:id/reject', async (req, res) => {
  const id = v.id(req.params.id);
  const done = await one(
    `UPDATE purchase_requests SET status='rejected', handled_at=$2, handled_by=$3 WHERE id=$1 AND status='pending' RETURNING shop_id`,
    [id, now(), req.admin.id]);
  //  ردیفِ سابقه فقط وقتی واقعاً رد شد — دوباره‌زدن ردیفِ دوم نمی‌سازد.
  //  دلیل (اگر آمد — برنامهٔ مدیرِ اندروید می‌فرستد) همان‌جا می‌ماند.
  if (done) {
    await audit.log({
      shopId: done.shop_id, actorType: 'admin', userId: req.admin.id, action: 'admin.request_rejected',
      targetType: 'purchase_request', targetId: id, detail: { reason: reasonOf(req) },
    });
  }
  res.json({ ok: true });
});

// ---------- سابقه ----------
router.get('/audit', async (req, res) => {
  const limit = v.integer(req.query?.limit, { min: 1, max: 500, def: 100 });
  const shopId = v.id(req.query?.shopId, { required: false });
  const rows = shopId
    ? await many('SELECT * FROM audit_logs WHERE shop_id=$1 ORDER BY created_at DESC LIMIT $2', [shopId, limit])
    : await many('SELECT * FROM audit_logs ORDER BY created_at DESC LIMIT $1', [limit]);
  res.json({ entries: rows });
});

// ---------- مدیران (ساختن، نقش/وضعیت، نشست‌ها) — `routes/admin-admins.js` ----------
router.use('/admins', require('./admin-admins'));

// ---------- پشتیبان‌گیری ----------
router.get('/backups', async (req, res) => {
  const backup = require('../lib/backup');
  //  F0-08: بی رمز ⇒ پنل هشدارِ قرمز می‌دهد (خودِ رمز هرگز این‌جا نمی‌آید)
  const configured = !!config.backup.passphrase;
  //  SEC-07: `required` = پرچمِ `security / backup.require_encryption` (بی رمز ⇒ پشتیبان نمی‌سازد)
  const required = await backup.encryptionRequired();
  res.json({
    backups: await backup.list(), dir: config.backup.dir, enabled: config.backup.enabled,
    encryption: {
      configured, required,
      warning: configured ? '' : (required ? backup.REFUSED_WARNING : backup.UNENCRYPTED_WARNING),
    },
    //  OPS-02@29: تمرین‌های بازیابیِ ثبت‌شده با RTO/RPO ِ اندازه‌گرفته (فقط عدد؛ `npm run restore-drill`)
    drill: await require('../lib/restore-drill').history().catch(() => null),
  });
});

//  `Idempotency-Key` (پنلِ مرکزی، `idempotent-writes.v1`) ⇒ یک pg_dump برای یک کلید، هم‌زمان ۴۰۹ (`lib/admin-write-once.js`)
router.post('/backups', requireSuperAdmin, async (req, res, next) => {
  const backup = require('../lib/backup');
  const kind = v.oneOf(req.body?.kind, ['daily', 'weekly', 'monthly', 'manual'], { field: 'نوع', def: 'manual' });
  const once = require('../lib/admin-write-once');
  once.send(res, await once.writeOnce(req, {}, async () => {
    const out = await backup.run({ kind });
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.backup_created', detail: { file: out.file } });
    return out;
  }), 201);
});

/* ==========================================================
   بخش‌های تازه — تخفیف، کد وی‌آی‌پی، بازدیدکننده‌ها، پشتیبانی،
   اشتراک‌های رو به پایان، برنامه‌های دیگر، ایمیل و پوش.
   ----------------------------------------------------------
   در فایل جدا نوشته شده‌اند تا این فایل خوانا بماند، ولی زیر همان
   `requireAdmin` بالا سوارند — پس قاعده‌ی دسترسی همان یکی است.
   ========================================================== */
router.use('/logins', require('./admin-logins'));
//  میزِ «فروشگاه» — بندهای ۴.۲ و ۴.۳ سندِ ریمیک. فقط می‌خواند.
router.use('/business-catalog', require('./admin-business-catalog'));
router.use('/shop-desk', require('./admin-shop-desk'));
router.use('/shop-offline-codes', require('./admin-shop-offline'));
//  میزِ «کدِ شاگرد» — بندِ ۴.۴ سندِ ریمیک. ⛔ زیرِ `/shops/:id` می‌نشیند تا همان `v.id` و همان مرزِ دکان را داشته باشد، نه یک درِ موازی.
router.use('/shops/:id/staff-codes', require('./admin-staff-codes'));
//  مجوزهای کارمندان و دستگاه‌های یک دکان (STF-01..03، STF-10)
router.use('/shops/:id/staff-perms', require('./admin-staff-perms'));
/*
 *  ⚠️ **دو دفترِ کد هست و هر دو میز می‌خواهند.** `/logins` مالِ
 *  `login_requests` است (ورود با کدِ ایمیلی) و `/otp` مالِ `otp_codes`
 *  (ثبت‌نام، رمزِ فراموش‌شده، کدِ ورودِ ساده). دومی تا ۲.۸.۳ هیچ میزی
 *  نداشت و کدِ ثبت‌نامِ کاربرِ تازه هیچ‌جا دیده نمی‌شد.
 *
 *  ⛔ **این دو یکی نمی‌شوند**: دو جدول با دو قرارداد و دو عمرِ متفاوت.
 *  کارِ یکی کردنشان دستِ پنل است، که هر دو را می‌خواند و یک فهرست نشان می‌دهد.
 */
router.use('/otp', require('./admin-otp'));
router.use('/sync', require('./admin-sync'));
//  پنلِ مرکزی، فاز ۳: سلامت و حالت‌های مدیریتیِ دکان، پرچم‌ها با تاریخچه، کلیدِ سرویسِ پلِ پنل
router.use('/shops/:id', require('./admin-shop-state'), require('./admin-access-grants'), require('./admin-image-changes'));   //  + ۲-۹ دسترسیِ پشتیبانی، IMG-PRO-17
router.use('/flags', require('./admin-flags'));
router.use('/support-requests', require('./admin-support-requests'));   //  صفِ «از پشتیبانی بخواه» و «درستش کن» (مهاجرتِ ۹۶۰)
//  پوستهٔ کنسول — جست‌وجوی سراسریِ بخشِ «فروشگاه» ِ پنل (توانایی `search.v1`)
router.use('/search', require('./admin-synonyms'), require('./admin-search'));   //  + ۴-۱ «ب» فهرستِ مرکزیِ مترادف
router.use('/service-keys', require('./admin-service-keys'));
//  سلامتِ سرور (§۳۸.۸، OPS-01@38) — فقط عدد و وضعیت، بی هیچ راز
router.use('/system', require('./admin-system'));
//  پنلِ مرکزی ۴.۶ و ۴.۷: مدیریتِ بازار و نظارت بر پیک — فقط خواندن (+ آستانه‌های «گیر کرده»، فقط ارشد)
router.use('/market', require('./admin-market'));
router.use('/delivery', require('./admin-delivery'));
router.use('/ops', require('./admin-ops'));         //  پنلِ مرکزی ۴.۸–۴.۱۱، ۴.۱۳: نسخه، سلامت، رخداد، هشدار، یکپارچه‌سازی
//  F0-27: کانالِ آزمایشیِ نسخه‌ها (فقط مدیرِ ارشد) — درِ خودش، نه `/pump/live-config`
router.use('/release', require('./admin-release'));
router.use('/', require('./admin-platform'));
//  بخشِ پمپ‌بنزین — زیر همان `requireAdmin`، ولی روی دفترِ خودش
router.use('/pump', require('./admin-pump'));

module.exports = router;
