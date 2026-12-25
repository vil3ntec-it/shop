'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');
const { query, newId, now } = require('../src/db');

const PASS = 'Admin!12345';
let sup = '';

test.before(async () => {
  await h.start();
  const hash = await require('../src/lib/password').hashPassword(PASS);
  await query(`INSERT INTO admins (id, username, name, password_hash, role, status, created_at) VALUES ($1,'parcham','parcham',$2,'superadmin','active',$3)`,
    [newId('adm'), hash, now()]);
  sup = (await h.post('/api/admin/login', { username: 'parcham', password: PASS })).body.token;
});
test.after(async () => { await h.stop(); });
test('only admins publish validated public profiles, all four can be removed', async () => {
  const path = '/api/admin/profile-links';
  const links = { youtube: 'https://www.youtube.com/@Shop', telegram: 'https://t.me/Shop',
    tiktok: 'https://www.tiktok.com/@Shop', instagram: 'https://instagram.com/shop' };
  assert.ok((await h.put(path, {links})).status >= 400);
  const auth = { token: sup };
  assert.equal((await h.put(path, {links}, auth)).status, 200);
  assert.deepEqual((await h.get(path, auth)).body.links, links);
  for (const bad of ['https://t.me.example.org/test','javascript:alert(1)','http://t.me/test','https://test@t.me/shop']) {
    assert.equal((await h.put(path, {links:{telegram:bad}}, auth)).status,400);
  }
  assert.deepEqual((await h.get('/api/config')).body.profileLinks, links);
  assert.equal((await h.put(path, {links:{}},auth)).status,200);
  assert.deepEqual((await h.get('/api/config')).body.profileLinks, {});
});
