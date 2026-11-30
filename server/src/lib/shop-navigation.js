'use strict';

// Home, More, profile and settings are the way back to the app and remain available.
const SECTIONS = [
  { key: 'shop.navigation.sale', label: 'صندوق فروش' },
  { key: 'shop.navigation.sales', label: 'تاریخچهٔ فروش' },
  { key: 'shop.navigation.products', label: 'کالاها' },
  { key: 'shop.navigation.stock', label: 'انبار' },
  { key: 'shop.navigation.debtors', label: 'قرض‌داران' },
  { key: 'shop.navigation.purchasing', label: 'خرید و تأمین‌کننده' },
  { key: 'shop.navigation.expenses', label: 'مصارف' },
  { key: 'shop.navigation.receipts', label: 'رسیدها' },
  { key: 'shop.navigation.reports', label: 'گزارش‌ها' },
  { key: 'shop.navigation.orders', label: 'سفارش‌های آنلاین' },
  { key: 'shop.navigation.storefront', label: 'ویترین' },
  { key: 'shop.navigation.delivery', label: 'تحویل و پیک' },
  { key: 'shop.navigation.chat', label: 'گفت‌وگوی مشتری' },
  { key: 'shop.navigation.promos', label: 'تخفیف‌ها' },
  { key: 'shop.navigation.admin', label: 'مرکز مدیریت' },
  { key: 'shop.navigation.team', label: 'کارمندان' },
  { key: 'shop.navigation.devices', label: 'دستگاه‌های جانبی' },
  { key: 'shop.navigation.subscription', label: 'اشتراک' },
  { key: 'shop.navigation.support', label: 'پشتیبانی' },
  { key: 'shop.navigation.whats_new', label: 'تازه‌ها' },
  { key: 'shop.navigation.app', label: 'نسخه و به‌روزرسانی' },
];
const PREFIX = 'shop.navigation.';
const KEYS = SECTIONS.map(({ key }) => key);
const STATES = Object.freeze(['available', 'disabled', 'hidden']);
const known = SECTIONS.map(({ key, label }) => ({
  key, scope: 'shop', default: 'available',
  what: `نمایش ${label} در دیلی‌شاپ • available فعال، disabled موقتاً غیرفعال، hidden پنهان`,
}));

function choicesFor(key) {
  return KEYS.includes(key) ? STATES : null;
}

const sectionId = (key) => key.slice(PREFIX.length).replaceAll('_', '-');

function panelItems(values) {
  return SECTIONS.map(({ key, label }) => ({
    key, label, state: STATES.includes(values.get(key)) ? values.get(key) : 'available',
  }));
}

function changed(scope, key) {
  if (choicesFor(key)) require('./chat-wait').wakeHere(`navigation:${scope}`);
}

async function read(shopId, version = '') {
  const db = require('../db');
  const cache = require('./hot-cache');
  return cache.get('flag', `${shopId || 'all'}\u0000shop-navigation:${version}`, async () => {
    const rows = await db.many(
      'SELECT scope, key, value FROM live_config WHERE scope IN ($1,$2) AND key = ANY($3::text[]) ORDER BY CASE WHEN scope=$1 THEN 0 ELSE 1 END',
      ['all', shopId || 'all', KEYS],
    );
    const sections = {};
    for (const row of rows) {
      let state;
      try { state = JSON.parse(row.value); } catch { continue; }
      const id = sectionId(row.key);
      if (STATES.includes(state) && sections[id] !== 'hidden') sections[id] = state;
    }
    return sections;
  });
}

module.exports = { known, choicesFor, panelItems, changed, read };
