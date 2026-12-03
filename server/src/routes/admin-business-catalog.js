'use strict';
const router = require('express').Router();
const { many, tx } = require('../db');
const { requireSuperAdmin } = require('../middleware/auth');
const { badRequest, notFound, conflict } = require('../middleware/errors');
const audit = require('../lib/audit');
const modes = new Set(['hidden', 'private', 'public']);
const columns = 'business_type, title, stable, preview, private_user_id, revision';

router.use(requireSuperAdmin);
router.get('/', async (_req, res) => res.json({ types: await many('SELECT ' + columns + ' FROM business_catalog ORDER BY business_type') }));
router.put('/:type', async (req, res) => {
  const { stable, preview, revision } = req.body || {};
  const privateMode = stable === 'private' || preview === 'private';
  const account = privateMode ? String(req.body?.private_user_id || '').trim() : '';
  if (!modes.has(stable) || !modes.has(preview) || !Number.isSafeInteger(revision) || revision < 0 ||
      (privateMode && !account))
    throw badRequest('حالت نمایش یا حساب خصوصی درست نیست', 'invalid_business_policy');
  const result = await tx(async c => {
    let userId = null;
    if (privateMode) {
      const byEmail = account.includes('@');
      const lookup = byEmail ? 'SELECT id FROM users WHERE email=$1' : 'SELECT id FROM users WHERE id=$1';
      userId = (await c.query(lookup, [byEmail ? account.toLowerCase() : account])).rows[0]?.id;
      if (!userId) throw badRequest('حساب دیلی‌شاپ پیدا نشد', 'unknown_business_user');
    }
    const existing = (await c.query('SELECT revision FROM business_catalog WHERE business_type=$1 FOR UPDATE', [req.params.type])).rows[0];
    if (!existing) throw notFound('صنف پیدا نشد', 'unknown_business');
    if (revision !== existing.revision) throw conflict('تنظیم تغییر کرده؛ دوباره بخوانید', 'business_revision');
    const row = (await c.query('UPDATE business_catalog SET stable=$2, preview=$3, private_user_id=$4, revision=revision+1 WHERE business_type=$1 RETURNING ' + columns,
      [req.params.type, stable, preview, userId])).rows[0];
    await audit.logIn(c, { actorType: 'admin', userId: req.admin.id, action: 'admin.business_visibility', targetType: 'business_type',
      targetId: req.params.type, detail: { stable, preview, revision: row.revision } });
    return row;
  });
  res.json(result);
});
module.exports = router;
