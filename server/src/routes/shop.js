'use strict';
/**
 * دکان، اعضا و کدهای شاگرد.
 *
 * shop_id هیچ‌وقت از بدنه‌ی درخواست خوانده نمی‌شود؛ همیشه از عضویت
 * کاربرِ توکن پیدا می‌شود.
 */
const express = require('express');
const { one, many, now, newId, query } = require('../db');
const { hashToken } = require('../lib/tokens');
const config = require('../config');
const v = require('../lib/validate');
const shops = require('../lib/shops');
const catalog = require('../lib/business-catalog');
const staffCodes = require('../lib/staff-codes');
const audit = require('../lib/audit');
const { requireRecentAuth, assertFresh } = require('../lib/reauth');

/** نقش‌هایی که کدِ دعوتشان تأییدِ دوباره نمی‌خواهد — هر نقشِ دیگری (مدیر و هر نقشِ تازهٔ بالاتر) می‌خواهد. */
const INVITE_WITHOUT_REAUTH = new Set(['staff', 'courier']);
const subsLib = require('../lib/subscriptions');
const { entitlementOf } = require('../lib/entitlement');
const { permissionsOf, STAFF_ROLES, legacyRole } = require('../lib/permissions');
const { requireUser, requireShop, optionalShop, requirePermission, requireFeature } = require('../middleware/auth');
const { rateLimit, clientIp } = require('../middleware/ratelimit');
const { badRequest, forbidden, notFound } = require('../middleware/errors');

const router = express.Router();
router.use(requireUser);

const joinLimit = rateLimit({ max: config.rateLimit.joinMax, keyPrefix: 'join' });

function shopPayload(shop, member, extra = {}) {
  return {
    shop: {
      id: shop.id, name: shop.name, status: shop.status, businessType: shop.business_type,
      ownerUserId: shop.owner_user_id, createdAt: Number(shop.created_at),
      maxMembers: shop.max_members,
    },
    //  A16: نسخهٔ قدیم فقط `role` را می‌خواند ⇐ نقشِ تازه آن‌جا «staff»؛ نقشِ واقعی در `actualRole`
    role: legacyRole(member.role),
    actualRole: member.role,
    isOwner: member.role === 'owner',
    permissions: permissionsOf(member.role),
    ...extra,
  };
}

// ---------- دکان من ----------
// «/me» نام قدیمی همین مسیر است و برای نسخه‌های قبلی برنامه باز مانده.
router.get(['/', '/me'], optionalShop, async (req, res) => {
  if (!req.member) return res.json({ shop: null, role: null, permissions: [] });
  const shop = await shops.getShop(req.shopId);
  const ent = await entitlementOf(req.shopId);
  //  STF-01..03: `permissions` با لایه‌های دکان (هرگز بیش از نقش) و `policy` برای هستهٔ برنامه
  const { permissions, policy } = await require('../lib/staff-perms').policyOf(req.shopId, req.member);
  res.json(shopPayload(shop, req.member, {
    permissions, policy,
    memberCount: await shops.memberCount(req.shopId),
    entitlement: { source: ent.source, subscription: ent.subscription, trial: ent.trial },
    serverTime: now(),
  }));
});

// Additional businesses are opt-in. Creating one does not change a device's session.
router.get('/workspaces', async (req, res) => {
  const rows = await shops.membershipsOf(req.user.id);
  const types = await catalog.visibleRows(await catalog.audienceOf(req, rows));
  const visibleTypes = types.map(t => t.business_type);
  const typeTitles = Object.fromEntries(types.filter(t => t.business_type.includes('__')).map(t => [t.business_type, t.title]));
  const visible = rows.filter(m => visibleTypes.includes(m.business_type));
  res.set('Cache-Control', 'private, no-store');
  res.json({ enabled: config.businessWorkspaces, visibleTypes, typeTitles, canCreate: rows.some(m => m.role === 'owner'), unavailableIds: rows.filter(m => !visibleTypes.includes(m.business_type)).map(m => m.shop_id), workspaces: visible.map(m => ({ id: m.shop_id, name: m.shop_name, role: m.role, businessType: m.business_type })) });
});

