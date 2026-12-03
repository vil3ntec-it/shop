'use strict';
/**
 * پیکربندی سرور — همه چیز از متغیرهای محیطی خوانده می‌شود.
 *
 * هیچ آدرس، رمز، مسیر یا نام کامپیوتری در کد نیست؛ به همین دلیل همین
 * سرور بدون تغییر روی کامپیوتر خانگی، VPS، سرور اختصاصی یا هاست
 * دارای Node.js بالا می‌آید.
 */
const path = require('path');
const fs = require('fs');

// بارگذاری ساده‌ی .env بدون وابستگی بیرونی
(function loadDotEnv() {
  const p = process.env.ENV_FILE || path.join(__dirname, '..', '.env');
  if (!fs.existsSync(p)) return;
  for (const line of fs.readFileSync(p, 'utf8').split('\n')) {
    const s = line.trim();
    if (!s || s.startsWith('#')) continue;
    const i = s.indexOf('=');
    if (i < 0) continue;
    const k = s.slice(0, i).trim();
    let v = s.slice(i + 1).trim();
    if ((v.startsWith('"') && v.endsWith('"')) || (v.startsWith("'") && v.endsWith("'"))) v = v.slice(1, -1);
    if (process.env[k] === undefined) process.env[k] = v;
  }
})();

const ROOT = path.join(__dirname, '..');
const num  = (v, d) => (v === undefined || v === '' || Number.isNaN(Number(v)) ? d : Number(v));
const bool = (v, d) => (v === undefined || v === '' ? d : /^(1|true|yes|on)$/i.test(String(v)));
const list = (v) => String(v || '').split(',').map(s => s.trim()).filter(Boolean);

/** رشته‌ی اتصال دیتابیس؛ اگر DATABASE_URL نبود، از تکه‌های جداگانه ساخته می‌شود. */
function databaseUrl() {
  if (process.env.DATABASE_URL) return process.env.DATABASE_URL;
  const host = process.env.PGHOST || '127.0.0.1';
  const port = process.env.PGPORT || '5432';
  const user = process.env.PGUSER || 'shop';
  const pass = process.env.PGPASSWORD || '';
  const name = process.env.PGDATABASE || 'shop';
  const auth = pass ? `${encodeURIComponent(user)}:${encodeURIComponent(pass)}` : encodeURIComponent(user);
  return `postgres://${auth}@${host}:${port}/${name}`;
}

