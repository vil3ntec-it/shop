'use strict';
/**
 * «کد آمد اما سرور آن را نمی‌بیند» و «کد ده جا نوشته شده» — ۱۴۰۵/۰۷/۱۳.
 *
 * ⛔ گزارشِ صاحب سامانه با عکس: دو ایمیلِ کد پشتِ سرِ هم و دیر رسیدند؛ کدِ
 * نخست که زده شد، سرور فقط تازه‌ترین را می‌سنجید و «کد درست نیست» می‌گفت.
 * و در اعلانِ گوشی کد در عنوان و پیش‌نمایش پیدا بود.
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');
const { query, one } = require('../src/db');
const otp = require('../src/lib/otp');
const config = require('../src/config');

test.before(async () => { await h.start(); });
test.after(async () => { await h.stop(); });

/** دو کد برای یک نشانی، با فاصله‌ای که سقفِ «دوباره بفرست» را رد کند. */
async function twoCodes(email, purpose) {
  await otp.request(email, { purpose, app: 'pump' });
  //  دو دقیقه به عقب — همان «یک بار دیگر بفرست»ِ کاربر
  await query('UPDATE otp_codes SET created_at = created_at - $3 WHERE destination=$1 AND purpose=$2',
    [email, purpose, config.otp.resendMs + 1000]);
  await otp.request(email, { purpose, app: 'pump' });
  const rows = await require('../src/db').many(
    'SELECT id FROM otp_codes WHERE destination=$1 AND purpose=$2 ORDER BY created_at ASC', [email, purpose]);
  assert.equal(rows.length, 2);
  return Promise.all(rows.map(async (r) => (await otp.reveal(r.id)).code));
}

test('⛔ کدِ نخست (که دیرتر رسید) هنوز پذیرفته می‌شود، و بعدش هیچ کدی از همان نشانی نه', async () => {
  const [first, second] = await twoCodes('late@example.com', 'login');
  assert.notEqual(first, second);
  assert.equal(await otp.verify('late@example.com', first, { purpose: 'login', app: 'pump' }), true);
  await assert.rejects(() => otp.verify('late@example.com', second, { purpose: 'login', app: 'pump' }),
    (e) => ['otp_not_found', 'otp_used'].includes(e.code), 'کدِ دوم هم باطل شد');
});

test('⛔ کدِ غلط همچنان رد می‌شود و سقفِ تلاش سرِ جایش است', async () => {
  await twoCodes('guess@example.com', 'login');
  await assert.rejects(() => otp.verify('guess@example.com', '000000', { purpose: 'login', app: 'pump' }), (e) => e.code === 'otp_wrong');
  const { attempts } = await one(
    "SELECT attempts FROM otp_codes WHERE destination='guess@example.com' ORDER BY created_at DESC LIMIT 1");
  assert.equal(attempts, 1, 'یک خانه از سقف');
});

test('⛔ کدِ منقضی پذیرفته نمی‌شود، حتی اگر درست باشد', async () => {
  const [a, b] = await twoCodes('old@example.com', 'login');
  await query("UPDATE otp_codes SET expires_at = 1 WHERE destination='old@example.com'");
  await assert.rejects(() => otp.verify('old@example.com', a, { purpose: 'login', app: 'pump' }), (e) => e.code === 'otp_expired');
  await assert.rejects(() => otp.verify('old@example.com', b, { purpose: 'login', app: 'pump' }), (e) => e.code === 'otp_expired');
});

test('a shared inbox can complete an independent reset challenge for each product', async () => {
  const email = 'two-products@example.com';
  const purpose = 'reset';
  const shop = await otp.request(email, { purpose, app: 'shop' });
  const pump = await otp.request(email, { purpose, app: 'pump' });

  assert.equal(await otp.verify(email, shop.devCode, { purpose, app: 'shop' }), true);
  const remaining = await one(
    "SELECT app FROM otp_codes WHERE destination=$1 AND purpose=$2 AND consumed_at IS NULL",
    [email, purpose]
  );
  assert.equal(remaining.app, 'pump');
  assert.equal(await otp.verify(email, pump.devCode, { purpose, app: 'pump' }), true);
});

