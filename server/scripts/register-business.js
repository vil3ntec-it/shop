#!/usr/bin/env node
'use strict';
// Data only. Operators register a hidden trade, then use the existing audited
// visibility controls to make it available to a test account or a channel.
const { one, closeDb } = require('../src/db');

async function register(key, title) {
  if (!/^(retail|wholesale|mobile|auto_parts)\.[a-z][a-z0-9_-]{0,47}$/.test(key) ||
      !title?.trim() || title.trim().length > 80 || /[\x00-\x1F\x7F-\x9F\u202A-\u202E\u2066-\u2069]/.test(title)) {
    throw new Error('Expected a supported template.slug and a title of 1–80 characters');
  }
  const row = await one(
    "INSERT INTO business_catalog (business_type,title,stable,preview) VALUES ($1,$2,'hidden','hidden') ON CONFLICT DO NOTHING RETURNING business_type",
    [key, title.trim()]);
  if (!row) throw new Error('Trade already exists. No changes made.');
  return row.business_type;
}

if (require.main === module) {
  register(...process.argv.slice(2))
    .then(key => console.log('Registered hidden trade', key))
    .catch(error => { console.error(error.message); process.exitCode = 1; })
    .finally(closeDb);
}
module.exports = { register };