router.post('/workspaces', requireShop, joinLimit, async (req, res) => {
  if (!config.businessWorkspaces) throw notFound('ساخت کسب‌وکار تازه هنوز فعال نشده است', 'workspaces_disabled');
  if (req.role !== 'owner') throw forbidden('ساخت محیط تازه فقط برای صاحب دکان است', 'owner_required');
  const body = req.body || {};
  const name = v.text(body.name, { required: true, max: 80, field: 'نام کسب‌وکار' });
  const type = body.businessType;
  const audience = await catalog.audienceOf(req, await shops.membershipsOf(req.user.id));
  const requestId = v.id(body.requestId, { field: 'شناسهٔ درخواست' });
  const workspace = await shops.createShop(req.user.id, name, null, { fromShopId: req.shopId, type, requestId, audience });
  res.status(201).json({ workspace: { id: workspace.id, name: workspace.name, role: 'owner', businessType: workspace.business_type } });
});

// ---------- ساخت دکان ----------
router.post(['/', '/create'], async (req, res) => {
  const name = v.text(req.body?.name, { max: 80 }) || 'دکان من';
  const shop = await shops.createShop(req.user.id, name, req.device?.device_uid || null);
  const member = await shops.membershipOf(req.user.id, { shopId: shop.id });
  await audit.log({ shopId: shop.id, userId: req.user.id, action: 'shop.created', detail: { name }, ip: clientIp(req) });
  res.status(201).json(shopPayload(shop, member, { memberCount: 1 }));
});

/* ---------- دکانِ فعالِ نشست — کاربرِ چنددکانی (بندِ ۲۹.۲ قاعدهٔ ۱، ۲۱.۱) ----------
 *
 *  ⛔ شناسهٔ دکان فقط **یک بار** و فقط این‌جا از بدنه خوانده می‌شود، و فقط
 *  پس از سنجیدنِ عضویتِ فعالِ همین کاربر در همان دکان. از آن پس دکان از
 *  ردیفِ توکن می‌آید (`tokens.shop_id`)، نه از درخواست؛ و هر پرسشِ دکان
 *  (`requireShop`) باز هم عضویت را در همان دکان می‌سنجد.
 */
//  ⛔ `GET /memberships` (فهرستِ دکان‌های همین آدم) برداشته شد (۱۴۰۵/۰۸/۲۲): هیچ برنامه‌ای صدایش نمی‌زد.
//  `POST /active` می‌ماند (قاعدهٔ TEN-01 در `docs/RULES-fa.md`، «حذفِ حساب»).
router.post('/active', async (req, res, next) => {
  const shopId = v.id(req.body?.shopId || req.body?.shop_id, { field: 'شناسهٔ دکان' });
  const member = await shops.membershipOf(req.user.id, { shopId });
  //  همان پاسخ برای «دکان نیست» و «عضوش نیستی» — وجودِ دکانِ دیگران لو نمی‌رود
  if (!member) return next(forbidden('شما عضوِ فعالِ این دکان نیستید', 'not_member'));

  /*
   *  «نشست» = توکنِ همین درخواست، به‌علاوهٔ توکن‌های زندهٔ دکانِ **همین
   *  دستگاه** (تا تازه‌سازی همان دکان را نگه دارد) و توکنِ تازه‌سازی‌ای که
   *  برنامه در بدنه فرستاده (برای نشستِ بی شناسهٔ دستگاه). نشستِ دستگاه‌های
   *  دیگرِ همین آدم دست نمی‌خورد.
   */
  const visibleTypes = await catalog.list(await catalog.audienceOf(req, await shops.membershipsOf(req.user.id)));
  if (!visibleTypes.includes(member.business_type)) throw forbidden('این صنف فعلاً در دسترس نیست', 'business_unavailable');
  const t = req.tokenRow;
  const refresh = String(req.body?.refreshToken || req.body?.refresh_token || '');
  const r = await query(
    `UPDATE tokens SET shop_id=$1
      WHERE subject_id=$2 AND app='shop' AND revoked_at IS NULL AND kind IN ('access','refresh')
        AND (token_hash=$3 OR token_hash=$4 OR ($5::text IS NOT NULL AND device_id=$5::text))`,
    [shopId, req.user.id, t.token_hash, refresh ? hashToken(refresh) : '', t.device_id || null]
  );
  //  ⛔ S78: سوکتی که هنوز در اتاقِ دکانِ قبلیِ همین نشست است بسته می‌شود (4401) و
  //  برنامه در اتاقِ دکانِ تازه برمی‌گردد؛ دستگاه‌های دیگرِ همین آدم دست نمی‌خورند
  await require('../lib/sync-v1-live').accessChanged({ userId: req.user.id });
  await audit.log({
    shopId, userId: req.user.id, action: 'auth.active_shop',
    detail: { sessions: r.rowCount }, ip: clientIp(req),
  });
  res.json({ ok: true, activeShopId: shopId, shop: { id: shopId, name: member.shop_name || '', role: member.role, businessType: member.business_type } });
});

