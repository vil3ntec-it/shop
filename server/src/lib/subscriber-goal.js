'use strict';

const { one, now } = require('../db');
const plans = require('./plans');
const { badRequest } = require('../middleware/errors');

const key = 'shop.subscriber_goal';
const initial = { enabled: false, target: 1000, description: '', metric: 'buyers' };
const metrics = ['buyers', 'payments', 'active', 'shops', 'custom'];
const validNumber = n => Number.isSafeInteger(n) && n >= 0 && n <= 10000000;
const short = (s, max) => typeof s === 'string' && s.trim() && s.length <= max && !/[\x00-\x1f\u202a-\u202e\u2066-\u2069]/.test(s);

function validate(value) {
  const metric = value?.metric === undefined ? 'buyers' : value.metric;
  if (!value || typeof value.enabled !== 'boolean' || !validNumber(value.target) || !value.target ||
      typeof value.description !== 'string' || value.description.length > 500 || !metrics.includes(metric) ||
      (metric === 'custom' && (!validNumber(value.current) || !short(value.title, 60) || !short(value.unit, 20)))) {
    throw badRequest('هدف یا توضیحات معتبر نیست.', 'bad_subscriber_goal');
  }
  const config = { enabled: value.enabled, target: value.target, description: value.description.trim(), metric };
  if (metric === 'custom') Object.assign(config, { title: value.title.trim(), unit: value.unit.trim(), current: value.current });
  return config;
}

// A confirmed purchase may also have a receipt. Group both paths by owner.
// Grants and VIP codes alone do not prove payment. Active access is a separate goal.
const realShop = "NOT EXISTS (SELECT 1 FROM shop_census_marks m WHERE m.shop_id=s.id AND m.kind='test')";
const receipts = "SELECT tenant_id FROM sub_payments WHERE app='shop' AND tenant_kind='shop' AND deleted=false AND amount>0";
const queries = {
  buyers: `SELECT COUNT(DISTINCT s.owner_user_id)::int n FROM shops s
    JOIN (${receipts} UNION SELECT shop_id FROM purchase_requests WHERE status='approved') p
    ON p.tenant_id=s.id WHERE ${realShop}`,
  payments: `SELECT COUNT(*)::int n FROM shops s JOIN (${receipts}) p ON p.tenant_id=s.id WHERE ${realShop}`,
  shops: `SELECT COUNT(*)::int n FROM shops s WHERE s.status='active' AND ${realShop}`,
  // Match subscriptions.stateOf, including grace, clock repairs and scheduled starts.
  active: `SELECT COUNT(*)::int n FROM shops s WHERE s.status='active' AND ${realShop}
    AND EXISTS (SELECT 1 FROM subscriptions sub WHERE sub.shop_id=s.id
      AND (sub.status='active' OR (sub.status='expired' AND sub.auto_expired_at > $1::bigint))
      AND (sub.starts_at <= $1 OR sub.updated_at >= sub.starts_at)
      AND sub.ends_at + sub.grace_days * 86400000::bigint >= $1)`,
};

// Coalesce concurrent reads without caching a stale total after a committed purchase.
const pending = new Map();
async function count(metric) {
  if (!pending.has(metric)) {
    pending.set(metric, one(queries[metric], metric === 'active' ? [now()] : [])
      .then(row => row.n).finally(() => pending.delete(metric)));
  }
  return pending.get(metric);
}

async function read(admin = false, extended = false) {
  const raw = await plans.getConfig(key);
  const config = raw ? validate(JSON.parse(raw)) : initial;
  const { metric, target, description } = config;
  // Old clients hardcode "subscribers" for every count. Keep their normal dashboard for other units.
  if (!admin && (!config.enabled || (!extended && metric !== 'buyers'))) return null;
  const current = metric === 'custom' ? config.current : await count(metric);
  if (admin) return { ...config, current, buyers: metric === 'buyers' ? current : await count('buyers'),
    remaining: Math.max(0, target - current), metrics };
  const goal = { target, progress: Math.min(current, target), description };
  if (extended) {
    goal.metric = metric;
    if (metric === 'custom') Object.assign(goal, { title: config.title, unit: config.unit });
  }
  return goal;
}

async function save(value) {
  const config = validate(value);
  if (value.metric === undefined) {
    const raw = await plans.getConfig(key);
    if (raw && validate(JSON.parse(raw)).metric !== 'buyers') {
      throw badRequest('برای ویرایش این هدف پنل را به‌روز کنید.', 'goal_update_required');
    }
  }
  await plans.setConfig(key, JSON.stringify(config));
}

module.exports = { read, save };
