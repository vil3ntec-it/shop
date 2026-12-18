'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');
const { hashPassword } = require('../src/lib/password');

test.before(() => h.start());
test.after(() => h.stop());

test('published goal replaces the footer only while enabled and counts unique paying owners', async () => {
  const user = await h.newUser('Goal', 'shop');
  const customer = { token: user.accessToken };
  const shop = await h.post('/api/shop', { name: 'Goal shop' }, customer);
  const shopId = shop.body.shop.id;
  const read = () => h.get('/api/events/subscriber-goal', customer);
  assert.deepEqual((await read()).body, { goal: null });
  const adminPath = '/api/admin/sales/subscriber-goal';
  const settings = { enabled: true, target: 1000, description: 'فروش آنلاین' };
  assert.notEqual((await h.put(adminPath, settings, customer)).status, 200);
  const password = 'GoalTest!12345';
  await h.query("INSERT INTO admins (id,username,name,password_hash,role,status,created_at) VALUES ('goal-admin','goal-admin','test',$1,'superadmin','active',1)", [await hashPassword(password)]);
  const session = await h.post('/api/admin/login', { username: 'goal-admin', password });
  const admin = { token: session.body.token };
  for (const [id, app, deleted] of [['one','shop',false], ['renew','shop',false], ['pump','pump',false], ['void','shop',true]]) {
    await h.query(`INSERT INTO sub_payments(id,app,tenant_kind,tenant_id,amount,paid_at,created_at,deleted,receipt_no)
      VALUES ($1,$2,$3,$4,100,1,1,$5,$1)`, [id, app, app === 'shop' ? 'shop' : 'station', shopId, deleted]);
  }
  const saved = await h.put(adminPath, settings, admin);
  assert.equal(saved.status, 200, JSON.stringify(saved.body));
  assert.equal(saved.body.goal.remaining, 999);
  assert.equal((await h.get(adminPath, admin)).body.goal.buyers, 1);
  assert.deepEqual((await read()).body.goal, { target: 1000, progress: 1, description: settings.description });
  const v2 = async () => (await h.get('/api/events/subscriber-goal?format=2', customer)).body.goal;
  const set = async (metric, extra = {}) => {
    const r = await h.put(adminPath, { ...settings, metric, ...extra }, admin);
    assert.equal(r.status, 200, JSON.stringify(r.body));
    return r.body.goal;
  };
  const second = { token: (await h.newUser('GoalTwo', 'shop')).accessToken };
  const other = (await h.post('/api/shop', { name: 'Second shop' }, second)).body.shop.id;
  const req = await h.post('/api/me/purchase-request', { plan: 'm6' }, second);
  assert.equal(req.status, 201);
  assert.equal((await v2()).progress, 1);
  const approve = '/api/admin/purchase-requests/' + req.body.request.id + '/approve';
  assert.equal((await h.post(approve, { days: 30 }, admin)).status, 200);
  assert.equal((await v2()).progress, 2);
  assert.equal((await h.post(approve, {}, admin)).status, 404);
  await h.query("INSERT INTO sub_payments(id,app,tenant_kind,tenant_id,amount,paid_at,created_at,receipt_no) VALUES ('also','shop','shop',$1,100,1,1,'also')", [other]);
  assert.equal((await v2()).progress, 2);
  assert.equal((await set('payments')).current, 3);
  assert.equal((await read()).body.goal, null);
  assert.equal((await v2()).metric, 'payments');
  await h.query("UPDATE sub_payments SET deleted=true WHERE id='also'");
  assert.equal((await v2()).progress, 2);
  assert.equal((await set('active')).current, 1);
  await h.query("UPDATE subscriptions SET status='suspended' WHERE shop_id=$1", [other]);
  assert.equal((await v2()).progress, 0);
  assert.equal((await set('shops')).current, 2);
  await h.query("INSERT INTO shop_census_marks(shop_id, kind, set_at) VALUES ($1,'test',1)", [other]);
  assert.equal((await v2()).progress, 1);
  assert.equal((await set('buyers')).current, 1);
  const manual = { current: 42, title: '  آموزش  ', unit: 'درس', target: 40 };
  assert.equal((await set('custom', manual)).remaining, 0);
  assert.deepEqual(await v2(), { metric: 'custom', progress: 40, target: 40, title: 'آموزش', unit: 'درس', description: settings.description });
  assert.equal((await h.get(adminPath, admin)).body.goal.current, 42);
  for (const bad of [{ metric: 'other' }, { metric: 'custom', ...manual, current: -1 }, { metric: 'custom', ...manual, unit: ' ' }, {}]) {
    assert.equal((await h.put(adminPath, { ...settings, ...bad }, admin)).status, 400);
  }
  assert.equal((await set('buyers', { current: 999 })).current, 1);
  assert.equal((await h.put(adminPath, { ...settings, target: -1 }, admin)).status, 400);
  assert.equal((await h.put(adminPath, { ...settings, enabled: false }, admin)).status, 200);
  assert.equal((await read()).body.goal, null);
});
