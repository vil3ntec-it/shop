/**
 * «دستگاهِ برنامهٔ دکان» در سطحِ پروتکل — همان کاری که برنامهٔ اندروید/کامپیوتر می‌کند،
 * بی رابطِ کاربری.
 *
 * از کجا «همان» است:
 *   • شکلِ ردیف‌ها از خودِ `android-native/.../data/Models.kt` خوانده می‌شود (همهٔ فیلدها با
 *     پیش‌فرضشان، `@SerialName`، و `@EncodeDefault(NEVER)`؛ همان `encodeDefaults = true` ِ
 *     `LedgerDiff`). فیلدی که این‌جا نوشته شود و در مدل نباشد خطاست ⇒ جابه‌جایی پیدا می‌شود.
 *   • تفاضل، هش، `$inc`، اعمالِ opِ رسیده و Snapshot با `license/sync-core.js` — قرینهٔ
 *     دقیقِ `sync/v1/LedgerDiff.kt` و `OpHash.kt` (همان قرارداد؛ `SyncV1CoreTest.kt` و
 *     `server/test/sync-client.test.js` هر دو را می‌سنجند).
 *   • push/pull/snapshot با همان بدنه و سرآیندهای `SyncV1Client.kt` و `HttpEngine.kt`
 *     (`X-App` · `X-Device` · `X-App-Version` · `X-Request-Id`)؛ ترتیبِ کار همان
 *     `SyncV1Engine.runOnce`/`firstSync`/`SyncCommit.absorb`.
 *   • کارهای دکان (کالا، ورودِ انبار، فروش، قرض، صندوق، مرجوعی، فروشِ تحویلِ سفارش) سطر به
 *     سطر از `WarehouseEngine.kt`، `SalesEngine.kt`، `DebtorEngine.kt`، `CashShift.kt` و
 *     `OrderFulfillment.kt` برگردانده شده‌اند (نامِ تابعِ کاتلین کنارِ هر کدام).
 *   • «حالتِ هواپیما»: `offline = true` ⇒ هیچ درخواستی بیرون نمی‌رود (همان `Backend.isOnline`).
 *   • پس از بازیابیِ سرور (§۹.۵): دوران، دوباره‌فرستادن و ساختنِ دوباره از Snapshot همان
 *     `sync/v1/V1Restore.kt` و `core/sync/RestoreReplay.kt` (`restorePlan`، `replayAbove`).
 */
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import { randomUUID } from 'node:crypto';

const require = createRequire(import.meta.url);
const ROOT = path.join(import.meta.dirname, '..', '..', '..', '..');
export const core = require(path.join(ROOT, 'license', 'sync-core.js'));
const countAbsorb = require(path.join(ROOT, 'license', 'count-absorb-core.js'));
export const MODELS_KT = path.join(ROOT, 'android-native', 'app', 'src', 'main', 'java', 'ir', 'vil3ntec', 'tohid', 'data', 'Models.kt');
/**
 * `X-App-Version` ِ پیش‌فرضِ دستگاه‌ها: گوشیِ `3.2.N` بالاتر از کفِ همهٔ فیلدهای
 * `server/src/lib/newer-fields.js` (A00) — همان قالبی که برنامهٔ واقعی می‌فرستد.
 */
export const APP_VERSION = '3.2.9999';

/* ---- §۹.۵ — قرینهٔ سطر به سطرِ `core/sync/RestoreReplay.kt` و `sync/v1/V1Restore.kt` ---- */

/** `RestoreReplay.Epoch.from` */
export function epochFrom(e) {
  if (!e || typeof e !== 'object' || typeof e.id !== 'string' || !e.id) return null;
  const base = Number(e.base);
  const head = Number(e.head);
  if (!Number.isInteger(base) || !Number.isInteger(head) || base < 0 || head < 0) return null;
  return { id: e.id, base, head };
}

/** `RestoreReplay.plan` ⇒ {epoch, restore, base} */
export function restorePlan(known, cursor, server, sentAbove = () => false) {
  if (!server) return { epoch: known, restore: false, base: 0 };
  const base = Math.min(server.base, server.head);
  const rotated = known !== '' && known !== server.id;
  const behind = cursor > server.head;
  if (!rotated && !behind) return { epoch: server.id, restore: false, base };
  return { epoch: server.id, restore: cursor > base || sentAbove(base), base };
}

/** `ReplayBook.replayAbove`: آخرین server_seq ِ هر op_id، به ترتیبِ همان شماره (خودی و گرفته‌شده با هم) */
export function replayAbove(sent, base) {
  const byId = new Map();
  for (const s of sent) {
    const prev = byId.get(s.id);
    byId.set(s.id, prev ? { ...prev, seq: s.seq } : s);
  }
  return [...byId.values()].filter((s) => s.seq > base).sort((a, b) => a.seq - b.seq);
}

/** `SERVER_DEVICE` ِ `sync-v1.js` — opِ خودِ سرور در دفترچه نمی‌نشیند */
export const SERVER_DEVICE = 'server';

/** opِ گرفته‌شده ⇒ همان بدنه‌ای که دوباره فرستاده می‌شود (`SyncOp.fromJson(…).toJson()`) */
function opOf(o) {
  const op = { op_id: o.op_id, ts: Number(o.ts) || 0, table: o.table, row_id: o.row_id, type: o.type };
  if (o.type !== 'delete') op.fields = o.fields || {};
  op.hash = core.hashOf(op);
  return op;
}

/* ═══════════════════════════ Models.kt ⇒ شکلِ ردیف ═══════════════════════════ */

function literal(src) {
  const s = src.trim();
  if (s === 'null') return { v: null };
  if (s === 'true' || s === 'false') return { v: s === 'true' };
  if (/^"(?:[^"\\]|\\.)*"$/.test(s)) return { v: JSON.parse(s) };
  if (/^-?\d+(\.\d+)?[LlfF]?$/.test(s)) return { v: Number(s.replace(/[LlfF]$/, '')) };
  if (/^emptyList\(\)$|^listOf\(\)$/.test(s)) return { v: [] };
  if (/^emptyMap\(\)$/.test(s)) return { v: {} };
  return null;   //  عبارتِ دیگری (مثلاً ثابتِ DEFAULT_*) — فقط در ShopData
}

/** همهٔ `@Serializable data class` ها ⇒ {Class: [{name, key, def, required, never}]} */
export function parseModels(file = MODELS_KT) {
  const text = fs.readFileSync(file, 'utf8').replace(/\r\n?/g, '\n').replace(/\/\*[\s\S]*?\*\//g, '');
  const out = {};
  const re = /@Serializable\s+data class (\w+)\(([\s\S]*?)\n\)/g;
  let m;
  while ((m = re.exec(text))) {
    const fields = [];
    let never = false;
    let serial = null;
    let aliases = [];
    for (const raw of m[2].split('\n')) {
      const line = raw.replace(/\/\/.*$/, '').trim();
      if (!line) continue;
      if (/@EncodeDefault\(EncodeDefault\.Mode\.NEVER\)/.test(line)) never = true;
      //  حاشیه‌نویسی می‌تواند روی خطِ خودش باشد (`@SerialName("amount")` بالای `val`)
      const sn = /@SerialName\("([^"]+)"\)/.exec(line);
      if (sn) serial = sn[1];
      const jn = /@JsonNames\(([^)]*)\)/.exec(line);
      if (jn) aliases = [...jn[1].matchAll(/"([^"]+)"/g)].map((x) => x[1]);
      const f = /(?:^|\s)val (\w+):\s*([^=]+?)(?:\s*=\s*(.+?))?,?$/.exec(line);
      if (!f) continue;
      const def = f[3] !== undefined ? literal(f[3]) : null;
      fields.push({ name: f[1], key: serial || f[1], aliases, type: f[2].trim(), required: f[3] === undefined, def: def ? def.v : undefined, expr: def ? null : (f[3] || null), never });
      never = false;
      serial = null;
      aliases = [];
    }
    out[m[1]] = fields;
  }
  return out;
}

export const MODELS = parseModels();

/** ردیفی که `kotlinx` با `encodeDefaults = true` می‌نویسد (پس از `jsNumbers`) */
export function row(cls, values) {
  const fields = MODELS[cls];
  if (!fields) throw new Error(`مدلِ ${cls} در Models.kt نیست`);
  const known = new Set(fields.map((f) => f.name));
  for (const k of Object.keys(values)) if (!known.has(k)) throw new Error(`${cls}.${k} در Models.kt نیست — شکلِ ردیفِ برنامه عوض شده است`);
  const o = {};
  for (const f of fields) {
    let v = values[f.name] !== undefined ? values[f.name] : f.def;
    if (v === undefined) {
      if (f.required) throw new Error(`${cls}.${f.name} لازم است`);
      throw new Error(`${cls}.${f.name}: پیش‌فرضِ «${f.expr}» خوانده نشد`);
    }
    if (f.never && (v === null || v === f.def)) continue;
    o[f.key] = Array.isArray(v) ? v.slice() : v;
  }
  return o;
}

/** دفترِ تازهٔ برنامه (`ShopData()`): مجموعه‌ها خالی، فهرست‌های پیش‌فرض از خودِ Models.kt */
export function emptyLedger() {
  const text = fs.readFileSync(MODELS_KT, 'utf8');
  const list = (name) => {
    const m = new RegExp(`val ${name} = (?:listOf\\(([^)]*)\\)|emptyList<String>\\(\\))`).exec(text);
    return m && m[1] ? [...m[1].matchAll(/"([^"]*)"/g)].map((x) => x[1]) : [];
  };
  const d = {};
  for (const c of core.COLLECTIONS) d[c] = [];
  d.expenseCategories = list('DEFAULT_EXPENSE_CATEGORIES');
  d.productCategories = list('DEFAULT_PRODUCT_CATEGORIES');
  d.productUnits = list('DEFAULT_UNITS');
  d.nextInvoiceNo = 1;
  return d;
}

/* ═══════════════ گذر از درِ مدل: `LedgerDiff.fromJson` ⇐ `toJson` ═══════════════ */

/** نوعِ فیلد ⇒ مدلِ تو در تو (`List<SalePayment>?`، `Address?`) یا null */
function nestedModel(type) {
  const l = /^List<(\w+)>\??$/.exec(type);
  if (l && MODELS[l[1]]) return { list: true, cls: l[1] };
  const o = /^(\w+)\??$/.exec(type);
  if (o && MODELS[o[1]]) return { list: false, cls: o[1] };
  return null;
}

/**
 * یک ردیف همان‌طور که برنامه پس از `decodeFromJsonElement` (با `ignoreUnknownKeys`) و
 * `encodeToJsonElement` (با `encodeDefaults`) می‌بیند: کلیدِ ناشناختهٔ مدل می‌افتد، پیش‌فرض‌ها
 * پر می‌شوند، `@EncodeDefault(NEVER)` با مقدارِ پیش‌فرض نوشته نمی‌شود، `@JsonNames` خوانده می‌شود.
 */
export function project(cls, src, keep = null) {
  const out = {};
  for (const f of MODELS[cls]) {
    //  ساختِ قدیمی‌تر فیلدِ تازه‌ترِ مدل را ندارد ([oldModelOf])
    if (keep && !keep(f.key)) continue;
    let v = src[f.key];
    if (v === undefined) for (const a of f.aliases || []) if (src[a] !== undefined) { v = src[a]; break; }
    if (v === undefined) v = f.def;
    if (v === undefined) continue;
    const nm = nestedModel(f.type);
    if (nm && v !== null) v = nm.list ? (Array.isArray(v) ? v.map((x) => project(nm.cls, x)) : v) : project(nm.cls, v);
    if (f.never && (v === null || JSON.stringify(v) === JSON.stringify(f.def))) continue;
    out[f.key] = v;
  }
  return out;
}

/** مدلِ ردیف‌های هر مجموعه از `ShopData` (کلیدِ `@SerialName`، مثلاً `returns`) */
export const COLLECTION_MODEL = Object.fromEntries((MODELS.ShopData || [])
  .map((f) => [f.key, (/^List<(\w+)>$/.exec(f.type) || [])[1]]).filter(([, c]) => c && MODELS[c]));

/**
 * همهٔ ردیف‌های مجموعه‌ها از درِ مدل؛ بقیهٔ کلیدهای دفتر دست نمی‌خورند. [keepOf]: مدلِ ساختی
 * قدیمی‌تر از `Models.kt` ِ امروز (مجموعه ⇒ پالایهٔ کلید، یا null یعنی همان مدلِ امروز).
 */
/**
 * مدلِ دفترِ یک ساختِ دیگر از دفتری که **همان ساخت** با همهٔ فیلدهایش پر نوشت (`android-native/app/src/test/resources/compat/
 * old-maximal.json`، `tools/compat-ledger`): مجموعه ⇒ کلیدهای ردیف — گزینهٔ `model` ِ [NativeDevice].
 */
export function modelOfLedger(file) {
  const t = JSON.parse(fs.readFileSync(file, 'utf8'));
  const out = {};
  for (const c of core.COLLECTIONS) if (Array.isArray(t[c]) && t[c][0]) out[c] = new Set(Object.keys(t[c][0]));
  return out;
}

export function projectLedger(tree, keepOf = null) {
  const out = { ...tree };
  for (const c of core.COLLECTIONS) {
    if (!Array.isArray(tree[c]) || !COLLECTION_MODEL[c]) continue;
    const keep = keepOf ? keepOf(c) : null;
    out[c] = tree[c].map((r) => project(COLLECTION_MODEL[c], r, keep));
  }
  return out;
}

/** فهرستِ منجمدِ تورِ سرور: مدلِ دفترِ ساخت‌های پیش از A00، هر فیلد با کفِ نسخه‌اش */
const newerFields = require(path.join(ROOT, 'server', 'src', 'lib', 'newer-fields.js'));

