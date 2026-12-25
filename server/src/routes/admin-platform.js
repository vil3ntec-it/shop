'use strict';
/**
 * بخش‌های تازه‌ی پنل مدیریت.
 *
 * از `routes/admin.js` جداست تا آن فایل هزار خطی نشود؛ هر دو زیر همان
 * `requireAdmin` سوار می‌شوند، پس قاعده‌ی دسترسی یکی است.
 *
 * اینجا هفت چیز هست که تا امروز در پنل نبود:
 *   • تخفیف روی نرخ‌های وی‌آی‌پی
 *   • کد وی‌آی‌پی، با ایمیلی که خودِ سرور می‌فرستد
 *   • بازدیدکننده‌ها — از جمله مهمان‌هایی که هنوز حساب نساخته‌اند
 *   • چت پشتیبانی
 *   • اشتراک‌هایی که دارند تمام می‌شوند
 *   • برنامه‌ها و سایت‌های دیگرِ صاحب سامانه
 *   • تنظیمات ایمیل و پوش
 */
const express = require('express');
const { one, many, now } = require('../db');
const v = require('../lib/validate');
const plans = require('../lib/plans');
const mailer = require('../lib/mailer');
//  باتِ پمپ در ریپوی پمپ است (lib/bots.js)؛ نبود ⇒ «نصب نیست»
const bots = require('../lib/bots');
const push = require('../lib/push');
const vip = require('../lib/vip-codes');
const maskCards = (t) => require('../lib/ops-errors').maskCards(t);   //  S117: یادداشتِ پنل بی شمارهٔ کاملِ کارت
const visitors = require('../lib/visitors');
const support = require('../lib/support');
const apps = require('../lib/managed-apps');
const subs = require('../lib/subscriptions');
const audit = require('../lib/audit');
const { sanitizeFeatures } = require('../lib/features');
const { requireSuperAdmin } = require('../middleware/auth');
const { rateLimit, clientIp } = require('../middleware/ratelimit');
const { badRequest, notFound } = require('../middleware/errors');
const { requireReason } = require('../lib/admin-access');

const router = express.Router();

/* ==========================================================
   تخفیف روی پلن‌ها
   ==========================================================
   قیمتِ اصلی دست نمی‌خورد؛ تخفیف کنارش می‌نشیند و وقتی مهلتش تمام شد
   خودبه‌خود برمی‌گردد. پس مدیر لازم نیست عددِ قبلی را جایی یادداشت کند.
*/

router.put('/plans/:code/discount', requireSuperAdmin, async (req, res, next) => {
  try {
    const code = v.text(req.params.code, { max: 20, required: true, field: 'کد پلن' });
    //  ⚠️ بخش هم لازم است: بی آن، تخفیفی که برای دکان‌ها گذاشته می‌شد
    //  روی پلنِ هم‌نامِ پمپ هم می‌نشست.
    const app = String(req.query?.app || req.body?.app || '').trim().toLowerCase() === 'pump'
      ? 'pump' : 'shop';
    const p = await plans.getPlan(code, app);
    if (!p) return next(notFound('پلن پیدا نشد'));

    const percent = v.integer(req.body?.percent, { field: 'درصد تخفیف', min: 0, max: 95, def: 0 });
    const price = req.body?.price === undefined || req.body?.price === null || req.body?.price === ''
      ? null : v.integer(req.body.price, { field: 'قیمت با تخفیف', min: 0, max: 1e7 });
    const label = v.text(req.body?.label, { max: 40 });
    const until = v.timestamp(req.body?.until, { def: null });

    if (price !== null && price >= p.price_afn) {
      return next(badRequest('قیمت با تخفیف باید کمتر از قیمت اصلی باشد', 'bad_discount'));
    }
    if (until !== null && until <= now()) {
      return next(badRequest('مهلت تخفیف باید در آینده باشد', 'bad_until'));
    }

    const row = await one(
      `UPDATE plans SET discount_percent=$2, discount_price=$3, discount_label=$4,
              discount_until=$5, updated_at=$6 WHERE code=$1 AND app=$7 RETURNING *`,
      [code, percent, price, label, until, now(), app]
    );
    await audit.log({
      actorType: 'admin', userId: req.admin.id, action: 'admin.plan_discount',
      targetType: 'plan', targetId: code, detail: { percent, price, until },
    });
    res.json({ plan: plans.shapePlan(row) });
  } catch (err) { next(err); }
});

/** برداشتن تخفیف — قیمت به همان عددِ اصلی برمی‌گردد. */
router.delete('/plans/:code/discount', requireSuperAdmin, async (req, res, next) => {
  try {
    const code = v.text(req.params.code, { max: 20, required: true, field: 'کد پلن' });
    const app = String(req.query?.app || req.body?.app || '').trim().toLowerCase() === 'pump'
      ? 'pump' : 'shop';
    const row = await one(
      `UPDATE plans SET discount_percent=0, discount_price=NULL, discount_label='',
              discount_until=NULL, updated_at=$2 WHERE code=$1 AND app=$3 RETURNING *`,
      [code, now(), app]
    );
    if (!row) return next(notFound('پلن پیدا نشد'));
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.plan_discount_cleared', targetId: code });
    res.json({ plan: plans.shapePlan(row) });
  } catch (err) { next(err); }
});

