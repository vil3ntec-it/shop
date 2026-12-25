'use strict';
const { many } = require('../db');
const { forbidden, badRequest } = require('../middleware/errors');

async function audienceOf(req, memberships) {
  const channel = req.query.channel || req.body?.channel;
  const preview = channel === 'preview';
  const primary = memberships.find(m => m.role === 'owner' && !m.shop_id.startsWith('shp_w_'));
  const enrolled = preview && await require('../routes/releases').isBeta({ shop: primary?.shop_id, device: req.device?.device_uid });
  return { userId: req.user.id, preview, enrolled };
}

function offered(row, audience) {
  const mode = audience.preview ? row.preview : row.stable;
  if (mode === 'hidden') return false;
  const mine = row.private_user_id === audience.userId;
  if (mode === 'private') return mine;
  // Extra preview access is granted to a server-enrolled tester, never by a client hint alone.
  return !audience.preview || row.stable === 'public' || mine || audience.enrolled;
}

async function visibleRows(audience) {
  const rows = await many('SELECT business_type, title, stable, preview, private_user_id FROM business_catalog ORDER BY business_type');
  return rows.filter(row => offered(row, audience));
}

async function list(audience) {
  return (await visibleRows(audience)).map(row => row.business_type);
}

async function requireType(client, type, audience) {
  const row = (await client.query('SELECT * FROM business_catalog WHERE business_type=$1 FOR SHARE', [type])).rows[0];
  if (!row) throw badRequest('نوع کسب‌وکار معتبر نیست', 'invalid_business_type');
  if (!offered(row, audience)) throw forbidden('این صنف فعلاً در دسترس نیست', 'business_unavailable');
}

module.exports = { audienceOf, list, visibleRows, requireType };
