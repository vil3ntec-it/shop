'use strict';
process.env.BUSINESS_WORKSPACES_ENABLED = '1';
const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');

test.before(() => h.start());
test.after(() => h.stop());

test('one owner safely creates four businesses, selects one on one device and keeps each ledger separate', async () => {
  const owner = await h.newUser();
  const token = owner.accessToken;
  const post = (path, body, headers) => h.api('POST', path, { token, body, headers });
  const retail = (await post('/api/shop', { name: 'Original' })).body.shop;
  assert.equal(retail.businessType, 'retail');
  const outsider = await h.newUser();
  const second = await h.api('POST','/api/auth/login',{ body: { identifier: owner.email, password: owner.password, device: { deviceId: 'other-device', platform: 'test' } } });
  assert.equal(second.status, 200);
  await h.paidShop(retail.id);
  const ids = [retail.id];
  for (const type of ['wholesale','mobile','auto_parts']) {
    const body = { name: type, businessType: type, requestId: 'req-'+type };
    const answers = await Promise.all([post('/api/shop/workspaces',body),post('/api/shop/workspaces',body)]);
    for (const res of answers) assert.equal(res.status,201,JSON.stringify(res.body));
    assert.equal(answers[0].body.workspace.id,answers[1].body.workspace.id);
    ids.push(answers[0].body.workspace.id);
  }
  assert.equal(new Set(ids).size, 4);
  assert.equal((await h.get('/api/shop/workspaces',{token})).body.workspaces.length,4);
  assert.equal((await h.get('/api/shop/workspaces',{token: outsider.accessToken})).body.workspaces.length,0);
  assert.equal((await h.post('/api/shop/active',{shopId:ids[1]},{token:outsider.accessToken})).status,403);
  assert.equal((await h.get('/api/shop/me',{token})).body.shop.id,retail.id);
  const sync = (id, marker) => post('/api/sync/v1/push',{device_id:'dev-1',schema_version:2,ops:[
    {op_id:'test-op-'+marker,table:'products',row_id:'shared-product-id',type:'insert',ts:Date.now(),fields:{name:marker,stock:11}}
  ]},{'X-App':'shop','X-Workspace-Id':id});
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
    const pushed=await sync(id,'item-'+index);
    assert.equal(pushed.body.results?.[0]?.status,'applied',JSON.stringify(pushed.body));
  }
  assert.equal((await h.get('/api/shop/me',{token:second.body.accessToken})).body.shop.id,retail.id);
  const rows=(await h.query("SELECT account_id,data FROM sync_rows WHERE row_id='shared-product-id'")).rows;
  assert.equal(rows.length,4);
  for (const [index,id] of ids.entries()) assert.equal(rows.find(r=>r.account_id===id).data.name,'item-'+index);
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