/* ==========================================================
   کد وی‌آی‌پی
   ========================================================== */

router.get('/profile-links', async (req, res, next) => {
  try {
    const links = JSON.parse(await plans.getConfig('shop_profile_links', '{}'));
    res.json({ links });
  } catch (err) { next(err); }
});

router.put('/profile-links', requireSuperAdmin, async (req, res, next) => {
  let links;
  try {
    links = require('../lib/profile-links').profileLinks(req.body?.links);
  } catch {
    return next(badRequest('نشانی صفحه یا کانال را با https وارد کنید', 'invalid_profile_link'));
  }
  try {
    await plans.setConfig('shop_profile_links', JSON.stringify(links));
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.profile_links_updated',
      targetType: 'app_config', targetId: 'shop_profile_links', detail: { networks: Object.keys(links) } });
    res.json({ links });
  } catch (err) { next(err); }
});

router.get('/vip-codes', async (req, res, next) => {
  try {
    res.json({
      codes: await vip.list({
        status: v.text(req.query?.status, { max: 20 }),
        limit: v.integer(req.query?.limit, { min: 1, max: 300, def: 100 }),
      }),
    });
  } catch (err) { next(err); }
});

/**
 * ساخت کد و — اگر ایمیل داده شده باشد — فرستادنش.
 *
 * کدِ خام فقط همین یک بار در پاسخ می‌آید. بعد از این، حتی خودِ سرور هم
 * نمی‌تواند نشانش بدهد؛ پس مدیر یا همان لحظه برش می‌دارد یا می‌گذارد
 * ایمیل کارش را بکند.
 */
router.post('/vip-codes', requireSuperAdmin, async (req, res, next) => {
  try {
    const email = v.text(req.body?.email, { max: 160 });
    if (email && !email.includes('@')) return next(badRequest('نشانی ایمیل درست نیست', 'bad_email'));
    //  ⛔ «فقط ایمیل» (۱۴۰۵/۰۸/۲۳): کدِ VIP ِ دکان دیگر پیامک نمی‌شود (حسابِ پیامک لازم نیست) ⇐ به‌جایش همان ایمیل؛
    //  `phone` ِ بدنه نادیده است. پیامکِ کدِ VIP فقط برای پمپ مانده (`admin-pump.js`، کدِ پمپ دست نمی‌خورد).

    const { code, row } = await vip.create({
      plan: v.text(req.body?.plan, { max: 20 }) || 'custom',
      days: req.body?.days === undefined || req.body?.days === null || req.body?.days === ''
        ? null : v.integer(req.body.days, { field: 'روزها', min: 1, max: 3650 }),
      features: req.body?.features ? sanitizeFeatures(req.body.features) : [],
      maxDevices: v.integer(req.body?.maxDevices, { field: 'تعداد دستگاه', min: 1, max: 100, def: 10 }),
      note: maskCards(v.text(req.body?.note, { max: 300 })),
      email: email ? email.toLowerCase() : '',
      shopId: req.body?.shopId ? v.id(req.body.shopId) : null,
      expiresInDays: v.integer(req.body?.expiresInDays, { field: 'مهلت', min: 0, max: 365, def: 30 }),
      createdBy: req.admin.id,
    });

    //  ایمیل همین‌جا و همین حالا. نتیجه‌اش — رفت یا نرفت و چرا — در همان
    //  ردیف می‌نشیند، پس مدیر «ساخته شد» نمی‌بیند در حالی که چیزی بیرون
    //  نرفته.
    const finalRow = email ? await vip.mail(row.id, code) : vip.shape(row);

    await audit.log({
      actorType: 'admin', userId: req.admin.id, action: 'admin.vip_code_created',
      targetType: 'vip_code', targetId: row.id,
      detail: { plan: row.plan, days: row.days, email: email ? 'yes' : 'no' },
    });

    res.status(201).json({
      code,                       // فقط همین یک بار
      vipCode: finalRow,
      emailStatus: finalRow.emailStatus,
      emailError: finalRow.emailError,
      smsStatus: finalRow.smsStatus,
      smsError: finalRow.smsError,
    });
  } catch (err) { next(err); }
});

router.post('/vip-codes/:id/revoke', async (req, res, next) => {
  try {
    const row = await vip.revoke(v.id(req.params.id));
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.vip_code_revoked', targetId: row.id });
    res.json({ vipCode: row });
  } catch (err) { next(err); }
});

/* ==========================================================
   بازدیدکننده‌ها
   ========================================================== */

router.get('/visitors', async (req, res, next) => {
  try {
    res.json({
      visitors: await visitors.list({
        app: v.text(req.query?.app, { max: 40 }),
        onlyGuests: v.bool(req.query?.guests, false),
        q: v.text(req.query?.q, { max: 60 }),
        limit: v.integer(req.query?.limit, { min: 1, max: 300, def: 100 }),
        offset: v.integer(req.query?.offset, { min: 0, max: 1e6, def: 0 }),
      }),
      summary: await visitors.summary({ app: v.text(req.query?.app, { max: 40 }) }),
    });
  } catch (err) { next(err); }
});

