'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');
const { one, query, now } = require('../src/db');
const { LIMIT } = require('../src/lib/shop-trial-credit');
const DAY = 86400000;
test.before(() => h.start());
test.after(() => h.stop());

test('account trial starts at registration and counts a credit invoice once across devices', async () => {
  const u = await h.newUser('trial');
  const created = now() - 2 * DAY;
  await query('UPDATE users SET created_at=$1 WHERE email=$2', [created, u.email]);
  const token = u.accessToken;
  const shop = (await h.post('/api/shop', { name: 'Trial' }, { token })).body.shop;
  const ent = (await h.get('/api/shop', { token })).body.entitlement;
  assert.equal(ent.trial.endsAt, created + 7 * DAY);
  const trialShop = await one('SELECT created_at, trial_started_at FROM shops WHERE id=$1', [shop.id]);
  const { trialState } = require('../src/lib/entitlement');
  assert.equal((await trialState(trialShop, ent.trial.endsAt - 1)).active, true);
  assert.equal((await trialState(trialShop, ent.trial.endsAt)).active, false);
  const add = documents => h.post('/api/license/trial-credit', { documents }, { token });
  const credit = i => ({ table: 'transactions', id: 'tx-' + i, debtorId: 'debtor-one', type: 'give', amount: 12 });
  const sale = { table: 'sales', id: 'sale-one', debtorId: 'debtor-one', debtGiven: 12 };
  const tx = { ...credit(1), kind: 'sale_credit', refId: sale.id };
  assert.equal((await add([sale, tx])).status, 200);
  assert.equal((await add([tx, sale])).status, 200);
  assert.equal((await add([{ ...tx, amount: 15 }])).status, 403);
  assert.equal((await add([{ ...tx, debtorId: 'another' }])).status, 403);
  const results = await Promise.all(Array.from({length: LIMIT}, (_, i) => add([credit(i + 2)])));
  assert.equal(results.filter(r => r.status === 200).length, LIMIT - 1);
  assert.equal(results.filter(r => r.body.error?.code === 'trial_credit_limit').length, 1);
  assert.equal((await add([sale, tx])).status, 200);
  const row = await one('SELECT count(*)::int AS n FROM shop_trial_credit WHERE identity_key=(SELECT trial_identity_key FROM shops WHERE id=$1)', [shop.id]);
  assert.equal(row.n, LIMIT);
});

test('verified Gmail aliases share a trial and its quota namespace, other providers stay separate', async () => {
  const identity = await one(`SELECT shop_trial_key('shop.name+one@gmail.com') = shop_trial_key('shopname@googlemail.com') AS same,
    shop_trial_key('x.y@example.com') <> shop_trial_key('xy@example.com') AS separate`);
  assert.equal(identity.same, true);
  assert.equal(identity.separate, true);
});

test('switching accounts on the same registered installation does not start a second introductory trial', async () => {
  const first = await h.newUser('First');
  const second = await h.newUser('Second');
  const loginOnRegister = async u => {
    const login = await h.post('/api/auth/login', { identifier: u.email, password: u.password,
      app: 'shop', device: { deviceId: 'test-shared-register', platform: 'test' } });
    assert.equal(login.status, 200);
    const token = login.body.accessToken;
    assert.equal((await h.post('/api/shop', { name: 'Shop' }, { token })).status, 201);
    return (await h.get('/api/shop', { token })).body.entitlement;
  };
  assert.equal((await loginOnRegister(first)).source, 'trial');
  assert.equal((await loginOnRegister(second)).source, 'free');
});

test('an official app login carrying the installation in the header can start one trial', async () => {
  const headers = { 'X-Device': 'qa-header-install' };
  for (const expected of ['trial', 'free']) {
    const user = await h.newUser('Header');
    const login = await h.post('/api/auth/login', { identifier: user.email, password: user.password, app: 'shop' }, { headers });
    assert.equal(login.status, 200);
    const options = { token: login.body.accessToken };
    assert.equal((await h.post('/api/shop', { name: 'Header shop' }, options)).status, 201);
    const profile = await h.get('/api/me/subscription', options);
    assert.equal(profile.status, 200);
    assert.equal(profile.body.source, expected);
  }
});