/**
 * مدلِ دفترِ ساختِ نصب‌شدهٔ پیش از A00 با شمارهٔ [version]: فقط فیلدهایی که آن ساخت می‌شناخت
 * (`newer-fields.knows`) — نه `Models.kt` ِ امروز، که فیلدهای پس از A00 (`orderId`، `payments`، …)
 * را هم دارد و ساختِ قدیمی را «داناتر» از آن‌چه بود نشان می‌داد.
 */
function oldModelOf(version) {
  const client = newerFields.clientOf(version);
  return (table) => (newerFields.PRE_A00[table] ? (key) => newerFields.knows(client, table, key) : null);
}

/*
 * رفتارِ همین لحظهٔ `LedgerDiff.kt` ِ برنامه — از خودِ کدِ کاتلین خوانده می‌شود تا شبیه‌سازی از
 * برنامه جدا نیفتد (و آزمونِ سرتاسری با برگشتِ هر یک از این قاعده‌ها در کاتلین قرمز شود):
 *   • `applyRemote` خروجی را از درِ مدل رد می‌کند (دفتر و سایه هر دو)؛
 *   • A00 سایهٔ Snapshot (`SyncV1Engine.writeShadow` با `modelTree(`) از درِ مدل است؛ پیش از
 *     آن خام بود — ردیف‌های سرور با کلیدهایی که دفتر نمی‌تواند نگه دارد؛
 *   • A00 `changedFields` با `isModelField(`: کلیدی که مدل نمی‌شناسد هرگز `null` نمی‌شود؛
 *   • A00 `diff` با `modelView(`: ردیفی که خام فرق دارد به زبانِ مدل سنجیده می‌شود؛
 *   • A00 `SyncV1Client.push` با `"caps"`: نشانِ `a00` که سرور با آن تورِ ساخت‌های پیشین را
 *     کنار می‌گذارد (`server/src/lib/newer-fields.js`). دستگاهِ «وب» (`raw`) `client: "web"` می‌فرستد.
 * سایه هیچ‌وقت کلیدی را که مدل نمی‌شناسد نگه نمی‌دارد (بازبینیِ #341، B1).
 */