/* ==========================================================
   چت پشتیبانی
   ========================================================== */

router.get('/support/threads', async (req, res, next) => {
  try {
    res.json({
      threads: await support.list({
        status: v.text(req.query?.status, { max: 20 }),
        q: v.text(req.query?.q, { max: 60 }),
        //  ⚠️ بی این، گفت‌وگوهای پمپ و دکان در یک فهرست قاطی می‌شدند و
        //  مدیر نمی‌توانست فقط پمپ‌ها را ببیند
        app: v.oneOf(req.query?.app, ['shop', 'pump'], { field: 'بخش', def: '' }),
        limit: v.integer(req.query?.limit, { min: 1, max: 200, def: 100 }),
        offset: v.integer(req.query?.offset, { min: 0, max: 1e6, def: 0 }),
      }),
      unread: await support.unreadForAdmin(),
    });
  } catch (err) { next(err); }
});

router.get('/support/threads/:id', async (req, res, next) => {
  try {
    const id = v.id(req.params.id);
    const row = await one('SELECT * FROM support_threads WHERE id=$1', [id]);
    if (!row) return next(notFound('این گفت‌وگو پیدا نشد', 'thread_not_found'));
    const after = v.integer(req.query?.after, { min: 0, max: 1e15, def: 0 });
    //  باز کردنِ گفت‌وگو یعنی مدیر دیدش — و دیدنِ گفت‌وگوی یک حساب سابقه دارد (TEN-04)؛
    //  نظرسنجیِ پیام‌های تازه (`after`) نه، وگرنه سابقه هر چند ثانیه یک ردیف می‌گرفت
    if (!after) {
      await support.markRead(id, 'admin');
      await audit.log({
        shopId: row.shop_id || '', actorType: 'admin', userId: req.admin.id, action: 'admin.support_thread_viewed',
        targetType: 'support_thread', targetId: id, ip: clientIp(req),
        detail: { app: row.app, ...(row.station_id ? { tenantId: row.station_id } : {}) },
      });
    }
    res.json({
      thread: support.shapeThread(row),
      messages: await support.messages(id, { after }),
      serverTime: now(),
    });
  } catch (err) { next(err); }
});

router.post('/support/threads/:id/messages', async (req, res, next) => {
  try {
    const id = v.id(req.params.id);
    const kind = v.oneOf(req.body?.kind, ['text', ...support.MEDIA_KINDS], { field: 'نوعِ پیام', def: 'text' });
    const raw = req.body?.body ?? req.body?.text;
    const body = kind === 'text' || String(raw ?? '').trim() ? support.cleanBody(raw) : '';
    const message = await support.post(id, {
      sender: 'admin',
      senderId: req.admin.id,
      senderName: req.admin.name || req.admin.username,
      body,
      kind,
      mediaId: kind === 'text' ? null : req.body?.mediaId,
    });
    await support.markRead(id, 'admin');
    res.status(201).json({ message });
  } catch (err) { next(err); }
});

/*
 *  رسانهٔ پشتیبانی — فقط رشته‌های پمپ (برنامهٔ دکان رسانه را نشان
 *  نمی‌دهد). ⛔ فقط در عبور: رسانه‌ای که پمپ فرستاده همان لحظه که مدیر
 *  کاملش را گرفت از سرور پاک می‌شود؛ پنلِ سرورِ خانگی نسخهٔ خودش را روی
 *  دیسکِ خودش نگه می‌دارد.
 */
router.post('/support/threads/:id/media', support.rawMedia, async (req, res, next) => {
  try {
    const id = v.id(req.params.id);
    const row = await one('SELECT id, app FROM support_threads WHERE id=$1', [id]);
    if (!row) return next(notFound('این گفت‌وگو پیدا نشد', 'thread_not_found'));
    if (row.app !== 'pump') return next(badRequest('رسانه فقط در پشتیبانیِ پمپ', 'media_not_supported'));
    const out = await support.putMedia({
      threadId: id, uploader: 'admin',
      mime: req.headers['content-type'] || '', buf: Buffer.isBuffer(req.body) ? req.body : null,
    });
    res.status(201).json({ ok: true, ...out });
  } catch (err) { next(err); }
});

router.get('/support/media/:mid', async (req, res, next) => {
  try {
    const m = await support.getMedia({ id: req.params.mid });
    if (!m) return next(notFound(require('../lib/chat-relay').GONE_MESSAGE, 'media_gone'));
    support.sendMedia(req, res, m, 'admin');
  } catch (err) { next(err); }
});

router.post('/support/threads/:id/status', async (req, res, next) => {
  try {
    const id = v.id(req.params.id);
    const status = v.oneOf(req.body?.status, ['open', 'pending', 'closed'], { field: 'وضعیت' });
    const thread = await support.setStatus(id, status);
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.support_status', targetType: 'support_thread', targetId: id, detail: { status } });
    res.json({ thread });
  } catch (err) { next(err); }
});

