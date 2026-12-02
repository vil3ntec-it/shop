'use strict';
/**
 * همگام‌سازی تفاضلی دفتر دکان.
 *
 * روش کار:
 *   - هر رکورد شناسه‌ی یکتای خودش را دارد؛ پس دو نفر که آفلاین فروخته‌اند
 *     رکورد یکدیگر را پاک نمی‌کنند و فروش‌ها کنار هم جمع می‌شوند.
 *   - هر دکان یک شمارنده‌ی سراسری rev دارد. هر نوشتن، rev تازه می‌گیرد.
 *   - گوشی فقط رکوردهای با rev بزرگ‌تر از آخرین rev دیده‌شده را می‌گیرد؛
 *     پس بعد از یک هفته آفلاین بودن هم کل دفتر دانلود نمی‌شود.
 *
 * تعارض:
 *   داوری با updated_at خود رکورد است (آخرین ویرایش برنده). نسخه‌ی
 *   قدیمی‌تر رد می‌شود ولی داده‌ی سرور پاک نمی‌شود و همان رکورد در پاسخ
 *   به گوشی برمی‌گردد تا خودش را اصلاح کند.
 */
const { one, many, tx, newId, now } = require('../db');
const { badRequest, forbidden } = require('../middleware/errors');
const { can } = require('./permissions');
const permCore = require('./perm-core');
const roleRows = require('./role-rows');
const contact = require('./customer-contact');

/** نام مجموعه در برنامه → جدول دیتابیس. هر چیز بیرون این فهرست رد می‌شود. */
const TABLES = {
  products:         'products',
  warehouseEntries: 'inventory',
  sales:            'sales',
  saleItems:        'sale_items',
  returns:          'sale_returns',
  debtors:          'debtors',
  transactions:     'payments',
  expenses:         'expenses',
  suppliers:        'suppliers',
  purchases:        'purchases',
  supplierPayments: 'supplier_payments',
  stockMovements:   'stock_movements',
  priceHistory:     'price_history',
  auditLog:         'shop_audit_log',
  //  F0-04 (migrations/048): سه فهرستِ تنظیماتی، هر نام یک ردیف
  //  (`id` = ‎sha256(نام)‎، `data = {name}`). کلیدها همین‌جا فهرستِ سفیدِ
  //  Sync v1 برای `shop` هم هستند (`sync-v1.js` همین‌ها را می‌خواند).
  productCategories: 'product_categories',
  productUnits:      'product_units',
  expenseCategories: 'expense_categories',
  //  PAY-18 (پلهٔ ۴): گاوصندوق — فقط در Sync v1/v3 (`sync_rows`)، جدولِ راهِ قدیم ندارد (`V1_ONLY`)؛
  //  شکل و مجوز در `safe-ledger.js`
  safeEntries:       null,
};
const COLLECTIONS = Object.keys(TABLES);
/**
 * مجموعه‌هایی که فقط Sync v1/v3 دارد، با سنجشِ شکل و مجوزِ خودشان (`safe-ledger.js`). کلیدشان
 * در `TABLES` است چون همین کلیدها فهرستِ سفیدِ v1 ِ دکان‌اند، ولی جدولِ راهِ قدیم ندارند (`null`).
 * راهِ قدیم آن‌ها را نه می‌نویسد (هر تغییرش با کدِ `sync_v1_only` برمی‌گردد) نه می‌خواند و نه در
 * فهرستِ مجموعه‌هایش نشان می‌دهد — درِ بی‌سنجش نمی‌ماند.
 */
const V1_ONLY = new Set(['safeEntries']);
/** آنچه راهِ قدیم (`/api/sync`، پنلِ مدیر) می‌بیند */
const LEGACY_COLLECTIONS = COLLECTIONS.filter((c) => !V1_ONLY.has(c));

const MAX_BATCH = 2000;
const MAX_RECORD_BYTES = 64 * 1024;
const DEFAULT_LIMIT = 1000;
const MAX_LIMIT = 5000;

/** گرفتن یک بازه‌ی rev برای این دسته از تغییرات. */
async function reserveRevs(client, shopId, count) {
  await client.query(
    'INSERT INTO shop_rev (shop_id, last_rev) VALUES ($1, 0) ON CONFLICT (shop_id) DO NOTHING',
    [shopId]
  );
  const { rows } = await client.query(
    'UPDATE shop_rev SET last_rev = last_rev + $2 WHERE shop_id = $1 RETURNING last_rev',
    [shopId, count]
  );
  const end = Number(rows[0].last_rev);
  return end - count;           // revها از start+1 تا start+count
}