const KT = (...p) => fs.readFileSync(path.join(ROOT, 'android-native', 'app', 'src', 'main', 'java', 'ir', 'vil3ntec', 'tohid', 'sync', 'v1', ...p), 'utf8');
const LEDGER_DIFF_KT = KT('LedgerDiff.kt');
const SYNC_V1_ENGINE_KT = KT('SyncV1Engine.kt');
const SYNC_V1_CLIENT_KT = KT('SyncV1Client.kt');
const bodyOf = (name, src = LEDGER_DIFF_KT) => {
  const at = src.indexOf(`fun ${name}(`);
  if (at < 0) return '';
  const end = src.indexOf('\n  }\n', at);
  return src.slice(at, end < 0 ? undefined : end);
};
const SALES_ENGINE_KT = fs.readFileSync(path.join(ROOT, 'android-native', 'app', 'src', 'main', 'java', 'ir', 'vil3ntec', 'tohid', 'data', 'SalesEngine.kt'), 'utf8');
export const KOTLIN = {
  //  شمارهٔ فاکتور: `InvoiceNumber.next(d, series)` (ِ `SalesEngine.record`) — هرگز شماره‌ای که در همان سری در دفتر هست (پس از Snapshot،
  //  ورودِ حسابِ دیگر روی همان دستگاه، یا فاکتورِ رسیده از همگام‌سازی). نبودش ⇒ همان `nextInvoiceNo` ِ پیشین (سفرِ J-SERIES سرخ)
  invoiceBySeries: /val invoiceNumber = InvoiceNumber\.next\(d, series\)/.test(SALES_ENGINE_KT),
  //  `SyncV1Engine.deviceId` ⇐ `V1ReplicaAndroid.kt` (`core/sync/SyncReplica.kt`): حسابِ دومِ تازه روی همان گوشی `device_id` ِ خودش را دارد.
  //  نبودش ⇒ همان شناسهٔ دستگاه برای هر حساب (سفرِ J2b سرخ: فروشِ شاگرد به دفترِ صاحب روی همان گوشی نمی‌رسد)
  replicaPerAccount: /fun deviceId\(\): String = V1Replica\.id\(/.test(SYNC_V1_ENGINE_KT) && /SyncReplica\.choose\(/.test(KT('V1ReplicaAndroid.kt')),
  applyRemoteShaped: /fromJson\(|modelTree\(/.test(bodyOf('applyRemote')),
  snapshotShaped: /modelTree\(/.test(bodyOf('writeShadow', SYNC_V1_ENGINE_KT)),
  keepsUnknownFields: /isModelField\(/.test(bodyOf('changedFields')),
  diffInModelTerms: /modelView\(/.test(bodyOf('diff')),
  //  بدنهٔ push از ۶۰h در `pushBody` ِ همان پرونده ساخته می‌شود (همان بایت‌ها به هاب هم می‌روند) ⇒ نشان در خودِ push یا در pushBody ای که push صدا می‌زند
  capsA00: /put\("caps"/.test(bodyOf('push', SYNC_V1_CLIENT_KT))
    || (/\bpushBody\(/.test(bodyOf('push', SYNC_V1_CLIENT_KT)) && /put\("caps"/.test(bodyOf('pushBody', SYNC_V1_CLIENT_KT))),
  //  S143: بازیابی از `RestoreRoute.decide` ِ core می‌گذرد و هرگز op نمی‌سازد (پیش از آن «ذخیره»ٔ عادی بود)
  restoreNoOps: restoreWiredNoOps(bodyOf('restoreBackup', fs.readFileSync(
    path.join(ROOT, 'android-native', 'app', 'src', 'main', 'java', 'ir', 'vil3ntec', 'tohid', 'data', 'ShopStore.kt'), 'utf8'))),
  //  پس از «کنار بگذار»/«اصلاح» ِ صاحب: کارگرِ همگام‌سازی (`SyncV1Worker` ⇒ `SetAsideSync.afterSync`) سند را از دفترِ شمرده
  //  بیرون می‌برد (`SyncV1Engine.setAside` ⇒ `SetAsideCommit.run`). نبودش ⇒ [NativeDevice.settleRejected] هیچ (سفرِ JB6 سرخ)
  setAside: /SetAsideCommit\.run\(/.test(SYNC_V1_ENGINE_KT) && /SetAsideSync\.afterSync\(/.test(KT('SyncV1Worker.kt')),
  //  DATA-06: گوشیِ بازیابی‌شده از پشتیبانِ گوشیِ دیگر (`V1ReplicaAndroid.kt`، `core/sync/RestoredDevice.kt`) — `tohid-sync-v1` با
  //  پشتیبان نمی‌رود، پایهٔ سایه = دفترِ بازیابی‌شده، و پیش از هر Pull «بازسازی از سرور» (کارگر). نبودش ⇒ همان نسخهٔ پیشین:
  //  replica و cursor ِ گوشیِ اول روی گوشیِ دوم (سفرِ JB6 سرخ: سریِ دوتایی، دفترِ جدا از سرور)
  restoredFence: restoredFenceWired(),
};

/* ---- پس از «کنار بگذار»/«اصلاح و ثبت» — قرینهٔ سطر به سطرِ `core/sync/RejectedSettle.kt` ---- */

const isPlain = (v) => v !== null && typeof v === 'object' && !Array.isArray(v);

/** `RejectedSettle.same`: عدد با عدد، بقیه همان */
function sameValue(a, b) {
  if (typeof a === 'number' && typeof b === 'number') return a === b;
  return JSON.stringify(a ?? null) === JSON.stringify(b ?? null);
}

/**
 * `RejectedSettle.plan` ⇒ {undo, rows, ops, kept, touched} یا null. m: ردیفِ `/mine`؛ book: opهای ردشدهٔ همین دستگاه؛
 * ledger: دفتر؛ done: شناسهٔ ردیف‌های صندوقی که پیش‌تر کنار گذاشته شدند.
 */
export function settlePlan(m, book, ledger, done) {
  if (!m || !['dismissed', 'fixed'].includes(m.status) || done.has(m.id)) return null;
  const s = m.settle;
  if (!s || s.truncated || !Array.isArray(s.ops) || !s.ops.length) return null;
  const mine = new Map();
  for (const op of book) if (op.op_id && !mine.has(op.op_id)) mine.set(op.op_id, op);
  const local = s.ops.map((o) => mine.get(o.id)).filter(Boolean);
  if (!local.length) return null;
  const missing = s.ops.filter((o) => !mine.has(o.id));
  if (missing.some((o) => (o.type !== 'insert') || !o.table || !o.rowId)) return null;
  const rowOf = (t, r) => (ledger[t] || []).find((x) => String(x.id) === r) || null;
  const key = (t, r) => `${t}/${r}`;
  const removed = new Map();
  for (const op of local) if (op.type === 'insert') removed.set(key(op.table, op.row_id), [op.table, op.row_id]);
  for (const o of missing) removed.set(key(o.table, o.rowId), [o.table, o.rowId]);
  const inc = new Map(); const set = new Map(); const revive = new Map(); const kept = [];
  for (const op of [...local].reverse()) {
    const k = key(op.table, op.row_id);
    if (removed.has(k)) continue;
    const base = Object.prototype.hasOwnProperty.call(s.base || {}, k) ? s.base[k] : undefined;
    if (op.type === 'update') {
      for (const [f, v] of Object.entries(op.fields || {})) {
        if (isPlain(v) && typeof v.$inc === 'number') {
          const acc = inc.get(k) || new Map(); inc.set(k, acc);
          acc.set(f, (acc.get(f) || 0) - v.$inc);
          continue;
        }
        if (!isPlain(base) || !(f in base)) { kept.push(`${k}.${f}`); continue; }
        if (!sameValue(rowOf(op.table, op.row_id)?.[f], v)) { kept.push(`${k}.${f}`); continue; }
        const acc = set.get(k) || new Map(); set.set(k, acc);
        acc.set(f, base[f]);
      }
    } else if (op.type === 'delete') {
      if (rowOf(op.table, op.row_id)) continue;
      if (isPlain(base)) revive.set(k, base); else kept.push(k);
    }
  }
  const tag = String(m.id).replace(/[^A-Za-z0-9]/g, '').slice(-24);
  const undo = [];
  const mk = (table, rowId, type, fields) => undo.push({ op_id: `sx_${tag}_${undo.length}`, ts: 0, table, row_id: rowId, type, ...(fields ? { fields } : {}) });
  for (const [k, row] of revive) { const [t, r] = [k.slice(0, k.indexOf('/')), k.slice(k.indexOf('/') + 1)]; mk(t, r, 'insert', { ...row }); }
  for (const k of new Set([...inc.keys(), ...set.keys()])) {
    const [t, r] = [k.slice(0, k.indexOf('/')), k.slice(k.indexOf('/') + 1)];
    if (!rowOf(t, r)) continue;
    const fields = {};
    for (const [f, v] of set.get(k) || []) fields[f] = v;
    for (const [f, d] of inc.get(k) || []) if (d !== 0) fields[f] = { $inc: d };
    if (Object.keys(fields).length) mk(t, r, 'update', fields);
  }
  const rows = {};
  for (const [k, [t, r]] of removed) {
    const row = rowOf(t, r);
    if (!row) continue;
    if (s.base && s.base[k]) { kept.push(k); continue; }
    (rows[t] = rows[t] || []).push(row);
    mk(t, r, 'delete', null);
  }
  return { undo, rows, ops: local, kept, touched: new Set(undo.map((o) => key(o.table, o.row_id))) };
}

/** `restoredFence` ِ [KOTLIN]: قاعدهٔ پشتیبان، حصار با پایهٔ سایه، سدِ Pull و بازسازیِ کارگر — هر چهار در کدِ امروز */
function restoredFenceWired() {
  const rules = fs.readFileSync(path.join(ROOT, 'android-native', 'app', 'src', 'main', 'res', 'xml', 'backup_rules.xml'), 'utf8');
  const cloud = rules.slice(rules.indexOf('<cloud-backup>'), rules.indexOf('</cloud-backup>'));
  return /<exclude domain="sharedpref" path="tohid-sync-v1\.xml" \/>/.test(cloud)
    && /baseline\(ledger\)/.test(KT('V1ReplicaAndroid.kt'))
    && /!state\.restoredRebuild/.test(SYNC_V1_ENGINE_KT)
    && /V1Replica\.rebuildRestored\(/.test(KT('SyncV1Worker.kt'));
}

/**
 * `ShopStore.restoreBackup` واقعاً بی op است؟ تنها «decide هست» کافی نبود: `writeInternal` در شاخهٔ
 * FROM_SERVER سبز می‌ماند (بازبینیِ #485). حالا: بدنه هیچ `writeInternal(`/`save(`/`record(` ندارد،
 * LOCAL حتماً `engine.resetTo(` و FROM_SERVER حتماً `engine.rebuildFromServer(` است؛ وگرنه هارنس همان
 * [NativeDevice.save] (تفاضل با سایه) را بازی می‌کند و S143 سرخ می‌شود.
 */
export function restoreWiredNoOps(body) {
  if (!/RestoreRoute\.decide\(/.test(body)) return false;
  if (/\b(writeInternal|save|record)\(/.test(body)) return false;
  const branch = (name) => {
    const at = body.indexOf(`RestoreRoute.Route.${name} ->`);
    if (at < 0) return '';
    const next = body.slice(at + 1).search(/RestoreRoute\.Route\.[A-Z_]+ ->/);
    return body.slice(at, next < 0 ? undefined : at + 1 + next);
  };
  return /^RestoreRoute\.Route\.LOCAL -> runCatching \{ engine\.resetTo\(next, staging\) \}/.test(branch('LOCAL'))
    //  e-newinstall (۱۴۰۵/۰۸/۲۶): آرگومانِ سومِ `carry` (صفِ نرفتهٔ نصبِ دیگرِ همین حساب از همان پشتیبان، پیش‌فرض خالی) همان راه است
    && /^RestoreRoute\.Route\.FROM_SERVER -> try \{\s*when \(val out = engine\.rebuildFromServer\(next, pushedStaging(?:, carry)?\)\)/.test(branch('FROM_SERVER'));
}

/*
 * برگشتِ تازه (`ReturnFlow.kt`، RET-07): شاخهٔ «ضایعات» از خودِ کدِ کاتلین خوانده می‌شود — ردیفِ اصلاحیِ
 * انبار با `adjKind = "damage"` و حرکتِ `damage`. اگر کاتلین این شاخه را از دست بدهد، شبیه‌سازی هم
 * کالای «خراب» را به موجودی برمی‌گرداند و `S13.waste` قرمز می‌شود.
 */
const RETURN_FLOW_KT = fs.readFileSync(path.join(ROOT, 'android-native', 'app', 'src', 'main', 'java', 'ir', 'vil3ntec', 'tohid', 'data', 'ReturnFlow.kt'), 'utf8');
export const KOTLIN_RETURNS = {
  waste: /adjKind = "damage"/.test(RETURN_FLOW_KT) && /type = "damage"/.test(RETURN_FLOW_KT),
};

/** ساختِ نصب‌شدهٔ پیش از A00: همان `applyRemote` ِ از درِ مدل، بی قاعده‌های تازه */
export const PRE_A00 = Object.freeze({ applyRemoteShaped: true, snapshotShaped: false, keepsUnknownFields: false, diffInModelTerms: false, capsA00: false, frozenModel: true });
/** وب: دفترِ خام، هیچ مدلی در کار نیست */
const NO_MODEL = Object.freeze({ applyRemoteShaped: false, snapshotShaped: false, keepsUnknownFields: false, diffInModelTerms: false, capsA00: false });

/** کلیدهایی که مدلِ ردیف‌های این مجموعه می‌شناسد (با `@JsonNames`)؛ null یعنی مدل ندارد */
const knownKeys = (table) => {
  const cls = COLLECTION_MODEL[table];
  return cls ? new Set(MODELS[cls].flatMap((f) => [f.key, ...(f.aliases || [])])) : null;
};

/** همان پالایشِ `changedFields` ِ کاتلین: حذفِ کلیدی که مدل نمی‌شناسد op نمی‌شود */
function dropUnknownRemovals(ops, flags = KOTLIN) {
  if (!flags.keepsUnknownFields) return ops;
  const out = [];
  for (const op of ops) {
    const known = op.type === 'update' ? knownKeys(op.table) : null;
    if (!known) { out.push(op); continue; }
    const fields = {};
    for (const [k, v] of Object.entries(op.fields || {})) if (!(v === null && !known.has(k))) fields[k] = v;
    if (Object.keys(fields).length === Object.keys(op.fields || {}).length) { out.push(op); continue; }
    if (!Object.keys(fields).length) continue;
    out.push({ ...op, fields, hash: core.hashOf({ ...op, fields }) });
  }
  return out;
}

const clone = (x) => JSON.parse(JSON.stringify(x));
const todayOf = (t) => {
  const d = new Date(t);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
const money = (n) => Math.round(n).toLocaleString('en-US');
const roundHalfUp = (x) => Math.round(x);   //  `roundToLong()` ِ کاتلین برای عددهای مثبتِ این دفتر

/** `SyncReplica.choose` ِ برنامه (core/sync/SyncReplica.kt) — همان `server/src/lib/sync-replica.js` (بردارهای مشترک در دو آزمون) */
const replicaChoose = require(path.join(ROOT, 'server', 'src', 'lib', 'sync-replica.js')).choose;

/**
 * `InvoiceNumber.next` (‎data/InvoiceNumber.kt‎): `nextInvoiceNo` ِ دفتر، ولی هرگز نه پایین‌تر از بلندترین شمارهٔ **همان سری** + ۱
 * (سریِ خالی = فاکتورهای بی سری). `nextInvoiceNo` همگام نمی‌شود؛ دفتری که از Snapshot ساخته شد (نصبِ دوباره، حسابِ
 * دیگر روی همان دستگاه با همان سری) یا فاکتورِ همان سری را از همگام‌سازی گرفت، بی این شمارهٔ تکراری می‌ساخت.
 */
export function nextInvoiceNumber(d, series = '') {
  const s = String(series || '').trim();
  let top = 0;
  for (const x of d.sales || []) if (String(x.series || '').trim() === s) top = Math.max(top, Number(x.invoiceNumber) || 0);
  return Math.max(Number(d.nextInvoiceNo) || 1, top + 1);
}

export class NetworkDown extends Error { constructor() { super('به سرور نرسیدیم (حالتِ هواپیما)'); this.code = 'offline'; } }

/* ═══════════════════════════ دستگاه ═══════════════════════════ */

export class NativeDevice {
  /**
   * @param {object} E        هارنس (نشانیِ سرور و صندوقِ ایمیل)
   * @param {string} label    نامِ کوتاه برای گزارش
   * @param {object} [o]
   * @param {string} [o.deviceId]  `store.deviceUid`
   * @param {string} [o.seller]    نامِ فروشنده روی فاکتور
   * @param {string} [o.appVersion] سرآیندِ `X-App-Version` (گوشی `3.2.N`، کامپیوتر `1.0.N`)
   * @param {object} [o.kotlin]    قاعده‌های `LedgerDiff` ِ همین ساخت؛ پیش‌فرض همان کدِ امروز (`KOTLIN`).
   *                               `PRE_A00` = ساختِ نصب‌شدهٔ پیش از A00
   * @param {boolean} [o.raw]      دفترِ JSON ِ خام بی مدل — همان وب (`license/sync-core.js`)
   * @param {object} [o.model]     مدلِ دفترِ ساختی دیگر: مجموعه ⇒ Set ِ کلیدهایی که آن ساخت می‌شناسد ([modelOfLedger])؛
   *                               نبود ⇒ امروز (یا فهرستِ منجمدِ `PRE_A00`)
   */
  constructor(E, label, { deviceId = null, seller = '', appVersion = APP_VERSION, kotlin = KOTLIN, raw = false, phone = null, model = null } = {}) {
    this.E = E;
    this.label = label;
    this.appVersion = appVersion;
    this.kotlin = raw ? NO_MODEL : kotlin;
    this.raw = raw;
    //  مدلِ دفترِ همین ساخت: امروز ⇒ `Models.kt`؛ ساختِ پیش از A00 ⇒ فهرستِ منجمدِ همان نسخه
    this.keepOf = model ? (c) => (model[c] ? (k) => model[c].has(k) : null) : (this.kotlin.frozenModel ? oldModelOf(appVersion) : null);
    this.deviceId = deviceId || `e2e-${label}-${randomUUID().slice(0, 8)}`.replace(/[^A-Za-z0-9_-]/g, '');
    this.seller = seller || label;
    this.offline = false;
    this.countAbsorb = false;   //  INV-10: `StockFlag` ⇐ `stockFlags()`
    this.token = '';
    this.refreshToken = '';
    //  `TokenStorage.staffDeviceKey`: رازِ دستگاهِ شاگرد — مثلِ Keystore با نصبِ تازه (دستگاهِ نو) نمی‌آید و با خروج نمی‌رود
    this.staffKey = '';
    this.refreshes = 0;
    this.ledger = emptyLedger();
    this.shadow = {};
    this.queue = [];
    this.dropped = [];
    this.cursor = 0;
    this.snapshotAt = 0;
    //  §۹.۵ (`V1Restore`): دورانِ بازیابیِ سرور، «در انتظارِ ساختنِ دوباره» و دفترچهٔ `ReplayBook`
    this.epoch = '';
    this.restorePending = false;
    //  `SyncStateV1.epochLive`: آخرین pull دوران آورد (پرچمِ سرور روشن) ⇒ درِ دوران پرسیده می‌شود
    this.epochLive = false;
    this.epochCalls = 0;
    this.sent = [];          //  …-sent.jsonl: {id, seq, op} ِ پذیرفته‌شده‌ها و گرفته‌شده‌ها (`sent` + `seen`)
    this.replayedIds = new Set();
    this.replayed = 0;
    this.rebuilt = 0;
    this.lastError = '';
    this.holding = false;
    //  `SyncState.serverSchema`: پله‌ای که سرور در push/pull گفته (۰ = هنوز نمی‌دانیم)
    this.serverSchema = 0;
    this.requests = [];
    //  `DocSeries.current`: سریِ سندِ همین دستگاه در همین دکان (خالی تا `ensureSeries`)
    this.series = '';
    //  حالِ مالِ **گوشی** (نه حساب) که میانِ حساب‌های همان گوشی مشترک است: `SyncStore.replicaOwner`
    this.phone = phone || { replicaOwner: '' };
    //  `SyncStateV1.replica` ِ همین حساب (یک بار انتخاب) و `lastPushAt`
    this.syncId = '';
    this.lastPushAt = 0;
    //  DATA-06 (`SyncStateV1.restoredRebuild`): حالِ گوشیِ دیگر ⇒ تا «بازسازی از سرور» Pull نه
    this.restoredRebuild = false;
  }

  /**
   *  پشتیبانِ خودکارِ اندروید از همین گوشی (`backup_rules.xml`): پرونده‌ها (`file`) — دفتر، صف و ردشده‌هایش، دفترچهٔ §۹.۵.
   *  `tohid-sync`، `tohid-session*` و `tohid-doc-series` هرگز. `syncV1`: حالِ `tohid-sync-v1` (replica، cursor، سایه) — فقط
   *  ساخت‌هایی که آن را بیرون نمی‌گذاشتند ([restoredFrom]).
   */
  deviceBackup() {
    return {
      ledger: clone(this.ledger), queue: clone(this.queue), dropped: clone(this.dropped), sent: clone(this.sent),
      syncV1: clone({
        shadow: this.shadow, cursor: this.cursor, snapshotAt: this.snapshotAt, lastPushAt: this.lastPushAt, epoch: this.epoch,
        syncId: this.syncId,
      }),
    };
  }

  /**
   *  گوشیِ **دیگری** که از [files] بالا آمد: شناسهٔ دستگاهِ تازه، بی نشست و بی سری.
   *  کدِ امروز (`KOTLIN.restoredFence`، `V1Replica.fence`): پایهٔ سایه = دفترِ بازیابی‌شده (پیش از نخستین ذخیره) و «در انتظارِ
   *  بازسازی» ⇒ نخستین دور: صف ⇐ بازسازی از سرور ⇐ Pull. ساختِ پیشین: `tohid-sync-v1` با replica ِ گوشیِ اول آمد.
   *  `naive` (شاهدِ خطر، همان آیفونِ #1012 پیش از این): `tohid-sync-v1` با cursor و سایه، ولی replica ِ تازه و بی بازسازی.
   */
  static restoredFrom(E, label, files, { naive = false, ...opts } = {}) {
    const d = new NativeDevice(E, label, opts);
    d.ledger = clone(files.ledger);
    d.queue = clone(files.queue);
    d.dropped = clone(files.dropped);
    d.sent = clone(files.sent);
    if (naive || !d.kotlin.restoredFence) {
      Object.assign(d, clone(files.syncV1));
      if (naive) d.syncId = '';
      return d;
    }
    d.shadow = core.shadowOf(d.ledger);
    d.restoredRebuild = true;
    return d;
  }

  /** `LedgerDiff.wireSchema(state.serverSchema)`: پلهٔ همان سرور روی سیم، نه بیشتر (پرچمِ گاوصندوق) */
  wireSchema() { return core.wireSchema(this.serverSchema); }

  /* ---------------- شبکه ---------------- */

  headers(extra = {}) {
    return {
      'Content-Type': 'application/json',
      'X-App': 'shop',
      'X-Device': this.deviceId,
      'X-App-Version': this.appVersion,
      'X-Request-Id': randomUUID(),
      ...(this.token ? { Authorization: `Bearer ${this.token}` } : {}),
      ...extra,
    };
  }

  /** یک درخواست با سرآیندهای برنامه؛ ۴۰۱ ِ توکنِ کهنه ⇒ یک بار تازه‌سازیِ چرخشی (TokenStore) */
  async api(method, p, body, { headers = {}, retry = true } = {}) {
    if (this.offline) throw new NetworkDown();
    const url = this.E.apiBase + (p.startsWith('/api') ? p : `/api${p}`);
    this.requests.push(`${method} ${p.split('?')[0]}`);
    const r = await fetch(url, { method, headers: this.headers(headers), body: body === undefined ? undefined : JSON.stringify(body) });
    const text = await r.text();
    let json = null;
    try { json = text ? JSON.parse(text) : null; } catch { json = { raw: text.slice(0, 200) }; }
    if (r.status === 401 && retry && this.refreshToken && !/\/auth\//.test(p)) {
      if (await this.refresh()) return this.api(method, p, body, { headers, retry: false });
    }
    return { status: r.status, body: json };
  }

  /** `POST /auth/refresh` — توکنِ چرخیده جای قبلی می‌نشیند (#246) */
  async refresh() {
    if (this.offline) throw new NetworkDown();
    const r = await fetch(`${this.E.apiBase}/api/auth/refresh`, {
      method: 'POST', headers: this.headers(), body: JSON.stringify({ refreshToken: this.refreshToken }),
    });
    const b = await r.json().catch(() => null);
    if (r.status !== 200 || !b || !(b.accessToken || b.access_token)) { this.lastRefresh = { status: r.status, body: b }; return false; }
    this.token = b.accessToken || b.access_token;
    this.refreshToken = b.refreshToken || b.refresh_token || this.refreshToken;
    this.refreshes++;
    return true;
  }

  /** ورود با کدِ ایمیل (`CodeLoginRepository`): درخواست ⇐ کد از نامه ⇐ تأیید با شناسهٔ همین دستگاه */
  async login(email) {
    const at = Date.now();
    let rq = await this.api('POST', '/auth/shop/request-code', { email, device_name: this.label });
    if (rq.status === 429 && Number(rq.body?.retry_after) <= 60) {
      //  دستگاهِ دومِ همان آدم: «یک دقیقه بعد» — فاصلهٔ ارسالِ دوبارهٔ کد (RESEND_S) گذشته است
      await this.E.db.query("UPDATE login_requests SET created_at = created_at - 61000 WHERE app='shop' AND email=$1", [email.toLowerCase()]);
      rq = await this.api('POST', '/auth/shop/request-code', { email, device_name: this.label });
    }
    if (rq.status !== 200) throw new Error(`${this.label}: درخواستِ کد ${rq.status} ${JSON.stringify(rq.body)}`);
    const code = await this.E.mailCode(email, at);
    const v = await this.api('POST', '/auth/shop/verify', { request_id: rq.body.request_id, code, device_id: this.deviceId, device_name: this.label });
    if (v.status !== 200) throw new Error(`${this.label}: ورود ${v.status} ${JSON.stringify(v.body)}`);
    this.token = v.body.access_token || v.body.accessToken;
    this.refreshToken = v.body.refresh_token || v.body.refreshToken;
    this.user = v.body.user;
    this.email = email;
    return this;
  }

  /**
   * `AuthRepository.loginWithStaffCode`: شاگرد فقط با کدِ صاحب (`POST /auth/staff`) — بی ایمیل و رمز. همان دستگاه
   * و همان دکان ⇒ همان حساب، نه عضوِ تازه — ⛔ از ۲.۱۴.۵ با **رازِ دستگاه** (`keyVersion: 1`، `key`)، نه فقط
   * `device.uid`؛ `deviceKey` ِ پاسخ نگه داشته می‌شود. خطا ⇒ `Error` با `status` و `code` ِ سرور.
   */
  async loginStaff(code, name) {
    const device = { uid: this.deviceId, name: this.label, platform: 'android', keyVersion: 1 };
    if (this.staffKey) device.key = this.staffKey;
    const r = await this.api('POST', '/auth/staff', {
      code: String(code).trim().toUpperCase(), name: String(name).trim(), app: 'shop', device,
    });
    if (r.status !== 201 && r.status !== 200) {
      const e = new Error(`${this.label}: ورودِ شاگرد ${r.status} ${JSON.stringify(r.body)}`);
      e.status = r.status;
      e.code = r.body?.error?.code || r.body?.code || '';
      throw e;
    }
    this.token = r.body.access_token || r.body.accessToken;
    this.refreshToken = r.body.refresh_token || r.body.refreshToken;
    this.user = r.body.user;
    this.shop = r.body.shop;
    if (typeof r.body.deviceKey === 'string' && r.body.deviceKey) this.staffKey = r.body.deviceKey;
    return this;
  }

  /**
   * `SyncV1Engine.deviceId`: `device_id` ِ همین حساب روی همین گوشی برای push/pull/سری — نخستین حساب (یا حسابی با
   * حالِ همگام‌سازی) شناسهٔ خامِ گوشی؛ حسابِ دیگری که تازه روی همین گوشی شروع می‌کند `<خام>-<برچسب>`.
   */
  replica() {
    if (this.syncId) return this.syncId;
    const account = String(this.user?.id || '').trim();
    if (!this.kotlin.replicaPerAccount || !account) return this.deviceId;
    const fresh = this.lastPushAt === 0;   //  `SyncStateV1.lastPushAt == 0`: هرگز از این گوشی push نکرده
    const id = replicaChoose(this.deviceId, account, this.phone.replicaOwner, fresh);
    if (id === this.deviceId && !this.phone.replicaOwner) this.phone.replicaOwner = account;
    this.syncId = id;
    return id;
  }

  /** `DocSeries.ensure`: سریِ این دستگاه (`POST /shop/series`)؛ سرور برای همان دستگاه همیشه همان را می‌دهد */
  async ensureSeries() {
    if (this.series) return this.series;
    const r = await this.api('POST', '/shop/series', { deviceId: this.replica() });
    if (r.status === 200 && /^[A-Z][1-9][0-9]{0,3}$/.test(String(r.body?.series || ''))) this.series = r.body.series;
    return this.series;
  }

  /** `LogoutGuard.decide(queued)` (core/sync/SyncGuard.kt) — صفِ پُر ⇒ بسته */
  logoutVerdict() { return this.queue.length > 0 ? { block: true, pending: this.queue.length } : { block: false }; }

  /** خروجِ عادی: فقط وقتی `LogoutGuard` اجازه دهد؛ سرور هر دو توکن را باطل می‌کند */
  async logout() {
    const v = this.logoutVerdict();
    if (v.block) return { blocked: true, pending: v.pending };
    const r = await this.api('POST', '/auth/logout', { refreshToken: this.refreshToken });
    this.token = '';
    return { blocked: false, status: r.status };
  }

  /* ---------------- همگام‌سازیِ v1 ---------------- */

  /** نشانِ صریحِ بدنهٔ push: `caps: ["a00"]` ِ ساختِ A00 به بعد، یا `client: "web"` ِ وب */
  marks() {
    if (this.raw) return { client: 'web' };
    return this.kotlin.capsA00 ? { caps: ['a00'] } : {};
  }

  /** `ShopStore.save` ⇒ `SyncV1Engine.record`: تفاضل با سایه ⇒ صف */
  save(next) {
    //  A00: تفاضل به زبانِ مدل (`modelView`) — برای ردیفی که خام برابر است همان نتیجه را دارد
    const k = this.kotlin;
    const base = k.diffInModelTerms ? projectLedger(this.shadow, this.keepOf) : this.shadow;
    const ops = dropUnknownRemovals(core.diff(base, next).ops, k);
    if (ops.length) this.queue.push(...ops);
    this.shadow = core.shadowOf(next);
    this.ledger = next;
    return ops.length;
  }

  /**
   *  `SyncV1Engine.checkEpoch` + `V1Restore.check` — هر دور، **فقط اگر** آخرین pull دوران آورد
   *  (`V1Restore.asks`): دورانِ سرور؛ بازیابی ⇒ opهای خودِ دستگاه جلوی صف و «در انتظار». ۴۰۴ ⇒ `closed`.
   */
  async checkEpoch() {
    if (!this.epochLive) return;
    let r;
    this.epochCalls++;
    try { r = await this.api('GET', '/shop/sync-epoch'); } catch { return; }
    if (r.status === 404) { this.epochLive = false; return; }
    if (r.status !== 200) return;                              //  خطا ⇒ این دور رفتارِ پیشین
    const latest = new Map();
    for (const x of this.sent) latest.set(x.id, x.seq);
    const plan = restorePlan(this.epoch, this.cursor, epochFrom(r.body?.epoch), (base) => [...latest.values()].some((q) => q > base));
    if (!plan.restore) { this.epoch = plan.epoch; return; }
    //  `OpQueue.pushFront`: جلوی صف، به ترتیبِ سرور، همان op_id، بی تکرارِ آنچه در صف هست
    const have = new Set(this.queue.map((o) => o.op_id));
    const again = replayAbove(this.sent, plan.base).filter((x) => !have.has(x.id) && have.add(x.id)).map((x) => x.op);
    this.queue.unshift(...again);
    this.replayed += again.length;
    for (const o of again) this.replayedIds.add(o.op_id);
    //  `SyncStateV1.commitRestore`
    this.epoch = plan.epoch;
    this.restorePending = true;
  }

  /**
   *  `V1Restore.rebuild` + `SyncCommit.rebuild` — «نگه‌دارِ محلی»: دفتر = Snapshot + ردیف‌هایی که فقط
   *  این‌جا هستند (جز آنچه سرور حذف‌شده می‌داند)؛ سایه = Snapshot ⇒ تنهاها «درج» به صف. فقط با صفِ
   *  خالی و تفاضلِ هیچ (پس از ثبتِ همین لحظه).
   */
  async rebuild() {
    const r = await this.api('GET', '/sync/v1/snapshot');
    if (r.status !== 200) return false;
    const ask = core.restoreLocalOnly(r.body, this.ledger);
    let gone = [];
    for (let i = 0; i < ask.length; i += 500) {
      const d = await this.api('POST', '/shop/sync-epoch/deleted', { rows: ask.slice(i, i + 500) });
      if (d.status === 404) break;
      if (d.status !== 200) return false;
      gone = gone.concat(d.body.deleted || []);
    }
    this.asked = (this.asked || 0) + ask.length;
    if (this.queue.length) return false;
    if (this.save(this.ledger) > 0) return false;
    const merged = core.restoreMerge(r.body, this.ledger, gone);
    //  `RestoreMerge.merge`: دفتر و سایه هر دو از درِ مدل (وب: خام)
    this.ledger = this.raw ? merged.ledger : projectLedger(merged.ledger);
    this.shadow = core.shadowOf(this.raw ? merged.shadow : projectLedger(merged.shadow));
    this.cursor = Number(r.body.cursor || 0);
    this.restorePending = false;
    this.rebuilt++;
    this.save(this.ledger);
    return true;
  }

  /** `SyncV1Engine.pushAll`: همهٔ صف در دسته‌ها؛ پذیرفته‌ها پیش از بیرون رفتن در دفترچه */
  async pushAll() {
    let guard = 0;
    while (this.queue.length && guard++ < 500) {
      //  `OpQueue.batch()`: حداکثر ۲۰۰ op و ۲۵۶KB
      const batch = [];
      let size = 2;
      for (const op of this.queue) {
        const s = Buffer.byteLength(JSON.stringify(op)) + 1;
        if (batch.length >= 200 || (batch.length && size + s > 256 * 1024)) break;
        size += s;
        batch.push(op);
      }
      //  A00 (`caps`) — جز دسته‌ای که opِ دوباره‌فرستاده دارد (شاید از ساختِ پیش از A00): §۹.۵، `SyncV1Engine.pushAll`
      const known = new Set(this.sent.map((x) => x.id));
      const marks = !this.raw && batch.some((o) => known.has(o.op_id)) ? {} : this.marks();
      const r = await this.api('POST', '/sync/v1/push', { device_id: this.replica(), schema_version: this.wireSchema(), queued: this.queue.length, ops: batch, ...marks });
      if (r.status === 426) {
        //  `SyncV1Engine.pushQueue`: پلهٔ بالاتر از پایه را سرور دیگر نمی‌شناسد ⇒ بارِ بعد با پایه
        if (this.wireSchema() > core.BASE_SCHEMA) this.serverSchema = 0;
        this.holding = true; this.lastError = r.body?.message || 'upgrade'; return { ok: false, status: 426 };
      }
      if (r.status !== 200) { this.lastError = `${r.status} ${r.body?.error?.code || ''}`.trim(); return { ok: false, status: r.status, body: r.body }; }
      this.holding = false;
      this.lastPushAt = Date.now();
      this.serverSchema = Number(r.body.schema_version || 0);
      const res = r.body.results || [];
      const ok = new Set(res.filter((x) => x.status === 'applied' || x.status === 'duplicate').map((x) => x.op_id));
      //  `V1Restore.accepted`: پذیرفته‌شده‌ها با server_seq — پیش از بیرون رفتن از صف
      const seqOf = new Map(res.filter((x) => ok.has(x.op_id) && Number(x.server_seq) > 0).map((x) => [x.op_id, Number(x.server_seq)]));
      for (const op of batch) if (seqOf.has(op.op_id)) this.sent.push({ id: op.op_id, seq: seqOf.get(op.op_id), op });
      //  `V1Restore.isReplay`: ردِ opِ دوباره‌فرستاده ردشده‌ای نیست که کاربر ببیند
      const sentIds = new Set(this.sent.map((x) => x.id));
      const bad = res.filter((x) => !ok.has(x.op_id));
      for (const b of bad) if (!sentIds.has(b.op_id)) this.dropped.push({ ...batch.find((o) => o.op_id === b.op_id), why: b.reason || b.status });
      const gone = new Set([...ok, ...bad.map((b) => b.op_id)]);
      this.queue = this.queue.filter((o) => !gone.has(o.op_id));
    }
    return null;
  }

  /** `SyncV1Engine.runOnce`: دوران ⇒ همهٔ صف در دسته‌ها ⇒ (در انتظار و صفِ خالی ⇒ از نو) ⇒ pull تا تهِ cursor */
  async sync() {
    if (this.offline) { this.lastError = 'offline'; return { ok: false, offline: true }; }
    try {
      await this.checkEpoch();
      let step = await this.pushAll();
      if (step) return step;
      //  DATA-06 (`SyncV1Worker` ⇐ `V1Replica.rebuildRestored` = `ShopStore.restoreBackup` با دفترِ همین حالا): صف رفت ⇒ از سرور
      if (this.restoredRebuild && this.token && !this.queue.length) {
        const r = await this.restore(this.ledger, { pushed: true });
        if (!r.ok) return { ok: false, restored: r };
        this.restoredRebuild = false;
      }
      if (this.restorePending && !this.queue.length && await this.rebuild() && (step = await this.pushAll())) return step;
      for (let i = 0; !this.restorePending && !this.restoredRebuild && i < 50; i++) {
        const r = await this.api('GET', `/sync/v1/pull?device_id=${encodeURIComponent(this.replica())}&since=${this.cursor}`);
        if (r.status !== 200) { this.lastError = `${r.status} ${r.body?.error?.code || ''}`.trim(); return { ok: false, status: r.status, body: r.body }; }
        const ops = r.body.ops || [];
        //  `ReplayBook.seen`: گرفته‌ها با شماره و دستگاه — پیش از نشاندن؛ opِ خودِ سرور نه
        for (const o of ops) if (o.device_id && o.device_id !== SERVER_DEVICE && Number(o.server_seq) > 0) this.sent.push({ id: o.op_id, seq: Number(o.server_seq), op: opOf(o) });
        //  `V1Restore.pulled`: دوران کنارِ pull ⇔ پرچمِ سرور روشن
        this.epochLive = !!epochFrom(r.body?.epoch);
        if (ops.length) this.absorb(ops);
        this.cursor = Number(r.body.cursor || this.cursor);
        if (Number(r.body.schema_version) > 0) this.serverSchema = Number(r.body.schema_version);
        if (!r.body.has_more) break;
      }
      this.lastError = '';
      return { ok: true };
    } catch (e) {
      this.lastError = e.message;
      return { ok: false, error: e.message };
    }
  }

  /** `SyncCommit.absorb`: دفتر و سایه هر دو با همان opها جلو می‌روند */
  absorb(ops) {
    //  `LedgerDiff.applyRemote` خروجی را از درِ مدل رد می‌کند: کلیدِ ناشناخته در دفتر و سایه نمی‌ماند
    const shape = this.kotlin.applyRemoteShaped ? (x) => projectLedger(x, this.keepOf) : (x) => x;
    this.ledger = shape(core.applyRemote(this.ledger, ops).data);
    this.shadow = core.shadowOf(shape(core.applyRemote(this.shadow, ops).data));
  }

  /**
   * `SetAsideSync.afterSync` (پس از دورِ همگام‌سازیِ کارگر؛ صفحهٔ تاریخچه `due` می‌گذارد) ⇒ `SyncV1Engine.setAside` ⇒
   * `SetAsideCommit.run`: ردِ بازی هست ⇒ `/mine` ⇒ هر «کنار گذاشته/اصلاح‌شده» ِ همین دستگاه: opهای برگرداننده روی دفتر و
   * سایه (همان [absorb]، cursor دست نمی‌خورد) و نشانِ `setAside` در همان نوشتن. هیچ op ای به صف نمی‌رود.
   * @returns {Promise<number>} چند سند کنار گذاشته شد
   */
  async settleRejected() {
    if (!this.kotlin.setAside || this.offline) return 0;
    const book = this.dropped.map(({ why: _w, ...op }) => op);
    const aside = () => this.ledger.setAside || [];
    const settled = new Set(aside().flatMap((d) => d.ops.map((o) => o.op_id)));
    if (!book.some((o) => !settled.has(o.op_id))) return 0;
    const r = await this.api('GET', '/shop/conflict-inbox/mine');
    if (r.status !== 200) return 0;
    let n = 0;
    for (const m of r.body.conflicts || []) {
      const plan = settlePlan(m, book, this.ledger, new Set(aside().map((d) => d.id)));
      if (!plan || this.queue.some((o) => plan.touched.has(`${o.table}/${o.row_id}`))) continue;
      this.absorb(plan.undo);
      this.ledger = {
        ...this.ledger,
        setAside: [...aside(), {
          id: m.id, status: m.status, note: m.note || '', reason: m.reason || '', fixedDoc: m.fixedDoc || '', table: m.table, rowId: m.rowId,
          resolvedAt: m.resolvedAt || 0, settledAt: this.now(), ops: plan.ops, rows: plan.rows, undo: plan.undo, kept: plan.kept,
        }],
      };
      n++;
    }
    return n;
  }

  /** `SyncV1Engine.firstSync`: دفترِ خالی ⇒ Snapshot؛ وگرنه کلِ دفتر یک بار */
  async firstSync() {
    const rows = core.COLLECTIONS.reduce((s, c) => s + (this.ledger[c] || []).length, 0);
    if (rows === 0) {
      const r = await this.api('GET', '/sync/v1/snapshot');
      if (r.status !== 200) return { ok: false, status: r.status, body: r.body };
      const next = core.fromSnapshot(r.body, this.ledger);
      //  `restoreFromServer`: دفتر = fromJson(next) (از درِ مدل)؛ سایه = `writeShadow(next)` —
      //  از A00 از درِ مدل (`modelTree`)، پیش از آن خام
      this.ledger = this.raw ? next : projectLedger(next, this.keepOf);
      this.shadow = core.shadowOf(this.kotlin.snapshotShaped ? projectLedger(next, this.keepOf) : next);
      this.cursor = Number(r.body.cursor || 0);
      this.snapshotAt = Date.now();
      //  `restoreFromServer`: دورانِ پیش از Snapshot کنارِ خودش — دستگاهِ تازه هم بداند Snapshot ِ کدام دوران
      //  است (§۹.۵)، بی درِ جدای دوران
      const seen = epochFrom(r.body?.epoch);
      this.epochLive = !!seen;
      if (seen) { this.epoch = seen.id; this.restorePending = false; }
      return { ok: true, rows: Number(r.body.rows || 0) };
    }
    this.queue.push(...core.diff({}, this.ledger).ops);
    this.shadow = core.shadowOf(this.ledger);
    return this.sync();
  }

  /** همگام تا خالی شدنِ صف (برای گام‌هایی که «باید برسد») */
  async drain() {
    const r = await this.sync();
    if (!r.ok || this.queue.length) throw new Error(`${this.label}: همگام نشد (${this.queue.length} در صف؛ ${this.lastError || JSON.stringify(r)})`);
    return r;
  }

  /**
   * «بازیابیِ پشتیبان» = `ShopStore.restoreBackup` (S143، #455) — راه از `RestoreRoute.decide` ِ core
   * (`core/.../backup/RestoreRoute.kt`؛ یکی را عوض کنی، هر دو را). بازیابی **هرگز op نمی‌سازد**:
   *   • هرگز هم‌تراز نشده و (بی ورود یا Snapshot ِ خالی) ⇒ `SyncV1Engine.resetTo`: پشتیبان جای دفتر و خودش سایه، cursor صفر؛
   *   • هرگز هم‌تراز نشده، واردشده و Snapshot ردیف دارد ⇒ همان راهِ همگام (پایین)؛ Snapshot نیامد ⇒ `sync_first`، هیچ؛
   *   • همگام، بی ورود یا بی شبکه ⇒ هیچ چیزی عوض نمی‌شود؛
   *   • همگام ⇒ `SyncRebuild.run`: صف تا ته (این‌جا همان دورِ همیشه)، بعد Snapshot — ردیف‌ها فقط از سرور،
   *     از پشتیبان فقط آنچه همگام نمی‌شود (`fromServer`)، کفِ فاکتور (`withInvoiceCursor`)؛ سایه و
   *     cursor با همان Snapshot.
   * ساختی که بازیابی را هنوز «ذخیره» می‌کند (`KOTLIN.restoreNoOps` خاموش) ⇒ همان [save] (تفاضل با سایه).
   * @returns {Promise<{ok:boolean, route:string, rows?:number, notOnServer?:number}>}
   */
  async restore(backup, { pushed: queueSent = false } = {}) {
    if (!this.kotlin.restoreNoOps) { this.save(backup); return { ok: true, route: 'save' }; }
    const shaped = (t) => (this.kotlin.snapshotShaped ? projectLedger(t, this.keepOf) : t);
    const synced = this.cursor > 0 || this.snapshotAt > 0;
    const signedIn = !!this.token;
    //  #485: واردشده ولی هرگز همگام‌نشده ⇒ `SyncV1Engine.serverRows` (Snapshot.rows؛ نیامد ⇒ null)
    let serverRows = null;
    if (!synced && signedIn && !this.offline) {
      const s = await this.api('GET', '/sync/v1/snapshot');
      const n = s.status === 200 ? Number(s.body?.rows) : NaN;
      serverRows = Number.isInteger(n) && n >= 0 ? n : null;
    }
    //  `RestoreRoute.decide` (v1؛ v3 این‌جا نیست)
    if (!synced && (!signedIn || serverRows === 0)) {
      this.ledger = this.raw ? backup : projectLedger(backup, this.keepOf);
      this.shadow = core.shadowOf(shaped(backup));
      this.cursor = 0;
      return { ok: true, route: 'local' };
    }
    if (!synced && (serverRows === null || this.offline)) return { ok: false, route: 'sync_first' };
    if (!signedIn) return { ok: false, route: 'need_sign_in' };
    if (this.offline) return { ok: false, route: 'need_net' };
    //  `queueSent`: صف همین دور رفت (حصارِ DATA-06 از درونِ [sync]) — همان `SyncRebuild.run` که خودش اول صف را می‌فرستد
    const pushed = queueSent ? { ok: true } : await this.sync();
    if (!pushed.ok) return { ok: false, route: 'from_server', error: this.lastError };
    if (this.queue.length) return { ok: false, route: 'queue_left' };
    const r = await this.api('GET', '/sync/v1/snapshot');
    if (r.status !== 200) return { ok: false, route: 'from_server', status: r.status };
    const syncedKeys = new Set([...core.COLLECTIONS, ...core.LIST_COLLECTIONS]);
    const base = emptyLedger();
    for (const [k, v] of Object.entries(backup)) if (!syncedKeys.has(k)) base[k] = v;
    const next = core.fromSnapshot(r.body, base);
    const highest = Math.max(0, ...(next.sales || []).map((s) => Number(s.invoiceNumber) || 0));
    next.nextInvoiceNo = Math.max(Number(next.nextInvoiceNo) || 1, highest + 1);
    this.ledger = this.raw ? next : projectLedger(next, this.keepOf);
    this.shadow = core.shadowOf(shaped(next));
    this.cursor = Number(r.body.cursor || 0);
    this.snapshotAt = Date.now();
    //  `RestoreRoute.notOnServer`: ردیف‌های پشتیبان که دفترِ تازه ندارد — افزوده نمی‌شوند، فقط شمرده
    const notOnServer = core.COLLECTIONS.reduce((n, t) => {
      const have = new Set((this.ledger[t] || []).map((x) => String(x.id)));
      return n + new Set((backup[t] || []).map((x) => String(x.id)).filter((id) => !have.has(id))).size;
    }, 0);
    return { ok: true, route: 'from_server', rows: Number(r.body.rows || 0), notOnServer };
  }

  /* ---------------- کارهای دکان (سطر به سطرِ موتورهای کاتلین) ---------------- */

  now() { return Date.now(); }

  /** `WarehouseEngine.addProduct` + `addEntry` (کالای تازه با ورودِ انبار) */
  stockIn({ name, price, cost, units, unit = 'عدد', category = '', barcode = '' }) {
    const d = clone(this.ledger);
    const now = this.now();
    const today = todayOf(now);
    const id = core.ulid(now);
    d.products.push(row('Product', {
      id, name, category, unit, purchasePrice: cost, salePrice: price, wholesalePrice: 0, minStock: 0,
      notes: '', barcodes: barcode ? [barcode] : [], createdAt: now, subcategory: '', supplierId: '',
      active: true, saleUnit: '', unitFactor: 1,
    }));
    if (category && !d.productCategories.includes(category)) d.productCategories.push(category);
    if (unit && !d.productUnits.includes(unit)) d.productUnits.push(unit);
    this.save(d);
    this.addEntry(id, units, cost, unit);
    return id;
  }

  /** `WarehouseEngine.addEntry` */
  addEntry(productId, units, price, unit = 'عدد') {
    const d = clone(this.ledger);
    const now = this.now();
    const date = todayOf(now);
    const id = core.ulid(now);
    d.warehouseEntries.push(row('WarehouseEntry', {
      id, productId, cartons: 0, perCarton: 0, units, unit, price, date, notes: '', createdAt: now,
      expiryDate: '', batch: '', productionDate: '',
    }));
    d.stockMovements.push(row('StockMovement', {
      id: core.ulid(now), productId, type: 'purchase_in', qty: units, date, notes: 'ثبت ورود کالا', refId: id, createdAt: now,
    }));
    if (unit && !d.productUnits.includes(unit)) d.productUnits.push(unit);
    this.save(d);
    return id;
  }

  /** `WarehouseEngine.editProduct` — فقط قیمتِ فروش */
  setSalePrice(productId, salePrice) {
    const d = clone(this.ledger);
    const now = this.now();
    const p = d.products.find((x) => x.id === productId);
    const old = p.salePrice;
    p.salePrice = salePrice;
    d.auditLog.push(row('AuditEntry', {
      id: core.ulid(now), type: 'product_edit', date: todayOf(now), refId: productId,
      notes: `ویرایش «${p.name}»: قیمت فروش ${money(old)} ⇐ ${money(salePrice)}`, createdAt: now,
    }));
    this.save(d);
  }

  /** `DebtorEngine.add` */
  addDebtor(name, phone = '') {
    const d = clone(this.ledger);
    const now = this.now();
    const id = core.ulid(now);
    d.debtors.push(row('Debtor', { id, name, phone, notes: '', createdAt: now }));
    this.save(d);
    return id;
  }

  /** `ShopStore.stock`: Σ ورودِ انبار − Σ (فروخته − برگشته)ِ فاکتورهای لغونشده − جذب‌شدهٔ INV-10 (`CountAbsorbWiring`) */
  stock(productId, d = this.ledger) {
    const entered = d.warehouseEntries.filter((e) => e.productId === productId).reduce((s, e) => s + e.units, 0);
    const cancelled = new Set(d.sales.filter((s) => s.status === 'cancelled').map((s) => s.id));
    const sold = d.saleItems.filter((i) => i.productId === productId && !cancelled.has(i.saleId)).reduce((s, i) => s + (i.quantity - i.returnedQty), 0);
    const g = this.absorbed(d).get(productId);
    return entered - sold - (g ? g.gapMilli / 1000 : 0);
  }

  /** `StockFlag.kick`: پرچم‌های موجودیِ دکان (INV-10: `countAbsorb` ⇒ `CountAbsorbWiring.serverFlag`) */
  async stockFlags() {
    const r = await this.api('GET', '/shop/stock-ledger/config');
    this.countAbsorb = r.status === 200 && r.body.countAbsorb === true;
    return this.countAbsorb;
  }

  /** `CountAbsorbWiring.gaps` — پرچم خاموش یا بی ردیفِ لحظه‌دار ⇒ خالی */
  absorbed(d = this.ledger) {
    if (!this.countAbsorb || !d.warehouseEntries.some((e) => e.countedAt != null)) return new Map();
    const lines = d.warehouseEntries
      .filter((e) => e.isAdjustment && e.productId && (e.countedAt != null || e.adjKind === 'count' || String(e.notes || '').startsWith('انبارگردانی')))
      .map((e) => ({ id: e.id, productId: e.productId, countedAt: e.countedAt ?? e.createdAt, seenMilli: e.countedAt != null ? e.seenMilli ?? null : null, createdAt: e.createdAt, correctedAt: e.correctedAt ?? null }));
    return countAbsorb.gaps(lines, this.absorbEvents(d));
  }

  /**
   * «انبارگردانیِ تازه» (`CountToolsRoute`): `CountShift` + `WarehouseEngine.stockCount(…, COUNT, countedAt)` — هر
   * اختلاف یک ردیفِ «اصلاحِ شمارش» با لحظهٔ کالا و دانستهٔ همین دستگاه (`CountAbsorbWiring.seen`).
   * counted: {کالا: عدد}، at: {کالا: لحظه} ⇒ شمارِ اختلاف‌ها
   */
  count(counted, at, note = '') {
    const d = clone(this.ledger);
    const now = this.now();
    const date = todayOf(now);
    const why = ['انبارگردانی', note.trim()].filter(Boolean).join(' — ');
    let n = 0;
    for (const [pid, c] of Object.entries(counted)) {
      const moved = d.stockMovements.filter((m) => m.productId === pid && !countAbsorb.TRANSFER_TYPES.includes(m.type) && m.createdAt > at[pid])
        .reduce((s, m) => s + Math.round(m.qty * 1000), 0);
      const diff = c - (this.stock(pid, d) - moved / 1000);
      if (Math.abs(diff) < 0.0005) continue;
      const p = d.products.find((x) => x.id === pid);
      const moment = Math.min(at[pid], now);
      const seenMilli = countAbsorb.seen(this.absorbEvents(d), pid, moment, now);
      const id = core.ulid(now);
      d.warehouseEntries.push(row('WarehouseEntry', {
        id, productId: pid, cartons: 0, perCarton: 0, units: diff, unit: p.unit, price: 0, date, notes: why, isAdjustment: true,
        createdAt: now, expiryDate: '', batch: '', productionDate: '', adjKind: 'count', countedAt: moment, seenMilli,
      }));
      d.stockMovements.push(row('StockMovement', {
        id: core.ulid(now), productId: pid, type: 'count_adjust', qty: diff, date, notes: why, refId: id, createdAt: now, reason: why,
      }));
      d.auditLog.push(row('AuditEntry', {
        id: core.ulid(now), type: 'stock_adjustment', date, refId: id, createdAt: now,
        notes: `اصلاحِ شمارش «${p.name}» به مقدار ${diff > 0 ? '+' : '−'}${money(Math.abs(diff))} — دلیل: ${why}`,
      }));
      n += 1;
    }
    this.save(d);
    return n;
  }

  /** `CountAbsorbWiring.events`: هر ردیفِ `stockMovements` */
  absorbEvents(d) {
    return d.stockMovements.map((m) => ({ id: m.id, productId: m.productId, at: m.createdAt, qtyMilli: Math.round(m.qty * 1000), type: m.type, refId: m.refId ?? null, correctedAt: m.correctedAt ?? null }));
  }

  /** `ShopStore.debt` */
  debt(debtorId, d = this.ledger) {
    return d.transactions.filter((t) => t.debtorId === debtorId).reduce((s, t) => s + (t.type === 'give' ? t.amount : -t.amount), 0);
  }

  /**
   * `SalesEngine.record`. lines: [{id, qty}]؛ payment: 'cash' | 'credit'
   * `approval`: همان `Checkout.approval` ⇒ `Sale.approval` (برگهٔ امضاشده، یا ارجاعِ «درخواستِ تأیید» `{v:1, request}` ِ
   * `RemoteApproval.ref`)؛ نیامده ⇒ فیلد نوشته نمی‌شود (`EncodeDefault.NEVER`)
   * @returns {{ok:true, saleId:string, invoiceNumber:number} | {ok:false, message:string}}
   */
  sell({ lines, payment = 'cash', debtorId = null, paid = null, discountType = 'amount', discountValue = 0, saleId = null, approval = null }) {
    const d = clone(this.ledger);
    const now = this.now();
    const today = todayOf(now);
    if (!lines.length) return { ok: false, message: 'سبد خرید خالی است' };
    if (saleId && d.sales.some((s) => s.id === saleId)) return { ok: false, message: 'این فاکتور یک بار ثبت شده است' };
    for (const l of lines) {
      const p = d.products.find((x) => x.id === l.id);
      if (!p) continue;
      if (!p.active) return { ok: false, message: `«${p.name}» غیرفعال است` };
      const available = this.stock(p.id, d);
      if (l.qty > available) return { ok: false, message: `از «${p.name}» فقط ${available} مانده` };
    }
    const subtotal = lines.reduce((s, l) => s + roundHalfUp(d.products.find((x) => x.id === l.id).salePrice * l.qty), 0);
    let value = discountValue > 0 ? discountValue : 0;
    let discount;
    if (discountType === 'percent') { value = Math.min(value, 100); discount = roundHalfUp(subtotal * (value / 100)); } else { value = Math.min(value, subtotal); discount = roundHalfUp(value); }
    const finalTotal = Math.max(0, subtotal - discount);
    let p0 = payment === 'cash' ? finalTotal : Number(paid ?? 0);
    if (Number.isNaN(p0) || p0 < 0) return { ok: false, message: 'مبلغ پرداختی درست نیست' };
    p0 = Math.min(p0, finalTotal);
    const remaining = Math.max(0, finalTotal - p0);
    if (debtorId && !d.debtors.some((x) => x.id === debtorId)) return { ok: false, message: 'قرض‌دار پیدا نشد' };
    if (payment === 'credit' && remaining > 0 && !debtorId) return { ok: false, message: 'برای فروش نسیه، قرض‌دار را انتخاب کنید' };
    const onCredit = payment === 'credit' && remaining > 0;
    const id = saleId || core.ulid(now);
    const invoiceNumber = this.kotlin.invoiceBySeries ? nextInvoiceNumber(d, this.series) : (d.nextInvoiceNo || 1);
    d.sales.push(row('Sale', {
      id, invoiceNumber, total: subtotal, discountType: discountType === 'percent' ? 'percent' : 'amount', discountValue: value, discount, finalTotal,
      paymentMethod: payment === 'cash' ? 'cash' : 'credit', debtorId: debtorId || null, paidAmount: p0, remaining, status: 'completed',
      debtGiven: onCredit ? remaining : 0, debtSettled: 0, createdAt: now, date: today, syncStatus: 'pending', seller: this.seller,
      ...(this.series ? { series: this.series } : {}),
      ...(approval ? { approval } : {}),
    }));
    for (const l of lines) {
      const p = d.products.find((x) => x.id === l.id);
      d.saleItems.push(row('SaleItem', {
        id: core.ulid(now), saleId: id, productId: p.id, quantity: l.qty, unitPrice: p.salePrice, purchasePrice: p.purchasePrice,
        totalPrice: roundHalfUp(p.salePrice * l.qty), returnedQty: 0,
      }));
      d.stockMovements.push(row('StockMovement', {
        id: core.ulid(now), productId: p.id, type: 'sale', qty: -l.qty, date: today, notes: `فاکتور #${invoiceNumber}`, refId: id, createdAt: now,
      }));
    }
    if (onCredit) {
      d.transactions.push(row('DebtTransaction', {
        id: core.ulid(now), debtorId, type: 'give', amount: remaining, date: today, notes: `فروش نسیه — فاکتور #${invoiceNumber}`, createdAt: now,
      }));
    }
    d.auditLog.push(row('AuditEntry', {
      id: core.ulid(now), type: 'sale', date: today, refId: id, notes: `ثبت فروش فاکتور #${invoiceNumber} به مبلغ ${money(finalTotal)} افغانی`, createdAt: now,
    }));
    d.nextInvoiceNo = invoiceNumber + 1;
    this.save(d);
    return { ok: true, saleId: id, invoiceNumber, finalTotal };
  }

  /**
   * `OrderFulfillment.fulfill` (+ `OrdersLive.post`): تحویلِ سفارشِ آنلاین ⇒ یک فروشِ عادی در
   * همین دفتر با شناسه‌های ثابتِ سفارش (`o-<سفارش>`، `o-<سفارش>-<قلم>`، `…-m`، `…-a`)،
   * قیمت‌های دقیقِ سفارش، هزینهٔ ارسال به‌صورتِ قلمِ آزاد، `channel = online` و روشِ پرداختِ
   * واقعی؛ سریِ `O` با شمارهٔ سفارش و زمانِ گذارِ تحویل (یکسان روی هر دستگاه). موجودی: پیش از
   * گذار (`allowShortage: false`) سیاستِ صندوق؛ پس از تحویل ثبت با کمبودِ گزارش‌شده (INV-19).
   * order: یک ردیفِ `GET /shop/orders/handover` (یا جزئیاتِ سفارش با خطِ زمانی).
   * @returns {{ok:true, saleId:string, already?:true, short?:string[]} | {ok:false, message:string}}
   */
  fulfillOrder(o, { allowShortage = true } = {}) {
    const d = clone(this.ledger);
    const saleId = `o-${o.id}`;
    const have = d.sales.find((s) => s.orderId === o.id || s.id === saleId || s.id === `w-${o.id}`);
    if (have) return { ok: true, already: true, saleId: have.id };
    if (o.isTest) return { ok: false, message: 'سفارشِ آزمایشی فروش و کسرِ موجودی ندارد' };
    const tag = `سفارش #${o.orderNo}: `;
    const lines = [...(o.lines || [])].sort((a, b) => a.lineNo - b.lineNo);
    if (!lines.length) return { ok: false, message: `قلم‌های سفارش #${o.orderNo} نیامد؛ سفارش را دوباره باز کنید` };
    //  `handedOverAt`: زمان و روزِ فاکتور = زمانِ گذارِ تحویل (نه لحظهٔ ثبت)
    const evAt = (o.events || []).filter((e) => e.kind === 'status' && ['picked_up', 'out_for_delivery', 'delivered'].includes(e.toStatus)).map((e) => e.at);
    const now = o.handedOverAt || (evAt.length ? Math.min(...evAt) : this.now());
    const today = todayOf(now);
    const byId = new Map(d.products.map((p) => [p.id, p]));
    const plan = lines.map((l) => {
      const p = l.productId ? byId.get(l.productId) || null : null;
      let q = l.qtyMilli / 1000;
      //  `SalesEngine.toStockQty`: واحدِ فروش (کارتن) ⇒ واحدِ موجودی
      if (p && l.unit && l.unit === p.saleUnit && l.unit !== p.unit && p.unitFactor > 0) q = Math.round(q * p.unitFactor * 1000) / 1000;
      return { itemId: `${saleId}-${l.lineNo}`, lineNo: l.lineNo, p, q, name: l.name, totalMinor: l.lineTotalMinor };
    });
    const need = new Map();
    for (const x of plan) {
      if (!x.p) continue;
      if (!x.p.active) return { ok: false, message: `${tag}«${x.p.name}» غیرفعال است` };
      need.set(x.p.id, (need.get(x.p.id) || 0) + x.q);
    }
    const short = [];
    for (const [pid, q] of need) {
      const available = this.stock(pid, d);
      if (q <= available + 1e-9) continue;
      const msg = `از «${byId.get(pid).name}» فقط ${available} مانده`;
      //  پیش از گذار: سیاستِ صندوق؛ پس از تحویل (کالا رفته): ثبت و گزارشِ کمبود (INV-19)
      if (!allowShortage) return { ok: false, message: tag + msg };
      short.push(msg);
    }
    const fee = Number(o.deliveryFeeMinor || 0);
    const rows = plan.map((x) => [x.itemId, x.totalMinor]);
    if (fee > 0) rows.push([`${saleId}-fee`, fee]);
    const finalTotal = o.totalMinor / 100;
    let pay;
    //  `OrderFulfillment.atCounter`: نخستین گذارِ تحویل «مشتری گرفت» ⇒ نقدِ پیشخوان (حتی سفارشِ «ارسال»)
    const first = (o.events || []).filter((e) => e.kind === 'status' && ['picked_up', 'out_for_delivery', 'delivered'].includes(e.toStatus))
      .sort((a, b) => a.at - b.at)[0];
    const atCounter = first ? first.toStatus === 'picked_up' : o.status === 'picked_up';
    if (o.paymentMethod === 'online') {
      const paid = o.paymentStatus === 'paid';
      pay = { method: 'online', rows: [{ method: 'online', kind: 'other', amount: o.totalMinor, status: paid ? 'confirmed' : 'pending', ...(paid ? { verification: 'provider' } : {}) }] };
    } else if (o.fulfillment === 'delivery' && !atCounter) {
      pay = { method: 'cod', rows: [{ method: 'cod', kind: 'cash', amount: o.totalMinor, status: 'pending', custody: 'courier' }] };
    } else {
      pay = { method: 'cash', rows: [{ method: 'cash', kind: 'cash', amount: o.totalMinor, status: 'confirmed' }] };
    }
    const digits = (s) => String(s || '').replace(/\D/g, '').slice(-9);
    const phone = digits(o.customer && o.customer.phone);
    const debtor = phone.length >= 7 ? d.debtors.find((x) => digits(x.phone) === phone) : null;
    //  سریِ O و شمارهٔ همان سفارش؛ شمارندهٔ فاکتورِ دستگاه دست نمی‌خورد
    const invoiceNumber = Number(o.orderNo);
    const label = `O-${invoiceNumber}`;
    const discount = Number(o.discountMinor || 0) / 100;
    d.sales.push(row('Sale', {
      id: saleId, invoiceNumber, total: rows.reduce((s, r) => s + r[1], 0) / 100, discountType: 'amount',
      discountValue: discount, discount, finalTotal, paymentMethod: pay.method, debtorId: debtor ? debtor.id : null,
      paidAmount: finalTotal, remaining: 0, status: 'completed', debtGiven: 0, debtSettled: 0, createdAt: now, date: today,
      syncStatus: 'pending', seller: this.seller, orderId: o.id, orderNo: o.orderNo, series: 'O', payments: pay.rows, channel: 'online',
    }));
    for (const x of plan) {
      const total = x.totalMinor / 100;
      d.saleItems.push(row('SaleItem', {
        id: x.itemId, saleId, productId: x.p ? x.p.id : '', name: x.p ? '' : (x.name || 'قلمِ سفارش'), quantity: x.q,
        unitPrice: Math.round((total / x.q) * 100) / 100, purchasePrice: x.p ? x.p.purchasePrice : 0, totalPrice: total, returnedQty: 0,
      }));
    }
    if (fee > 0) {
      d.saleItems.push(row('SaleItem', {
        id: `${saleId}-fee`, saleId, productId: '', name: 'هزینهٔ ارسال', quantity: 1, unitPrice: fee / 100, purchasePrice: 0,
        totalPrice: fee / 100, returnedQty: 0,
      }));
    }
    for (const x of plan) {
      if (!x.p) continue;
      d.stockMovements.push(row('StockMovement', {
        id: `${x.itemId}-m`, productId: x.p.id, type: 'sale', qty: -x.q, date: today,
        notes: `فاکتور #${label} — سفارشِ اینترنتی #${o.orderNo}`, refId: saleId, createdAt: now,
      }));
    }
    d.auditLog.push(row('AuditEntry', {
      id: `${saleId}-a`, type: 'sale', date: today, refId: saleId,
      notes: `ثبت فروش فاکتور #${label} — سفارشِ اینترنتی #${o.orderNo} به مبلغ ${money(finalTotal)} افغانی`, createdAt: now,
    }));
    this.save(d);
    return { ok: true, saleId, short };
  }

  /**
   * `OrderFulfillment.reverse`: سفارشِ برگشته به دکان ⇒ لغوِ فروشِ `o-<سفارش>` با شناسه‌های ثابت
   * (وضعیت، نه شمارنده ⇒ تکرار و دستگاهِ دوم بی‌اثر).
   */
  reverseOrder(o) {
    const d = clone(this.ledger);
    const saleId = `o-${o.id}`;
    const sale = d.sales.find((s) => s.id === saleId);
    if (!sale || sale.status === 'cancelled') return { ok: true, already: true, saleId };
    //  `OrderFulfillment.reverseBlock`: فاکتوری که «مرجوعیِ» دستی گرفته ⇒ لغوِ خاموش نه، بررسیِ صاحب
    if (d.saleItems.some((x) => x.saleId === saleId && x.returnedQty > 1e-9) || (d.returns || []).some((r) => r.saleId === saleId)) {
      return { ok: false, review: true, saleId, message: `سفارش #${o.orderNo} به دکان برگشت ولی برای فاکتورش پیش‌تر «مرجوعیِ» دستی ثبت شده — لغوِ خودکار نشد` };
    }
    const now = o.returnedAt || this.now();
    const today = todayOf(now);
    const reason = 'سفارشِ اینترنتی به دکان برگشت';
    const label = `${sale.series}-${sale.invoiceNumber}`;
    //  همگام‌سازیِ نیمه (حرکت یا ممیزیِ لغو از دستگاهِ دیگر رسیده) ⇒ شناسهٔ تکراری ساخته نمی‌شود
    const moved = new Set(d.stockMovements.map((m) => m.id));
    for (const it of d.saleItems.filter((x) => x.saleId === saleId && x.productId && x.quantity - x.returnedQty > 0 && !moved.has(`${x.id}-x`))) {
      d.stockMovements.push(row('StockMovement', {
        id: `${it.id}-x`, productId: it.productId, type: 'sale_cancel', qty: it.quantity - it.returnedQty, date: today,
        notes: `لغو فروش — فاکتور #${label} — ${reason}`, refId: saleId, createdAt: now,
      }));
    }
    Object.assign(sale, { status: 'cancelled', cancelReason: reason });
    if (!d.auditLog.some((a) => a.id === `${saleId}-x`)) {
      d.auditLog.push(row('AuditEntry', {
        id: `${saleId}-x`, type: 'cancel_sale', date: today, refId: saleId,
        notes: `لغو فروش فاکتور #${label} — سفارشِ اینترنتی #${o.orderNo}: ${reason}`, createdAt: now,
      }));
    }
    this.save(d);
    return { ok: true, saleId };
  }

  /**
   * `OrdersRepository.config` ِ برنامه: `caps=saleOnHandover` ⇒ سرور کفِ تحویلِ این دکان را (اگر
   * نیست) همین لحظه می‌گذارد؛ تحویلِ پیش از آن هرگز فروش نمی‌گیرد.
   */
  ordersConfig() {
    return this.api('GET', '/shop/orders/config?caps=saleOnHandover');
  }

  /**
   * `SalesEngine.cancel` (`cancelPlain`؛ بی کارتِ هدیه و امتیاز): وضعیت ⇒ لغو، بدهیِ بازِ همان فاکتور با رسیدِ سیستمی
   * (`kind = sale_cancel`، پولی به دخل نیامده) بسته، جنسِ نبرگشته با حرکتِ `sale_cancel` به گردشِ انبار، و سابقه.
   */
  cancelSale(saleId, reason = '', by = null) {
    const d = clone(this.ledger);
    const now = this.now();
    const today = todayOf(now);
    const sale = d.sales.find((s) => s.id === saleId);
    if (!sale) return { ok: false, message: 'فاکتور پیدا نشد' };
    if (sale.status === 'cancelled') return { ok: false, message: 'این فاکتور قبلاً لغو شده است' };
    if (sale.channel === 'online' || String(sale.series || '').trim() === 'W') return { ok: false, message: 'فاکتورِ سفارشِ اینترنتی لغو نمی‌شود' };
    const why = reason.trim();
    const label = sale.series ? `${sale.series}-${sale.invoiceNumber}` : String(sale.invoiceNumber);
    if (sale.debtorId) {
      const outstanding = sale.debtGiven - sale.debtSettled;
      if (outstanding > 0) {
        d.transactions.push(row('DebtTransaction', {
          id: core.ulid(now), debtorId: sale.debtorId, type: 'receive', amount: outstanding, date: today,
          notes: `لغو فروش — فاکتور #${label}`, createdAt: now, refId: sale.id, kind: 'sale_cancel',
        }));
        sale.debtSettled += outstanding;
      }
    }
    for (const it of d.saleItems.filter((x) => x.saleId === saleId && x.productId && x.quantity - x.returnedQty > 0)) {
      d.stockMovements.push(row('StockMovement', {
        id: core.ulid(now), productId: it.productId, type: 'sale_cancel', qty: it.quantity - it.returnedQty, date: today,
        notes: `لغو فروش — فاکتور #${label}`, refId: saleId, createdAt: now,
      }));
    }
    Object.assign(sale, { status: 'cancelled', cancelReason: why });
    d.auditLog.push(row('AuditEntry', {
      id: core.ulid(now), type: 'cancel_sale', date: today, refId: saleId,
      notes: `لغو فروش فاکتور #${label}${why ? ` — دلیل: ${why}` : ''}`, createdAt: now, ...(by ? { by } : {}),
    }));
    this.save(d);
    return { ok: true, saleId };
  }

  /** `LedgerEngine.addSupplier` */
  addSupplier(name, phone = '') {
    const d = clone(this.ledger);
    const now = this.now();
    const id = core.ulid(now);
    d.suppliers.push(row('Supplier', { id, name: name.trim(), phone, address: '', notes: '', createdAt: now }));
    this.save(d);
    return id;
  }

  /**
   * `LedgerEngine.addPurchase` — یک کار، چهار اثر: ورودِ انبار، حرکتِ `purchase_in`، ماندهٔ مبلغ به حسابِ تأمین‌کننده،
   * و قیمتِ خریدِ تازه روی کالا با تاریخچه.
   */
  purchase({ supplierId, productId, quantity, price, paid = 0, notes = '' }) {
    const d = clone(this.ledger);
    const now = this.now();
    const today = todayOf(now);
    const supplier = d.suppliers.find((x) => x.id === supplierId);
    if (!supplier) return { ok: false, message: 'تأمین‌کننده را انتخاب کنید' };
    const product = d.products.find((x) => x.id === productId);
    if (!product) return { ok: false, message: 'کالا را انتخاب کنید' };
    if (!(quantity > 0)) return { ok: false, message: 'مقدار درست نیست' };
    if (!(price >= 0)) return { ok: false, message: 'قیمت درست نیست' };
    const unit = product.unit;
    const totalAmount = Math.round(quantity * price);
    const p0 = Math.min(Math.max(0, Number(paid) || 0), totalAmount);
    const purchaseId = core.ulid(now);
    const entryId = core.ulid(now);
    if (product.purchasePrice !== price) {
      d.priceHistory.push(row('PriceChange', { id: core.ulid(now), productId, oldPrice: product.purchasePrice, newPrice: price, date: today, createdAt: now }));
      d.auditLog.push(row('AuditEntry', {
        id: core.ulid(now), type: 'price_change', date: today, refId: productId,
        notes: `تغییر قیمت خرید از ${money(product.purchasePrice)} به ${money(price)} افغانی`, createdAt: now,
      }));
      product.purchasePrice = price;
    }
    d.auditLog.push(row('AuditEntry', {
      id: core.ulid(now), type: 'purchase', date: today, refId: purchaseId,
      notes: `ثبت خرید ${money(quantity)} ${unit} از «${supplier.name}» به مبلغ ${money(totalAmount)} افغانی`, createdAt: now,
    }));
    d.warehouseEntries.push(row('WarehouseEntry', {
      id: entryId, productId, cartons: 0, perCarton: 0, units: quantity, unit, price, date: today,
      notes: notes || 'خرید از تأمین‌کننده', purchaseId, createdAt: now, expiryDate: '', productionDate: '',
    }));
    d.purchases.push(row('Purchase', {
      id: purchaseId, productId, supplierId, quantity, unit, purchasePrice: price, totalAmount, date: today, notes,
      paidAmount: p0, debt: totalAmount - p0, warehouseEntryId: entryId, createdAt: now,
    }));
    d.stockMovements.push(row('StockMovement', {
      id: core.ulid(now), productId, type: 'purchase_in', qty: quantity, date: today, notes: notes || 'ثبت خرید', refId: purchaseId, createdAt: now,
    }));
    this.save(d);
    return { ok: true, purchaseId, totalAmount, debt: totalAmount - p0 };
  }

  /** `LedgerEngine.paySupplier` (با کلید ⇒ دو لمس یک پرداخت) */
  paySupplier(supplierId, amount, key = null) {
    const d = clone(this.ledger);
    const now = this.now();
    if (key && d.supplierPayments.some((x) => x.id === key)) return { ok: false, message: 'این پرداخت ثبت شده است' };
    const supplier = d.suppliers.find((x) => x.id === supplierId);
    if (!supplier) return { ok: false, message: 'تأمین‌کننده پیدا نشد' };
    if (!(amount > 0)) return { ok: false, message: 'مبلغ درست نیست' };
    const id = key || core.ulid(now);
    d.supplierPayments.push(row('SupplierPayment', { id, supplierId, amount, date: todayOf(now), notes: '', createdAt: now }));
    d.auditLog.push(row('AuditEntry', {
      id: key ? `${key}-a` : core.ulid(now), type: 'supplier_payment', date: todayOf(now), refId: id,
      notes: `پرداخت به «${supplier.name}» به مبلغ ${money(amount)} افغانی`, createdAt: now,
    }));
    this.save(d);
    return { ok: true, id };
  }

  /** `ShopStore.supplierDebt`: Σ خرید − Σ پیش‌پرداخت − Σ پرداخت */
  supplierDebt(supplierId, d = this.ledger) {
    const mine = d.purchases.filter((x) => x.supplierId === supplierId);
    return mine.reduce((s, x) => s + x.totalAmount, 0) - mine.reduce((s, x) => s + x.paidAmount, 0)
      - d.supplierPayments.filter((x) => x.supplierId === supplierId).reduce((s, x) => s + x.amount, 0);
  }

  /** `DebtorEngine.addTransaction(kind = RECEIVE)` */
  receive(debtorId, amount) {
    const d = clone(this.ledger);
    const now = this.now();
    const debtor = d.debtors.find((x) => x.id === debtorId);
    if (!debtor) return { ok: false, message: 'قرض‌دار پیدا نشد' };
    if (!(amount > 0)) return { ok: false, message: 'مبلغ معتبر وارد کنید' };
    const id = core.ulid(now);
    d.transactions.push(row('DebtTransaction', { id, debtorId, type: 'receive', amount, date: todayOf(now), notes: '', createdAt: now }));
    d.auditLog.push(row('AuditEntry', {
      id: core.ulid(now), type: 'customer_payment', date: todayOf(now), refId: id,
      notes: `پرداخت مشتری «${debtor.name}» به مبلغ ${money(amount)} افغانی`, createdAt: now,
    }));
    this.save(d);
    return { ok: true, id };
  }

  /** `CashShift.list/current/totals` */
  shifts(d = this.ledger) {
    const closes = new Map(d.auditLog.filter((a) => a.type === 'shift_close' && a.refId).map((a) => [a.refId, a]));
    return d.auditLog.filter((a) => a.type === 'shift_open').sort((a, b) => b.createdAt - a.createdAt).map((o) => ({ open: o, close: closes.get(o.id) || null }));
  }
  currentShift(d = this.ledger) { return this.shifts(d).find((s) => !s.close) || null; }
  shiftTotals(s, now = this.now(), d = this.ledger) {
    const from = s.open.createdAt; const to = s.close ? s.close.createdAt : now;
    const inW = (t) => t >= from && t <= to;
    const sum = (a, f) => a.reduce((x, y) => x + f(y), 0);
    const t = {
      opening: s.open.amount,
      sales: sum(d.sales.filter((x) => x.status !== 'cancelled' && inW(x.createdAt)), (x) => Math.max(0, x.finalTotal - x.debtGiven)),
      receipts: sum(d.transactions.filter((x) => x.type === 'receive' && inW(x.createdAt)), (x) => x.amount),
      returns: sum(d.returns.filter((x) => inW(x.createdAt)), (x) => x.amount),
      expenses: sum(d.expenses.filter((x) => inW(x.createdAt)), (x) => x.amount),
      suppliers: sum(d.supplierPayments.filter((x) => inW(x.createdAt)), (x) => x.amount) + sum(d.purchases.filter((x) => inW(x.createdAt)), (x) => x.paidAmount),
    };
    t.expected = t.opening + t.sales + t.receipts - t.returns - t.expenses - t.suppliers;
    return t;
  }

  /** `CashShift.open` */
  openShift(opening) {
    if (this.currentShift()) return { ok: false, message: 'صندوق از قبل باز است' };
    const d = clone(this.ledger);
    const now = this.now();
    d.auditLog.push(row('AuditEntry', { id: core.ulid(now), type: 'shift_open', date: todayOf(now), amount: opening, createdAt: now, notes: `باز کردنِ صندوق با ${money(opening)} افغانی — ${this.seller}` }));
    this.save(d);
    return { ok: true };
  }

  /** `CashShift.close` — اختلاف فقط نوشته می‌شود، خودکار «درست» نمی‌شود */
  closeShift(counted, note = '') {
    const s = this.currentShift();
    if (!s) return { ok: false, message: 'صندوقِ بازی نیست' };
    const d = clone(this.ledger);
    const now = this.now();
    const t = this.shiftTotals(s, now, d);
    const diff = counted - t.expected;
    const extra = [note.trim(), this.seller].filter(Boolean).join(' — ');
    d.auditLog.push(row('AuditEntry', {
      id: core.ulid(now), type: 'shift_close', date: todayOf(now), refId: s.open.id, amount: counted, createdAt: now,
      notes: `بستنِ صندوق: مورد انتظار ${money(t.expected)}، شمرده ${money(counted)}، `
        + (Math.abs(diff) < 0.5 ? 'بی اختلاف' : diff > 0 ? `اضافه ${money(diff)}` : `کسری ${money(-diff)}`) + (extra ? ` — ${extra}` : ''),
    }));
    this.save(d);
    return { ok: true, totals: t, diff };
  }

  /**
   * `ReturnFlow.post` (برگشتِ تازه، `ReturnSettings.enabled`) — با رسید، مقصدِ هر قلم «به موجودی» یا
   * «ضایعات»، سطر به سطر از `ReturnFlow.quote/post`: مبلغ با سهمِ تخفیف و گردِ هر قلم، سقفِ مبلغِ
   * نهاییِ فاکتور، بیش از «قابلِ برگشت» رد (نه بریده)، `docId` یکتا (تکرار رد)، ردیف‌های `SaleReturn`
   * با `docId`/`disposition`/`refund`، حرکتِ `customer_return`، و برای ضایعات ردیفِ اصلاحیِ انبار
   * (`adjKind = damage`) و حرکتِ `damage`.
   *
   * ⛔ زیرمجموعه: فقط صاحبِ دکان (دروازهٔ نقش `allow`)، فاکتورِ بی `payments` (#286)، و بازپرداختِ
   * `original`/`cash` با همان ترتیبِ `Pay.refund`: اول بدهیِ بازِ همین فاکتور (رسیدِ `customer_return`)،
   * بقیه نقد. اعتبارِ فروشگاه، بی رسید و تعویض این‌جا نیستند (آزمونِ `ReturnFlowTest`).
   * picks: {saleItemId: {qty, disposition: 'restock' | 'damaged'}}
   * @returns {{ok:true, docId:string, amount:number, cash:number, account:number} | {ok:false, code:string}}
   */
  returnFlow(saleId, picks, { reason = '', mode = 'original', docId = null, by = '', approval = null } = {}) {
    const d = clone(this.ledger);
    const now = this.now();
    const today = todayOf(now);
    const doc = docId || core.ulid(now);
    if (d.returns.some((r) => r.docId === doc)) return { ok: false, code: 'ALREADY_POSTED' };
    const why = reason.trim();
    if (!why) return { ok: false, code: 'REASON_REQUIRED' };
    const sale = d.sales.find((s) => s.id === saleId);
    if (!sale) return { ok: false, code: 'SALE_NOT_FOUND' };
    if (sale.status === 'cancelled') return { ok: false, code: 'SALE_CANCELLED' };
    if (mode !== 'original' && mode !== 'cash') throw new Error(`returnFlow: روشِ «${mode}» در این شبیه‌سازی نیست`);
    if ((sale.payments || []).length) throw new Error('returnFlow: پرداختِ ترکیبی (#286) در این شبیه‌سازی نیست');
    //  `quote`
    const ratio = sale.total > 0 && sale.discount > 0 ? Math.min(1, Math.max(0, (sale.total - sale.discount) / sale.total)) : 1;
    const lines = [];
    for (const item of d.saleItems) {
      if (item.saleId !== saleId) continue;
      const p = picks[item.id];
      if (!p) continue;
      const q = Number(p.qty);
      if (!Number.isFinite(q) || q < 0) return { ok: false, code: 'BAD_QTY' };
      if (q === 0) continue;
      const disposition = p.disposition || 'restock';
      if (disposition !== 'restock' && disposition !== 'damaged') return { ok: false, code: 'BAD_DISPOSITION' };
      if (q > item.quantity - item.returnedQty + 1e-9) return { ok: false, code: 'QTY_EXCEEDS' };
      const amount = item.quantity > 0 ? roundHalfUp(item.totalPrice / item.quantity * q * ratio) : 0;
      lines.push({ item, q, amount, disposition });
    }
    if (!lines.length) return { ok: false, code: 'NOTHING_TO_RETURN' };
    const cap = Math.max(0, sale.finalTotal - d.returns.filter((r) => r.saleId === saleId).reduce((s, r) => s + r.amount, 0));
    let total = lines.reduce((s, l) => s + l.amount, 0);
    if (total > cap) {
      let extra = total - cap;
      for (let i = lines.length - 1; i >= 0 && extra > 0; i--) { const cut = Math.min(extra, lines[i].amount); lines[i].amount -= cut; extra -= cut; }
      total = lines.reduce((s, l) => s + l.amount, 0);
    }
    //  `split` (`Pay.refund`): اول بدهیِ بازِ همین فاکتور، بقیه نقد — به پول (یک‌صدم) و بی ممیزِ شناور
    const minor = (afn) => Math.round(afn * 100);
    let leftAccount = Math.min(minor(total), Math.max(0, minor(sale.debtGiven - sale.debtSettled)));
    const account = leftAccount / 100;
    const tag = `R-${doc.slice(-6).toUpperCase()}`;
    const invoice = `فاکتور #${sale.series ? `${sale.series}-` : ''}${sale.invoiceNumber}`;
    for (const l of lines) {
      const rowId = core.ulid(now);
      const accM = Math.min(leftAccount, minor(l.amount));
      leftAccount -= accM;
      d.returns.push(row('SaleReturn', {
        id: rowId, saleId, saleItemId: l.item.id, productId: l.item.productId, quantity: l.q, amount: l.amount, reason: why,
        date: today, createdAt: now, docId: doc, disposition: l.disposition, refund: mode,
        toAccount: accM > 0 ? accM / 100 : null, by: by.trim() || null,
        //  `SaleReturn.approval`: فقط روی نخستین ردیفِ سند (سند = `returns/<docId>`)
        ...(approval && l === lines[0] ? { approval } : {}),
      }));
      l.item.returnedQty += l.q;
      if (!l.item.productId) continue;
      const product = d.products.find((x) => x.id === l.item.productId);
      d.stockMovements.push(row('StockMovement', {
        id: core.ulid(now), productId: l.item.productId, type: 'customer_return', qty: l.q, date: today,
        notes: `برگشت ${tag} — ${invoice} — ${why}`, refId: rowId, createdAt: now,
      }));
      if (l.disposition === 'damaged' && KOTLIN_RETURNS.waste) {
        d.warehouseEntries.push(row('WarehouseEntry', {
          id: core.ulid(now), productId: l.item.productId, units: -l.q, unit: product ? product.unit : '', date: today,
          notes: `ضایعاتِ برگشتی ${tag} — ${why}`, isAdjustment: true, createdAt: now, adjKind: 'damage', refId: doc,
        }));
        d.stockMovements.push(row('StockMovement', {
          id: core.ulid(now), productId: l.item.productId, type: 'damage', qty: -l.q, date: today,
          notes: `ضایعاتِ برگشتی ${tag} — ${why}`, refId: rowId, createdAt: now,
        }));
      }
    }
    if (account > 0 && sale.debtorId) {
      d.transactions.push(row('DebtTransaction', {
        id: core.ulid(now), debtorId: sale.debtorId, type: 'receive', amount: account, date: today,
        notes: `برگشت ${tag} — ${invoice}`, createdAt: now, refId: doc, kind: 'customer_return',
      }));
      sale.debtSettled += account;
    }
    d.auditLog.push(row('AuditEntry', {
      id: core.ulid(now), type: 'return', date: today, refId: saleId, createdAt: now, amount: total,
      notes: `برگشت ${tag} به مبلغ ${money(total)} افغانی — ${invoice} — دلیل: ${why}`
        + (lines.some((l) => l.disposition === 'damaged') ? ' — ضایعات' : ''),
    }));
    this.save(d);
    return { ok: true, docId: doc, amount: total, account, cash: Math.round((total - account) * 100) / 100 };
  }

  /** `SalesEngine.recordReturn` — quantities: {saleItemId: qty} */
  returnItems(saleId, quantities, reason = '') {
    const d = clone(this.ledger);
    const now = this.now();
    const today = todayOf(now);
    const sale = d.sales.find((s) => s.id === saleId);
    if (!sale) return { ok: false, message: 'فاکتور پیدا نشد' };
    if (sale.status === 'cancelled') return { ok: false, message: 'این فاکتور لغو شده است' };
    const ratio = sale.total > 0 && sale.discount > 0 ? Math.min(1, Math.max(0, (sale.total - sale.discount) / sale.total)) : 1;
    let total = 0;
    let any = false;
    for (const item of d.saleItems) {
      if (item.saleId !== saleId) continue;
      let q = quantities[item.id];
      if (!(q > 0)) continue;
      const allowed = Math.max(0, item.quantity - item.returnedQty);
      if (q > allowed) q = allowed;
      if (q <= 0) continue;
      const amount = item.quantity > 0 ? roundHalfUp(item.totalPrice / item.quantity * q * ratio) : 0;
      item.returnedQty += q;
      const rid = core.ulid(now);
      d.returns.push(row('SaleReturn', { id: rid, saleId, saleItemId: item.id, productId: item.productId, quantity: q, amount, reason, date: today, createdAt: now }));
      if (item.productId) {
        d.stockMovements.push(row('StockMovement', {
          id: core.ulid(now), productId: item.productId, type: 'customer_return', qty: q, date: today,
          notes: reason || `مرجوعی فاکتور #${sale.invoiceNumber}`, refId: rid, createdAt: now,
        }));
      }
      total += amount;
      any = true;
    }
    if (!any) return { ok: false, message: 'مقدار معتبری برای مرجوعی وارد نشده' };
    if (sale.debtorId && total > 0) {
      const settle = Math.min(total, Math.max(0, sale.debtGiven - sale.debtSettled));
      if (settle > 0) {
        d.transactions.push(row('DebtTransaction', { id: core.ulid(now), debtorId: sale.debtorId, type: 'receive', amount: settle, date: today, notes: `مرجوعی کالا — فاکتور #${sale.invoiceNumber}`, createdAt: now }));
        sale.debtSettled += settle;
      }
    }
    d.auditLog.push(row('AuditEntry', { id: core.ulid(now), type: 'return', date: today, refId: saleId, notes: `مرجوعی به مبلغ ${money(total)} افغانی — فاکتور #${sale.invoiceNumber}`, createdAt: now }));
    this.save(d);
    return { ok: true, amount: total };
  }
}