/**
 * پیام همگانی — به دکان‌دارها، به پمپ‌دارها، یا به هر دو.
 *
 * ⛔ **تا امروز فقط `shops` را می‌گرفت.** یعنی هر پیامی که مدیر
 * می‌فرستاد — «سرور فردا خاموش است»، «قیمت‌ها عوض شد» — به هیچ
 * پمپ‌بنزینی نمی‌رسید، و هیچ‌جا هم گفته نمی‌شد که نرسیده. مدیر
 * «۴۲ نفر» می‌دید و خیالش راحت بود.
 *
 * ⚠️ **پمپی که صاحب ندارد هم پیام می‌گیرد.** برنامهٔ کامپیوترِ پمپ
 * حساب ندارد (`owner_user_id` می‌تواند خالی باشد) و رشته‌اش به
 * `station_id` بسته است، نه به آدم. اگر فقط پمپ‌های صاحب‌دار را
 * می‌گرفتیم، تازه‌ترین مشتری‌ها — همان‌هایی که هنوز گوشی وصل نکرده‌اند —
 * هیچ‌وقت خبر نمی‌شدند.
 *
 * محدود شده به همان‌هایی که مدیر انتخاب می‌کند؛ «همه» هم سقف دارد تا
 * یک اشتباه، هزار پیام نفرستد.
 */
router.post('/support/broadcast', rateLimit({ max: require('../config').rateLimit.broadcastMax, keyPrefix: 'admin-broadcast' }), async (req, res, next) => {
  try {
    const body = support.cleanBody(req.body?.body);
    const target = v.oneOf(req.body?.target, ['expiring', 'active', 'all'], { field: 'گیرنده', def: 'expiring' });
    const app = v.oneOf(req.body?.app, ['shop', 'pump', 'both'], { field: 'بخش', def: 'shop' });
    const limit = v.integer(req.body?.limit, { min: 1, max: 500, def: 200 });

    /** گیرنده‌های بخشِ دکان. */
    async function shopTargets() {
      if (target === 'expiring') {
        const rows = await subs.expiringSoon({ withinDays: 7, includeExpired: 3, limit });
        return rows.map(r => ({ app: 'shop', userId: r.ownerUserId, shopId: r.shopId, who: r.ownerName }));
      }
      const rows = await many(
        `SELECT s.id AS shop_id, s.owner_user_id, u.name
           FROM shops s JOIN users u ON u.id = s.owner_user_id
          WHERE s.status='active'
            AND ($1 = 'all' OR EXISTS (
                  SELECT 1 FROM subscriptions x
                   WHERE x.shop_id = s.id AND x.status='active'))
          ORDER BY s.created_at DESC LIMIT $2`,
        [target, limit]
      );
      return rows.map(r => ({ app: 'shop', userId: r.owner_user_id, shopId: r.shop_id, who: r.name }));
    }

    /** گیرنده‌های بخشِ پمپ — با یا بی صاحب. */
    async function pumpTargets() {
      if (target === 'expiring') {
        const rows = await subs.pump.expiringSoon({ withinDays: 7, includeExpired: 3, limit });
        return rows.map(r => ({
          app: 'pump', userId: r.ownerUserId || '', stationId: r.tenantId, who: r.ownerName || r.tenantName || '',
        }));
      }
      const rows = await many(
        `SELECT st.id AS station_id, st.owner_user_id, st.name, u.name AS owner_name
           FROM stations st
           LEFT JOIN users u ON u.id = st.owner_user_id
          WHERE st.status='active'
            AND ($1 = 'all' OR EXISTS (
                  SELECT 1 FROM station_subscriptions x
                   WHERE x.station_id = st.id AND x.status='active'))
          ORDER BY st.created_at DESC LIMIT $2`,
        [target, limit]
      );
      return rows.map(r => ({
        app: 'pump', userId: r.owner_user_id || '', stationId: r.station_id,
        who: r.owner_name || r.name || '',
      }));
    }

    const owners = [
      ...(app === 'shop' || app === 'both' ? await shopTargets() : []),
      ...(app === 'pump' || app === 'both' ? await pumpTargets() : []),
    ];

    let sent = 0;
    const failed = [];
    for (const o of owners) {
      try {
        await support.systemMessage({
          app: o.app, userId: o.userId || '', shopId: o.shopId || '',
          stationId: o.stationId || '', who: o.who || '', body,
        });
        sent++;
      } catch (err) {
        //  ⚠️ نرسیدن به یکی، نباید جلوی بقیه را بگیرد — ولی بی‌صدا هم
        //  نمی‌ماند: شمارِ نرسیده‌ها در پاسخ می‌آید تا مدیر «همه رفت»
        //  نبیند در حالی که نرفته.
        failed.push(o.stationId || o.shopId || o.userId);
        console.error('[broadcast]', err.message);
      }
    }
    await audit.log({
      actorType: 'admin', userId: req.admin.id, action: 'admin.broadcast',
      detail: { target, app, sent, failed: failed.length },
    });
    res.json({ sent, targets: owners.length, failed: failed.length, app, target });
  } catch (err) { next(err); }
});