// ---------- ویرایش دکان ----------
router.put('/', requireShop, requirePermission('shop.update'), async (req, res) => {
  const name = v.text(req.body?.name, { max: 80, required: true, field: 'نام دکان' });
  const shop = await shops.updateShop(req.shopId, { name });
  await audit.log({ shopId: shop.id, userId: req.user.id, action: 'shop.updated', detail: { name } });
  res.json(shopPayload(shop, req.member));
});

// ---------- اعضا ----------
router.get('/members', requireShop, requirePermission('members.view'), async (req, res) => {
  const rows = await shops.members(req.shopId);
  res.json({
    members: rows.map(m => ({
      id: m.id, userId: m.user_id, name: m.name || '',
      phone: m.phone || '', email: m.email || '',
      role: m.role, status: m.status,
      joinedAt: Number(m.created_at), lastLoginAt: m.last_login_at ? Number(m.last_login_at) : null,
    })),
    maxMembers: (await shops.getShop(req.shopId)).max_members,
  });
});

//  ⛔ نقشِ کارمند = مجوزهایش ⇒ فقط از نشستِ تازه احراز‌شده (بندِ ۲۱.۱، `lib/reauth`)
async function updateMemberRoute(req, res) {
  const id = v.id(req.params.id, { field: 'شناسه عضو' });
  const patch = {
    role: req.body?.role ? v.oneOf(req.body.role, STAFF_ROLES, { field: 'نقش' }) : undefined,
    status: req.body?.status ? v.oneOf(req.body.status, ['active', 'suspended'], { field: 'وضعیت' }) : undefined,
  };
  const row = await shops.updateMember(req.shopId, id, patch, { by: req.user.id, ip: clientIp(req) });
  await audit.log({ shopId: req.shopId, userId: req.user.id, action: 'member.updated', targetType: 'member', targetId: id, detail: patch });
  res.json({ member: { id: row.id, role: row.role, status: row.status } });
}
router.patch('/members/:id', requireShop, requirePermission('members.role'), requireRecentAuth, updateMemberRoute);
//  برنامهٔ نصبی (HttpURLConnection) PATCH ندارد — «تغییرِ نقش» (A16) همین در را با PUT می‌زند،
//  با همان تأییدِ دوبارهٔ هویت
router.put('/members/:id', requireShop, requirePermission('members.role'), requireRecentAuth, updateMemberRoute);

/**
 * برداشتنِ یک عضو.
 *
 * ⚠️ **دو نشانی، یک کار.** `DELETE /members/<شناسه>` از روزِ اول بود،
 * ولی نسخه‌ی وب `POST /members/<شناسه>/remove` را صدا می‌زند (چون
 * `fetch`ِ داخلِ `apiAuth` بدنه‌بردار است و DELETE نمی‌زند) و همیشه
 * ۴۰۴ می‌گرفت. شناسه هم می‌تواند شناسه‌ی عضویت باشد و هم شناسه‌ی
 * کاربر — `shops.findMember` هر دو را می‌شناسد.
 */
async function removeMember(req, res) {
  const id = v.id(req.params.id, { field: 'شناسه عضو' });
  await shops.updateMember(req.shopId, id, { status: 'removed' }, { by: req.user.id, ip: clientIp(req) });
  await audit.log({ shopId: req.shopId, userId: req.user.id, action: 'member.removed', targetType: 'member', targetId: id });
  res.json({ ok: true });
}

