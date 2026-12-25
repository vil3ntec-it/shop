'use strict';
// Shop grants follow the signed subscription term regardless of legacy settings.
const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');

const DAY = 24 * 3600 * 1000;
const FLAG = 'shop.license_offline_30d';

test.before(async () => { await h.start(); });
test.after(async () => { await h.stop(); });

const payloadOf = (token) => JSON.parse(Buffer.from(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'), 'base64').toString('utf8'));

async function shop(name) {
  const u = await h.newUser(name);
  const r = await h.post('/api/shop', { name: `دکانِ ${name}` }, { token: u.accessToken });
  assert.equal(r.status, 201, JSON.stringify(r.body));
  return { u, shopId: r.body.shop.id };
}

async function paid(shopId, days, graceDays = 3) {
  const t = Date.now();
  await h.query(
    `INSERT INTO subscriptions (id, shop_id, plan, status, starts_at, ends_at, features, max_devices, grace_days, note, created_at, updated_at)
     VALUES ($1,$2,'pro','active',$3,$4,'[]'::jsonb,10,$5,'',$3,$3)`,
    [`sub_off30_${shopId}`, shopId, t - DAY, t + days * DAY, graceDays]
  );
}

const flag = (shopId, on) => h.query(
  `INSERT INTO live_config (scope, key, value, updated_at) VALUES ($1,$2,$3,1)
   ON CONFLICT (scope, key) DO UPDATE SET value = excluded.value`,
  [String(shopId), FLAG, on ? 'true' : 'false']
);

async function licenseOf(token, uid) {
  const r = await h.post('/api/license/sync', { device: { uid, name: 'کامپیوترِ صندوق' } }, { token });
  assert.equal(r.status, 200, JSON.stringify(r.body));
  assert.ok(r.body.license, `مجوز صادر نشد: ${JSON.stringify(r.body)}`);
  return payloadOf(r.body.license);
}

test('paid shop works through the entire term, with either legacy flag', async () => {
  const s = await shop('سالانه');
  await paid(s.shopId, 365);
  for (const on of [false, true]) {
    await flag(s.shopId, on);
    const p = await licenseOf(s.u.accessToken, 'YEAR');
    assert.ok(p.sub_ends > p.iat + 364 * DAY);
    assert.equal(p.exp, p.sub_ends);
  }
});

test('no offline extension into the billing grace period', async () => {
  const s = await shop('کوتاه');
  await paid(s.shopId, 20, 3);
  const p = await licenseOf(s.u.accessToken, 'SHORT');
  assert.equal(p.exp, p.sub_ends);
  await h.query('UPDATE subscriptions SET ends_at=$1 WHERE shop_id=$2', [Date.now()-1000, s.shopId]);
  const r = await h.post('/api/license/sync', { device: { uid: 'SHORT' } }, { token: s.u.accessToken });
  assert.equal(r.status, 200);
  assert.equal(r.body.license, null);
});

test('پرچمِ روشن، دورهٔ آزمایشی ⇒ سقف همان پایانِ آزمایشی', async () => {
  const s = await shop('آزمایشی');
  await flag(s.shopId, true);
  const p = await licenseOf(s.u.accessToken, 'OFF30-D');
  assert.ok(p.sub_ends > p.iat, 'آزمایشی پایان دارد');
  assert.equal(p.exp, p.sub_ends, 'هیچ روزِ مجانی پس از آزمایشی');
});

test('license.issue بی ttlMs (پمپ و بقیه) ⇒ همان ده روز', async () => {
  const license = require('../src/lib/license');
  const at = Date.now();
  const r = await license.issue({ deviceUid: 'PUMP-1', accountId: 'acc', subscriptionEndsAt: at + 300 * DAY, activeUntil: at + 300 * DAY, at });
  assert.equal(r.expiresAt - at, 10 * DAY);
  assert.equal(license.TOKEN_TTL_MS, 10 * DAY);
  assert.equal(license.SHOP_OFFLINE_TTL_MS, 35 * DAY);
});
