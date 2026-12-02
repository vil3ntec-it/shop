'use strict';
const router = require('express').Router();
const storeUpdate = require('../lib/store-update');

router.get('/config/store-update', (req, res) => {
  const rule = req.get('X-App-Id') === 'shop' ? storeUpdate.policy(req.get('X-App-Store')) : null;
  res.set('Cache-Control', 'no-store').json({ storeUpdate: rule });
});

router.use((req, res, next) => {
  // Recovery, support and release discovery stay reachable from an older client.
  if (/^\/(?:config|releases|downloads|support|admin|store|pump|portal)(?:\/|$)/.test(req.path)
      || /^\/auth\/logout(?:-all)?\/?$/.test(req.path)) return next();
  return storeUpdate.required(req, res, next);
});

module.exports = router;