/* ==========================================================
   اشتراک‌های رو به پایان
   ========================================================== */

router.get('/subscriptions/expiring', async (req, res, next) => {
  try {
    await subs.expireDue();
    res.json({
      expiring: await subs.expiringSoon({
        withinDays: v.integer(req.query?.days, { field: 'روزها', min: 1, max: 90, def: 7 }),
        includeExpired: v.integer(req.query?.expired, { field: 'روزها', min: 0, max: 90, def: 3 }),
        limit: v.integer(req.query?.limit, { min: 1, max: 300, def: 100 }),
      }),
      serverTime: now(),
    });
  } catch (err) { next(err); }
});

/** خبر دادن دستی به کسانی که اشتراکشان نزدیک پایان است. */
router.post('/subscriptions/notify-expiring', async (req, res, next) => {
  try {
    const out = await subs.notifyExpiring();
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.expiry_notified', detail: out });
    res.json(out);
  } catch (err) { next(err); }
});

/* ==========================================================
   برنامه‌ها و سایت‌های دیگر
   ========================================================== */

router.get('/apps', async (req, res, next) => {
  try {
    res.json({ apps: await apps.list({ includeArchived: v.bool(req.query?.archived, false) }) });
  } catch (err) { next(err); }
});

/*
 *  ⛔ SEC-API-03 — ساختن و ویرایشِ برنامه یعنی گذاشتنِ نشانی‌ای که **سرور** خودش به آن وصل
 *  می‌شود (`checkHealth`) و وضعیت، زمان و پیامِ خطایش را پس می‌دهد. تا ۲.۱۴.۴ هر مدیرِ معمولی
 *  می‌توانست `healthUrl` را ‎http://127.0.0.1:5432/‎ یا هر نشانیِ شبکهٔ خانگی بگذارد و با
 *  «سنجیدنِ سلامت» درگاه‌های پشتِ سرور را بشمارد (SSRF). حالا فقط مدیرِ ارشد — همان کسی که
 *  کلیدِ برنامه را هم می‌چرخاند — و فقط http/https (`managed-apps.cleanUrl`).
 */
router.post('/apps', requireSuperAdmin, async (req, res, next) => {
  try {
    const app = await apps.create(req.body || {});
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.app_created', targetId: app.id, detail: { slug: app.slug } });
    res.status(201).json({ app });
  } catch (err) { next(err); }
});

router.put('/apps/:id', requireSuperAdmin, async (req, res, next) => {
  try {
    const app = await apps.update(v.id(req.params.id), req.body || {});
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.app_updated', targetId: app.id });
    res.json({ app });
  } catch (err) { next(err); }
});

router.delete('/apps/:id', async (req, res, next) => {
  try {
    const app = await apps.remove(v.id(req.params.id));
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.app_archived', targetId: app.id });
    res.json({ app });
  } catch (err) { next(err); }
});

/** کلید تازه. خام فقط همین یک بار برمی‌گردد. */
router.post('/apps/:id/key', requireSuperAdmin, async (req, res, next) => {
  try {
    const out = await apps.rotateKey(v.id(req.params.id));
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.app_key_rotated', targetId: out.app.id });
    res.json(out);
  } catch (err) { next(err); }
});

/** سنجیدن سلامتِ همه — از سرور، نه از گوشیِ مدیر. */
router.post('/apps/health', async (req, res, next) => {
  try {
    res.json({ checked: await apps.checkHealth(), apps: await apps.list() });
  } catch (err) { next(err); }
});

/* ==========================================================
   تنظیمات ایمیل
   ========================================================== */

/* ==========================================================
   مهرها — «آخرین باری که هر دفتر عوض شد»
   ========================================================== */

/**
 * تورِ ایمنیِ زنده بودنِ پنلِ سرورِ خانگی.
 *
 * ── چرا هست ─────────────────────────────────────────────────────────
 * راهِ اصلی pushِ خودِ این سرور است (`lib/panel-live.js`): تا چیزی عوض
 * می‌شود، پنل همان لحظه خبردار می‌شود. ولی اگر آن یک درخواست گم شود —
 * یا پنلِ تازه با سرورِ حسابِ قدیمی کار کند — پنل باید راهِ دومی داشته
 * باشد که نه داده می‌خواهد و نه سنگین است.
 *
 * ⛔ **این مسیر هیچ داده‌ای نمی‌دهد، فقط عدد.** بیشینهٔ زمانِ هر دفتر.
 *    پس هرچند تب در پنل باز باشد، بارِ این سرور همان یکی است.
 *
 * ⚠️ و هر پرس‌وجو سبک است: `MAX(<ستونِ زمان>)` روی همان ایندکسی که از
 *    قبل هست. جدولِ نبوده صفر می‌دهد، نه خطا — سرورِ تازه‌تر از مهاجرت.
 */
