'use strict';

const express = require('express');
const { requireUser, optionalShop } = require('../middleware/auth');
const navigation = require('../lib/shop-navigation');

const router = express.Router();
router.get('/', requireUser, optionalShop, async (req, res) => {
  res.set('Cache-Control', 'private, no-store').json({ sections: await navigation.read(req.shopId) });
});

module.exports = router;
