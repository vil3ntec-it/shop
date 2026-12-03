'use strict';
process.env.BUSINESS_WORKSPACES_ENABLED = '1';
const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');

test.before(() => h.start());
test.after(() => h.stop());

test('one owner safely creates five businesses, selects one on one device and keeps each ledger separate', async () => {
  const owner = await h.newUser();
  const token = owner.accessToken;
  const post = (path, body, headers) => h.api('POST', path, { token, body, headers });
  const retail = (await post('/api/shop', { name: 'Original' })).body.shop;
  assert.equal(retail.businessType, 'retail');
  const outsider = await h.newUser();
  const second = await h.api('POST','/api/auth/login',{ body: { identifier: owner.email, password: owner.password, device: { deviceId: 'other-device', platform: 'test' } } });
  assert.equal(second.status, 200);
  await h.paidShop(retail.id);
  await require('../src/db').query("UPDATE business_catalog SET stable='public' WHERE business_type='mobile'");
  const ids = [retail.id];
  for (const [n, type] of ['wholesale', 'mobile', 'auto_parts', 'mobile'].entries()) {
    const body = { name: type + ' ' + n, businessType: type, requestId: 'req-' + n };
    const answers = await Promise.all([post('/api/shop/workspaces',body),post('/api/shop/workspaces',body)]);
    for (const res of answers) assert.equal(res.status,201,JSON.stringify(res.body));
    assert.equal(answers[0].body.workspace.id,answers[1].body.workspace.id);
    ids.push(answers[0].body.workspace.id);
  }
  assert.equal(new Set(ids).size, 5);
  assert.equal((await h.get('/api/shop/workspaces',{token})).body.workspaces.length,5);
  assert.equal((await h.get('/api/shop/workspaces',{token: outsider.accessToken})).body.workspaces.length,0);
  assert.equal((await h.post('/api/shop/active',{shopId:ids[1]},{token:outsider.accessToken})).status,403);
  assert.equal((await h.get('/api/shop/me',{token})).body.shop.id,retail.id);
  const sync = (id, marker) => post('/api/sync/v1/push',{device_id:'dev-1',schema_version:2,ops:[
    {op_id:'test-op-'+marker,table:'products',row_id:'shared-product-id',type:'insert',ts:Date.now(),fields:{name:marker,stock:11}}
  ]},{'X-App':'shop','X-Workspace-Id':id});
  const branches = new Map();
  for (const [index,id] of ids.entries()) {
    assert.equal((await post('/api/shop/active',{shopId:id})).status,200);
    const me = await h.api('GET','/api/shop/me',{token,headers:{'X-Workspace-Id':id}});
    assert.equal(me.status,200,JSON.stringify(me.body));
    assert.equal(me.body.shop.id,id);
    assert.equal(me.body.entitlement.source,index === 0 ? 'subscription' : 'free');
    if (index) {
      assert.equal(me.body.entitlement.trial.active,false);
      assert.equal((await sync(retail.id,'stale')).status,409);
      assert.equal((await h.get('/api/shop/me',{token})).status,409);
    }
    await require('../src/lib/live-config').set(id, 'shop.branches', true);
    const branch = await post('/api/shop/branches', { name: 'Main outlet' }, { 'X-Workspace-Id': id });
    assert.equal(branch.status, 201, JSON.stringify(branch.body));
    branches.set(id, branch.body.branch.id);
    await require('../src/lib/live-config').set(id, 'shop.settings_sync', true);
    const preferences = await h.api('PUT', '/api/shop/settings-sync', {
      token, headers: { 'X-Workspace-Id': id },
      body: { entries: [{ store: 'tohid-policy', key: 'return_window_days', t: 'i', v: 7 + index }] }
    });
    assert.equal(preferences.status, 200, JSON.stringify(preferences.body));
    const pushed=await sync(id,'item-'+index);
    assert.equal(pushed.body.results?.[0]?.status,'applied',JSON.stringify(pushed.body));
  }
  const reader = second.body.accessToken;
  assert.equal((await h.get('/api/shop/me', {token: reader})).body.shop.id, retail.id);
  for (const [index, id] of Array.from(ids.entries()).reverse()) {
    assert.equal((await h.post('/api/shop/active', { shopId: id }, { token: reader })).status, 200);
    const headers = { 'X-App': 'shop', 'X-Workspace-Id': id };
    const settings = await h.api('GET', '/api/shop/settings-sync?since=0', { token: reader, headers });
    assert.equal(settings.status, 200);
    assert.deepEqual(settings.body.rows.filter(row => row.key === 'return_window_days').map(row => row.v), [7 + index]);
    const list = await h.api('GET', '/api/shop/branches', { token: reader, headers });
    assert.equal(list.status, 200);
    assert.deepEqual(list.body.branches.filter(b => b.name === 'Main outlet').map(b => b.id), [branches.get(id)]);
    const pull = await h.api('GET', '/api/sync/v1/pull?since=0&device_id=desk-reader', { token: reader, headers });
    assert.equal(pull.status, 200, JSON.stringify(pull.body));
    assert.deepEqual(pull.body.ops.filter(op => op.row_id === 'shared-product-id').map(op => op.op_id), ['test-op-item-' + index]);
  }
  const lastShop = ids.at(-1);
  assert.equal((await h.api('GET', '/api/shop/me', { token, headers: { 'X-Workspace-Id': lastShop } })).body.shop.id, lastShop);
  const rows=(await h.query("SELECT account_id,data FROM sync_rows WHERE row_id='shared-product-id'")).rows;
  assert.equal(rows.length,5);
  for (const [index,id] of ids.entries()) assert.equal(rows.find(r=>r.account_id===id).data.name,'item-'+index);
  await h.query("UPDATE shop_members SET status='suspended' WHERE user_id=$1 AND shop_id=$2", [owner.user.id, retail.id]);
  const returning = await h.signIn(owner);
  assert.equal(returning.shop, null);
  assert.deepEqual(returning.shops.map(shop => shop.id).sort(), ids.slice(1).sort());
});

