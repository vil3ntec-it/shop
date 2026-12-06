'use strict';
/**
 * توزیعِ نسخه‌های برنامه — بندِ ۲۶ِ ممیزی (۱۴۰۵/۰۷/۲۰).
 *
 *   GET /api/releases/:tag/latest        ⇐ { version, notes, assets: [{ name, size }] }
 *   GET /api/releases/:tag/file/:name    ⇐ خودِ فایل (نصبی، SHA256SUMS.txt و امضایش)
 *
 * ── چرا ─────────────────────────────────────────────────────────────
 * برنامه‌ها تا امروز یک‌راست از github.com می‌پرسیدند و دانلود می‌کردند: نامِ
 * مخزن در هر نصبی بود، خصوصی کردنِ مخزن به‌روزرسانیِ همه را می‌کشت، و سهمیهٔ
 * ۶۰ درخواستِ بی‌نامِ GitHub پشتِ یک اینترنتِ مشترک زود تمام می‌شد.
 * حالا سرور تنها نقطهٔ توزیع است: از انتشارِ مخزن می‌خواند (با توکن اگر
 * خصوصی است — توکن هرگز به برنامه نمی‌رسد)، فایل را یک بار روی دیسکِ خودش
 * نگه می‌دارد، و از آن پس خودش می‌دهد.
 *
 * ── کانالِ آزمایشی (F0-27، ۱۴۰۵/۰۷/۲۱) ───────────────────────────────
 * push به main فقط زیرِ `<برچسب>-beta` منتشر می‌شود؛ برچسبِ پایدار فقط با
 * workflow_dispatch. کدام دکان یا دستگاه آزمایشی است را `live_config`
 * می‌گوید — scope `release`، کلیدهای `beta.shops` و `beta.devices` (فهرست
 * یا رشتهٔ جداشده با ویرگول). برنامه `?shop=&device=` می‌فرستد؛ اگر عضو بود،
 * از دو انتشار هر کدام نسخهٔ بالاتر دارد داده می‌شود و `tag` در پاسخ می‌گوید
 * فایل‌ها را از کدام برچسب بگیرد. برنامهٔ قدیمی این‌ها را نمی‌فرستد ⇒ پایدار.
 *   ⛔ شناسه‌ها راز نیستند و نباید باشند: بدترین حالتِ جعل، گرفتنِ یک نسخهٔ
 *      آزمایشیِ امضاشده است که روی GitHub هم عمومی است.
 *
 * ── انتشارِ مرحله‌ای (OPS-01، پشتِ پیکربندی؛ `lib/release-stage.js`) ───────────
 * با کلیدِ `stage.<برچسب>` در همان scope `release` (مثلاً `{version:"2.14.5",percent:10}`)
 * دستگاهی که در سطلِ آن درصد است و `staged=1` می‌فرستد (برنامه‌ای که برچسبِ نسخه‌دار را
 * می‌شناسد) نسخه را از برچسبِ نسخه‌دارِ ثابت `<برچسب>-v<نسخه>` می‌گیرد، اگر از برچسبِ
 * روان بالاتر باشد؛ بقیه و برنامهٔ قدیمی همان برچسبِ روان. کلید نیست یا ناجور است ⇒
 * رفتارِ پیشین. برچسبِ نسخه‌دار فقط همانی است که مرحلهٔ جاری می‌گوید. دکانِ فهرستِ `shops` ِ
 * مرحله (`?shop=`) هر درصدی درون است؛ مرحلهٔ ایستاده (`halted`، دستی یا نگهبانِ خودکار) ⇒ هیچ‌کس.
 * برچسبِ نسخه‌دار را فقط ورک‌فلوی «انتشارِ مرحله‌ای» (`release-stage.yml`) از روی آزمایشیِ آزموده می‌سازد.
 *
 * ── شناسهٔ نصبِ برنامهٔ دکان (تصمیمِ صاحب‌کار ۱۴۰۵/۰۸/۲۴) ───────────────────────
 * انتشارِ اندروید `app-id.txt` دارد (شناسهٔ نصبِ همان نصبی، از خودِ APK) ⇒ `appId` ِ پاسخ؛ نبود ⇒ «». برنامه‌ای که
 * `?app=<شناسهٔ خودش>` می‌فرستد خودش «برنامه با نامِ تازه آمده» را نشان می‌دهد (`update/AppMove.kt`). برنامهٔ پیش از
 * آن `app` نمی‌فرستد و همیشه `ir.vil3ntec.tohid` است: اگر نصبی شناسهٔ دیگری دارد، هشدارِ گذار سرِ `notes` می‌آید
 * (تنها چیزی که آن برنامه از پاسخ نشان می‌دهد) — هر دو شناسه پذیرفته‌اند، هیچ‌کدام رد نمی‌شود.
 *
 * ⛔ فقط برچسب‌ها و فایل‌هایی که در انتشار هست؛ نامِ فایل هرگز مسیر نمی‌شود.
 * ⛔ اصالت را سرور تضمین نمی‌کند — برنامه `SHA256SUMS.txt` و امضای ECDSAِ آن را
 *    با کلیدِ سنجاق‌شدهٔ خودش می‌سنجد؛ سرورِ دست‌کاری‌شده هم نمی‌تواند نصبیِ جعلی بدهد.
 */