async function currentRev(shopId) {
  const r = await one('SELECT last_rev FROM shop_rev WHERE shop_id=$1', [shopId]);
  return r ? Number(r.last_rev) : 0;
}

/**
 * نوشتن تغییرات یک دستگاه.
 *
 * @param {object} ctx {shopId, userId, deviceId, role, hideContact?} — `hideContact` (CRM-15): اصل `customers.contact` ندارد
 * @param {Array}  changes [{collection,id,updatedAt,deleted,data}]
 */
async function pushChanges(ctx, changes) {
  const { shopId, userId, deviceId = '', role = 'staff' } = ctx;
  if (!Array.isArray(changes)) throw badRequest('قالب تغییرات درست نیست', 'bad_changes');
  if (changes.length > MAX_BATCH) {
    throw badRequest(`حداکثر ${MAX_BATCH} رکورد در هر درخواست`, 'batch_too_large');
  }
  if (!changes.length) {
    return { applied: 0, skipped: 0, conflicts: [], rev: await currentRev(shopId) };
  }
  if (!can(role, 'data.write')) throw forbidden('اجازه‌ی ثبت اطلاعات ندارید', 'permission_denied');
  //  A16: جدولی که این نقش نمی‌نویسد ⇒ کلِ دسته رد (همه یا هیچ؛ فاکتورِ کاملِ یک دسته
  //  هم همین‌جا می‌رسد). سه نقشِ قدیم «*»اند و این‌جا هرگز گیر نمی‌کنند.
  const offTable = changes.find((ch) => {
    const col = String(ch?.collection || '');
    return Object.prototype.hasOwnProperty.call(TABLES, col) && !permCore.canWrite(role, col);
  });
  if (offTable) {
    throw forbidden(`این کار در حدِ نقشِ شما نیست (${String(offTable.collection)})`, 'table_not_allowed');
  }
  const ruled = changes.some((ch) => permCore.rowRule(role, String(ch?.collection || '')));
  //  پرچمِ گاوصندوق بیرون از تراکنش و فقط اگر لازم شد (‎lib/safe-flag.js‎)
  const safeOn = changes.some((r) => V1_ONLY.has(String(r?.collection || '')))
    && await require('./safe-flag').enabledFor(shopId);

  //  STF-03 (پرچمِ خاموشِ `shop.credit_cap`): بالا بردنِ `debtGiven` ِ فاکتور بیش از سقفِ `sales.credit` ⇒ کلِ دسته
  //  ۴۰۳ (‎lib/credit-cap.js‎)؛ پرچم و لایه‌ها فقط وقتی ردیفِ فاکتورِ قرض‌دار هست و نقش صاحب نیست
  const creditCtx = { accountId: shopId, role };
  const creditLayers = role !== 'owner'
    && changes.some((ch) => ch?.collection === 'sales' && ch?.deleted !== true && Number(ch?.data?.debtGiven) > 0)
    && await require('./credit-cap').on(creditCtx)
    ? await require('./staff-perms').layersFor(shopId, role, userId) : null;
  //  CRM-03 §۱۰.۱ (پرچمِ خاموشِ `shop.credit_limit_perm`): تغییرِ سقفِ اعتبارِ مشتری بی `customers.credit_limit` ⇒ کلِ دسته ۴۰۳
  const limitLayers = await require('./credit-limit-perm').legacyLayers({ shopId, role, userId }, changes);
  //  S89 (پرچمِ `shop.doc_chain`): `finalized` = `log` (راهِ قدیم) یا `enforce` (دیگر صدازننده ندارد؛ درِ مستقیمِ API برداشته شد) — ‎lib/finalized-sales.js‎؛
  //  `boundDevice` = دستگاهِ نشست (SEC-03: نشستِ زنجیره‌دار در راهِ قدیم هم `enforce`)
  const guard = ctx.finalized
    ? await require('./finalized-sales').legacyGuard({ shopId, userId, deviceId, boundDevice: ctx.boundDevice || '', ip: ctx.ip || '' }, ctx.finalized, changes)
    : null;
  //  رویداد پس از تراکنش — در `enforce` همان ردی که تراکنش را برگرداند هم ثبت می‌شود
  //  PRD-07: ردیفِ کالا با `purchaseUnits` ِ نادرست ⇒ ۴۰۰ و هیچ ردیفی نمی‌نشیند (‎lib/purchase-units.js‎)
  { const why = require('./purchase-units').legacyReason(changes); if (why) throw badRequest('واحدهای خریدِ کالا درست نیستند', why); }
  return tx(async (c) => {
    let rev = await reserveRevs(c, shopId, changes.length);
    //  قاعدهٔ ردیف (صندوق‌دار: اصلاحِ قلمِ برگشتِ خودش، حرکتِ فاکتور و برگشت؛ `role-rows.js`).
    //  راهِ قدیم «ویرایش» و «درج» را از هم جدا نمی‌کند: ردیفِ موجود (حتی حذف‌شده) ویرایش است.
    //  دسته همه یا هیچ است، پس برگشتی که این‌جا «تازه» است با همین دسته می‌نشیند — مگر کنار
    //  گذاشته شود (شناسهٔ نادرست یا ردیفِ بزرگ)، که همان‌ها تازه شمرده نمی‌شوند.
    //  ⛔ درونِ همین تراکنش و پس از `reserveRevs` (قفلِ ردیفِ `shop_rev` ⇐ Pushهای این دکان پشتِ هم):
    //  وگرنه دو Pushِ هم‌زمان هر دو «جا» می‌دیدند و سهمِ هر قلم دو بار خرج می‌شد (بازبینیِ دومِ #336، د).
    if (ruled) {
      const items = changes.map((ch) => {
        const id = String(ch?.id || '');
        const data = ch?.data && typeof ch.data === 'object' && !Array.isArray(ch.data) ? ch.data : null;
        const insert = ch?.deleted !== true && !!data;
        const fits = insert && id.length <= 80 && Buffer.byteLength(JSON.stringify(data), 'utf8') <= MAX_RECORD_BYTES;
        return { ch, table: String(ch?.collection || ''), rowId: id, insert, fresh: fits, live: fits, fields: data, unit: 0 };
      });
      const rows = async (sql, params) => (await c.query(sql, params)).rows;
      const res = await roleRows.judge(role, items, roleRows.legacyDb(rows, shopId, userId, TABLES));
      const bad = items.find((it) => res.has(it) && !res.get(it).ok);
      if (bad) throw forbidden(`این کار در حدِ نقشِ شما نیست (${bad.table})`, 'table_not_allowed');
    }
    //  STF-03 (پرچمِ خاموشِ `shop.price_cap`): فاکتور یا قلمِ تازه با قیمتِ ردیفِ بیرون از سقف یا «تخفیفِ پنهان» ⇒ ۴۰۳ و
    //  کلِ دسته برمی‌گردد (‎lib/price-cap.js‎)؛ پرچم فقط وقتی دسته فاکتور/قلم دارد و نقش صاحب نیست
    {
      const bad = await require('./price-cap').judgeLegacy(c, { shopId, role, userId }, changes);
      if (bad) throw bad;
    }
    //  ⛔ برگشتِ بیش از فروخته‌شدهٔ هر قلم — همه، صاحب هم — زیرِ قفلِ برگشت ⇒ کلِ دسته ۴۰۹ (‎lib/return-line-cap.js‎)
    await require('./return-line-cap').legacyCheck(c, { shopId, userId, role, deviceId }, changes);
    let applied = 0, skipped = 0;
    const conflicts = [];
    const t = now();

    for (const raw of changes) {
      const collection = String(raw?.collection || '');
      //  ⛔ SEC-API-06 — فقط کلیدِ خودِ جدول؛ ‎constructor‎/‎__proto__‎ تابع یا شیءِ JS اند و
      //  تا ۲.۱۴.۴ به‌جای نامِ جدول در SQL می‌نشستند ⇒ خطای نحوی و ۵۰۰ِ کلِ بسته
      const table = Object.hasOwn(TABLES, collection) ? TABLES[collection] : null;
      const recordId = String(raw?.id || '');
      if (V1_ONLY.has(collection)) {
        //  پرچمِ خاموش ⇒ همان main: مجموعهٔ ناشناخته، بی‌صدا کنار می‌رود (‎lib/safe-flag.js‎)
        if (safeOn) conflicts.push({ collection, id: recordId, reason: 'sync_v1_only' });
        skipped++;
        continue;
      }
      if (!table || !recordId || recordId.length > 80) { skipped++; continue; }

      const updatedAt = Number(raw.updatedAt) || t;
      const deleted = raw.deleted === true;
      let data = deleted ? {} : (raw.data && typeof raw.data === 'object' ? raw.data : {});
      let json = JSON.stringify(data);
      if (Buffer.byteLength(json, 'utf8') > MAX_RECORD_BYTES) { skipped++; continue; }

      // رکورد فعلی سرور را قفل می‌کنیم تا دو دستگاه همزمان روی هم ننویسند
      //
      // `data` هم خوانده می‌شود، نه فقط برای مقایسه: اگر این تغییر رد شود،
      // نسخه‌ی سرور همراه خودِ تعارض به گوشی برمی‌گردد. بدون آن، گوشی
      // می‌فهمید «رد شد» ولی نمی‌دانست چه چیزی جای آن نشسته، و چون rev
      // رکورد عوض نشده بود در pull بعدی هم نمی‌آمد — یعنی دو طرف تا ابد
      // ناهمگام می‌ماندند.
      const existing = (await c.query(
        `SELECT updated_at, deleted, version, user_id, data FROM ${table} WHERE shop_id=$1 AND id=$2 FOR UPDATE`,
        [shopId, recordId]
      )).rows[0];

      /** تعارض، همراه با آنچه سرور واقعاً دارد (CRM-15: بی شماره و نشانیِ مشتری برای اصلِ بی مجوز). */
      const conflictWith = (reason) => ({
        collection, id: recordId, reason,
        serverUpdatedAt: Number(existing.updated_at),
        serverVersion: existing.version,
        deleted: existing.deleted === true,
        data: existing.deleted ? null : ctx.hideContact ? contact.omit(collection, existing.data) : existing.data,
      });

      //  ⛔ CRM-15: راهِ قدیم کلِ ردیف را جایگزین می‌کند؛ اصلِ بی `customers.contact` شماره و نشانیِ ردیفِ موجود را
      //  نه عوض می‌کند نه پاک (همان سرور می‌ماند، هرچه فرستاده — پوشیده، خالی یا هیچ)؛ ردیفِ تازه بی مقدارِ پوشیده.
      //  نامِ فیلدِ ناامن (`__proto__`، `constructor`…) ⇐ همان ردیف کنار (`bad_field_name`)
      if (ctx.hideContact && !deleted && contact.fieldsOf(collection)) {
        data = contact.keepServer(collection, data, existing ? existing.data : null);
        if (!data) { conflicts.push({ collection, id: recordId, reason: 'bad_field_name' }); skipped++; continue; }
        json = JSON.stringify(data);
        if (Buffer.byteLength(json, 'utf8') > MAX_RECORD_BYTES) { skipped++; continue; }
      }

      if (existing) {
        // شاگرد فقط رکورد خودش را حذف می‌کند
        if (deleted && !can(role, 'data.delete.any') && existing.user_id !== userId) {
          conflicts.push(conflictWith('delete_not_allowed'));
          skipped++;
          continue;
        }
        // ویرایش قدیمی‌تر از چیزی که سرور دارد، نوشته نمی‌شود
        if (Number(existing.updated_at) > updatedAt) {
          conflicts.push(conflictWith('stale'));
          skipped++;
          continue;
        }
      } else if (deleted) {
        // حذف رکوردی که سرور ندیده — سنگ قبر ثبت می‌شود تا بقیه هم خبردار شوند
      }

      //  فاکتورِ ثبت‌شده: `enforce` ⇒ ۴۰۹ و کلِ دسته برمی‌گردد؛ `log` ⇒ همان امروز + رویداد
      if (guard) {
        const g = await guard.check(c, {
          table: collection, rowId: recordId, type: deleted ? 'delete' : 'update', fields: data, full: true,
        }, existing && !existing.deleted ? existing.data : null);
        if (g && g.reject) throw require('./finalized-sales').forbiddenError(g.reject);
      }
      if (creditLayers && collection === 'sales' && !deleted) {
        const bad = await require('./credit-cap').judgeLegacy({ role }, recordId, data, existing, creditLayers);
        if (bad) throw bad;
      }
      if (limitLayers && collection === 'debtors' && !deleted) {
        const bad = require('./credit-limit-perm').judgeLegacy(role, recordId, data, existing, limitLayers);
        if (bad) throw bad;
      }

      if (!deleted) await require('./shop-trial-credit').checkRow(c, shopId, collection, recordId, data);
      rev++;
      await c.query(
        `INSERT INTO ${table} (shop_id, id, rev, version, created_at, updated_at, deleted, device_id, user_id, data)
         VALUES ($1,$2,$3,1,$4,$5,$6,$7,$8,$9::jsonb)
         ON CONFLICT (shop_id, id) DO UPDATE SET
           rev = excluded.rev,
           version = ${table}.version + 1,
           updated_at = excluded.updated_at,
           deleted = excluded.deleted,
           device_id = excluded.device_id,
           user_id = CASE WHEN ${table}.user_id = '' THEN excluded.user_id ELSE ${table}.user_id END,
           data = CASE WHEN excluded.deleted THEN ${table}.data ELSE excluded.data END`,
        [shopId, recordId, rev, t, updatedAt, deleted, deviceId, userId, json]
      );
      applied++;
    }
    //  SR43-1: جابه‌جاییِ مشتریِ سندِ ثبت‌شده که به ادغامِ همین دسته تکیه کرد ولی آن ادغام ننشست ⇒ ۴۰۹ و کلِ دسته برمی‌گردد
    if (guard) {
      const g = guard.settle();
      if (g && g.reject) throw require('./finalized-sales').forbiddenError(g.reject);
    }

    return { applied, skipped, conflicts, rev: await (async () => {
      const r = (await c.query('SELECT last_rev FROM shop_rev WHERE shop_id=$1', [shopId])).rows[0];
      return Number(r.last_rev);
    })() };
  }).then(async (out) => {
    //  نسیهٔ بی مشتری از برنامهٔ کهنه: پذیرفته، فقط سابقه (‎lib/credit-debtor.js‎)
    await require('./credit-debtor').flagLegacy({ shopId, userId, deviceId, role, ip: ctx.ip || '', path: ctx.finalized === 'enforce' ? 'api' : 'legacy' }, changes, out.conflicts);
    return out;
  }, async (err) => {
    //  برگشتِ ردشده بی‌صدا نمی‌رود: صندوقِ تعارض برای صاحب، پس از برگشتِ تراکنش
    await require('./return-line-cap').boxRest(err);
    throw err;
  }).finally(() => (guard ? guard.finish() : null));
}