const config = {
  businessWorkspaces: bool(process.env.BUSINESS_WORKSPACES_ENABLED, false),
  env:  process.env.NODE_ENV || 'development',
  host: process.env.HOST || '0.0.0.0',
  port: num(process.env.PORT, 3000),
  //  PERF-04: مهلتِ سراسریِ درخواستِ `/api` (`middleware/deadline.js`)؛ ۰ = خاموش (پیش‌فرض)، کف ۵ ثانیه، long-poll +۳۰
  http: { requestTimeoutMs: Math.max(0, Math.floor(num(process.env.REQUEST_TIMEOUT_MS, 0))) },

  /**
   *  آدرسی که برنامه‌ها با آن به این سرور می‌رسند — فقط برای نمایش و لینک‌ها، و `publicUrl` ِ
   *  `GET /api/v1/config/server`. `PUBLIC_URL` نامِ دومِ همین است (docs/SERVERS-fa.md).
   */
  serverUrl: process.env.SERVER_URL || process.env.PUBLIC_URL || '',
  /**
   *  نشانی‌های عمومیِ دیگرِ **همین** سرور، با کاما (`PUBLIC_BASE_URLS=https://a.example,https://b.example`) ⇒
   *  `publicUrls` ِ `GET /api/v1/config/server`. برنامه‌ای که همین سرور را می‌شناسد (همان `serverId`) هر کدام را جدا
   *  می‌پرسد و فقط اگر همان شناسه را بدهد نشانیِ جایگزین می‌کند (docs/SERVERS-fa.md §۳). خالی (پیش‌فرض) ⇒ پاسخ همان امروز.
   */
  publicBaseUrls: String(process.env.PUBLIC_BASE_URLS || ''),

  /**
   *  HTTPS ِ مستقیم، بی Caddy و بی تونل — برای سرورِ شبکهٔ دکان (برنامه‌ها `http` ِ شبکه را
   *  نمی‌پذیرند؛ گواهیِ خودامضا در برنامه سنجاق می‌شود). یا `TLS_CERT_FILE` + `TLS_KEY_FILE`
   *  (PEM)، یا `TLS_PFX_FILE` (+ `TLS_PFX_PASSPHRASE`، خروجیِ ویندوز). خالی ⇒ همان http ِ امروز.
   */
  tls: {
    certFile:   process.env.TLS_CERT_FILE || '',
    keyFile:    process.env.TLS_KEY_FILE || '',
    pfxFile:    process.env.TLS_PFX_FILE || '',
    passphrase: process.env.TLS_PFX_PASSPHRASE || '',
  },

  db: {
    url:              databaseUrl(),
    poolMax:          num(process.env.PG_POOL_MAX, 10),
    idleTimeoutMs:    num(process.env.PG_IDLE_TIMEOUT_MS, 30000),
    connectTimeoutMs: num(process.env.PG_CONNECT_TIMEOUT_MS, 10000),
    //  سقفِ صفِ انتظارِ استخر (`db.js`، PERF-04)؛ ۰ = بی سقف
    maxWaiting:       Math.max(0, Math.floor(num(process.env.PG_POOL_MAX_WAITING, 0))),
    //  PERF-04 (`db.js`): سقفِ هر پرس‌وجو و تراکنشِ بیکار در PostgreSQL؛ ۰ = خاموش (پیش‌فرض، همان پیشین).
    //  مهاجرت‌ها همیشه بی سقف (`migrate.js`). پیشنهادِ تولید: ۱۵٬۰۰۰ و ۶۰٬۰۰۰
    statementTimeoutMs: Math.max(0, Math.floor(num(process.env.PG_STATEMENT_TIMEOUT_MS, 0))),
    idleTxTimeoutMs:    Math.max(0, Math.floor(num(process.env.PG_IDLE_TX_TIMEOUT_MS, 0))),
    ssl:              bool(process.env.PGSSL, false),
    /**
     * نسخهٔ فقط-خواندنی (read replica، `lib/read-replica.js`، docs/SCALING-fa.md). خالی (پیش‌فرض) ⇒ هیچ استخرِ دومی
     * ساخته نمی‌شود و همه چیز بیت‌به‌بیت همان. پر ⇒ فقط خواندن‌های داوطلبِ ویترین/بازار و گزارش، و فقط وقتی
     * تأخیرِ اندازه‌گرفتهٔ نسخه ≤ `REPLICA_MAX_LAG_MS` است؛ وگرنه همان پایگاهِ اصلی. فقط PostgreSQL.
     */
    replicaUrl:       String(process.env.DATABASE_REPLICA_URL || '').trim(),
    replicaPoolMax:   Math.max(1, Math.floor(num(process.env.PG_REPLICA_POOL_MAX, num(process.env.PG_POOL_MAX, 10)))),
    replicaMaxLagMs:  Math.max(0, Math.floor(num(process.env.REPLICA_MAX_LAG_MS, 1000))),
    replicaCheckMs:   Math.max(200, Math.floor(num(process.env.REPLICA_CHECK_MS, 1000))),
    //  مشتری/کاربری که همین حالا نوشت (هر درخواستِ غیرِ GET) تا این مدت فقط از پایگاهِ اصلی می‌خواند؛ باید بیش از
    //  بیشینهٔ کهنگی (`replicaMaxLagMs` + `replicaCheckMs`) باشد. ۰ = خاموش (فقط برای سنجشِ بار، نه تولید)
    replicaStickyMs:  Math.max(0, Math.floor(num(process.env.REPLICA_STICKY_MS, 5000))),
  },

  /**
   * چند نمونهٔ سرور پشتِ load balancer روی یک PostgreSQL (`lib/cluster.js`، docs/SCALING-fa.md).
   * پیش‌فرض خاموش ⇒ همان سرورِ تک‌نمونه، بیت‌به‌بیت. روشن ⇒ گذرگاهِ LISTEN/NOTIFY (سوکت‌ها، long-poll،
   * نسخهٔ پیکربندی)، کارگرهای پس‌زمینه فقط روی رهبر (قفلِ advisory)، سقفِ نرخِ مشترک (`RATE_LIMIT_STORE=pg`)،
   * بلیتِ سوکتِ مشترک و قفلِ گاوصندوقِ پایگاه (`SAFE_LOCK_SCOPE=db`) — هر کدام با متغیرِ خودش برگشت‌پذیر.
   * فقط PostgreSQL؛ با PGlite `validate()` رد می‌کند. هر نمونه دو اتصالِ همیشگیِ بیرون از استخر دارد.
   */
  /** حافظهٔ کوتاهِ پرچم‌های دکان و تقویم (`lib/hot-cache.js`)؛ ۰ = خاموش (پیش‌فرض). پیشنهادِ تولید: ۲۰۰۰ */
  hotCache: {
    ttlMs: Math.max(0, Math.floor(num(process.env.HOT_CACHE_MS, 0))),
  },

  cluster: {
    enabled:       bool(process.env.CLUSTER_ENABLED, false),
    instanceId:    String(process.env.INSTANCE_ID || '').trim().slice(0, 64),
    //  گذرگاه (LISTEN) و قفلِ رهبر اتصالِ **نشستی** می‌خواهند: پشتِ PgBouncer ِ حالتِ transaction، نشانیِ مستقیمِ
    //  PostgreSQL را این‌جا بدهید (خالی ⇒ همان DATABASE_URL)
    dbUrl:         String(process.env.CLUSTER_DATABASE_URL || '').trim(),
    //  رهبر افتاد ⇒ نمونهٔ دیگر حداکثر پس از همین فاصله رهبر می‌شود؛ تپشِ اتصالِ قفل
    leaderRetryMs: Math.max(200, num(process.env.CLUSTER_LEADER_RETRY_MS, 5000)),
    heartbeatMs:   Math.max(200, num(process.env.CLUSTER_HEARTBEAT_MS, 5000)),
  },

  /** رازها — بدون این‌ها سرور در حالت production بالا نمی‌آید. */
  secrets: {
    api:  process.env.API_SECRET || '',
    jwt:  process.env.JWT_SECRET || '',
    otp:  process.env.OTP_SECRET || '',
  },

  /**
   *  کلیدِ خصوصیِ امضای مجوز (‎lib/license.js‎، SEC-ART-05 / F0-28).
   *  `mode`: ‎legacy‎ (پیش‌فرض؛ محیط ⇒ app_config ⇒ ساختن) یا ‎env‎ (فقط فایل/محیط؛ نبودن ⇒ سرور بالا نمی‌آید).
   */
  license: {
    mode:        /^env$/i.test(process.env.LICENSE_KEY_MODE || '') ? 'env' : 'legacy',
    file:        process.env.LICENSE_PRIVATE_KEY_FILE || '',
    revokedKids: list(process.env.LICENSE_REVOKED_KIDS).map((k) => k.toLowerCase()),
  },

  tokens: {
    accessTtlMs:  num(process.env.ACCESS_TOKEN_TTL_MIN, 60) * 60 * 1000,
    refreshTtlMs: num(process.env.REFRESH_TOKEN_TTL_DAYS, 90) * 24 * 60 * 60 * 1000,
    adminTtlMs:   num(process.env.ADMIN_TOKEN_TTL_HOURS, 12) * 60 * 60 * 1000,
    /*
     *  تأییدِ دوباره برای کارهای حساس (بندِ ۲۱.۱) — `lib/reauth.js`.
     *  پنجره: چند دقیقه پس از ورود یا تأییدِ دوباره، همان نشست «تازه» است.
     *  `AUTH_REAUTH=off` کلیدِ بازگشت است (رفتارِ پیش از این تغییر).
     */
    reauthWindowMs: num(process.env.REAUTH_WINDOW_MIN, 10) * 60 * 1000,
    reauthEnforced: bool(process.env.AUTH_REAUTH, true),
  },

  otp: {
    //  راه فرستادن کد برای «شماره»: log | webhook | whatsapp
    provider:   process.env.OTP_PROVIDER || 'log',
    //  راه فرستادن کد برای «ایمیل»: log | email
    emailProvider: process.env.OTP_EMAIL_PROVIDER || 'log',
    webhookUrl: process.env.OTP_WEBHOOK_URL || '',
    webhookKey: process.env.OTP_WEBHOOK_KEY || '',
    digits:     num(process.env.OTP_DIGITS, 6),
    ttlMs:      num(process.env.OTP_TTL_MIN, 10) * 60 * 1000,   // ⚠️ ده دقیقه — همان که قالبِ ایمیل می‌گوید، و ایمیل دیر هم می‌رسد
    maxAttempts: num(process.env.OTP_MAX_ATTEMPTS, 5),
    /*
     *  ⛔ SEC-API-04 — کدِ راهِ `log` در خودِ پاسخ (`devCode`) فقط وقتی **صریح** خواسته شود:
     *  `NODE_ENV=test` یا `OTP_DEV_ECHO=true`؛ و در production هرگز (`lib/otp.js`). تا ۲.۱۴.۴
     *  شرط فقط «NODE_ENV ≠ production» بود، و `NODE_ENV`ِ نیامده یعنی development — سرورِ
     *  واقعی‌ای که بی `NODE_ENV` بالا بیاید و پیامک/ایمیلش `log` باشد، کدِ ورودِ هر شماره و
     *  ایمیلی را به هر کسی که درخواستش را می‌زد پس می‌داد.
     */
    devEcho: (process.env.NODE_ENV || '') === 'test' || bool(process.env.OTP_DEV_ECHO, false),
    //  دو دقیقه. هر بار «ارسال دوباره» یک پیامک است و پول دارد؛ ۶۰ ثانیه
    //  آن‌قدر کوتاه بود که کاربرِ بی‌حوصله سه بار می‌زد.
    resendMs:   num(process.env.OTP_RESEND_SECONDS, 120) * 1000,
    dailyMax:   num(process.env.OTP_DAILY_MAX, 20),
    /*
     *  ⛔ F0-16 — تأخیرِ یکسانِ `password/forgot`. حسابِ موجود ایمیل می‌فرستد
     *  و ناموجود نه؛ بی این کف، زمانِ پاسخ (۴۰۰ میلی‌ثانیه در برابرِ ۳) لو
     *  می‌داد کدام ایمیل حساب دارد. پاسخِ هر دو تا این‌قدر صبر می‌کند؛ ایمیلی
     *  که کندتر برود پشتِ پاسخ ادامه می‌دهد. ۰ = بی کف (فقط برای آزمون).
     */
    uniformMs:  num(process.env.OTP_UNIFORM_MS, 1500),
    //  SEC-06 (سقفِ هزینه و ضدِ SMS pumping ِ کدِ پیامکی، `OTP_SMS_*`) با «فقط ایمیل» (۱۴۰۵/۰۸/۲۳) رفت: هیچ کدی پیامک نمی‌شود.
  },

  /*
   *  سرویس پیامک — هر سرویسی، بدون عوض کردن کد.
   *
   *  هر سرویس پیامکی شکل درخواست خودش را دارد: یکی کلید را در سرآیند
   *  می‌خواهد، یکی در بدنه، یکی اصلاً GET است. به‌جای نوشتن کد برای هر
   *  کدام، شکل درخواست از همین‌جا تنظیم می‌شود.
   *
   *  در URL و سرآیندها و بدنه، این جاگذاری‌ها جایگزین می‌شوند:
   *    {to}       شماره‌ی گیرنده
   *    {code}     کد شش‌رقمی
   *    {message}  متن کامل پیام
   *    {sender}   شماره‌ی فرستنده (خط خدماتی شما)
   *    {key}      کلید API
   *
   *  کلید فقط اینجا روی سرور می‌ماند و هرگز داخل برنامه‌ی گوشی نمی‌رود.
   */
  sms: {
    url:      process.env.SMS_API_URL || '',
    method:   (process.env.SMS_API_METHOD || 'POST').toUpperCase(),
    key:      process.env.SMS_API_KEY || '',
    sender:   process.env.SMS_SENDER || '',
    //  JSON: مثلاً {"Authorization":"Bearer {key}"}
    headers:  process.env.SMS_API_HEADERS || '',
    //  JSON برای POST، یا رشته‌ی query برای GET
    body:     process.env.SMS_API_BODY || '',
    //  متن پیام؛ اگر خالی باشد متن پیش‌فرض می‌رود
    template: process.env.SMS_TEMPLATE || '',
  },

  //  واتساپ — API رسمی Meta. کلیدها فقط اینجا می‌مانند و هرگز داخل
  //  برنامه‌ی گوشی نمی‌روند.
  whatsapp: {
    token:    process.env.WHATSAPP_TOKEN || '',
    phoneId:  process.env.WHATSAPP_PHONE_ID || '',
    template: process.env.WHATSAPP_TEMPLATE || 'otp_login',
    language: process.env.WHATSAPP_LANG || 'fa',
  },

  //  ایمیل — هر سرویسی که API با کلید دارد
  email: {
    url:     process.env.EMAIL_API_URL || '',
    key:     process.env.EMAIL_API_KEY || '',
    from:    process.env.EMAIL_FROM || '',
    //  ⚠️ خالی = عنوانِ قالبِ همان برنامه («کد ورود ویلن»، «کد ورود VILL3N Shop») — lib/otp.js
    subject: process.env.EMAIL_SUBJECT || '',
  },

  //  هشدارِ ورود از دستگاه/شبکهٔ تازه (بندِ ۲۱.۱) — `lib/login-alerts.js`؛
  //  `LOGIN_ALERTS=off` کلیدِ بازگشت است
  loginAlerts: bool(process.env.LOGIN_ALERTS, true),
  //  حسابِ تازه‌ساخته در این چند دقیقه دستگاه‌هایش را راه می‌اندازد — هشدار نه
  loginAlertGraceMs: num(process.env.LOGIN_ALERT_GRACE_MIN, 10) * 60 * 1000,

  google: {
    //  همه‌ی شناسه‌های پذیرفته‌شده — سنجشِ توکن هر کدام را قبول می‌کند.
    //  شناسه‌ی Desktop هم این‌جاست، وگرنه توکنی که خودِ ما خواستیم
    //  در سنجش رد می‌شد (‎aud‎ آن با هیچ‌کدام نمی‌خواند).
    clientIds: [
      ...list(process.env.GOOGLE_CLIENT_ID),
      ...list(process.env.GOOGLE_DESKTOP_CLIENT_ID),
    ].filter((id, i, all) => all.indexOf(id) === i),
    //  ⚠️ شناسه‌ی «برنامه‌ی کامپیوتر» جداست و باید جدا بماند.
    //  گوگل برای برنامه‌ی نصبی نوعِ Desktop می‌خواهد (ورود روی
    //  127.0.0.1 با PKCE)؛ شناسه‌ی Web آن‌جا کار نمی‌کند. پس
    //  ‎/config‎ باید هر کدام را به صاحبِ خودش بدهد، وگرنه برنامه‌ی
    //  کامپیوتر شناسه‌ی سایت را برمی‌دارد و ورود با خطای
    //  ‎invalid_client‎ می‌افتد.
    desktopClientId: (process.env.GOOGLE_DESKTOP_CLIENT_ID || '').trim(),
    certsUrl:  process.env.GOOGLE_CERTS_URL || 'https://www.googleapis.com/oauth2/v3/certs',
    //  ⛔ بندِ ۲۹.۲ قاعدهٔ ۵: گوگل فقط با اثباتِ روشِ قبلیِ حساب وصل می‌شود.
    //  `1` فقط کلیدِ بازگشتِ اضطراری به وصلِ خودکار با ایمیلِ تأییدشده است.
    legacyEmailLink: bool(process.env.GOOGLE_EMAIL_AUTOLINK, false),
  },

  //  ورود با اپل (`lib/apple.js`) — شناسهٔ برنامهٔ آیفون (bundle id: com.vill3n.dailyshop از ۱۴۰۵/۰۸/۲۴؛ فهرست است، پس در
  //  گذار شناسهٔ پیشین ir.vil3ntec.tohid هم می‌تواند کنارش بماند) از
  //  حسابِ اپلِ صاحب‌کار؛ خالی ⇒ خاموش (`/config` ⇐ appleLogin: false). هرگز وصلِ خودکار با ایمیل.
  apple: {
    clientIds: list(process.env.APPLE_CLIENT_IDS),
    keysUrl: process.env.APPLE_KEYS_URL || 'https://appleid.apple.com/auth/keys',
    nonceTtlMs: 10 * 60 * 1000,
  },

  /*
   *  توزیعِ نسخه‌ها — برنامه‌ها نسخهٔ تازه را از **همین سرور** می‌گیرند، نه از
   *  GitHub. سرور از انتشارِ مخزن می‌خواند (با `GITHUB_TOKEN` اگر مخزن خصوصی
   *  باشد) و فایل‌ها را روی دیسکِ خودش نگه می‌دارد. توکن هرگز به برنامه نمی‌رسد.
   */
  releases: {
    repo:    (process.env.RELEASE_REPO || 'vil3ntec-it/shop').trim(),
    token:   (process.env.GITHUB_TOKEN || process.env.RELEASE_GITHUB_TOKEN || '').trim(),
    dir:     process.env.RELEASE_CACHE_PATH || path.join(ROOT, 'data', 'releases'),
    ttlMs:   num(process.env.RELEASE_CACHE_MINUTES, 10) * 60 * 1000,
    apiBase: process.env.RELEASE_API_BASE || 'https://api.github.com',
  },

  //  DLV-05 (§۳.۱۱، §۳.۲): نقشهٔ آفلاینِ شهر برای پیک — فایل‌های `*.pmtiles` (عصارهٔ OSM) که
  //  گردانندهٔ سرور در این پوشه می‌گذارد؛ سرور فقط همین‌ها را به پیکِ دکانِ پرچم‌دار می‌دهد.
  courierMap: {
    dir: process.env.COURIER_MAP_DIR || path.join(ROOT, 'data', 'maps'),
  },

  backup: {
    dir:        process.env.BACKUP_PATH || path.join(ROOT, 'data', 'backups'),
    keepDaily:  num(process.env.BACKUP_KEEP_DAILY, 14),
    keepWeekly: num(process.env.BACKUP_KEEP_WEEKLY, 8),
    keepMonthly:num(process.env.BACKUP_KEEP_MONTHLY, 12),
    intervalMs: num(process.env.BACKUP_INTERVAL_HOURS, 24) * 60 * 60 * 1000,
    //  D-24 (گرفته‌شده ۱۴۰۵/۰۸/۱۳، الف): حداکثر یک روز داده و نصفِ روز توقف — `restore-drill` با این‌ها می‌سنجد
    rpoTargetMs: num(process.env.BACKUP_RPO_HOURS, 24) * 60 * 60 * 1000,
    rtoTargetMs: num(process.env.BACKUP_RTO_HOURS, 12) * 60 * 60 * 1000,
    enabled:    bool(process.env.BACKUP_ENABLED, true),
    passphrase: process.env.BACKUP_PASSPHRASE || '',   // اگر پر باشد، پشتیبان رمز می‌شود
    //  F0-28: plain (پیش‌فرض، همان امروز) | seal — رازهای app_config در پشتیبان با BACKUP_SECRETS_KEY مهر می‌شوند (lib/backup-secrets.js)
    secrets:    process.env.BACKUP_SECRETS || 'plain',
    pgDump:     process.env.PG_DUMP_BIN || 'pg_dump',
    pgRestore:  process.env.PSQL_BIN || 'psql',
    //  OPS-02@29: «سلامت» زرد اگر آخرین تمرینِ بازیابیِ موفق کهنه‌تر از این چند روز است (`npm run restore-drill`).
    //  ۳۱ = «تمرینِ ماهانه» ِ D-24 (گرفته‌شده ۱۴۰۵/۰۸/۱۳، الف)؛ ۰ = خاموش. سرورِ بی هیچ تمرینِ ثبت‌شده زرد نمی‌شود.
    drillMaxDays: num(process.env.BACKUP_DRILL_MAX_DAYS, 31),

    /*
     *  پشتیبانِ **هر حساب** — چیزی جدا از `pg_dump`ِ بالا.
     *
     *  بالایی مالِ صاحبِ سامانه است و کلِ دیتابیس را می‌گیرد. این یکی
     *  مالِ خودِ دکان‌دار و پمپ‌دار است: فایلِ خودش، پوشهٔ خودش.
     *
     *  ⚠️ **سهم دو پله دارد و این عمدی است.** دیسک پول است و حسابی که
     *  هیچ‌وقت اشتراک نخریده نباید بتواند چند گیگابایت از آن را بگیرد.
     *  ولی بستنِ کاملش هم غلط است — همان کسی که اشتراک ندارد، بیشتر
     *  از همه ممکن است گوشی‌اش را گم کند. پس پلهٔ رایگان کوچک است،
     *  نه صفر. `Tier` در `lib/account-backups.js` تصمیم می‌گیرد.
     */
    account: {
      //  بزرگ‌ترین فایلی که یک بار فرستاده می‌شود
      maxBytes:   num(process.env.BACKUP_ACCOUNT_MAX_MB, 64) * 1024 * 1024,
      //  حسابِ بی‌اشتراک
      freeKeep:   num(process.env.BACKUP_ACCOUNT_FREE_KEEP, 3),
      freeBytes:  num(process.env.BACKUP_ACCOUNT_FREE_MB, 32) * 1024 * 1024,
      //  حسابی که اشتراک یا دورهٔ آزمایشی دارد
      paidKeep:   num(process.env.BACKUP_ACCOUNT_KEEP, 20),
      paidBytes:  num(process.env.BACKUP_ACCOUNT_MB, 1024) * 1024 * 1024,
    },
  },

  rateLimit: {
    //  `memory` (تک‌نمونه) یا `pg` (مشترکِ همهٔ نمونه‌ها، مهاجرتِ ۲۱۵) — `middleware/ratelimit.js`
    store: ((v) => (v === 'pg' || v === 'memory' ? v : (bool(process.env.CLUSTER_ENABLED, false) ? 'pg' : 'memory')))(
      String(process.env.RATE_LIMIT_STORE || '').trim().toLowerCase()),
    windowMs:     num(process.env.RATE_WINDOW_MS, 15 * 60 * 1000),
    authMax:      num(process.env.RATE_AUTH_MAX, 10),
    otpMax:       num(process.env.RATE_OTP_MAX, 5),
    //  کدِ وصلِ گوگل (`/auth/google/link-code`) به‌ازای «ایمیلِ توکن + IP».
    //  کلیدِ `otpMax` از بدنه می‌آید و این مسیر ایمیلی در بدنه ندارد، پس
    //  تا امروز فقط به‌ازای IP شمرده می‌شد.
    linkCodeMax:  num(process.env.RATE_LINK_CODE_MAX, 3),
    //  ⛔ F0-16 — `register/start` و `password/forgot` به‌ازای هر **IP**. سقفِ
    //  `otpMax` به‌ازای هر ایمیل است، پس امتحانِ هزار ایمیلِ گوناگون از یک
    //  جا هیچ سقفی نداشت. سی در ربع ساعت برای یک کافی‌نت هم بس است.
    probeIpMax:   num(process.env.RATE_PROBE_IP_MAX, 30),
    //  ⛔ S18 (ممیزیِ ۳۵): `otp/request` ِ ایمیلی فقط سطلِ «هر مقصد» داشت ⇒ از یک IP به هر شمار ایمیلِ گوناگون کد
    //  می‌رفت (فقط زیرِ سقفِ عمومیِ ۶۰۰). («فقط ایمیل»: کدِ پیامکی دیگر نیست.)
    otpIpMax:     num(process.env.RATE_OTP_IP_MAX, 30),
    /*
     *  زدنِ کد (تأییدِ ثبت‌نام، رمزِ تازه، ورود با کد) — **جدا از فرستادن**.
     *
     *  ⛔ تا ۲.۱۰.۵ همان سطلِ `otpMax` (پنج در ربع ساعت) را می‌خورد، پس
     *  کاربری که ثبت‌نام کرده بود و بعد رمزش را بازیابی می‌کرد، سرِ زدنِ کد
     *  «تلاشِ زیاد» می‌گرفت (سنجهٔ `linkstates`ِ برنامهٔ پمپ روی سرورِ
     *  واقعی). `otpMax` برای **ایمیلِ فرستاده** است، نه برای کدِ زده.
     *  حدس زدنِ کد همچنان بسته است: هر کد سقفِ تلاشِ خودش را دارد
     *  (`OTP_MAX_ATTEMPTS`) و قفلِ حساب (`lockoutTries`) سرِ جایش است.
     */
    verifyMax:    num(process.env.RATE_VERIFY_MAX, 20),
    joinMax:      num(process.env.RATE_JOIN_MAX, 10),
    //  ورودِ شاگرد به‌ازای **هر کد** (کلید HMAC ِ کد، نه خودش) — کنارِ `joinMax` ِ هر IP: یک کدِ لورفته از چند
    //  اینترنت هم بیش از این در پنجره امتحان نمی‌شود. کدِ ثابتِ یک دکان مالِ همهٔ شاگردهاست، پس بازتر از IP.
    joinCodeMax:  num(process.env.RATE_JOIN_CODE_MAX, 30),
    //  ⛔ ممیزیِ ۳۵ (X4): کدِ وی‌آی‌پی (`/vip/redeem`) — تلاشِ **ناموفق** به‌ازای هر حساب و (کارمندها با هم) هر دکان، کنارِ
    //  `joinMax` ِ هر IP: حدسِ پخش از IP های گوناگون هم ده در ساعت به‌ازای هر حساب. موفق پس داده می‌شود؛ صاحب فقط سطلِ خودش را دارد.
    vipFailMax:      num(process.env.RATE_VIP_FAIL_MAX, 10),
    vipFailWindowMs: num(process.env.RATE_VIP_FAIL_WINDOW_MS, 60 * 60 * 1000),
    //  تازه‌سازیِ نشست و خروج. بازتر از ورود چون کارِ روزمره‌ی هر گوشی
    //  است (ساعتی یک بار) و یک دکانِ چندگوشی‌ای پشتِ یک اینترنت
    //  نباید همدیگر را ببندند.
    sessionMax:   num(process.env.RATE_SESSION_MAX, 120),
    //  رازِ دستگاه از نشستِ باز (`POST /auth/staff/device-key`) به‌ازای **هر حساب**، پس از احراز — کنارِ `sessionMax` ِ
    //  هر IP. برنامه حداکثر هر شش ساعت یک بار می‌پرسد (`StaffDeviceKey.EVERY_MS`)؛ ده در پنجره برای چند گوشیِ همان
    //  حساب بس است و حلقهٔ یک توکنِ دزدیده از چند IP را می‌بندد.
    deviceKeyMax: num(process.env.RATE_DEVICE_KEY_MAX, 10),
    //  سنجیدنِ رمز با یک توکنِ باز (`/auth/password`، `/auth/reauth`) — به‌ازای
    //  **هر نشست**، نه هر IP (بازبینیِ امنیتی ۱۴۰۵/۰۷/۲۷). ده در پنجره برای
    //  آدمِ واقعی بس است؛ حدس زدن را از یک توکنِ دزدیده کند می‌کند.
    passwordSessionMax: num(process.env.RATE_PASSWORD_SESSION_MAX, 10),
    //  پیامِ همگانی — عمداً تنگ: یک اشتباه نباید هزار پیام بفرستد.
    //  از محیط خوانده می‌شود تا آزمون‌ها بتوانند چند بار بزنند و
    //  خودِ سقف هم جدا سنجیده شود.
    broadcastMax: num(process.env.RATE_BROADCAST_MAX, 5),
    generalMax:   num(process.env.RATE_GENERAL_MAX, 600),
    //  سطلِ جدای ترافیکِ اثبات‌شدهٔ مدیر و پلِ پنل (`middleware/admin-bucket.js`): کلیدِ سرویسِ فعال یا نشستِ زندهٔ
    //  مدیر روی درهای مدیر، به‌ازای همان کلید/مدیر. ⛔ تا ۲.۱۴.۵ پل (127.0.0.1، بی XFF) همان `generalMax` ِ یک IP را
    //  می‌خورد و کنسولِ صاحب را می‌بست. `adminProbeMax`: پرسشِ پایگاه برای اعتبارنامهٔ ناشناخته به‌ازای IP (فقط شکست‌ها).
    adminBucket:    bool(process.env.RATE_ADMIN_BUCKET, true),
    adminProvenMax: num(process.env.RATE_ADMIN_PROVEN_MAX, 6000),
    adminProbeMax:  num(process.env.RATE_ADMIN_PROBE_MAX, 60),
    /*
     *  همگام‌سازی (‎/api/sync/v1/*‎) — **سطلِ خودش، به‌ازای هر حساب**.
     *
     *  ⛔ تا ۲.۱۱.۸ همان سطلِ `generalMax`ِ هر آی‌پی را می‌خورد (۶۰۰ در ربع
     *  ساعت، یعنی چهل در دقیقه). سنجهٔ `tensync`ِ برنامهٔ پمپ (۱۴۰۵/۰۷/۱۴)
     *  نشان داد «بارِ اولِ» یک دفترِ ده‌ساله ~۱٬۶۵۰ دسته است: پمپ چهل
     *  دقیقه پشتِ «تلاشِ زیاد» می‌ماند، و چون سطل مالِ **آی‌پی** بود،
     *  مجوز و اپِ کارمندان و هر دستگاهِ دیگرِ همان اینترنت هم با آن بسته
     *  می‌شدند. حالا همگام‌سازی سطلِ خودش را دارد و بقیه دست نمی‌خورند.
     */
    syncMax:      num(process.env.RATE_SYNC_MAX, 3000),
    //  پشتوانه برای درخواستِ **بی توکن** به همان مسیر — به‌ازای آی‌پی
    syncIpMax:    num(process.env.RATE_SYNC_IP_MAX, 6000),
    adminMax:     num(process.env.RATE_ADMIN_MAX, 60),
    //  تلاشِ ناموفق از **یک IP** روی یک حساب — کسی که رمز را حدس
    //  می‌زند بسته می‌شود، و فقط خودش
    lockoutTries: num(process.env.LOGIN_LOCKOUT_TRIES, 8),
    /*
     *  تلاشِ ناموفق روی یک حساب از **همه‌ی** IPها.
     *
     *  پشتوانه‌ی حمله‌ی پخش‌شده. عمداً خیلی بالاتر از بالایی است، چون
     *  همین شمارنده است که می‌تواند علیهِ صاحبِ حساب به کار رود: تا
     *  دیروز تنها شمارنده بود و هشت رمزِ غلط از یک غریبه، حسابِ یک
     *  نفرِ دیگر را یک ربع می‌بست.
     *
     *  رسیدن به چهل از یک IP ممکن نیست — `authMax` (ده در ربع ساعت)
     *  زودتر جلویش را می‌گیرد. پس چهل یعنی چند IP هماهنگ.
     */
    lockoutGlobalTries: num(process.env.LOGIN_LOCKOUT_GLOBAL_TRIES, 40),
    lockoutMs:    num(process.env.LOGIN_LOCKOUT_MIN, 15) * 60 * 1000,
    /*
     *  ثبتِ سفارش از ویترین (‎POST /api/store/:slug/checkout‎) — به‌ازای IP.
     *  خواندنِ ویترین همان `generalMax` را با سطلِ خودش دارد (مثلِ کیو‌آرِ
     *  پمپ). ⚠️ پشتِ تونل و بی `TRUST_PROXY` همهٔ مشتری‌ها یک IP‌اند.
     */
    storeCheckoutMax: num(process.env.RATE_STORE_CHECKOUT_MAX, 20),
    //  هم‌گامیِ حسابِ ویترین (سبدِ سرور و ♥: `PUT/merge` ِ سبد، `PUT/DELETE` ِ دلخواه) — سطلِ خودش به‌ازای IP، تا
    //  ویرایشِ سبد هرگز سهمِ ثبتِ سفارش (`storeCheckoutMax`) را نخورد (`storefront-sync-limit.test.js`)
    storeSyncMax: num(process.env.RATE_STORE_SYNC_MAX, 240),
    //  گزارشِ مشکل و نظرِ سفارش (NTF-07/09): نوشتن به‌ازای هر سفارش (توکن) در **یک ساعت**
    storeFeedbackMax: num(process.env.RATE_STORE_FEEDBACK_MAX, 20),
    /*
     *  «این پین در محدوده است؟» (‎GET /api/store/:slug/delivery‎) — به‌ازای
     *  (IP، ویترین) در **۲۴ ساعت**. پاسخ خودش با خانهٔ ۳۰۰ متریِ شبکه است؛
     *  این سقف جمع کردنِ همهٔ خانه‌های لبه برای برازشِ مرکز را هم کند می‌کند.
     */
    storeLocateDailyMax: num(process.env.RATE_STORE_LOCATE_DAILY_MAX, 60),
    //  بازارچه (`/api/market/*`): خواندن سطلِ خودش را با `generalMax` دارد؛
    //  جست‌وجوی کالا در همهٔ دکان‌ها گران‌تر است ⇒ سطلِ تنگ‌ترِ خودش، به‌ازای IP.
    //  بازبینیِ امنیتی سقفِ ضربه‌ای در دقیقه گذاشت. ⚠️ اپراتورهای موبایل (CGNAT) صدها
    //  مشتری را پشتِ یک IP می‌برند؛ ۱۰ در دقیقه و ۶۰ در ربع ساعت یعنی مشتریِ عادی ۴۲۹ می‌گرفت.
    //  حالا ۳۰ در دقیقه و ۳۰۰ در ربع ساعت (میانگینِ ۲۰ در دقیقه). سپرِ دیتابیس فقط این سقف
    //  نیست: برشِ یک‌پروازِ دکان‌ها (eligibleCacheMs)، نمایهٔ باریکِ market_search، دست‌کم دو
    //  حرف و سقفِ نتیجه سرِ جایشان‌اند.
    marketSearchMax: num(process.env.RATE_MARKET_SEARCH_MAX, 300),
    marketSearchBurstMax: num(process.env.RATE_MARKET_SEARCH_BURST_MAX, 30),
    //  خانهٔ بازارچه (`/api/market/products`): همان ۳۰ در دقیقه، سطلِ جدا
    marketFeedBurstMax: num(process.env.RATE_MARKET_FEED_BURST_MAX, 30),
    //  S8: با پرچمِ `market.load` (lib/market-load.js) `/api/store/*` و `/api/market/*` به‌جای سطلِ
    //  `general` ِ هر IP (که `/api/shop/*` هم می‌خورد) این سطلِ جدا را می‌خورند.
    publicMax: num(process.env.RATE_PUBLIC_MAX, 600),
    //  فاکتورِ عمومی (QRِ هر فاکتور، `/api/receipt`) به‌ازای IP: ربع‌ساعته و ضربه‌ای در دقیقه.
    //  سقفِ ربع‌ساعته گشاد است: مشتری‌های پشتِ NAT ِ اپراتور یک IP دارند؛ ضربه‌ای تنگ می‌ماند
    receiptReadMax: num(process.env.RATE_RECEIPT_READ_MAX, 300),
    receiptReadBurstMax: num(process.env.RATE_RECEIPT_READ_BURST_MAX, 10),
    //  بارگذاریِ لوگوی فاکتور به‌ازای دکان در شبانه‌روز (لوگوی پیشین پاک می‌شود؛ این سقف بارِ دیسک را می‌بندد)
    receiptLogoDailyMax: num(process.env.RATE_RECEIPT_LOGO_DAILY_MAX, 20),
    //  M3: بارگذاریِ لوگو/تصویرِ سرِ ویترین به‌ازای دکان در شبانه‌روز (دو نسخهٔ آخر می‌مانند؛ سقف بارِ دیسک را می‌بندد)
    storefrontMediaDailyMax: num(process.env.RATE_STOREFRONT_MEDIA_DAILY_MAX, 30),
  },

  /**
   * ویترینِ اینترنتی (فاز ۴، D-06: `{slug}.vill3n.top`).
   * درخواستی که میزبانش `<slug>.<domain>` است و `slug`ش رزرو نیست، در
   * ریشه صفحهٔ ویترین را می‌گیرد. خالی ⇒ فقط نشانیِ `/store/<slug>`.
   */
  storefront: {
    //  پوستهٔ ویترین/بازار با نشانیِ نسخه‌دارِ پرونده‌ها (`?v=<هش>`، یک سال و immutable؛ `lib/asset-versions.js`).
    //  پیش‌فرض خاموش ⇒ پوسته بایت‌به‌بایت همان پرونده. با CDN جلوی ویترین روشن کنید.
    assetVersions: bool(process.env.ASSET_VERSIONS, false),
    //  WEB-16 / ۴-۲: WebP ِ عکس‌های ویترین با `sharp` ِ اختیاری (`lib/store-webp.js`)؛ خاموش یا بی sharp ⇒ همان JPEG
    webp: bool(process.env.STORE_WEBP, false),
    //  WEB-16 / ۴-۲: AVIF هم (سنگین‌تر از WebP) — جدا و پیش‌فرض خاموش؛ مرورگرِ بی AVIF همان WebP/JPEG
    avif: bool(process.env.STORE_AVIF, false),
    //  WEB-16: پهناهای پاسخ‌گو (`?w=` و srcset ِ ویترین) — جدا و پیش‌فرض خاموش
    sizes: bool(process.env.STORE_SIZES, false),
    //  CHK-08 / ۴-۳: الگوی تکه‌های نقشهٔ پینِ ثبت (`lib/store-map.js`)، مثلاً https://tile.openstreetmap.org/{z}/{x}/{y}.png؛ خالی ⇒ بی نقشه
    mapTiles: String(process.env.STORE_MAP_TILES || '').trim(),
    domain: String(process.env.STOREFRONT_DOMAIN ?? 'vill3n.top').trim().toLowerCase().replace(/^\.+|\.+$/g, ''),
    //  نشانیِ دیگرِ ویترینِ دکان (`lib/storefront-hosts.js`، پرچمِ `shop.storefront.host_alias`): دامنه‌هایی که گرداننده
    //  به همین سرور رسانده، با کاما (مثلاً `shop.example.af,example.com`). خالی (پیش‌فرض) ⇒ هیچ نشانیِ دیگری، بیت‌به‌بیت همان امروز
    aliasDomains: String(process.env.STOREFRONT_ALIAS_DOMAINS || ''),
    /*
     *  ۳۱.۲ بندِ ۴ — «اتصالِ تأییدشده» از آخرین تماسِ دستگاه‌های دکان:
     *  کهنه‌تر از `staleMs` ⇒ «اتصال تأیید نشده»؛ کهنه‌تر از `offlineMs` ⇒
     *  «موقتاً آفلاین». (N ِ D-18 تا تصمیمِ صاحب محصول: همین ۶۰ دقیقه.)
     */
    staleMs:   num(process.env.STORE_PRESENCE_STALE_MIN, 10) * 60 * 1000,
    offlineMs: num(process.env.STORE_PRESENCE_OFFLINE_MIN, 60) * 60 * 1000,
    //  ۲۳.۴ — شمارهٔ تأییدشدهٔ مشتری چند روز بی کدِ تازه می‌ماند
    ticketTtlMs: num(process.env.STORE_CUSTOMER_TICKET_DAYS, 14) * 24 * 60 * 60 * 1000,
    //  ساختن/ورود به حسابِ مشتری فقط با بلیتی که همین چند دقیقه پیش صادر شده
    accountTicketMaxMs: num(process.env.STORE_ACCOUNT_TICKET_MAX_MIN, 10) * 60 * 1000,
    //  CHK-02 — نشستِ حسابِ مشتری (لغوشدنی) چند روز می‌ماند
    customerSessionDays: num(process.env.STORE_CUSTOMER_SESSION_DAYS, 180),
    //  TEN-03 — لینکِ پیگیریِ سفارش (پرچمِ `shop.storefront.link_expiry`) چند روز پس از صدور کار می‌کند
    trackLinkTtlMs: num(process.env.STORE_TRACK_LINK_DAYS, 30) * 24 * 60 * 60 * 1000,
    //  TEN-03 / O-08 — QR ِ فاکتورِ کاغذی و پیگیریِ شکایت (همان پرچم) چند روز کار می‌کنند (`lib/paper-links.js`)
    paperLinkTtlMs: num(process.env.STORE_PAPER_LINK_DAYS, 365) * 24 * 60 * 60 * 1000,
    //  WEB-04 — زمانِ تقریبیِ عمومیِ ویترین (`GET /api/store/:slug/eta`) این‌قدر در حافظهٔ همین نمونه می‌ماند؛ ۰ ⇒ بی حافظه
    etaCacheMs: num(process.env.STORE_ETA_CACHE_MS, 30 * 1000),
    //  WEB-17 — نشانیِ هر برگِ نقشهٔ سایتِ دکان (`lib/store-seo.js`)؛ بیشتر ⇒ فهرستِ برگ‌ها (سقفِ پروتکل ۵۰٬۰۰۰)
    sitemapPageSize: num(process.env.STORE_SITEMAP_PAGE, 5000),
  },

  /**
   * بازارچه (`lib/market.js`، پرچمِ `market.directory`). نتیجهٔ دروازهٔ هر دکان
   * (پرچم‌ها و اشتراک) این‌قدر در حافظه می‌ماند؛ «روشن»، «فعال» و «در فهرست»
   * همیشه زنده خوانده می‌شوند. ۰ ⇒ بی حافظه.
   */
  market: {
    gateCacheMs: num(process.env.MARKET_GATE_CACHE_MS, 30 * 1000),
    //  «برشِ» دکان‌های در فهرست (شمارِ کالا، دیدهٔ دستگاه، نمایهٔ جست‌وجو) — یک‌پرواز.
    //  «روشن»، «فعال» و «در فهرست» باز هم در هر درخواست زنده سنجیده می‌شوند.
    eligibleCacheMs: num(process.env.MARKET_ELIGIBLE_CACHE_MS, 30 * 1000),
    //  خانهٔ بازارچه: «قفسهٔ» کالاهای هر دکان و «پرفروش/ارزان‌تر» ِ سراسری
    feedCacheMs: num(process.env.MARKET_FEED_CACHE_MS, 60 * 1000),
    //  S6: جریانِ تغییر (`market_changes`، پرچمِ `market.changes`) — هر چند وقت یک بار `seq` ِ تازه
    //  خوانده شود (۰ ⇒ هر درخواست) و ردیف‌ها چند روز بمانند
    changesPollMs: num(process.env.MARKET_CHANGES_POLL_MS, 2 * 1000),
    changesKeepMs: num(process.env.MARKET_CHANGES_KEEP_DAYS, 14) * 24 * 60 * 60 * 1000,
    //  S8 (پرچمِ `market.load`): سقفِ هم‌زمانیِ `/api/store/*` و `/api/market/*` — زیرِ `PG_POOL_MAX`
    //  تا همگام‌سازی و فروش همیشه اتصال داشته باشند؛ بیشتر ⇒ صفِ کوتاه، بعد ۵۰۳ `market_busy`.
    publicConcurrency: num(process.env.MARKET_PUBLIC_CONCURRENCY, 6),
    publicQueue:       num(process.env.MARKET_PUBLIC_QUEUE, 32),
    publicWaitMs:      num(process.env.MARKET_PUBLIC_WAIT_MS, 2000),
    //  S7: کمترین فاصلهٔ دو نوشتنِ `storefronts.last_seen_at` برای یک دکان
    seenWriteMs:       num(process.env.MARKET_SEEN_WRITE_MS, 30 * 1000),
  },

  // CORS_ORIGIN چند دامنه را با کاما می‌پذیرد. برنامه‌ی اندروید به CORS
  // نیازی ندارد؛ این فقط برای نسخه‌ی وب است.
  /**
   * باتِ تلگرامِ پمپ (`lib/telegram.js`).
   *
   * ⚠️ رمزِ بات معمولاً از پنلِ مدیر می‌آید (رمزشده در `app_config`)؛
   * `TELEGRAM_BOT_TOKEN` در محیط، اگر باشد، جلوتر است — برای استقرارِ داکر.
   * ⛔ رمزِ بات هیچ‌وقت داخلِ برنامهٔ کامپیوتر یا گوشی نیست: هر کسی آن را
   * از فایلِ برنامه بیرون می‌کشید و از طرفِ پمپ پیام می‌داد.
   */
  telegram: {
    token:   process.env.TELEGRAM_BOT_TOKEN || '',
    apiBase: (process.env.TELEGRAM_API_BASE || 'https://api.telegram.org').replace(/\/$/, ''),
    //  دامنهٔ خودِ پمپ — لینکِ فایلِ نصبِ اندروید و صفحهٔ آیفون از همین
    //  ساخته می‌شود، همان که `KarLink.ApkUrl`/`IphoneUrl`ِ برنامهٔ پمپ دارد.
    pumpSite: (process.env.PUMP_SITE_URL || 'https://yaqobipump.top').replace(/\/$/, ''),
    //  در آزمون خاموش است: حلقهٔ گرفتنِ پیام نباید به اینترنت برود.
    autoStart: bool(process.env.TELEGRAM_AUTOSTART, (process.env.NODE_ENV || '') !== 'test'),
  },

  /**
   * CRM-15 — «سابقهٔ دسترسی» (`lib/customer-access.js`): چند روز می‌ماند. ۰ (پیش‌فرض) = همان قاعدهٔ
   * `audit_logs` و `CHAT_SHOP_RETENTION_DAYS`: تا عددِ نگه‌داری تصویب نشده، سرور خودش پاک نمی‌کند.
   */
  customerAccess: {
    retentionDays: num(process.env.CUSTOMER_ACCESS_RETENTION_DAYS, 0),
  },

  /**
   * چتِ مشتری ↔ دکان (v3 §۳۳) — پشتِ پرچمِ `shop.chat`، پیش‌فرض خاموش.
   *
   * سقفِ رسانه: برنامه پیش از فرستادن عکس را کوچک و فشرده می‌کند (سرور
   * کتابخانهٔ تصویر ندارد ⇒ فقط بایت‌ها را می‌شناسد، EXIF ِ مکان را می‌برد
   * و سقف را می‌سنجد). پیش‌نمایش (`thumb`) را هم خودِ برنامه می‌سازد.
   * ⚠️ پنجرهٔ ویرایش/حذف برای همه و مدتِ نگهداری تصمیمِ بازِ صاحب محصول‌اند
   * (سند عدد نداده): این‌ها مقدارِ موقت‌اند و `retentionDays = 0` یعنی
   * «سرور خودش چیزی پاک نمی‌کند» تا تصمیم گرفته شود.
   */
  shopChat: {
    imageMax:       num(process.env.CHAT_IMAGE_MAX_KB, 1536) * 1024,
    thumbMax:       num(process.env.CHAT_THUMB_MAX_KB, 64) * 1024,
    audioMax:       num(process.env.CHAT_AUDIO_MAX_KB, 3072) * 1024,
    fileMax:        num(process.env.CHAT_FILE_MAX_KB, 5120) * 1024,
    editWindowMs:   num(process.env.CHAT_EDIT_WINDOW_MIN, 15) * 60 * 1000,
    deleteWindowMs: num(process.env.CHAT_DELETE_WINDOW_MIN, 1440) * 60 * 1000,
    retentionDays:  num(process.env.CHAT_SHOP_RETENTION_DAYS, 0),
    //  چرخهٔ عمرِ رشته (`lib/shop-chat-life.js`): «مشکل دارم» تا چند روز پس از پایانِ سفارش؛ رشتهٔ عمومی پس از چند روز بی‌کاری بسته
    issueWindowMs:  num(process.env.CHAT_ISSUE_WINDOW_DAYS, 7) * 24 * 3600 * 1000,
    idleCloseMs:    num(process.env.CHAT_IDLE_CLOSE_DAYS, 7) * 24 * 3600 * 1000,
    //  به‌ازای هر فرستنده (مشتری: دکان+شماره، کارمند: کاربر) در پنجرهٔ `rateLimit.windowMs`
    sendMax:        num(process.env.RATE_CHAT_SEND_MAX, 300),
    uploadMax:      num(process.env.RATE_CHAT_UPLOAD_MAX, 60),
  },

  //  CHK-08: عکسِ دروازه و یادداشتِ صوتیِ نشانیِ سفارش (`lib/order-address-media.js`، پرچمِ خاموشِ
  //  `shop.storefront.address_media`). ویترین پیش از فرستادن عکس را کوچک می‌کند و صدا را تا یک دقیقه می‌گیرد.
  addressMedia: {
    photoMax:  num(process.env.ADDRESS_PHOTO_MAX_KB, 1024) * 1024,
    voiceMax:  num(process.env.ADDRESS_VOICE_MAX_KB, 768) * 1024,
    //  بارگذاریِ هر سفارش (توکن) و هر IP در پنجرهٔ `rateLimit.windowMs`
    uploadMax:   num(process.env.RATE_ADDRESS_MEDIA_MAX, 20),
    uploadIpMax: num(process.env.RATE_ADDRESS_MEDIA_IP_MAX, 60),
  },

  //  اعتماد، شکایت و تخلفِ بازارچه (v3 §۳۸.۶) — پشتِ پرچمِ `market.trust`، پیش‌فرض خاموش.
  trust: {
    //  سقفِ ماندگار (در دیتابیس، پس از راه‌اندازیِ دوباره هم سر جاست) در ۲۴ ساعت
    dailyPerPhone:  num(process.env.TRUST_DAILY_PER_PHONE, 5),
    dailyPerIp:     num(process.env.TRUST_DAILY_PER_IP, 20),
    //  سقفِ حافظه‌ای در پنجرهٔ `rateLimit.windowMs`
    fileMax:        num(process.env.RATE_TRUST_FILE_MAX, 10),
    fileIpMax:      num(process.env.RATE_TRUST_FILE_IP_MAX, 30),
    uploadMax:      num(process.env.RATE_TRUST_UPLOAD_MAX, 30),
    imageMax:       num(process.env.TRUST_IMAGE_MAX_KB, 1536) * 1024,
    evidenceMax:    num(process.env.TRUST_EVIDENCE_MAX, 5),
    appealDays:     num(process.env.TRUST_APPEAL_DAYS, 14),
  },

  corsOrigins: list(process.env.CORS_ORIGIN || process.env.CORS_ORIGINS),

  allowRegistration: bool(process.env.ALLOW_REGISTRATION, true),
  //  ⛔ F0-16 — راهِ برگشتِ سازگاری: `1` همان ۴۰۹ِ `already_registered` را در
  //  پلهٔ اولِ ثبت‌نام برمی‌گرداند (رفتارِ پیش از 2.14.2). پیش‌فرض خاموش.
  signupLegacyConflict: bool(process.env.SIGNUP_LEGACY_CONFLICT, false),
  trustProxy:        bool(process.env.TRUST_PROXY, false),
  /*
   *  دو قفلِ نشستِ مدیر — هر دو پیش‌فرض خاموش؛ روشن کردن فقط با صاحبِ سامانه (F0-15، `lib/admin-guard.js`).
   *  `ADMIN_2FA_REQUIRED=1`: مدیرِ بی TOTP فقط به درهای روشن کردنِ همان می‌رسد (SEC-AUTH-12).
   *  `ADMIN_REAUTH=1`: نوشتنِ مدیرِ ارشد فقط چند دقیقه پس از ورود یا `/api/admin/reauth` (SEC-AUTH-13).
   */
  admin: {
    twoFactorRequired: bool(process.env.ADMIN_2FA_REQUIRED, false),
    reauthRequired:    bool(process.env.ADMIN_REAUTH, false),
  },
  /*
   *  SEC-AUTH-05: `X-Forwarded-For` فقط وقتی خوانده می‌شود که **همسایهٔ مستقیمِ** سوکت
   *  پروکسیِ مطمئن باشد. خالی ⇒ loopback و نشانی‌های خصوصی (پنلِ خانگی روی 127.0.0.1،
   *  Caddy در شبکهٔ docker). فهرست ⇒ فقط همان‌ها (IP یا CIDRِ IPv4، با ویرگول).
   */
  trustProxyFrom:    list(process.env.TRUST_PROXY_FROM),
  /*
   *  SEC-AUTH-06: کدِ یک‌بارمصرف در **پاسخ** (`devCode`) و در لاگ فقط وقتی `NODE_ENV`
   *  صریحاً `development` یا `test` است. تا ۲.۱۴.۴ «هر چه production نیست» بود، پس سروری
   *  که بی `NODE_ENV` بالا می‌آمد کدِ ورودِ هر شماره را به هر درخواست‌کننده‌ای پس می‌داد.
   */
  devCodes:          ['development', 'test'].includes(String(process.env.NODE_ENV || '').trim()),
  defaults: {
    timezone:  process.env.DEFAULT_TIMEZONE || 'Asia/Kabul',
    //  ⛔ F0-13: `TRIAL_DAYS` برداشته شد — هیچ جا خوانده نمی‌شد و فقط عددِ دومی
    //  (۷ این‌جا، ۱۴ در docker-compose) نشان می‌داد. مدتِ آزمایشی در
    //  `app_config.trial_days` است (پنلِ مدیر)؛ پیش‌فرضش `plans.TRIAL_DEFAULT`.
  },
  /*
   *  Sync v3 (بخشِ ۳.۸) — ⛔ پیش‌فرض خاموش. خاموش یعنی `/api/sync/v3/*` همان
   *  ۴۰۴ِ سرورِ قدیمی را می‌دهد و برنامه روی v1 می‌ماند؛ v1 و پمپ هیچ‌وقت
   *  دست نمی‌خورند. روشن کردن فقط «در دسترس» می‌کند؛ برنامه خودش انتخاب می‌کند.
   */
  syncV3: {
    enabled: bool(process.env.SYNC_V3_ENABLED, false),
    /**
     * دروازهٔ تراکنش‌های قفل‌دار (`lib/sync-v3-gate.js`، PERF-02/04): صفِ هر دکان و سقفِ push ِ
     * هم‌زمان **پیش از** گرفتنِ اتصالِ استخر. فقط PostgreSQL. `slots` پیش‌فرض نیمِ `PG_POOL_MAX`
     * (دست‌کم ۱؛ ۰ = بی سقف)، تا نیمِ دیگرِ استخر همیشه برای ویترین و میز بماند. بیرون از سقفِ
     * انتظار (`waitMs`) یا شمارِ منتظرها (`queueMax`، ۰ = بی سقف) ⇒ ۵۰۳ ِ `db_busy` با `Retry-After`.
     * `waitMs` کمتر از مهلتِ کلاینت است: سرور پیش از رفتنِ کلاینت پس می‌زند، نه پس از آن (burst ِ `docs/PERF-LOAD-fa.md`:
     * با ۱۵ ثانیه، ۵۰۳ ها پس از مهلتِ ۱۰ثانیه‌ایِ بارساز می‌رسید). مهلتِ برنامه‌ها: وب ۱۵ ثانیه برای کلِ درخواست
     * (`license/account-code.js` `TIMEOUT_MS`)، اندروید اتصال ۱۵ و خواندن ۳۰ ثانیه (`ApiConfig.kt`). گرفتنِ اتصال پس از
     * دروازه جداست (تا `PG_CONNECT_TIMEOUT_MS`) مگر `poolDeadline`.
     */
    gate: {
      enabled: bool(process.env.SYNC_V3_GATE, true),
      slots: Math.max(0, Math.floor(num(process.env.SYNC_V3_PUSH_SLOTS,
        Math.max(1, Math.floor(num(process.env.PG_POOL_MAX, 10) / 2))))),
      waitMs: Math.max(0, num(process.env.SYNC_V3_GATE_WAIT_MS, 8000)),
      queueMax: Math.max(0, Math.floor(num(process.env.SYNC_V3_GATE_QUEUE_MAX, 200))),
      /**
       * ⛔ پیش‌فرض خاموش (`SYNC_V3_GATE_POOL_DEADLINE`). خاموش: push ِ پذیرفته برای اتصالِ تراکنش جدا تا `PG_CONNECT_TIMEOUT_MS`
       * در صفِ استخر می‌ماند (انتظارِ پیش از کار تا waitMs + ۱۰ ثانیه). روشن: همان سقفِ waitMs گرفتنِ اتصال را هم می‌پوشاند ⇒
       * ۵۰۳ ِ `db_busy` پیش از هر کار، سرِ همان سقف (docs/PERF-LOAD-fa.md ۱۴۰۵/۰۸/۱۹ (سوم)). ⚠️ سنجیده: با مهلتِ ۱۵ثانیه‌ایِ برنامه‌ها
       * سودی نداشت و به‌تنهایی زیرِ اشباع بدتر بود (منتظرِ رهاشده در صفِ pg-pool می‌ماند)؛ فقط برای کلاینتی با مهلتِ کوتاه‌تر.
       */
      poolDeadline: bool(process.env.SYNC_V3_GATE_POOL_DEADLINE, false),
    },
    /**
     * ⛔ پیش‌فرض خاموش. اعمالِ دسته‌ایِ push (`lib/sync-v3-batch.js`): تکراری‌ها، ردیف‌ها و شمارهٔ دفترِ همهٔ
     * دسته یک‌جا، و نوشتنِ op/ردیف/تعارض در یک دستور — همان پاسخ و همان دفتر که راهِ تک‌تک (`sync-v3-batch.test.js`).
     */
    batch: bool(process.env.SYNC_V3_BATCH, false),
  },

  /**
   * انبارِ عکس (`lib/image-store.js`، docs/SCALING-fa.md §۳). `IMAGE_STORE` جای نوشتنِ بایت‌های تازه است:
   * `db` (پیش‌فرض، بیت‌به‌بیت پیشین) | `disk` (`IMAGE_STORE_DIR`) | `s3` (هر انبارِ S3-سازگار). `IMAGE_STORE_READ`
   * (`disk`|`s3`) فقط برای `db`: ردیف‌هایی که بایتشان در انبار است هنوز خوانده شوند (پنجرهٔ برگشت).
   * ⛔ رازِ S3 این‌جا نیست: فقط از env ِ `IMAGE_STORE_S3_ACCESS_KEY_ID`/`…SECRET_ACCESS_KEY`/`…SESSION_TOKEN`
   * (یا `AWS_*` ِ همتا) و فقط درونِ `lib/image-store-adapters.js` خوانده می‌شود.
   */
  imageStore: {
    mode: String(process.env.IMAGE_STORE || 'db').trim().toLowerCase(),
    read: String(process.env.IMAGE_STORE_READ || '').trim().toLowerCase(),
    dir: String(process.env.IMAGE_STORE_DIR || '').trim(),
    s3: {
      endpoint: String(process.env.IMAGE_STORE_S3_ENDPOINT || '').trim().replace(/\/+$/, ''),
      bucket: String(process.env.IMAGE_STORE_S3_BUCKET || '').trim(),
      region: String(process.env.IMAGE_STORE_S3_REGION || 'us-east-1').trim(),
      prefix: String(process.env.IMAGE_STORE_S3_PREFIX || '').trim().replace(/^\/+/, ''),
      pathStyle: bool(process.env.IMAGE_STORE_S3_PATH_STYLE, true),
    },
    timeoutMs: Math.max(1000, Math.floor(num(process.env.IMAGE_STORE_TIMEOUT_MS, 10000))),
  },

  /**
   * قفلِ حسابِ گاوصندوق (`lib/account-lock.js`): صفِ فرآیند همیشه؛ پیش‌فرض `local` (سرورِ تک‌نمونه،
   * بی اتصالِ اضافه). فقط با `SAFE_LOCK_SCOPE=db` (چند نمونهٔ سرور روی یک پایگاه) قفلِ advisory هم،
   * روی استخرِ جدای `poolMax` اتصال (هر push ِ گاوصندوقِ هم‌زمان یکی). روی PGlite همیشه `local`.
   */
  accountLock: {
    //  خوشه (`CLUSTER_ENABLED`) ⇒ پیش‌فرض `db`؛ `SAFE_LOCK_SCOPE=local` همچنان برمی‌گرداند
    scope: ((v) => (v === 'db' || (v !== 'local' && bool(process.env.CLUSTER_ENABLED, false)) ? 'db' : 'local'))(
      String(process.env.SAFE_LOCK_SCOPE || '').trim().toLowerCase()),
    poolMax: Math.max(1, Math.floor(num(process.env.SAFE_LOCK_POOL_MAX, 10))),
  },
  /*
   *  «دورانِ» همگام‌سازی پس از بازیابی (§۹.۵، `lib/sync-epoch.js`) — فقط دکان.
   *  پیش‌فرض خاموش (قاعدهٔ همگام‌سازی: رفتارِ تازه فقط پشتِ پرچمِ خاموش). خاموش ⇒ نه دوران
   *  در بالا آمدن و بازیابی، نه نشانِ پشتیبان، `/api/shop/sync-epoch*` و `/api/sync/v3/deleted`
   *  ۴۰۴ و pull ِ v3 و pull/Snapshot ِ v1 بی دوران ⇒ برنامه دفترچه نمی‌نویسد، درِ دوران را هم نمی‌زند
   *  (فقط پس از pull ِ دوران‌دار می‌پرسد) و همان رفتارِ پیشین را دارد.
   *  ⚠️ پشتیبانی که با پرچمِ خاموش گرفته شده نشان ندارد؛ بازیابی از آن را فقط
   *  `scripts/restore.js` (با پرچمِ روشن) یا «cursor جلوتر از سرِ دفترِ سرور» می‌شناسد.
   */
  syncEpoch: {
    enabled: bool(process.env.SYNC_EPOCH_ENABLED, false),
  },
};