test('کد ده دقیقه وقت دارد — همان که قالبِ ایمیل می‌گوید', () => {
  assert.equal(config.otp.ttlMs, 10 * 60 * 1000);
});

test('⛔ ایمیلِ کد: کد در عنوان نیست و در متن کارمود زود دیده می‌شود؛ فرستنده نامِ همان برنامه', async () => {
  const mailer = require('../src/lib/mailer');
  const orig = mailer.send;
  const mails = [];
  mailer.send = async (m) => { mails.push(m); return { delivered: true }; };
  try {
    await otp.senders.email('who@example.com', '735102', '', { app: 'pump', purpose: 'login' });
    await otp.senders.email('who@example.com', '735103', '', { app: 'shop', purpose: 'login' });
    await otp.senders.email('who@example.com', '735104', '', { app: 'pump', purpose: 'reset' });
  } finally {
    mailer.send = orig;
  }
  const [pump, shop, reset] = mails;
  assert.equal(pump.subject, 'کد ورود ویلن');
  assert.equal(shop.subject, 'کد ورود KARMOD3');
  assert.equal(reset.subject, 'کد بازیابیِ رمز');
  for (const m of mails) {
    assert.ok(!/\d{6}/.test(m.subject), `عنوان بی کد: ${m.subject}`);
    assert.equal(m.html, undefined);
    assert.equal(m.textOnly, true);
    if (m.fromName === 'KARMOD3') assert.match(m.text.split('\n\n')[1], /^\d{6}$/);
    else assert.doesNotMatch(m.text.slice(0, 150), /\d{6}/);
    assert.ok(!/\d{6}/.test(m.text.split('\n')[0]), 'خطِ نخستِ متن بی کد');
  }
  assert.equal(pump.fromName, 'ویلن');
  assert.equal(shop.fromName, 'KARMOD3');
  assert.ok(shop.text.includes('735103'));
  assert.doesNotMatch(shop.text, /cid:|<img|VILL3N Shop/i);
  assert.ok(pump.text.includes('735102'), 'کد داخلِ خودِ نامه هست');
});

test('⛔ نامِ فرستندهٔ هر نامه واقعاً در «From» می‌نشیند', async () => {
  const src = require('node:fs').readFileSync(require.resolve('../src/lib/mailer'), 'utf8');
  assert.match(src, /const eff = mail\.fromName \? \{ \.\.\.cfg, fromName: String\(mail\.fromName\) \} : cfg;/);
  assert.match(src, /return smtpSend\(eff, /);
});
test('shop sign-in and reset use lightweight mail with the original Kabul deadline', () => {
  const templates = require('../src/lib/mail-templates');
  const outbox = require('../src/lib/login-outbox');
  const expiresAt = Date.UTC(2026, 0, 3, 21, 12, 34);
  const code = '000042';
  for (const mail of [
    outbox.buildMail({ app: 'shop', code, email: 'a@example.org', expiresAt }),
    outbox.buildMail({ app: 'pump', code, email: 'a@example.org', expiresAt }),
    templates.shopAuthMail({ code, purpose: 'register', expiresAt }),
    templates.shopAuthMail({ code, purpose: 'reset', expiresAt }),
  ]) {
    assert.ok(['KARMOD3', 'ویلن'].includes(mail.fromName));
    assert.ok(mail.subject.includes(mail.fromName) && !mail.subject.includes(code));
    const raw = require('../src/lib/mailer').buildMessage(
      { from: 'sender@example.org', fromName: mail.fromName }, { ...mail, to: 'a@example.org' });
    const [headers, payload] = raw.split('\r\n\r\n');
    assert.match(headers, /Content-Type: text\/plain; charset=UTF-8/);
    assert.doesNotMatch(raw, /text\/html|multipart|Content-ID:/i);
    const text = Buffer.from(payload, 'base64').toString('utf8');
    assert.equal(text, mail.text);
    assert.equal(text.split(code).length, 2);
    assert.equal(mail.expiresAt, expiresAt);
    assert.match(text, /۱۴۰۴\/۱۰\/۱۴.*۰۱:۴۲:۳۴/);
  }
});
