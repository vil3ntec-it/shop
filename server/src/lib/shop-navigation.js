'use strict';

// Home, More, profile and settings are the way back to the app and remain available.
const LABELS = Object.freeze({
  sale: 'صندوق فروش',
  sales: 'تاریخچهٔ فروش',
  products: 'کالاها',
  stock: 'انبار',
  debtors: 'قرض‌داران',
  purchasing: 'خرید و تأمین‌کننده',
  expenses: 'مصارف',
  receipts: 'رسیدها',
  reports: 'گزارش‌ها',
  orders: 'سفارش‌های آنلاین',
  storefront: 'ویترین',
  delivery: 'تحویل و پیک',
  chat: 'گفت‌وگوی مشتری',
  promos: 'تخفیف‌ها',
  admin: 'مرکز مدیریت',
  team: 'کارمندان',
  devices: 'دستگاه‌های جانبی',
  subscription: 'اشتراک',
  support: 'پشتیبانی',
  'whats-new': 'تازه‌ها',
});
const PREFIX = 'shop.navigation.';
const KEYS = Object.keys(LABELS).map((section) => PREFIX + section);
const STATES = ['available', 'disabled', 'hidden'];
const known = Object.entries(LABELS).map(([section, label]) => ({
  key: PREFIX + section, scope: 'shop', default: 'available', choices: STATES,
  what: `نمایش ${label} در دیلی‌شاپ • available فعال، disabled موقتاً غیرفعال، hidden پنهان`,
}));

async function read(shopId) {
  const db = require('../db');
  const cache = require('./hot-cache');
  return cache.get('flag', `${shopId || 'all'}\u0000shop-navigation`, async () => {
    const rows = await db.many(
      'SELECT scope, key, value FROM live_config WHERE scope IN ($1,$2) AND key = ANY($3::text[]) ORDER BY CASE WHEN scope=$1 THEN 0 ELSE 1 END',
      ['all', shopId || 'all', KEYS],
    );
    const sections = {};
    for (const row of rows) {
      let state;
      try { state = JSON.parse(row.value); } catch { continue; }
      if (STATES.includes(state)) sections[row.key.slice(PREFIX.length)] = state;
    }
    return sections;
  });
}

module.exports = { known, read };
