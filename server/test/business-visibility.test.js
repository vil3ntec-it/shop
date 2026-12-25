'use strict';
process.env.BUSINESS_WORKSPACES_ENABLED = '1';
const test = require('node:test');
const assert = require('node:assert/strict');
const h = require('./helpers');
test.before(() => h.start());
test.after(() => h.stop());

test('catalog changes affect only one type and never erase a shop or grant an unregistered preview private access', async () => {
  const owner = await h.newUser();
  const customer = await h.newUser();
  const db = require('../src/db');
  const pw = require('../src/lib/password');
  await db.query("INSERT INTO admins (id,username,name,password_hash,role,status,created_at) VALUES ($1,'catalogroot','Admin',$2,'superadmin','active',$3)",
    [db.newId('adm'), await pw.hashPassword('CatalogRoot!384'), db.now()]);
  const admin = (await h.post('/api/admin/login', { username: 'catalogroot', password: 'CatalogRoot!384' })).body.token;
  const opt = u => ({ token: u.accessToken });
  const read = async (u, channel = 'standard') => (await h.get('/api/shop/workspaces?channel=' + channel, opt(u))).body;
  const p = '/api/admin/business-catalog';
  const update = (revision, stable, preview, userId = null) => h.put(p + '/mobile', { revision, stable, preview, private_user_id: userId }, { token: admin });
  const create = (u, type, id, channel = 'standard') => h.post('/api/shop/workspaces', { name: id, requestId: id, businessType: type, channel }, opt(u));
  await h.post('/api/shop', {name:'Owner'}, opt(owner));
  const original = (await h.post('/api/shop', {name:'Retail'}, opt(customer))).body.shop.id;
  assert.equal((await read(customer)).visibleTypes.includes('mobile'), false);
  assert.equal((await update(0,'public','public')).status,200);
  const phone = (await create(customer,'mobile','phone-a')).body.workspace.id;
  const parts = (await create(customer,'auto_parts','parts-a')).body.workspace.id;
  const before = (await h.get(p,{token:admin})).body.types;
  assert.equal(before.length,4);
  assert.equal((await h.put(p + '/mobile', { revision:0, stable:'hidden',preview:'hidden' }, opt(customer))).status,401);
  assert.equal((await update(1,'hidden','private',owner.user.email.toUpperCase())).status,200);
  assert.equal((await update(0,'public','public')).status,409);
  assert.equal((await read(owner)).visibleTypes.includes('mobile'),false);
  assert.equal((await read(owner,'preview')).visibleTypes.includes('mobile'),true);
  assert.equal((await read(customer,'preview')).visibleTypes.includes('mobile'),false);
  const hidden = await read(customer);
  assert.deepEqual(hidden.unavailableIds,[phone]);
  assert.deepEqual(new Set(hidden.workspaces.map(x=>x.id)), new Set([original,parts]));
  assert.equal((await create(customer,'mobile','blocked')).status,403);
  assert.equal((await h.post('/api/shop/active',{shopId:phone},opt(customer))).status,403);
  assert.equal((await create(customer,'wholesale','wholesale-a')).status,201);
  assert.equal((await update(2,'hidden','public')).status,200);
  assert.equal((await create(customer,'mobile','fake-preview','preview')).status,403);
  await require('../src/lib/live-config').set('release','beta.shops',[original]);
  require('../src/routes/releases')._forgetBeta();
  assert.equal((await create(customer,'mobile','enrolled','preview')).status,201);
  assert.equal((await read(customer)).visibleTypes.includes('mobile'),false);
  assert.equal((await update(3,'public','public')).status,200);
  assert.equal((await read(customer)).workspaces.find(x=>x.id===phone).name,'phone-a');
  const after = (await h.get(p,{token:admin})).body.types;
  assert.deepEqual(before.filter(x=>x.business_type!=='mobile'),after.filter(x=>x.business_type!=='mobile'));
});

test('catalog delivers many new titles without leaking hidden types or mixing two shops', async () => {
  const { register } = require('../scripts/register-business');
  const owner = await h.newUser();
  const token = owner.accessToken;
  const base = (await h.post('/api/shop', { name:'Base' }, {token})).body.shop.id;
  const read = async () => (await h.get('/api/shop/workspaces',{token})).body;
  await assert.rejects(register('unknown.shop','Shop'));
  await register('retail__bakery', 'Bakery');
  await assert.rejects(register('retail__bakery', 'Not a bakery'));
  assert.equal((await read()).typeTitles['retail__bakery'], undefined);
  await h.query("UPDATE business_catalog SET stable='public' WHERE business_type='retail__bakery'");
  for (let i=0; i<50; i++) {
    await h.query("INSERT INTO business_catalog (business_type,title,stable) VALUES ($1,$2,'public')", ['wholesale__trade'+i, 'Trade '+i]);
  }
  const catalog = await read();
  assert.equal(catalog.typeTitles['retail__bakery'], 'Bakery');
  assert.equal(catalog.typeTitles['wholesale__trade49'], 'Trade 49');
  const ids = [base];
  for (const key of ['retail__bakery', 'wholesale__trade49']) {
    const created = await h.post('/api/shop/workspaces',{name:key,requestId:'new-'+ids.length,businessType:key},{token});
    assert.equal(created.status,201,JSON.stringify(created.body));
    const { id, businessType } = created.body.workspace;
    assert.equal(businessType,key);
    ids.push(id);
  }
  assert.equal(new Set(ids).size, 3);
  for (const id of ids) {
    assert.equal((await h.post('/api/shop/active',{shopId:id},{token})).status,200);
    const pushed = await h.api('POST','/api/sync/v1/push',{token,headers:{'X-App':'shop','X-Workspace-Id':id},
      body:{device_id:'catalog-device',schema_version:2,ops:[{op_id:'op-'+id,table:'products',row_id:'same-code',type:'insert',ts:Date.now(),fields:{name:id,stock:11}}]}});
    assert.equal(pushed.body.results?.[0]?.status,'applied',JSON.stringify(pushed.body));
  }
  for (const id of ids) {
    assert.equal((await h.post('/api/shop/active',{shopId:id},{token})).status,200);
    const pull = await h.api('GET','/api/sync/v1/pull?since=0&device_id=catalog-reader',{token,headers:{'X-App':'shop','X-Workspace-Id':id}});
    assert.deepEqual(pull.body.ops.filter(op => op.row_id==='same-code').map(op => op.op_id),['op-'+id]);
  }
});