const express = require('express');
const fs = require('fs');
const path = require('path');
const { pipeline } = require('stream/promises');
const { Readable } = require('stream');
const config = require('../config');
const stage = require('../lib/release-stage');
const { notFound } = require('../middleware/errors');

const router = express.Router();

const STABLE = ['tohid-native', 'tohid-desktop'];
const BETA = (tag) => `${tag}-beta`;
const PREVIEW = 'tohid-native-preview';
const PREVIEW_APK = 'tohid-preview.apk.preview';
const PREVIEW_FILES = new Set([PREVIEW_APK, 'tohid-preview.zip', 'SHA256SUMS.txt', 'SHA256SUMS.txt.sig', 'app-id.txt']);
const TAGS = new Set([...STABLE, ...STABLE.map(BETA), PREVIEW]);
const ID = /^[A-Za-z0-9_-]{1,80}$/;
const NAME = /^[A-Za-z0-9][A-Za-z0-9._-]{0,120}$/;
/** نامِ بستهٔ اندروید — همان قاعدهٔ `AppMove.valid` ِ برنامه */
const PACKAGE = /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/;
const isPackage = (v) => typeof v === 'string' && v.length <= 150 && PACKAGE.test(v);
/** شناسهٔ نصبِ همهٔ برنامه‌های دکانِ پیش از ۱۴۰۵/۰۸/۲۴ (برنامه‌ای که `app` نمی‌فرستد) */
const LEGACY_APP_ID = 'ir.vil3ntec.tohid';
const APP_ID_FILE = 'app-id.txt';
/** هشدارِ گذار برای برنامهٔ پیشین — کوتاه، چون آن برنامه ۴۰۰ نویسهٔ اولِ یادداشت را نشان می‌دهد */
const MOVED_NOTE = '⚠️ این نسخه برنامهٔ تازه‌ای با نامِ تازه است و کنارِ برنامهٔ فعلی نصب می‌شود، نه رویش. '
  + 'اول مطمئن شوید همه‌چیز همگام شده، برنامهٔ تازه را نصب و وارد شوید، بعد این برنامهٔ قدیمی را پاک کنید. '
  + 'تا همه‌چیز همگام نشده، برنامهٔ قدیمی را پاک نکنید.';

/** انتشارِ هر برچسب، تا `ttlMs` در حافظه */
const cache = new Map();

function headers(accept = 'application/vnd.github+json') {
  const h = { Accept: accept, 'User-Agent': 'tohid-server' };
  if (config.releases.token) h.Authorization = `Bearer ${config.releases.token}`;
  return h;
}