router.get('/stamps', async (req, res, next) => {
  const stamp = async (sql) => {
    try {
      const row = await one(sql);
      return Number(row?.t || 0) || 0;
    } catch { return 0; }
  };

  try {
    const [logins, otp, support, customers, plansAt, notices, sales, sync] = await Promise.all([
      stamp('SELECT MAX(created_at) AS t FROM login_requests'),
      /*
       *  ⛔ **دفترِ دومِ کدها هم مهر می‌خورد.**
       *
       *  تا ۲.۸.۳ این مهر فقط از `login_requests` می‌آمد، پس کدِ
       *  **ثبت‌نام** و **رمزِ فراموش‌شده** (که در `otp_codes` می‌نشینند)
       *  هیچ‌وقت گذرگاهِ زنده را بیدار نمی‌کردند: کد ساخته می‌شد و صفحهٔ
       *  «کدهای شش‌رقمی» تا تازه کردنِ دستی هیچ نمی‌دانست.
       *
       *  یعنی میزش را در ۲.۸.۳ ساختیم ولی **زنده‌اش نکردیم** — همان درس،
       *  این بار از سمتِ نبض.
       */
      stamp('SELECT MAX(created_at) AS t FROM otp_codes'),
      stamp('SELECT MAX(created_at) AS t FROM support_messages'),
      stamp('SELECT MAX(created_at) AS t FROM subscriptions'),
      stamp('SELECT MAX(changed_at) AS t FROM plan_price_history'),
      stamp('SELECT MAX(created_at) AS t FROM notices'),
      stamp('SELECT MAX(created_at) AS t FROM sub_payments'),
      stamp('SELECT MAX(created_at) AS t FROM client_errors'),
    ]);
    res.json({
      ok: true,
      stamps: {
        //  ⚠️ «کدها» تازه‌ترینِ **هر دو** دفتر است، چون صفحهٔ کدهای پنل هر
        //  دو سرچشمه را نشان می‌دهد؛ «ورودها» فقط دفترِ خودش.
        codes: Math.max(logins, otp),
        logins,
        support,
        customers,
        plans: plansAt,
        notices,
        sales,
        sync,
      },
    });
  } catch (err) { next(err); }
});

router.get('/email', async (req, res, next) => {
  try {
    res.json({ email: await mailer.masked() });
  } catch (err) { next(err); }
});

router.put('/email', requireSuperAdmin, async (req, res, next) => {
  try {
    const body = req.body || {};
    const patch = {};
    if (body.provider !== undefined) {
      patch.provider = v.oneOf(body.provider, ['log', 'smtp', 'api'], { field: 'راه ارسال' });
    }
    if (body.secure !== undefined) {
      patch.secure = v.oneOf(body.secure, ['ssl', 'starttls', 'none'], { field: 'حالت رمزنگاری' });
    }
    for (const name of ['from', 'fromName', 'host', 'user', 'url', 'otpSubject']) {
      if (body[name] !== undefined) patch[name] = v.text(body[name], { max: 1000, field: name });
    }
    // Only the text body is multiline. Keep header fields single-line.
    if (body.otpTemplate !== undefined) {
      const raw = typeof body.otpTemplate === 'string' ? body.otpTemplate : '';
      patch.otpTemplate = raw.trim().replace(/\r\n?/g, '\n').slice(0, 1000)
        .split('\n').map(line => v.text(line, { max: 1000 })).join('\n');
    }
    if (body.port !== undefined) patch.port = String(v.integer(body.port, { field: 'پورت', min: 1, max: 65535, def: 587 }));

    //  رمز و کلید فقط وقتی عوض می‌شوند که مدیر واقعاً چیزی نوشته باشد —
    //  چون آن‌ها را نمی‌بیند، پس نباید بتواند ندانسته پاکشان کند
    if (body.clearPass === true) patch.pass = '';
    else if (typeof body.pass === 'string' && body.pass.trim()) patch.pass = body.pass.trim();
    if (body.clearKey === true) patch.key = '';
    else if (typeof body.key === 'string' && body.key.trim()) patch.key = body.key.trim();

    const saved = await mailer.save(patch);
    await audit.log({
      actorType: 'admin', userId: req.admin.id, action: 'admin.email_settings',
      detail: { provider: saved.provider, host: saved.host, passChanged: patch.pass !== undefined },
    });
    res.json({ email: await mailer.masked() });
  } catch (err) { next(err); }
});

/**
 * آزمایش واقعی — یک ایمیل به نشانیِ خودِ مدیر.
 *
 * خطای سرویس، خطای سرورِ ما نیست: پاسخ ۲۰۰ با `ok:false` می‌آید تا
 * برنامه‌ی مدیریت بتواند متنِ خودِ سرورِ ایمیل را نشان بدهد — همان که
 * می‌گوید دقیقاً چه چیزی غلط است.
 */