/** بررسی پیکربندی هنگام راه‌اندازی — بهتر است سرور بالا نیاید تا ناامن کار کند. */
function validate() {
  const problems = [];
  if (!config.db.url) problems.push('DATABASE_URL تنظیم نشده است');
  if (config.cluster.enabled && /^pglite:/i.test(String(config.db.url || ''))) {
    problems.push('CLUSTER_ENABLED فقط با PostgreSQL است (PGlite درونِ یک فرآیند است)');
  }
  if (config.db.replicaUrl && /^pglite:/i.test(String(config.db.url || ''))) {
    problems.push('DATABASE_REPLICA_URL فقط با PostgreSQL است (PGlite نسخهٔ خواندنی ندارد)');
  }
  problems.push(...require('./lib/image-store-adapters').problems(config.imageStore));
  if (config.tls.certFile && !config.tls.keyFile) problems.push('TLS_CERT_FILE بی TLS_KEY_FILE است');
  if (config.tls.keyFile && !config.tls.certFile) problems.push('TLS_KEY_FILE بی TLS_CERT_FILE است');
  if (config.env === 'production') {
    if (!config.secrets.api || config.secrets.api.length < 24) {
      problems.push('API_SECRET باید حداقل ۲۴ کاراکتر باشد');
    }
    if (!config.secrets.otp || config.secrets.otp.length < 24) {
      problems.push('OTP_SECRET باید حداقل ۲۴ کاراکتر باشد');
    }
  }
  //  حالتِ امنِ کلیدِ مجوز بی کلید = سرورِ بی امضا؛ بهتر که بالا نیاید تا بی‌صدا به app_config برگردد
  if (process.env.LICENSE_KEY_MODE && !/^(env|legacy)$/i.test(process.env.LICENSE_KEY_MODE)) {
    problems.push('LICENSE_KEY_MODE فقط env یا legacy');
  }
  if (config.license.mode === 'env' && !config.license.file && !(process.env.LICENSE_PRIVATE_KEY || '').trim()) {
    problems.push('LICENSE_KEY_MODE=env ولی LICENSE_PRIVATE_KEY_FILE یا LICENSE_PRIVATE_KEY تنظیم نشده است');
  }
  return problems;
}

module.exports = config;
module.exports.validate = validate;