async function release(tag) {
  const hit = cache.get(tag);
  if (hit && Date.now() - hit.at < config.releases.ttlMs) return hit.data;
  const url = `${config.releases.apiBase}/repos/${config.releases.repo}/releases/tags/${encodeURIComponent(tag)}`;
  try {
    const res = await fetch(url, { headers: headers(), signal: AbortSignal.timeout(15000) });
    if (!res.ok) throw new Error(`github ${res.status}`);
    const r = await res.json();
    if (r.draft || (r.tag_name && r.tag_name !== tag)) throw new Error('unpublished release');
    const assets = (r.assets || []).filter(a => tag !== PREVIEW || PREVIEW_FILES.has(a.name));
    const data = {
      tag,
      notes: String(r.body || ''),
      publishedAt: r.published_at || null,
      assets: assets.map(a => ({ id: a.id, name: a.name, size: a.size, updatedAt: a.updated_at, label: a.label })),
    };
    cache.set(tag, { at: Date.now(), data });
    return data;
  } catch (err) {
    //  GitHub در دسترس نیست ⇒ آخرین چیزی که دیدیم بهتر از هیچ است
    if (hit) return hit.data;
    throw err;
  }
}

/** نسخه: اول `version.txt`ِ انتشار، وگرنه شماره‌ای که در نامِ نصبی هست */
async function versionOf(data) {
  if (data.tag === PREVIEW) {
    const label = data.assets.find(a => a.name === PREVIEW_APK)?.label || '';
    if (!/^\d+(?:\.\d+)+-preview$/.test(label) || !data.assets.some(a => a.name === 'SHA256SUMS.txt')) {
      throw new Error('incomplete preview release');
    }
    return label;
  }
  const v = data.assets.find(a => a.name === 'version.txt');
  if (v) {
    const file = await cached(data.tag, v);
    const text = fs.readFileSync(file, 'utf8').trim().split(/\r?\n/)[0].trim();
    if (/^\d+(\.\d+)+$/.test(text)) return text;
  }
  for (const a of data.assets) {
    const m = /(\d+(?:\.\d+)+)/.exec(a.name);
    if (m && /\.(apk|msi|dmg|deb)$/i.test(a.name)) return m[1];
  }
  return '';
}

/** شناسهٔ نصبِ انتشار (`app-id.txt`)؛ نبود، ناخوانا یا ناجور ⇒ «» — هرگز خوراکِ انتشار را نمی‌خواباند */
async function appIdOf(data) {
  const a = data.assets.find(x => x.name === APP_ID_FILE);
  if (!a) return '';
  try {
    const file = await cached(data.tag, a);
    const text = fs.readFileSync(file, 'utf8').trim().split(/\r?\n/)[0].trim();
    return isPackage(text) ? text : '';
  } catch (err) {
    console.warn(`[releases] ${data.tag} ${APP_ID_FILE}: ${err.message}`);
    return '';
  }
}

//  پنلِ مرکزی ۴.۸ (`lib/ops-overview.js`): همان خواننده و همان کش — نسخهٔ پایدار/آزمایشیِ هر سکو در پنل
router._release = release;
router._versionOf = versionOf;

const downloads = new Map();

/** فایلِ یک دارایی روی دیسک — با شناسه و زمانِ به‌روزشدنش، پس نسخهٔ کهنه دوباره داده نمی‌شود */
async function cached(tag, asset) {
  const dir = path.join(config.releases.dir, tag);
  const stamp = String(asset.updatedAt || '').replace(/[^0-9A-Za-z]/g, '');
  const file = path.join(dir, `${asset.id}-${stamp}-${asset.name}`);
  if (fs.existsSync(file)) return file;
  if (downloads.has(file)) return downloads.get(file);
  const work = downloadAsset(dir, file, asset, stamp).finally(() => downloads.delete(file));
  downloads.set(file, work);
  return work;
}