router.post('/email/test', rateLimit({ max: 10, keyPrefix: 'admin-email-test' }), async (req, res, next) => {
  try {
    const to = v.text(req.body?.to, { max: 160, required: true, field: 'ایمیل' });
    if (!to.includes('@')) return next(badRequest('نشانی ایمیل درست نیست', 'bad_email'));
    try {
      const out = await mailer.send({
        to,
        subject: 'آزمایش ایمیل KARMOD3',
        text: 'اگر این را می‌بینید، ایمیل سرور درست کار می‌کند.',
        //  همان مدلی که به مشتری می‌رود، تا مدیر همان را ببیند که مشتری می‌بیند
        html: require('../lib/mail-templates').messageHtml({
          app: String(req.body?.app || 'shop'),
          title: 'ایمیل کار می‌کند',
          body: 'این یک پیام آزمایشی از سرورِ KARMOD3 است.\n\nحالا کد ثبت‌نام و کد اشتراک هم به همین شکل برای کاربران می‌رود.',
        }) || mailer.card({
          title: 'ایمیل کار می‌کند',
          lead: 'این یک پیام آزمایشی از سرورِ KARMOD3 است.',
          body: 'حالا کد ثبت‌نام و کد اشتراک هم به همین شکل برای کاربران می‌رود.',
        }),
      });
      await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.email_test', detail: { to, via: out.via } });
      res.json({ ok: true, via: out.via, response: out.response || '' });
    } catch (err) {
      res.json({ ok: false, error: String(err.message || err).slice(0, 400) });
    }
  } catch (err) { next(err); }
});

/* ==========================================================
   پشتیبانِ هر حساب — از دیدِ مدیر
   ----------------------------------------------------------
   ⚠️ این با `/admin/backups` یکی **نیست** و نباید یکی شود.
   آن یکی `pg_dump`ِ کلِ دیتابیس است و مالِ صاحبِ سامانه؛ این یکی
   فایلِ خودِ یک دکان یا یک پمپ است. برگرداندنِ یکی از آن یکی یعنی
   برگرداندنِ همهٔ مشتری‌ها به دیروز — کاری که هیچ‌کس نمی‌کند.

   ⚠️ `app` از مسیر می‌آید ولی خطرناک نیست: `forApp` فقط دو نام را
   می‌شناسد و هر چیز دیگری به بخشِ دکان می‌افتد، پس نامِ جدول و پوشه
   هیچ‌وقت از درخواست ساخته نمی‌شود.
   ========================================================== */
const acctBackups = require('../lib/account-backups');

function backupStore(req) {
  const app = String(req.params.app || '').toLowerCase();
  if (app !== 'shop' && app !== 'pump') throw badRequest('بخش معتبر نیست', 'bad_app');
  return acctBackups.forApp(app);
}

router.get('/accounts/:app/:tenantId/backups', async (req, res, next) => {
  try {
    const store = backupStore(req);
    const id = v.text(req.params.tenantId, { max: 64, required: true, field: 'شناسهٔ حساب' });
    res.json({
      app: store.app,
      backups: await store.list(id, { limit: v.integer(req.query?.limit, { min: 1, max: 500, def: 100 }) }),
      stats: await store.stats(id),
    });
  } catch (err) { next(err); }
});

/*
 *  ⛔ دانلودِ پشتیبانِ یک حساب یعنی «خروجیِ» کلِ دادهٔ خصوصیِ او (فروش،
 *  قرض، مشتری). پس: فقط مدیرِ ارشد، فقط با دلیلِ نوشته، و هر بار یک ردیفِ
 *  سابقه با همان دلیل — ADMIN-CONTROL-PLANE.md، v3 ۳۹.۸.
 */
router.get('/accounts/:app/:tenantId/backups/:id', requireSuperAdmin, async (req, res, next) => {
  try {
    //  SEC-AUTH-13: خروجیِ دادهٔ خصوصی هم «کارِ حساس» است، با آن‌که GET است (پرچمِ خاموشِ ADMIN_REAUTH)
    await require('../lib/admin-guard').assertFresh(req);
    const store = backupStore(req);
    const tenantId = v.text(req.params.tenantId, { max: 64, required: true, field: 'شناسهٔ حساب' });
    const reason = requireReason(req);
    const { row, data } = await store.read(
      tenantId,
      v.text(req.params.id, { max: 64, required: true, field: 'شناسه' })
    );
    //  TEN-04: پرچمِ خاموشِ `security / admin.support_grant` ⇒ فقط با اجازهٔ زندهٔ «خروجی» ِ همین کس (`lib/support-access.js`)
    const grant = await require('../lib/support-access').grantForExport(req, store.app, tenantId, 'backup_download');
    await audit.log({
      shopId: store.app === 'shop' ? tenantId : '',
      actorType: 'admin', userId: req.admin.id, action: 'admin.account_backup_downloaded',
      targetType: 'account_backup', targetId: row.id, ip: clientIp(req),
      detail: { app: store.app, tenantId, reason, bytes: data.length, ...(grant ? { grant } : {}) },
    });
    res.set('Content-Type', 'application/octet-stream');
    res.set('Content-Length', String(data.length));
    res.set('Content-Disposition', `attachment; filename="${row.name}"`);
    res.set('X-Backup-Sha256', row.sha256);
    res.send(data);
  } catch (err) { next(err); }
});

