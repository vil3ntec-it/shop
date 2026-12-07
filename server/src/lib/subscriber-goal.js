'use strict';

const { one } = require('../db');
const plans = require('./plans');
const { badRequest } = require('../middleware/errors');

const key = 'shop.subscriber_goal';
const initial = { enabled: false, target: 1000, description: '' };

function validate(value) {
  if (!value || typeof value.enabled !== 'boolean' || !Number.isSafeInteger(value.target)
      || value.target < 1 || value.target > 10000000 || typeof value.description !== 'string'
      || value.description.length > 500) {
    throw badRequest('هدف یا توضیحات معتبر نیست.', 'bad_subscriber_goal');
  }
  return { enabled: value.enabled, target: value.target, description: value.description.trim() };
}

let cachedBuyers;
let expires = 0;
let pending;
async function buyers() {
  if (Date.now() < expires) return cachedBuyers;
  if (!pending) pending = one(
    `SELECT COUNT(DISTINCT s.owner_user_id)::int AS buyers
       FROM sub_payments p JOIN shops s ON s.id=p.tenant_id
      WHERE p.app='shop' AND p.deleted=false AND p.amount>0
        AND NOT EXISTS (SELECT 1 FROM shop_census_marks m WHERE m.shop_id=s.id AND m.kind='test')`
  ).then(row => {
    cachedBuyers = row.buyers;
    expires = Date.now() + 30000;
    return cachedBuyers;
  }).finally(() => { pending = undefined; });
  return pending;
}

async function read(admin = false) {
  const raw = await plans.getConfig(key);
  const config = raw ? validate(JSON.parse(raw)) : initial;
  if (!admin && !config.enabled) return null;
  const count = await buyers();
  if (admin) return { ...config, buyers: count, remaining: Math.max(0, config.target - count) };
  return { target: config.target, progress: Math.min(count, config.target), description: config.description };
}

async function save(value) {
  await plans.setConfig(key, JSON.stringify(validate(value)));
}

module.exports = { read, save };