/** ساخت پرس‌وجوی خواندن تفاضلی روی همه‌ی مجموعه‌ها. */
const PULL_SQL = (() => {
  const parts = LEGACY_COLLECTIONS.map(col => `
    SELECT '${col}'::text AS collection, id, rev, updated_at, deleted, user_id, device_id, data
      FROM ${TABLES[col]} WHERE shop_id = $1 AND rev > $2`);
  return `${parts.join(' UNION ALL ')} ORDER BY rev ASC LIMIT $3`;
})();

/**
 * گرفتن تغییرات بعد از since.
 * @returns {{changes:Array, rev:number, hasMore:boolean}}
 */
async function pullChanges(shopId, since = 0, limit = DEFAULT_LIMIT) {
  const cap = Math.min(Math.max(1, Number(limit) || DEFAULT_LIMIT), MAX_LIMIT);
  const from = Math.max(0, Number(since) || 0);
  const rows = await many(PULL_SQL, [shopId, from, cap + 1]);
  const hasMore = rows.length > cap;
  const page = hasMore ? rows.slice(0, cap) : rows;
  const head = await currentRev(shopId);

  return {
    changes: page.map(r => ({
      collection: r.collection,
      id: r.id,
      rev: Number(r.rev),
      updatedAt: Number(r.updated_at),
      deleted: r.deleted,
      userId: r.user_id,
      data: r.deleted ? null : r.data,
    })),
    rev: page.length ? Number(page[page.length - 1].rev) : head,
    hasMore,
    serverRev: head,
    serverTime: now(),
  };
}

