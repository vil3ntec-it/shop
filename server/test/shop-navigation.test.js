'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');
const { query, newId, now } = require('../src/db');

test.before(() => h.start());
test.after(() => h.stop());

test('superadmin controls availability globally and per shop without exposing another shop policy', async () => {
  const name = 'navigation-admin';
  const password = 'TestNavigation!123';
  const hash = await require('../src/lib/password').hashPassword(password);
  await query('INSERT INTO admins (id, username, name, password_hash, role, status, created_at) VALUES ($1,$2,$2,$3,\'superadmin\',\'active\',$4)', [newId('adm'), name, hash, now()]);
  const admin = (await h.post('/api/admin/login', { username: name, password })).body.token;
  const one = (await h.newUser('دکان نخست', 'shop')).accessToken;
  const two = (await h.newUser('دکان دوم', 'shop')).accessToken;
  const firstShop = (await h.post('/api/shop', { name: 'دکان نخست' }, { token: one })).body.shop.id;
  await h.post('/api/shop', { name: 'دکان دوم' }, { token: two });

  const read = (token, after = '') => h.get(`/api/shop/navigation${after ? `?after=${after}` : ''}`, { token });
  const set = (scope, value, token = admin) => h.put('/api/admin/flags', {
    scope, key: 'shop.navigation.debtors', value, reason: 'navigation rollout test',
  }, { token });
  const readPanel = () => h.get('/api/admin/flags/navigation', { token: admin });
  const panelState = async () => (await readPanel()).body.sections.find(({ key }) => key === 'shop.navigation.debtors').state;

  assert.equal((await read()).status, 401);
  assert.equal(await panelState(), 'available');
  assert.equal((await set('all', 'hidden', one)).status, 401);
  assert.equal((await set('all', 'bad')).status, 400);
  assert.equal((await set(firstShop, 'disabled')).status, 200);
  const a = (await read(one)).body;
  const b = (await read(two)).body;
  assert.equal(a.sections.debtors, 'disabled');
  assert.deepEqual(b.sections, {});

  const requests = Promise.all([read(one, a.version), read(two, b.version)]);
  const { waiting } = require('../src/lib/chat-wait');
  for (let i = 0; waiting() < 4 && i < 100; i++) await new Promise((resolve) => setTimeout(resolve, 10));
  assert.equal(waiting(), 4);
  assert.equal((await set('all', 'hidden')).status, 200);
  const [hiddenA, hiddenB] = await requests;
  assert.notEqual(hiddenA.body.version, a.version);
  assert.notEqual(hiddenB.body.version, b.version);
  assert.equal(hiddenA.body.sections.debtors, 'hidden');
  assert.equal(hiddenB.body.sections.debtors, 'hidden');
  assert.equal(await panelState(), 'hidden');

  const restored = await h.api('DELETE', '/api/admin/flags', { token: admin, body: {
    scope: 'all', key: 'shop.navigation.debtors', reason: 'restore navigation',
  } });
  assert.equal(restored.status, 200);
  assert.equal(await panelState(), 'available');
  assert.equal((await read(one, hiddenA.body.version)).body.sections.debtors, 'disabled');
  assert.deepEqual((await read(two, hiddenB.body.version)).body.sections, {});
  await set('all', 'disabled');
  await set('all', 'hidden');
  const show = () => h.api('DELETE', '/api/admin/flags', { token: admin, body: {
    scope: 'all', key: 'shop.navigation.debtors', reason: 'show temporarily hidden section', restoreNavigation: true,
  } });
  assert.equal((await show()).body.state, 'disabled');
  assert.equal((await show()).body.changed, false);
  assert.equal(await panelState(), 'disabled');
  assert.equal((await read(two)).body.sections.debtors, 'disabled');
});