async function downloadAsset(dir, file, asset, stamp) {
  fs.mkdirSync(dir, { recursive: true });
  const res = await fetch(`${config.releases.apiBase}/repos/${config.releases.repo}/releases/assets/${asset.id}`, {
    headers: headers('application/octet-stream'), redirect: 'follow', signal: AbortSignal.timeout(10 * 60 * 1000),
  });
  if (!res.ok || !res.body) throw new Error(`github asset ${res.status}`);
  const tmp = `${file}.part-${process.pid}-${Date.now()}`;
  try {
    await pipeline(Readable.fromWeb(res.body), fs.createWriteStream(tmp));
    if (asset.size && fs.statSync(tmp).size !== asset.size) {
      throw new Error('اندازهٔ فایل با انتشار نمی‌خواند');
    }
    fs.renameSync(tmp, file);
  } finally {
    fs.rmSync(tmp, { force: true });
  }
  //  نسخه‌های کهنهٔ همین نام پاک شوند تا دیسک پر نشود
  for (const f of fs.readdirSync(dir)) {
    const previous = /^(\d+)-([0-9A-Za-z]+)-(.+)$/.exec(f);
    if (!previous || previous[3] !== asset.name || !stamp) continue;
    if (previous[2] > stamp || (previous[2] === stamp && Number(previous[1]) >= asset.id)) continue;
    try { fs.rmSync(path.join(dir, f), { force: true }); }
    catch (err) {
      // Windows may still have a reader on the previous version.
      if (!['EBUSY', 'EPERM', 'EACCES'].includes(err.code)) throw err;
    }
  }
  return file;
}

/** `1.2.10` > `1.2.9`؛ رشتهٔ خالی از همه کوچک‌تر */
function newer(a, b) {
  const x = String(a || '').split('.').map(Number);
  const y = String(b || '').split('.').map(Number);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] || 0) - (y[i] || 0);
    if (d) return d > 0;
  }
  return false;
}

/** پیکربندیِ انتشار از live_config (scope `release`): آزمایشی‌ها و مرحله‌ها، تا ۶۰ ثانیه در حافظه */
const EMPTY = () => ({ at: 0, shops: new Set(), devices: new Set(), stages: new Map() });
let betaCache = EMPTY();
async function betaMembers() {
  if (Date.now() - betaCache.at < 60 * 1000) return betaCache;
  const ids = (v) => new Set((Array.isArray(v) ? v : String(v ?? '').split(','))
    .map((x) => String(x).trim()).filter((x) => ID.test(x)));
  try {
    const { items } = await require('../lib/live-config').list('release');
    const val = (k) => items.find((i) => i.key === k)?.value;
    betaCache = {
      at: Date.now(), shops: ids(val('beta.shops')), devices: ids(val('beta.devices')),
      stages: stage.stagesOf(items, STABLE),
    };
  } catch (err) {
    //  دیتابیس در دسترس نیست ⇒ همان فهرستِ قبلی؛ هرگز خطا به‌خاطرِ کانال
    console.warn(`[releases] beta list: ${err.message}`);
  }
  return betaCache;
}

/** مرحلهٔ جاریِ یک برچسبِ پایدار؛ نبود ⇒ null */
async function stageOf(base) {
  return (await betaMembers()).stages.get(base) || null;
}

/** برچسبِ خواسته‌شده سرو می‌شود؟ ثابت‌ها همیشه؛ نسخه‌دار فقط اگر همان نسخهٔ مرحلهٔ جاری باشد */
async function servable(tag) {
  if (TAGS.has(tag)) return true;
  const v = stage.parseVersionedTag(tag, STABLE);
  if (!v) return false;
  const s = await stageOf(v.base);
  return !!s && s.version === v.version;
}

async function isBeta(q) {
  const shop = String(q.shop || '');
  const device = String(q.device || '');
  if (!shop && !device) return false;
  const m = await betaMembers();
  return (ID.test(shop) && m.shops.has(shop)) || (ID.test(device) && m.devices.has(device));
}

/** حداقلِ دکان از `app_config` — دیتابیسِ ناسالم خوراکِ انتشار را نمی‌خواباند. */
async function minVersion() {
  try {
    return require('../lib/app-compat').minVersionOf(await require('../lib/plans').allConfig(), 'shop');
  } catch {
    return '';
  }
}

