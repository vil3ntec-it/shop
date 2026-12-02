'use strict';
const { createHash } = require('node:crypto');
const { badRequest, forbidden } = require('../middleware/errors');
const { entitlementOf } = require('./entitlement');

const LIMIT = 10;
const hash = (value) => createHash('sha256').update(JSON.stringify(value)).digest();
const validId = (id) => typeof id === 'string' && id.length > 0 && id.length <= 200;

function creditDocument(table, id, row) {
  if (!row) return null;
  const sale = table === 'sales';
  if (!sale && (table !== 'transactions' || (row.type || 'give') !== 'give')) return null;
  const amount = Number(sale ? row.debtGiven : row.amount);
  if (!(amount > 0) || !Number.isFinite(amount)) return null;
  const invoice = sale ? id : row.kind === 'sale_credit' && row.refId;
  return { key: invoice ? ['sale', invoice] : ['transaction', id], id, sale, amount, debtor: row.debtorId || '' };
}

async function reserve(c, shopId, docs) {
  if (!docs.length) return;
  const shop = (await c.query('SELECT trial_identity_key AS identity FROM shops WHERE id=$1', [shopId])).rows[0];
  // Keep existing shops on the trial terms offered when they registered.
  if (!shop?.identity) return;
  const ent = await entitlementOf(shopId, Date.now(), c.query.bind(c));
  if (ent.source === 'subscription' && ent.features.includes('debtors')) return;
  if (ent.source !== 'trial') throw forbidden('برای ثبت نسیه اشتراک لازم است.', 'subscription_required');
  await c.query('SELECT pg_advisory_xact_lock(hashtext($1))', ['trial-credit:' + shop.identity.toString('hex')]);
  for (const d of docs) {
    if (!validId(d.id) || !validId(d.key[1]) || !validId(d.debtor))
      throw badRequest('برای ثبت نسیه، مشتری و سند معتبر لازم است.', 'credit_identity_required');
    const args = [shop.identity, hash([shopId, ...d.key])];
    const terms = hash([d.debtor, d.amount]);
    const tx = d.sale ? null : hash(d.id);
    const prior = (await c.query('SELECT terms_hash, transaction_key FROM shop_trial_credit WHERE identity_key=$1 AND doc_key=$2', args)).rows[0];
    if (prior) {
      if (!terms.equals(prior.terms_hash) || (tx && prior.transaction_key && !tx.equals(prior.transaction_key)))
        throw forbidden('مبلغ و بدهکار سند آزمایشی پس از ثبت قابل جایگزینی نیست.', 'trial_credit_immutable');
      if (tx && !prior.transaction_key)
        await c.query('UPDATE shop_trial_credit SET transaction_key=$3 WHERE identity_key=$1 AND doc_key=$2', [...args, tx]);
      continue;
    }
    const { rows } = await c.query('SELECT count(*)::int AS used FROM shop_trial_credit WHERE identity_key=$1', [shop.identity]);
    if (rows[0].used >= LIMIT)
      throw forbidden('۱۰ سند نسیهٔ دورهٔ آزمایشی ثبت شده است. برای ثبت سند تازه اشتراک بگیرید.', 'trial_credit_limit');
    await c.query('INSERT INTO shop_trial_credit(identity_key,doc_key,terms_hash,transaction_key) VALUES($1,$2,$3,$4)', [...args, terms, tx]);
  }
}

async function checkRow(c, shopId, table, id, data) {
  const doc = creditDocument(table, id, data);
  if (doc) await reserve(c, shopId, [doc]);
}
module.exports = { creditDocument, reserve, checkRow, LIMIT };