router.delete('/members/:id', requireShop, requirePermission('members.manage'), removeMember);
router.post('/members/:id/remove', requireShop, requirePermission('members.manage'), removeMember);

// ---------- کدهای شاگرد ----------
router.get('/staff-codes', requireShop, requirePermission('staffcode.view'), async (req, res) => {
  const rows = await staffCodes.list(req.shopId);
  res.json({
    codes: rows.map(r => ({
      id: r.id, hint: r.code_hint, role: r.role, status: r.status,
      createdAt: Number(r.created_at),
      expiresAt: r.expires_at ? Number(r.expires_at) : null,
      maxUses: r.max_uses, usedCount: r.used_count,
    })),
  });
});

/**
 * کد ثابت دکان.
 *
 * یک کد، برای همه‌ی شاگردها، که تا وقتی خودِ صاحب دکان عوضش نکند همان
 * می‌ماند. برخلاف کدهای یک‌بارمصرف، این هر بار قابل دیدن است چون از
 * shop_id ساخته می‌شود نه از دیتابیس خوانده.
 */
router.get('/staff-code', requireShop, requirePermission('staffcode.view'), async (req, res) => {
  const out = await staffCodes.standing(req.shopId, req.user.id);
  res.json({ code: out.code, id: out.id, role: out.role, generation: out.generation, standing: true, disabled: Boolean(out.disabled) });
});

/** خاموش کردنِ کدِ ثابت (STF-11) — بی اشتراک هم، چون بستنِ در همیشه باید ممکن باشد. */
router.post('/staff-code/disable', requireShop, requirePermission('staffcode.revoke'), async (req, res) => {
  const out = await staffCodes.disableStanding(req.shopId, req.user.id);
  await audit.log({ shopId: req.shopId, userId: req.user.id, action: 'staff_code.disabled', targetType: 'staff_code', detail: { generation: out.generation }, ip: clientIp(req) });
  res.json({ code: null, id: null, role: out.role, generation: out.generation, standing: true, disabled: true });
});

/** عوض کردن کد ثابت — برای وقتی که لو رفته باشد. شاگردهای فعلی می‌مانند. */
//  ⛔ کدِ تازه = درِ تازه به دکان (و کدِ خاموش‌شده را دوباره باز می‌کند) ⇒ فقط
//  از نشستِ تازه احراز‌شده (بازبینیِ امنیتی ۱۴۰۵/۰۷/۲۷، یافتهٔ ۳؛ `lib/reauth`)
router.post('/staff-code/rotate', requireShop, requirePermission('staffcode.create'), requireFeature('multi_device'), requireRecentAuth, async (req, res) => {
  const out = await staffCodes.rotateStanding(req.shopId, req.user.id);
  await audit.log({ shopId: req.shopId, userId: req.user.id, action: 'staff_code.rotated', targetType: 'staff_code', targetId: out.id, detail: { generation: out.generation } });
  res.json({ code: out.code, id: out.id, role: out.role, generation: out.generation, standing: true });
});