router.get('/:tag/latest', async (req, res, next) => {
  try {
    const tag = String(req.params.tag);
    if (!TAGS.has(tag)) return next(notFound('انتشاری با این نام نیست', 'release_not_found'));
    let use = tag;
    let data = await release(tag);
    let version = await versionOf(data);
    let channel = tag === PREVIEW ? 'preview' : tag.endsWith('-beta') ? 'beta' : 'stable';
    //  OPS-01: دستگاهِ درونِ مرحله (و برنامه‌ای که برچسبِ نسخه‌دار را می‌شناسد) نسخهٔ مرحله
    //  را از برچسبِ ثابتش می‌گیرد، اگر از برچسبِ روان بالاتر است. انتشارِ نسخه‌دار نبود یا
    //  خراب بود ⇒ همان برچسبِ روان، بی خطا.
    if (STABLE.includes(tag) && req.query.staged === '1') {
      const s = await stageOf(tag);
      if (s && stage.inStage(s, tag, req.query.device, req.query.shop)) {
        try {
          const vt = stage.versionedTag(tag, s.version);
          const d = await release(vt);
          const dv = await versionOf(d);
          if (dv === s.version && newer(dv, version)) { use = vt; data = d; version = dv; channel = 'staged'; }
        } catch (err) {
          console.warn(`[releases] stage ${tag}: ${err.message}`);
        }
      }
    }
    //  عضوِ آزمایشی: از پایدار و آزمایشی، هر کدام بالاتر. انتشارِ آزمایشی
    //  نبود یا خراب بود ⇒ همان پایدار، بی خطا.
    if (STABLE.includes(tag) && await isBeta(req.query)) {
      try {
        const b = await release(BETA(tag));
        const bv = await versionOf(b);
        if (bv && newer(bv, version)) { use = BETA(tag); data = b; version = bv; channel = 'beta'; }
      } catch (err) {
        console.warn(`[releases] ${BETA(tag)}: ${err.message}`);
      }
    }
    //  شناسهٔ نصب: برنامه‌ای که `app` نمی‌فرستد پیشین است (همیشه شناسهٔ قدیمی) و برگهٔ راهنما ندارد
    const appId = await appIdOf(data);
    const legacyClient = !isPackage(req.query.app);
    const notes = legacyClient && appId && appId !== LEGACY_APP_ID ? `${MOVED_NOTE}\n\n${data.notes}` : data.notes;
    //  پاسخ به شناسه بسته است ⇒ کشِ مشترک نباید پاسخِ یک دکان را به دیگری بدهد
    res.set('Cache-Control', req.query.shop || req.query.device ? 'private, max-age=60' : 'public, max-age=60');
    res.json({
      tag: use,
      channel,
      version,
      notes,
      //  شناسهٔ نصبِ همان نصبی؛ «» یعنی نامعلوم (انتشارِ پیش از ۱۴۰۵/۰۸/۲۴)
      appId,
      publishedAt: data.publishedAt,
      assets: data.assets.map(a => ({ name: a.name, size: a.size })),
      //  §۳۸.۹: حداقل نسخهٔ پشتیبانی‌شدهٔ دکان؛ خالی ⇒ حداقلی نیست. برنامهٔ زیرِ آن
      //  به‌جای «نسخهٔ تازه آمد» صادقانه می‌گوید «این نسخه دیگر پشتیبانی نمی‌شود».
      minVersion: await minVersion(),
    });
  } catch (err) {
    console.warn(`[releases] ${err.message}`);
    next(notFound('فعلاً به انتشارها دسترسی نیست', 'release_unavailable'));
  }
});

router.get('/:tag/file/:name', async (req, res, next) => {
  try {
    const tag = String(req.params.tag);
    const name = String(req.params.name);
    if (!NAME.test(name) || !(await servable(tag))) return next(notFound('فایلی با این نام نیست', 'release_file_not_found'));
    const data = await release(tag);
    const asset = data.assets.find(a => a.name === name);
    if (!asset) return next(notFound('فایلی با این نام نیست', 'release_file_not_found'));
    const file = await cached(tag, asset);
    res.set('Cache-Control', /\.(txt|sig)$/i.test(name) ? 'no-cache' : 'public, max-age=300');
    res.download(file, name);
  } catch (err) {
    console.warn(`[releases] ${err.message}`);
    next(notFound('فعلاً به این فایل دسترسی نیست', 'release_unavailable'));
  }
});

module.exports = router;
module.exports.isBeta = isBeta;
module.exports._cache = cache;
module.exports.STABLE = STABLE;
module.exports.LEGACY_APP_ID = LEGACY_APP_ID;
module.exports._forgetBeta = () => { betaCache = EMPTY(); };
