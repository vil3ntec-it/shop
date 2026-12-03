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