// «چند کاربر روی یک دکان» قابلیت اشتراکی است؛ بررسی‌اش اینجا سمت سرور
// انجام می‌شود، نه با پنهان کردن دکمه در گوشی.
router.post(['/staff-code', '/invite'], requireShop, requirePermission('staffcode.create'), requireFeature('multi_device'), async (req, res, next) => {
  const role = req.body?.role ? v.oneOf(req.body.role, [...STAFF_ROLES, 'courier'], { field: 'نقش' }) : 'staff';
  //  ⛔ کدِ دعوتِ نقشِ **بالاتر از شاگرد** یک درِ پشتیِ ماندگار است: نشستِ کهنهٔ
  //  صاحب دکان (گوشیِ باز، توکنِ دزدیده) با آن مدیرِ تازه می‌ساخت که پس از
  //  بیرون کردنِ نشست هم می‌ماند. پس همان تأییدِ دوبارهٔ «عوض کردنِ نقش»
  //  (`PATCH /members/:id`) را می‌خواهد. شاگرد و پیک مثلِ پیش (یافتهٔ ۳).
  //  A16: نقش‌های تازه هم تأیید می‌خواهند — انباردار اصلاحِ موجودی و حسابدار
  //  سابقه و عددِ مالی دارد که شاگرد ندارد؛ یک قاعده برای همه، نه فهرستِ استثنا.
  if (!INVITE_WITHOUT_REAUTH.has(role)) await assertFresh(req);
  //  دعوتِ پیک (DLV-01) — پشتِ پرچمِ `shop.delivery`، پیش‌فرض خاموش؛ همان
  //  سنجش‌های `routes/delivery.js` (بی پرچم ۴۰۴، بی اشتراکِ تحویل ۴۰۳)
  let maxUses, expiresAt;
  if (role === 'courier') {
    const st = await require('../lib/delivery').stateOf(req.shopId);
    if (!st.readable) return next(notFound('تحویل و پیک برای این دکان روشن نیست', 'delivery_disabled'));
    if (!st.entitled) return next(forbidden('این قابلیت نیازمندِ اشتراک است', 'subscription_required'));
    //  دعوتِ پیک: فقط ۱ بار و با مهلت (QA #282). بی مهلت ⇐ ۷۲ ساعت؛ ۰ («همیشه») یا بیش از سقف رد می‌شود
    const C = staffCodes.COURIER_INVITE;
    const rawUses = req.body?.maxUses;
    maxUses = rawUses === undefined || rawUses === null || rawUses === '' ? C.maxUses : Number(rawUses);
    if (maxUses !== C.maxUses) return next(badRequest('کدِ دعوتِ پیک فقط یک بار مصرف می‌شود', 'courier_invite_single_use'));
    const raw = req.body?.expiresInDays;
    if (raw === undefined || raw === null || raw === '') expiresAt = now() + C.defaultTtlMs;
    else {
      const d = Math.trunc(Number(raw));
      if (!Number.isFinite(d) || d < 1 || d > C.maxDays) {
        return next(badRequest(`مهلتِ کدِ دعوتِ پیک باید ۱ تا ${C.maxDays.toLocaleString('fa-IR')} روز باشد`, 'courier_invite_expiry'));
      }
      expiresAt = now() + d * 24 * 3600 * 1000;
    }
  } else {
    maxUses = v.integer(req.body?.maxUses, { field: 'تعداد استفاده', min: 0, max: 500, def: 1 });
    const days = v.integer(req.body?.expiresInDays, { field: 'مهلت', min: 0, max: 3650, def: 0 });
    expiresAt = days ? now() + days * 24 * 3600 * 1000 : null;
  }

  const out = await staffCodes.create(req.shopId, req.user.id, { role, expiresAt, maxUses });
  await audit.log({ shopId: req.shopId, userId: req.user.id, action: 'staff_code.created', targetType: 'staff_code', targetId: out.id, detail: { role, maxUses, expiresAt } });
  // کد فقط همین یک بار دیده می‌شود
  res.status(201).json({ code: out.code, id: out.id, role, maxUses, expiresAt });
});

router.delete('/staff-codes/:id', requireShop, requirePermission('staffcode.revoke'), async (req, res) => {
  const id = v.id(req.params.id, { field: 'شناسه کد' });
  await staffCodes.revoke(req.shopId, id, { by: req.user.id, ip: clientIp(req) });
  await audit.log({ shopId: req.shopId, userId: req.user.id, action: 'staff_code.revoked', targetType: 'staff_code', targetId: id });
  res.json({ ok: true });
});