router.delete('/accounts/:app/:tenantId/backups/:id', requireSuperAdmin, async (req, res, next) => {
  try {
    const store = backupStore(req);
    const tenantId = v.text(req.params.tenantId, { max: 64, required: true, field: 'شناسهٔ حساب' });
    const gone = await store.remove(tenantId, v.text(req.params.id, { max: 64, required: true, field: 'شناسه' }));
    await audit.log({
      actorType: 'admin', userId: req.admin.id, action: 'admin.account_backup_deleted',
      targetType: 'account_backup', targetId: gone.id, detail: { app: store.app, tenantId },
    });
    res.json({ ok: true, backup: gone, stats: await store.stats(tenantId) });
  } catch (err) { next(err); }
});

/* ==========================================================
   تنظیمات پوش
   ========================================================== */

router.get('/push', async (req, res, next) => {
  try {
    res.json({ push: await push.masked() });
  } catch (err) { next(err); }
});

router.put('/push', requireSuperAdmin, async (req, res, next) => {
  try {
    const out = await push.save({
      enabled: req.body?.enabled === undefined ? undefined : v.bool(req.body.enabled, false),
      serviceAccount: typeof req.body?.serviceAccount === 'string' ? req.body.serviceAccount : undefined,
      clearServiceAccount: req.body?.clearServiceAccount === true,
    });
    await audit.log({ actorType: 'admin', userId: req.admin.id, action: 'admin.push_settings' });
    res.json({ push: out });
  } catch (err) {
    if (err instanceof SyntaxError) return next(badRequest('فایل حساب سرویس یک JSON درست نیست', 'bad_json'));
    if (!err.status) return next(badRequest(err.message, 'bad_service_account'));
    next(err);
  }
});

/* ==========================================================
   باتِ تلگرامِ پمپ
   ----------------------------------------------------------
   ⛔ رمزِ بات هرگز در پاسخ نمی‌آید — فقط چهار نویسهٔ آخرش. همان
   قاعدهٔ رمزِ SMTP و کلیدِ پیامک. و فقط مدیرِ ارشد عوضش می‌کند:
   هر کس رمزِ بات را داشته باشد از طرفِ پمپ پیام می‌دهد.
   ========================================================== */

router.get('/telegram', async (req, res, next) => {
  try {
    res.json({ telegram: await bots.pump().status() });
  } catch (err) { next(err); }
});

router.put('/telegram', requireSuperAdmin, async (req, res, next) => {
  try {
    const body = req.body || {};
    let out;
    try {
      out = await bots.pump().configure({
        token: typeof body.token === 'string' ? body.token : undefined,
        clearToken: body.clearToken === true,
        enabled: body.enabled === undefined ? undefined : v.bool(body.enabled, true),
      });
    } catch (err) {
      if (err.code === 'bad_token' || err.code === 'token_rejected' || err.code === 'bot_missing') {
        return next(badRequest(err.message, err.code));
      }
      throw err;
    }
    await audit.log({
      actorType: 'admin', userId: req.admin.id, action: 'admin.telegram_settings',
      detail: { tokenChanged: typeof body.token === 'string' && body.token.trim() !== '', cleared: body.clearToken === true },
    });
    res.json({ telegram: await bots.pump().status(), ...out });
  } catch (err) { next(err); }
});

/** ثبت توکنِ پوشِ خودِ برنامه‌ی مدیریت — تا پیام کاربر به گوشیِ مدیر برسد. */
router.post('/push/register', async (req, res, next) => {
  try {
    const token = v.text(req.body?.token, { max: 500, required: true, field: 'توکن پوش' });
    await push.register({
      app: 'admin', token, adminId: req.admin.id,
      deviceUid: v.id(req.body?.deviceUid || '', { required: false, max: 64 }),
      platform: v.text(req.body?.platform, { max: 20 }),
    });
    res.status(201).json({ ok: true });
  } catch (err) { next(err); }
});

/* ==========================================================
   خلاصه‌ی خانه
   ==========================================================
   یک درخواست به‌جای هفت‌تا. صفحه‌ی خانه‌ی برنامه‌ی مدیریت روی نتِ ضعیف
   هفت بار منتظر می‌ماند؛ این‌طور یک بار.
*/
router.get('/overview', async (req, res, next) => {
  try {
    await subs.expireDue();
    const [expiring, unread, visitorSummary, appList, emailCfg, pushCfg, activeCodes] = await Promise.all([
      subs.expiringSoon({ withinDays: 7, includeExpired: 3, limit: 50 }),
      support.unreadForAdmin(),
      visitors.summary({}),
      apps.list(),
      mailer.masked(),
      push.masked(),
      one(`SELECT COUNT(*)::int n FROM vip_codes WHERE status='active'`),
    ]);
    res.json({
      expiring,
      expiringCount: expiring.filter(e => e.daysLeft >= 0).length,
      supportUnread: unread,
      visitors: visitorSummary,
      apps: appList,
      email: { ready: emailCfg.ready, provider: emailCfg.provider, missing: emailCfg.missing },
      push: { enabled: pushCfg.enabled, configured: pushCfg.configured, devices: pushCfg.devices },
      vipCodesActive: activeCodes.n,
      serverTime: now(),
    });
  } catch (err) { next(err); }
});

module.exports = router;
