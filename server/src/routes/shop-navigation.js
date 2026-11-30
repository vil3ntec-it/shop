'use strict';

const express = require('express');
const { requireUser, optionalShop } = require('../middleware/auth');
const { rateLimit } = require('../middleware/ratelimit');
const navigation = require('../lib/shop-navigation');
const liveConfig = require('../lib/live-config');
const { listen, goneSignal } = require('../lib/chat-wait');

const router = express.Router();
router.get('/', rateLimit({ max: 600, windowMs: 60_000, keyPrefix: 'shop-navigation-ip' }), requireUser, optionalShop, async (req, res) => {
  const shopId = req.shopId;
  const after = typeof req.query.after === 'string' && /^\d{1,16}\.\d{1,16}$/.test(req.query.after) ? req.query.after : '';
  const signal = goneSignal(res);
  const listeners = after ? ['all', ...(shopId ? [shopId] : [])].map((scope) => listen(`navigation:${scope}`, 20_000, signal)) : [];
  try {
    let version = await liveConfig.versionOf(shopId);
    if (after && after === version) {
      await Promise.race(listeners.map(({ promise }) => promise));
      version = await liveConfig.versionOf(shopId);
    }
    if (signal.aborted) return;
    const sections = await navigation.read(shopId, version);
    if (!signal.aborted) res.set('Cache-Control', 'private, no-store').json({ version, sections });
  } finally {
    listeners.forEach(({ cancel }) => cancel());
  }
});

module.exports = router;
