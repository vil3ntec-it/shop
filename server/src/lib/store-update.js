'use strict';
const { compare } = require('./app-compat');

const channels = new Set(['play', 'bazaar', 'appstore', 'desktop', 'direct']);
const version = /^\d{1,6}(\.\d{1,6}){1,3}$/;

// The operator sets the published version only after verifying its public listing.
function policy(channel, env = process.env) {
  if (!channels.has(channel)) return null;
  const prefix = 'SHOP_STORE_' + channel.toUpperCase();
  const minimum = env[prefix + '_MINIMUM'];
  const published = env[prefix + '_PUBLISHED'];
  if (!version.test(minimum) || !version.test(published) || compare(minimum, published) > 0) return null;
  const appleId = channel === 'appstore' ? env.SHOP_STORE_APPSTORE_ID : '';
  if (channel === 'appstore' && !/^[1-9]\d{4,15}$/.test(appleId)) return null;
  if (channel === 'direct') {
    const target = env.SHOP_STORE_DIRECT_TARGET;
    if (target !== 'play' && target !== 'bazaar') return null;
    return { minimum, target };
  }
  return { minimum, appleId };
}

function required(req, res, next) {
  if (req.get('X-App-Id') !== 'shop') return next();
  const rule = policy(req.get('X-App-Store'));
  if (!rule) return next();
  const current = req.get('X-App-Version');
  if (version.test(current) && compare(current, rule.minimum) >= 0) return next();
  res.set('Cache-Control', 'no-store').status(426).json({
    error: { code: 'store_update_required', message: 'برنامه را از فروشگاه به‌روز کنید.' },
    storeUpdate: rule,
  });
}
module.exports = { policy, required };
