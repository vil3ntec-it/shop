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

  const read = (token) => h.get('/api/shop/navigation', { token });
  const set = (scope, value, token = admin) => h.put('/api/admin/flags', {
    scope, key: 'shop.navigation.debtors', value, reason: 'navigation rollout test',
  }, { token });
  assert.equal((await read()).status, 401);
  assert.deepEqual((await read(one)).body.sections, {});
  assert.equal((await set('all', 'hidden', one)).status, 401);
  assert.equal((await set('all', 'bad')).status, 400);
  assert.equal((await set('all', 'hidden')).status, 200);
  assert.equal((await read(one)).body.sections.debtors, 'hidden');
  assert.equal((await set(firstShop, 'disabled')).status, 200);
  assert.equal((await read(one)).body.sections.debtors, 'disabled');
  assert.equal((await read(two)).body.sections.debtors, 'hidden');
  assert.equal((await set(firstShop, 'available')).status, 200);
  assert.equal((await read(one)).body.sections.debtors, 'available');
});