test('two retail workspaces belonging to one owner keep independent backups across device switches', async () => {
  const { accessToken: token } = await h.newUser();
  const original = (await h.post('/api/shop', { name: 'A' }, { token })).body.shop.id;
  const created = await h.post('/api/shop/workspaces', { name: 'B', businessType: 'retail', requestId: 'second-retail' }, { token });
  assert.equal(created.status, 201, JSON.stringify(created.body));
  const second = created.body.workspace.id;
  assert.match(second, /^shp_w_/);
  const catalog = await h.get('/api/shop/workspaces', { token });
  assert.equal(catalog.body.enabled, true);
  assert.deepEqual(catalog.body.workspaces.map(w => w.businessType), ['retail', 'retail']);
  const proofs = new Map();
  for (const id of [original, second]) {
    assert.equal((await h.post('/api/shop/active', { shopId: id }, { token })).status, 200);
    const auth = { token, headers: { 'X-Workspace-Id': id } };
    const saved = await h.raw('POST', '/api/me/backups?ext=json&kind=manual', Buffer.from(JSON.stringify({ products: [id] })), auth);
    assert.equal(saved.status, 201, JSON.stringify(saved.body));
    proofs.set(id, saved.body.backup.id);
  }
  for (const [id, other] of [[original, second], [second, original]]) {
    assert.equal((await h.post('/api/shop/active', { shopId: id }, { token })).status, 200);
    const auth = { token, headers: { 'X-Workspace-Id': id } };
    const list = await h.api('GET', '/api/me/backups', auth);
    assert.deepEqual(list.body.backups.map(b => b.id), [proofs.get(id)]);
    const copy = await h.download('/api/me/backups/' + proofs.get(id), auth);
    assert.deepEqual(JSON.parse(copy.buffer.toString()), { products: [id] });
    const absent = await h.download('/api/me/backups/' + proofs.get(other), auth);
    assert.equal(absent.status, 404);
  }
});

test('a staff invitation opens the additional workspace and the refreshed session stays there', async () => {
  const { accessToken: token, user } = await h.newUser();
  const original = (await h.post('/api/shop', { name: 'Retail' }, { token })).body.shop.id;
  const made = await h.post('/api/shop/workspaces', { name: 'Second retail', businessType: 'retail', requestId: 'second-shop' }, { token });
  assert.equal(made.status, 201);
  const id = made.body.workspace.id;
  await h.paidShop(id);
  const invite = await require('../src/lib/staff-codes').create(id, user.id, { role: 'staff', maxUses: 1 });
  const device = { uid: 'second-shop-register', platform: 'android', keyVersion: 1 };
  const first = await h.post('/api/auth/staff', { code: invite.code, name: 'Clerk', device });
  assert.equal(first.status, 201);
  assert.equal(first.body.shop?.id, id);
  assert.equal(first.body.shop.actualRole, 'staff');
  const back = await h.post('/api/auth/staff', { code: invite.code, device: { ...device, key: first.body.deviceKey } });
  assert.equal(back.status, 201);
  assert.equal(back.body.user.id, first.body.user.id);
  const refreshed = await h.post('/api/auth/refresh', { refreshToken: back.body.refreshToken });
  assert.equal(refreshed.status, 200);
  const options = { token: refreshed.body.accessToken, headers: { 'X-Workspace-Id': id } };
  assert.equal((await h.api('GET', '/api/shop/me', options)).body.shop.id, id);
  assert.equal((await h.post('/api/shop/active', { shopId: original }, options)).status, 403);
  assert.deepEqual((await h.get('/api/shop/workspaces', options)).body.workspaces.map(w => w.id), [id]);

  const emailStaff = await h.newUser();
  const anotherInvite = await require('../src/lib/staff-codes').create(id, user.id, { role: 'staff', maxUses: 1 });
  const joined = await h.post('/api/shop/join', { code: anotherInvite.code }, { token: emailStaff.accessToken });
  assert.equal(joined.status, 201, JSON.stringify(joined.body));
  const ownSession = await h.signIn(emailStaff);
  assert.equal(ownSession.shop?.id, id);
  const byEmail = { token: ownSession.accessToken, headers: { 'X-Workspace-Id': id } };
  assert.equal((await h.api('GET', '/api/shop/me', byEmail)).body.shop.id, id);
  assert.equal((await h.get('/api/shop/me', { token: ownSession.accessToken })).status, 409);
});