/**
 * اجرای یک عملیات با تضمین «فقط یک بار».
 *
 * اگر گوشی به‌خاطر قطع شدن اینترنت همان درخواست را دوباره بفرستد، پاسخ
 * دفعه‌ی اول برگردانده می‌شود و هیچ رکوردی دو بار ثبت نمی‌شود.
 */
async function runIdempotent({ shopId, userId, deviceId, operationId }, fn) {
  if (!operationId) return { result: await fn(), replayed: false };

  const existing = await one(
    'SELECT response FROM sync_operations WHERE shop_id=$1 AND client_operation_id=$2',
    [shopId, operationId]
  );
  if (existing) return { result: existing.response, replayed: true };

  const result = await fn();

  try {
    await one(
      `INSERT INTO sync_operations (id, shop_id, user_id, device_id, client_operation_id, response, created_at)
       VALUES ($1,$2,$3,$4,$5,$6::jsonb,$7)
       ON CONFLICT (shop_id, client_operation_id) DO NOTHING
       RETURNING id`,
      [newId('op'), shopId, userId, deviceId || '', operationId, JSON.stringify(result), now()]
    );
  } catch (err) {
    console.error('[sync] ثبت شناسه‌ی عملیات نشد:', err.message);
  }
  return { result, replayed: false };
}

module.exports = {
  TABLES, COLLECTIONS, V1_ONLY, LEGACY_COLLECTIONS, MAX_BATCH, MAX_LIMIT,
  pushChanges, pullChanges, currentRev, runIdempotent,
};