// ---------- ورود شاگرد به دکان ----------
router.post(['/staff/join', '/join'], joinLimit, async (req, res) => {
  const code = v.text(req.body?.code, { max: 40, required: true, field: 'کد شاگرد' });
  const { shop, role, unchanged } = await staffCodes.redeem(code, req.user.id, clientIp(req));
  //  ⛔ S78: پیک‌شدن نشست‌های بی‌دامنه را درونِ تراکنشِ `redeem` بست؛ سوکت‌هایشان پس از آن، همین‌جا
  if (!unchanged) await require('../lib/sync-v1-live').accessChanged({ userId: req.user.id });
  const member = await shops.membershipOf(req.user.id, { shopId: shop.id });
  const ent = await entitlementOf(shop.id);
  //  عضوِ فعالی که کد را دوباره زد: هیچ چیز عوض نشد (نقش فقط از PATCH/PUT /members/:id)
  await audit.log({ shopId: shop.id, userId: req.user.id, action: 'staff.joined', detail: unchanged ? { role, unchanged: true } : { role }, ip: clientIp(req) });
  //  پیک (DLV-01): `redeem` نشست‌های بی‌دامنهٔ همین حساب — از جمله همین —
  //  را بست؛ نشستِ تازه با دامنهٔ `courier` روی همان دستگاه همین‌جا داده می‌شود
  if (role === 'courier' && !unchanged) {
    const tokens = require('../lib/tokens');
    const deviceId = req.tokenRow?.device_id || null;
    const access = await tokens.issue({ kind: 'access', subjectId: req.user.id, deviceId, ttlMs: config.tokens.accessTtlMs, app: 'shop' });
    const refresh = await tokens.issue({ kind: 'refresh', subjectId: req.user.id, deviceId, ttlMs: config.tokens.refreshTtlMs, app: 'shop' });
    //  همان شکلِ پاسخِ پیوستن (`role` در بالا، بی مجوز) + نشستِ تازه که برنامه جایگزین می‌کند
    return res.status(201).json(shopPayload(shop, member, {
      courier: true,
      accessToken: access.token, accessExpiresAt: access.expiresAt,
      refreshToken: refresh.token, refreshExpiresAt: refresh.expiresAt,
      deviceId,
    }));
  }
  res.status(201).json(shopPayload(shop, member, {
    entitlement: { source: ent.source, subscription: ent.subscription, trial: ent.trial },
  }));
});

// ---------- تنظیمات مشترک دکان ----------
/*
 * «سری سند»ِ این دستگاه — F0-03.
 *
 * برنامهٔ اندروید و کامپیوتر هنگامِ پیوستن (نخستین همگام‌سازی) یک بار
 * می‌پرسند و نگهش می‌دارند؛ شمارهٔ نمایشیِ فاکتور `{سری}-{شماره}` می‌شود.
 * هر عضوِ دکان (صاحب یا شاگرد) برای دستگاهِ خودش می‌گیرد. شرح در
 * `lib/doc-series.js`.
 */
router.post('/series', requireShop, async (req, res) => {
  const deviceId = v.id(req.body?.deviceId, { field: 'شناسه دستگاه', max: 80 });
  const out = await require('../lib/doc-series').seriesFor(req.shopId, deviceId, req.user.id);
  res.json({ series: out.series, created: out.created });
});

//  ⛔ `GET`/`PUT /settings` (کلِ سندِ `shop_settings` یک‌جا) برداشته شد (۱۴۰۵/۰۸/۲۲): هیچ برنامه‌ای صدایش نمی‌زد؛
//  تنظیماتِ دکان فقط از `/api/shop/settings-sync` (پرچمِ `shop.settings_sync`) و سربرگ از `/api/shop/receipt-profile`.

// ---------- سابقه‌ی عملیات دکان ----------
router.get('/audit', requireShop, requirePermission('audit.view'), async (req, res) => {
  const limit = v.integer(req.query?.limit, { min: 1, max: 500, def: 100 });
  const rows = await many(
    `SELECT id, user_id, action, target_type, target_id, detail, created_at
       FROM audit_logs WHERE shop_id=$1 ORDER BY created_at DESC LIMIT $2`,
    [req.shopId, limit]
  );
  res.json({ entries: rows });
});

//  کارمندان، مجوزها و دستگاه‌ها (STF-01..03، STF-10) — زیرِ همان `requireUser`
router.use(require('./shop-staff'));
//  ۲-۹: دسترسیِ پشتیبانی — صاحبِ دکان می‌بیند، می‌پذیرد، رد یا لغو می‌کند (`lib/support-access.js`)
router.use(require('./shop-support-access'));

module.exports = router;
