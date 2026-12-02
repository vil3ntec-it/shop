'use strict';
/**
 * ویترینِ عمومی — `/api/store/:slug/…` (فاز ۴؛ WEB، CHK، بخش‌های ۲۳ و ۳۱).
 *
 * ⛔ بی‌توکن و عمومی، ولی پیش‌فرض خاموش: پرچم‌های `shop.orders` و
 * `shop.storefront` + روشن بودنِ ویترینِ خودِ دکان. هر کدام نباشد ⇒ ۴۰۴
 * (همان جوابِ «چنین ویترینی نیست») و هیچ ردیفی ساخته نمی‌شود.
 * ⛔ shop_id فقط از `slug` ِ ویترینِ روشن می‌آید، هرگز از بدنه.
 * ⛔ سقفِ درخواست: خواندن سطلِ خودش را با `generalMax` دارد (مثلِ کیو‌آرِ
 * پمپ)، ثبتِ سفارش و فرستادنِ کد `storeCheckoutMax`، زدنِ کد `verifyMax` —
 * همه به‌ازای IP، مثلِ بقیهٔ مسیرهای عمومی. ثبتِ سفارش افزون بر آن سقفِ
 * مشتریِ تأییدشده (ایمیل) را هم دارد (RSK-07، `lib/order-rate`).
 * ⛔ «فقط ایمیل» (۱۴۰۵/۰۸/۲۳): تأیید، حساب و «سفارش‌های من» فقط با ایمیل؛ شماره فقط تماسِ پیک (بی کد).
 *
 * پیشوندِ تازهٔ `apiRouter` است ⇒ `ACCOUNT_PREFIXES` ِ پنلِ خانگی باید
 * `/store` را هم بگیرد (ریپوی دیگر؛ دستورالعمل در PR).
 */
const express = require('express');
const config = require('../config');
const sf = require('../lib/storefront');
const sfd = require('../lib/storefront-delivery');
const sfm = require('../lib/storefront-media');
const customers = require('../lib/store-customers');
const extras = require('../lib/storefront-extras');
const shoppingList = require('../lib/store-shopping-list');
const finder = require('../lib/storefront-filters');
const cart = require('../lib/store-cart');
const storeSeo = require('../lib/store-seo');
const views = require('../lib/public-views');
const orders = require('../lib/orders');
const orderTimeout = require('../lib/order-timeout');
const campaigns = require('../lib/campaigns');
const addrMedia = require('../lib/store-address-media');
const addrCore = require('../lib/address-media');
const areas = require('../lib/storefront-area-requests');
const onlineReport = require('../lib/order-online-report');
const orderDesk = require('../lib/order-desk');
const eta = require('../lib/storefront-eta');
const audit = require('../lib/audit');
const erasure = require('../lib/customer-erasure');
const { email: validEmail } = require('../lib/validate');
const pay = require('../lib/payment-intents');
const flow = require('../lib/order-flow');
const orderView = require('../lib/store-order-view');
const plusCode = require('../lib/plus-code');
const gallery = require('../lib/storefront-gallery');
const { sniff } = require('../lib/product-photos');
const { rateLimit, clientIp } = require('../middleware/ratelimit');
const { reads: replicaReads } = require('../lib/read-replica');
const { notFound, ApiError } = require('../middleware/errors');

const router = express.Router();
//  S2: پرچمِ `market.public_views` پیش از هر پاسخ (خاموش ⇒ پاسخِ بی بُرش، همان main)
router.use(views.gate);
const RECENT_FLAG = 'shop.storefront.recent';
/** E2E-MKT-02: ۴۰۹ ِ `out_of_stock` در ویترین با فهرستِ همهٔ قلم‌های کم و «کم کن به …» (پیش‌فرض خاموش) */
const STOCK_LIST_FLAG = 'shop.storefront.stock_list';
//  CHK-08: شمارهٔ دوم و Plus Code در فرمِ نشانیِ وب (پیش‌فرض خاموش ⇒ همان فرم)
const ADDRESS_EXTRA_FLAG = 'shop.storefront.address_extra';
//  CHK-01/09، WEB-14: حسابِ مشتری در وبِ ویترین (`store/acct.js` ِ دیربار: پیشنهادِ حساب پس از ثبت، نشانی‌های نام‌دار، همگامیِ سبد)
const WEB_ACCOUNT_FLAG = 'shop.storefront.web_account';
//  S33: نشانیِ پین‌دار `pinCode` ِ همان پین را دارد فقط با پرچمِ `shop.orders.plus_code` ِ همین دکان (`lib/plus-code.js`)
const pinOpt = async (req) => ({ pinCode: await plusCode.flagOn(req.store.shop_id) });

const readLimit = rateLimit({ max: config.rateLimit.generalMax, keyPrefix: 'store-read' });
const checkoutLimit = rateLimit({ max: config.rateLimit.storeCheckoutMax, keyPrefix: 'store-checkout' });
//  ⛔ هم‌گامیِ سبد و ♥ ِ حساب سطلِ خودش را دارد: ۲۰ ویرایشِ سبد دیگر ثبتِ سفارش را ۴۲۹ نمی‌کند
const syncLimit = rateLimit({ max: config.rateLimit.storeSyncMax, keyPrefix: 'store-acct-sync' });
const sendCodeLimit = rateLimit({ max: config.rateLimit.storeCheckoutMax, keyPrefix: 'store-verify' });
const codeLimit = rateLimit({ max: config.rateLimit.verifyMax, keyPrefix: 'store-verify-code' });
//  ⛔ پیشگوی «درون/بیرون»: سقفِ روزانه به‌ازای (IP، ویترین) — نه سطلِ ربع‌ساعتهٔ خواندن
const locateLimit = rateLimit({
  max: config.rateLimit.storeLocateDailyMax, windowMs: 24 * 60 * 60 * 1000, keyPrefix: 'store-locate',
  key: (req) => `${clientIp(req)}|${String(req.params.slug || '').toLowerCase()}`,
});

/**
 * ویترینِ روشن — یا ۴۰۴. پاسخ‌ها کش نمی‌شوند (قیمت و وضعیت زنده‌اند).
 * S3 (پرچمِ `market.public_id`): نشانیِ پیشینِ دکانی که نشانی‌اش را عوض کرده ⇒
 * ۳۰۸ به همان مسیر با نشانیِ تازه (روش و بدنه می‌مانند). پرچمِ خاموش ⇒ همان ۴۰۴.
 */
const store = async (req, res, next) => {
  try {
    req.store = await sf.open(req.params.slug);
  } catch (err) {
    const moved = err && err.status === 404 ? await sf.movedTo(req.params.slug) : null;
    if (!moved) throw err;
    const location = `${req.baseUrl}${req.url.replace(/^\/[^/?]*/, `/${moved}`)}`;
    res.set('Cache-Control', 'no-store').location(location);
    return res.status(308).json({ error: { code: 'store_moved', message: 'نشانیِ این ویترین عوض شده است', slug: moved } });
  }
  res.set('Cache-Control', 'no-store');
  next();
};

const ticketOf = (req) => req.get('x-store-ticket') || '';
const sessionOf = (req) => req.get('x-store-session') || '';

/** حسابِ مشتری (نشستِ `X-Store-Session`) — یا ۴۰۱. */
const customer = async (req, res, next) => {
  const a = await customers.auth(sessionOf(req));
  if (!a) throw new ApiError(401, 'session_required', 'برای این کار وارد حسابِ خود شوید');
  req.customer = a.customer;
  req.session = a;
  next();
};

/**
 * S8 (پرچمِ `market.load`): پروفایل و نمای کالا داده‌ای همگانی‌اند ⇒ `no-cache` به‌جای `no-store`، تا
 * مرورگر با `ETag` ِ خودکارِ Express (`If-None-Match`) بازپرسی کند و ۳۰۴ ِ بی بدنه بگیرد. باز هم هر
 * بار با سرور سنجیده می‌شود (قیمت و وضعیت زنده می‌مانند). خاموش ⇒ همان `no-store`.
 */
const revalidate = async (req, res, next) => {
  if (await require('../lib/market-load').enabled()) {
    const authenticated = req.headers.authorization || req.headers['x-store-session'] || req.headers['x-store-ticket'];
    res.set('Cache-Control', authenticated ? 'private, no-cache' : 'no-cache');
  }
  next();
};

//  S3: شناسهٔ عمومیِ پایدار (`public_id`) و نشانیِ پیشین ⇐ تازه (۳۰۸ از `/:slug`) می‌مانند؛ درِ `GET /api/store?id=`
//  صدازننده نداشت (نه ویترین، نه بازارچه، نه برنامه) و برداشته شد (B15 ِ `docs/SECURITY-AUDIT-fa.md`)

router.get('/:slug', readLimit, store, revalidate, async (req, res) => {
  const [cats, status, delivery, seo, media, pid] = await Promise.all([
    sf.categories(req.store.shop_id, { hide: req.store.hide_out_of_stock === true }), sf.statusOf(req.store).then((st) => orderDesk.overlay(req.store.shop_id, st)), sfd.publicInfo(req.store),
    storeSeo.publicInfo(req.store), sfm.publicView(req.store), sf.publicIdOn(req.store.shop_id),
  ]);
  res.json({
    //  `payment`: «حساب‌پی» فقط با کلید + پرچمِ `pay.hesabpay` + اشتراکِ فعال (PAY-21)؛ وگرنه نقدِ هنگامِ تحویل
    store: views.pub('shop', {
      ...sf.profile(req.store, cats, status), payment: await pay.storefrontPayment(req.store.shop_id), delivery, media,
      ...(pid ? { publicId: req.store.public_id } : {}),
      //  shop.orders.subscribers_only روشن ⇒ `ordering` («سفارش می‌پذیرد؟»)؛ ثبت را `orders.create` می‌بندد. خاموش ⇒ کلید نیست (پاسخِ main)
      ...require('../lib/storefront-intake').orderingOf(req.store),
    }),
    verification: { available: await sf.verificationAvailable() },
    //  پیوندِ «بازارچه» فقط وقتی بازارچه باز است (پرچمِ `market.directory`)
    market: { available: await require('../lib/market').directoryOn() },
    //  WEB-13: «دیده‌شده‌های اخیر» (`recent.js`، فقط روی دستگاه) با پرچمِ `shop.storefront.recent`؛ خاموش ⇒ این کلید نیست
    ...((await orders.flagOf(req.store.shop_id, RECENT_FLAG)) ? { recent: true } : {}),
    //  فقط با پرچمِ روشن (E2E-MKT-02)؛ خاموش ⇒ همان پاسخِ پیشین، بی این کلید
    ...await featuresOf(req.store.shop_id, req.store),
    //  WEB-20: پیوندِ قابلِ پیش‌نمایشِ کالا فقط با پرچمِ `shop.storefront.seo`؛ خاموش ⇒ این کلید نیست
    ...(seo ? { seo } : {}),
    //  WEB-16: پهناهای srcset فقط وقتی سرور می‌سازدشان (`STORE_SIZES` + sharp)؛ وگرنه کلید نیست و کارت همان یک عکس
    ...(webp.sizesOn() ? { imageWidths: webp.WIDTHS } : {}),
  });
});

/** `features` فقط با پرچم‌های روشن؛ هیچ‌کدام ⇒ کلید نیست (پاسخِ پیشین) */
async function featuresOf(shopId, sf) {
  const f = {
    ...((await orders.flagOf(shopId, STOCK_LIST_FLAG)) ? { stockList: true } : {}),
    ...((await orders.flagOf(shopId, ADDRESS_EXTRA_FLAG)) ? { addressExtra: true } : {}),
    //  S33: Plus Code ِ پین زیرِ پینِ برگهٔ ثبت (`store/plus-code.js` ِ دیربار) با پرچمِ `shop.orders.plus_code`
    ...((await plusCode.flagOn(shopId)) ? { plusCode: true } : {}),
    //  WEB-11: ♥ و «فهرستِ خرید» ِ وب (`store/catalog.js`، روی همین دستگاه) با پرچمِ `shop.storefront.favorites`
    ...((await extras.favoritesOn(shopId)) ? { favorites: true } : {}),
    //  CHK-14: «با اسکناسِ … پرداخت می‌کنم» در فرمِ ثبتِ وب با پرچمِ `shop.orders.delivery_prefs` (همان درِ `delivery.cashTenderMinor`)
    ...((await require('../lib/delivery-prefs').flagOn(shopId)) ? { deliveryPrefs: true } : {}),
    //  CHK-15: «اگر کالایی نبود…» (کلی و قلم‌های کم‌موجود) در فرمِ ثبتِ وب (`store/line-prefs.js`) با همان پرچمِ `shop.orders.substitution` ِ ثبت
    ...((await require('../lib/order-substitution').flagOn(shopId)) ? { substitution: true } : {}),
    //  WEB-24: نمایشِ بنر در وب (`GET /:slug/banners`) با پرچمِ `shop.storefront.banners`
    ...((await extras.bannersOn(shopId)) ? { banners: true } : {}),
    //  WEB-07/10: فیلترِ کاتالوگ و «خبرم کن» ِ وب (`store/filters.js` ِ دیربار) با `shop.storefront.filters`/`.alerts`
    ...((await finder.flagOn(shopId)) ? { filters: true } : {}),
    ...((await require('../lib/storefront-alerts').flagOn(shopId)) ? { alerts: true } : {}),
    //  WEB-04: «تحویلِ تقریبی» در سبد و ثبت (`GET /:slug/eta`، `storefront-eta-store.js`) با پرچمِ `shop.storefront.eta`
    ...((await eta.flagOn(shopId)) ? { eta: true } : {}),
    //  NTF-09: نظرهای تأییدشده در ویترین (`store/reviews.js` ِ دیربار، `GET /:slug/reviews`) با پرچمِ `shop.orders.reviews`
    ...((await orders.flagOf(shopId, require('../lib/order-reviews').FLAG)) ? { reviews: true } : {}),
    //  AI-11: «جست‌وجو با عکس» ِ وب (`store/visual-search.js` ِ دیربار از catalog.js) با `shop.storefront.visual_search` و پرچمِ نمایه
    ...((await require('../lib/visual-search').storeFlagOn(shopId)) ? { visualSearch: true } : {}),
    //  CRM-13: «حسابِ من» (`/:slug/account/history`، `store/account.js`) با پرچمِ `shop.storefront.account_history`
    ...((await require('../lib/store-account-history').flagOn(shopId)) ? { accountHistory: true } : {}),
    //  CHK-01/09، WEB-14: «حسابِ من» ِ وب (همان درهای `/:slug/account…`)؛ سبدِ حساب (`accountCart`) فقط با `shop.storefront.cart` هم
    ...((await orders.flagOf(shopId, WEB_ACCOUNT_FLAG)) ? { webAccount: true, ...((await cart.flagOn(shopId)) ? { accountCart: true } : {}) } : {}),
    //  RET-11: «درخواست‌های برگشتِ من» در «سفارش‌های من» (`store/return-request.js` ِ دیربار از acct.js) با `shop.storefront.return_requests`
    ...((await require('../lib/order-return-requests').flagOn(shopId)) ? { returnRequests: true } : {}),
    //  SEC-10: «حذفِ داده‌های من در این دکان» در «حسابِ من» ِ وب (`store/erase.js` ِ دیربار از acct.js) با `shop.customer_erasure`
    ...((await erasure.flagOn(shopId)) ? { erasure: true } : {}),
    //  گفت‌وگو با دکان (`store/chat.js` ِ دیربار، `/:slug/chat/…`) با پرچمِ `shop.chat`
    ...((await require('../lib/shop-chat').flagOf(shopId)) ? { chat: true } : {}),
    //  CRM-09/CHK-08: عکسِ دروازه و یادداشتِ صوتیِ نشانیِ حساب (`/:slug/account/addresses/:id/media/:kind`) با `shop.storefront.address_media`
    ...((await addrMedia.flagOn(shopId)) ? { addressMedia: true } : {}),
    //  RPT-14: تپشِ بالای قیف (`POST /:slug/funnel/:step`، `storefront-funnel-store.js`) با پرچمِ `shop.orders.online_report`
    ...((await onlineReport.flagOf(shopId)) ? { funnel: true } : {}),
    //  PRD-17/27: گالریِ عکس‌های بیشترِ برگهٔ کالا (`store/gallery.js` ِ دیربار از product.js) با `shop.storefront.gallery` + `shop.image_bank`
    ...((await gallery.flagOn(shopId)) ? { gallery: true } : {}),
    //  ABUSE-01: «گزارشِ مشکل» ِ وب (`store/trust.js` ِ دیربار از catalog.js، درهای `/:slug/trust/…`) با پرچمِ `market.trust`
    ...((await require('../lib/market-trust').flagOf(shopId)) ? { trust: true } : {}),
    //  CHK-08 / ۴-۳: «انتخاب روی نقشه» (`store/pin-map.js` ِ دیربار) با `shop.storefront.map_pin` + `STORE_MAP_TILES` ِ سرور
    ...(await require('../lib/store-map').featureOf(shopId)),
  };
  //  S71: روش و مسئولِ هر تحویلی که این ویترین دارد (برگهٔ ثبت) با پرچمِ `shop.storefront.delivery_method`
  const dm = await require('../lib/order-delivery-method').storeMethods(sf);
  if (dm !== undefined) f.deliveryMethod = dm;
  return Object.keys(f).length ? { features: f } : {};
}

//  ── WEB-02: پرفروش‌ها و تازه‌ها (دادهٔ واقعی؛ نبود ⇒ خالی) ───────────
router.get('/:slug/highlights', readLimit, store, async (req, res) => {
  res.json(await sf.highlights(req.store.shop_id));
});

//  ── CHK-07/10: کدام ناحیه؟ (بی ذخیره، بی ژئوکدر؛ با خانهٔ ۳۰۰ متری) ──
router.get('/:slug/delivery', readLimit, locateLimit, store, async (req, res) => {
  res.json(await sfd.locate(req.store, req.query.lat, req.query.lng));
});

//  ── CHK-12: بازه‌های پیشِ رو — فقط «هست/پر/کم مانده» ─────────────────
router.get('/:slug/slots', readLimit, store, async (req, res) => {
  res.json(await sfd.publicSlots(req.store, String(req.query.fulfillment || '')));
});

//  ── CHK-10/S34: «وقتی به محلِ شما رسیدیم خبرم کن» ─────────────────────
//  ⛔ پرچمِ خاموشِ `shop.storefront.notify_area` (یا ناحیهٔ خاموش، یا ویترینِ بسته) ⇒
//  `next('route')` پیش از هر سقف و شماره: همان پاسخِ مسیرِ ناشناختهٔ main، بیت‌به‌بیت.
const areaStore = async (req, res, next) => {
  //  ویترینِ نبوده یا بسته (اشتراکِ منقضی/معلق/لغو) ⇒ همان ۴۰۴ `store_not_found` ِ درهای دیگرِ ویترین (SUB-10)،
  //  پیش از سنجشِ شماره؛ پرچمِ خاموش ⇒ این در نیست.
  const s = await sf.open(req.params.slug);
  if (!(await areas.flagOn(s.shop_id))) return next('route');
  req.store = s;
  res.set('Cache-Control', 'no-store');
  next();
};
//  مشتریِ تأییدشده (ایمیل): بلیتِ همین چند روز یا نشستِ حساب — همان که دکان با آن خبر می‌دهد
const verified = async (req, res, next) => {
  const email = await sf.verifiedEmail(ticketOf(req), sessionOf(req));
  if (!email) throw new ApiError(401, 'verification_required', 'برای «خبرم کن»، ایمیلِ خود را با کد تأیید کنید');
  req.verifiedKey = email;
  next();
};

router.post('/:slug/area-request', areaStore, checkoutLimit, verified, async (req, res) => {
  const out = await areas.request(req.store, req.verifiedKey, req.body);
  res.status(out.created ? 201 : 200).json({ request: out.request });
});

//  پس گرفتنِ رضایت — تکرارش همان پاسخ
router.delete('/:slug/area-request', areaStore, checkoutLimit, verified, async (req, res) => {
  res.json(await areas.withdraw(req.store, req.verifiedKey));
});

//  نسخهٔ خواندنی (`DATABASE_REPLICA_URL`، پیش‌فرض خاموش): فقط کاتالوگ/دسته/جست‌وجوی همین مسیر (`lib/read-replica.js`)
router.get('/:slug/products', readLimit, store, replicaReads, async (req, res) => {
  const out = req.query.ids !== undefined
    ? await sf.catalogByIds(req.store.shop_id, req.query.ids)
    : await sf.catalog(req.store.shop_id, {
      q: req.query.q, category: req.query.category, cursor: req.query.cursor, limit: req.query.limit, sort: req.query.sort,
      contactPhone: req.store.contact_phone,
      //  WEB-07: برند، قیمت، موجود بودن و مشخصه (پرچمِ خاموشِ `shop.storefront.filters` ⇒ null و همان پاسخ)؛
      //  WEB-09: «ناموجود را پنهان کن» ِ دکان (مهاجرتِ ۲۴۰؛ خاموش ⇒ همان). `?ids=` (سبد) و صفحهٔ کالا راستش را می‌گیرند.
      filters: finder.hiding(await finder.parse(req.store.shop_id, req.query), req.store.hide_out_of_stock === true),
    });
  //  RPT-14: صفحهٔ نخستِ جست‌وجوی بی‌نتیجه شمرده می‌شود (فقط با پرچمِ گزارش؛ خطا جواب را خراب نمی‌کند)
  if (req.query.ids === undefined && !req.query.cursor && req.query.q && !out.items.length) {
    await onlineReport.noteMiss(req.store.shop_id, req.query.q);
  }
  //  ۳۲.۳: با پرچمِ `shop.catalog` وضعیتِ موجودی از دفترِ سرور (#263)؛ خاموش ⇒ null
  //  و همان «در حال بررسی». موجودیِ نامعلوم/کهنه هرگز «موجود» نیست (`badgeOf`).
  const stock = out.items.length
    ? await require('../lib/catalog').publicStock(req.store.shop_id, out.items.map((p) => p.id)) : null;
  if (stock) out.items = out.items.map((p) => ({ ...p, stock: stock.get(p.id) || p.stock }));
  res.json({ ...out, items: views.pubList('product', out.items) });
});

//  ── WEB-08: صفحهٔ کالا ───────────────────────────────────────────────
router.get('/:slug/products/:id', readLimit, store, revalidate, async (req, res) => {
  res.json(await sf.productDetail(req.store.shop_id, req.params.id));
});

/** عکس: `display` برای صفحهٔ کالا، `thumb` برای کارت (WEB-16)، `zoom` برای بزرگ‌نمایی (IMG-11). */
const webp = require('../lib/store-webp');
const picture = (size) => async (req, res) => {
  const p = await sf.photo(req.store.shop_id, req.params.id, size);
  if (!p) {
    //  IMG-11: «zoom نیست» امروز ممکن است فردا باشد (پرچم، ساختِ نخست) ⇒ هرگز در کش نماند
    if (size === 'zoom') res.set('Cache-Control', 'no-store');
    throw notFound('عکس نیست', 'photo_not_found');
  }
  const etag = `"${p.hash}"`;
  //  پاسخ‌های JSON ِ ویترین کش نمی‌شوند؛ عکس با ETag ِ محتوا می‌شود. IMG-12: `?v=` (همان `photoVersion` ِ کالا)
  //  فقط وقتی همین عکسی است که سرو می‌شود یک روز می‌ماند — عکسِ تازه نشانیِ تازه دارد؛ یک روز (نه immutable، مثلِ
  //  M3) تا برداشتن/پنهان کردن دیر یا زود به کشِ مشترک هم برسد. بی `v` یا `v` ِ کهنه (پیوند، سبد، SEO) ⇒ همان
  //  عکسِ امروز با ۵ دقیقه، پس هیچ نشانیِ پیشینی نمی‌شکند و هیچ نشانی‌ای عکسِ دیگری را به‌درازا نگه نمی‌دارد.
  res.set('Cache-Control', p.tag && req.query.v === p.tag ? 'public, max-age=86400' : 'public, max-age=300');
  //  WEB-16 / ۴-۲: AVIF (`STORE_AVIF`) یا WebP (`STORE_WEBP`) فقط با `sharp` و همان `Accept` (`lib/store-webp.js`)؛ وگرنه همان امروز
  if (webp.available()) {
    res.set('Vary', 'Accept');
    //  نخستین قالبِ ساخته‌شده (AVIF ِ بیش از سقفِ پیکسل یا سرِ پر ⇒ WebP)؛ ⛔ بدنهٔ خالی هرگز — همان اصل
    //  WEB-16 srcset: `?w=` فقط پهنای مجاز با `STORE_SIZES` (`widthOf`)؛ بی قالبِ پذیرفته همان پهنا به JPEG
    const width = webp.widthOf(req.query.w);
    const list = webp.formats(req.get('accept'));
    for (const fmt of width ? [...list, null] : list) {
      const w = await webp.encodedOf(p.data, p.hash, size, fmt, width);
      if (!w || !w.length) continue;
      const wtag = `"${p.hash}${width ? `-w${width}` : ''}-${fmt || 'jpeg'}"`;
      res.set('ETag', wtag);
      if (req.get('if-none-match') === wtag) return res.status(304).end();
      return res.type(`image/${fmt || 'jpeg'}`).send(w);
    }
  }
  res.set('ETag', etag);
  if (req.get('if-none-match') === etag) return res.status(304).end();
  res.type(p.mime || sniff(p.data) || 'application/octet-stream').send(p.data);
};
//  ── M3: لوگو و تصویرِ سر — فقط نسخهٔ جاری. نشانی نسخه‌دار است ولی کشِ عمومی
//  یک روز می‌ماند (نه immutable) تا «برداشتنِ» عکس دیر یا زود به همه برسد ──
router.get('/:slug/media/:kind/:version', readLimit, store, async (req, res) => {
  const kind = String(req.params.kind);
  const f = sfm.KINDS.includes(kind) && await sfm.flagOn(req.store.shop_id)
    ? await sfm.file(req.store.shop_id, kind, req.params.version, { onlyCurrent: true }) : null;
  if (!f) throw notFound('عکس نیست', 'media_not_found');
  res.set('Cache-Control', 'public, max-age=86400');
  res.set('ETag', `"${f.hash}"`);
  res.set('X-Content-Type-Options', 'nosniff');
  if (req.get('if-none-match') === `"${f.hash}"`) return res.status(304).end();
  res.type(f.mime).send(f.data);
});
router.get('/:slug/products/:id/photo', readLimit, store, picture('display'));
router.get('/:slug/products/:id/thumb', readLimit, store, picture('thumb'));
//  IMG-11: نسخهٔ بزرگ برای بزرگ‌نمایی (پرچمِ خاموشِ `image_bank.zoom` + `sharp`؛ نبود ⇒ ۴۰۴ و کلاینت همان display را بزرگ می‌کند)
router.get('/:slug/products/:id/zoom', readLimit, store, picture('zoom'));
//  ── PRD-17/27 (تصمیمِ ۴-۲۲): گالریِ عکس‌های بیشترِ کالا — پشتِ `shop.storefront.gallery` + `shop.image_bank` (شرح: lib/storefront-gallery.js)
router.get('/:slug/products/:id/gallery', readLimit, store, async (req, res) => {
  const g = await gallery.list(req.store.shop_id, req.params.id);
  if (!g) throw notFound('گالری نیست', 'gallery_not_found');
  res.set('Cache-Control', 'no-store').json(g);
});
router.get('/:slug/products/:id/gallery/:tag/:size', readLimit, store, async (req, res) => {
  const f = await gallery.file(req.store.shop_id, req.params.id, req.params.tag, req.params.size);
  if (!f) throw notFound('عکس نیست', 'photo_not_found');
  //  نشانی با tag ِ (عکس، نسخه) ⇒ نسخهٔ تازه نشانیِ تازه؛ یک روز (نه immutable) تا «برداشتن» دیر یا زود به کشِ مشترک برسد
  res.set('Cache-Control', 'public, max-age=86400');
  res.set('ETag', `"${f.hash}"`);
  res.set('X-Content-Type-Options', 'nosniff');
  if (req.get('if-none-match') === `"${f.hash}"`) return res.status(304).end();
  res.type(f.mime).send(f.data);
});

//  ── ۲۳: تأییدِ ایمیل پیش از ثبتِ سفارش (کد فقط به ایمیل؛ «فقط ایمیل») ──
router.post('/:slug/verify/start', sendCodeLimit, store, async (req, res) => {
  res.json(await sf.startVerification(req.body, { ip: clientIp(req), shopId: req.store.shop_id }));
});

router.post('/:slug/verify/check', codeLimit, store, async (req, res) => {
  res.json(await sf.checkVerification(req.body));
});

//  ── ثبت: فقط از راهِ `orders.create` با کلیدِ یکتایی (CHK-19) ───────
router.post('/:slug/checkout', checkoutLimit, store, async (req, res) => {
  const key = orders.clientKeyOf(req);
  //  ORD-08/09: توقفِ موقتِ سفارش‌گیری ⇒ ۴۰۹ `store_paused` (تکرارِ سفارشِ پیشین آزاد)
  //  S30: «توقف هنگامِ قطع» ِ میز ⇒ ۴۰۹ `store_offline` برای سفارشِ فوری (زمان‌بندی‌شده آزاد)
  await orderDesk.guardCheckout(req.store.shop_id, key, undefined, { sf: req.store, body: req.body });
  let out;
  try {
    out = await sf.checkout(req.store, { key, body: req.body, ticket: ticketOf(req), session: sessionOf(req), ip: clientIp(req) });
  } catch (err) {
    //  RSK-07: سقفِ شماره (lib/order-rate) — کِی دوباره
    if (err && err.retryAfter) res.set('Retry-After', String(err.retryAfter));
    throw err;
  }
  //  MKT-11: سفارش ⇐ پیوندِ کمپین (`campaign` ِ بدنه، همان `?c=` ِ پیوند). بی‌صدا و
  //  پس از ثبت: کدِ نادرست یا شکستِ این‌جا سفارش را نه می‌بندد و نه عوض می‌کند.
  await campaigns.attribute(req.store, out.orderId, req.body && req.body.campaign)
    .catch((err) => console.error('[campaigns] attribute', err.message));
  //  CRM-09/CHK-08: سفارش ⇐ نشانیِ نام‌دارِ همان حساب (`address.savedId`)، برای عکسِ دروازه و یادداشتِ صوتی؛ بی‌صدا
  await addrMedia.linkOrder(req.store.shop_id, out.orderId, sessionOf(req), req.body)
    .catch((err) => console.error('[address-media] link', err.message));
  if (out.replayed) {
    res.set('Idempotent-Replayed', 'true');
    return res.status(200).json({ order: out.order, replayed: true });
  }
  //  ORD-05: زمان‌سنجِ قبول — فقط اگر دکان همین لحظه می‌پذیرد (سفارشِ «بعداً» نه).
  //  شکستش سفارش را پس نمی‌گیرد؛ فقط این سفارش بی زمان‌سنج می‌ماند.
  await orderTimeout.arm(req.store, out.orderId, { at: out.order.createdAt })
    .catch((err) => console.error('[order-timeout] arm', err.message));
  //  ORD-04 قبولِ خودکار و ORD-09 سنجشِ توقف (پرچمِ `shop.orders.desk`)؛ شکست سفارش را پس نمی‌گیرد
  await orderDesk.afterOrder(req.store, out.orderId).catch((err) => console.error('[order-desk] after', err.message));
  await audit.log({
    shopId: req.store.shop_id, actorType: 'customer', action: 'order.create',
    targetType: 'online_order', targetId: out.orderId,
    detail: { orderNo: out.order.orderNo, source: 'storefront', totalMinor: out.order.totalMinor },
    ip: clientIp(req),
  });
  res.status(201).json({ order: out.order });
});

router.get('/:slug/orders', readLimit, store, async (req, res) => {
  res.json({ orders: await sf.myOrders(req.store, ticketOf(req), sessionOf(req)) });
});

router.get('/:slug/orders/:token', readLimit, store, async (req, res) => {
  //  همان نمای پیگیری که هر کارِ مشتری روی سفارش هم با آن پاسخ می‌دهد (`lib/store-order-view.js`)
  res.json({ order: await orderView.customerOrder(req.store, req.params.token) });
});

/**
 * PAY-21: پرداختِ سفارشِ ویترین با حساب‌پی — توکنِ پیگیری همان اجازه است؛ مبلغ و نشانیِ بازگشت را
 * سرور می‌سازد. پاسخ فقط نشانیِ صفحهٔ حساب‌پی است؛ «پرداخت شد» فقط با وب‌هوک و تأییدِ دوم، هرگز با
 * برگشتِ مرورگر (صفحهٔ پیگیری وضعیت را از همین سرور می‌خواند).
 */
router.post('/:slug/orders/:token/pay', checkoutLimit, store, async (req, res) => {
  await sf.track(req.store, req.params.token);   // توکنِ درست و سفارشِ همین ویترین — وگرنه ۴۰۴
  const orderId = sf.orderIdOf(req.store.shop_id, req.params.token);
  await flow.guardOnlinePay(req.store.shop_id, orderId);   //  ۴۰۹ `order_not_accepted` / `order_invoiced`
  const base = String(config.serverUrl || '').trim().replace(/\/+$/, '');
  const page = base ? `${base}/store/${encodeURIComponent(req.store.slug)}`
    : `https://${req.store.slug}.${config.storefront.domain}/`;
  let out;
  try {
    out = await pay.createForStorefront(req.store.shop_id, orderId, {
      key: req.get('idempotency-key') || '', returnUrl: `${page}#/o/${encodeURIComponent(req.params.token)}`,
      description: String(req.store.title || '').slice(0, 100),
    });
  } catch (err) {
    if (err && err.code === 'provider_unavailable') {
      return res.status(502).json({ error: { code: err.code, message: err.message } });
    }
    throw err;
  }
  const p = out.intent;
  res.status(out.created ? 201 : 200).json({
    payment: { status: p.status, checkoutUrl: p.checkoutUrl, expiresAt: p.expiresAt, amountMinor: p.amountMinor, currency: p.currency },
  });
});

//  WEB-12: «خریدِ دوباره» — همان توکنِ پیگیری؛ فقط خواندن
router.get('/:slug/orders/:token/reorder', readLimit, store, async (req, res) => {
  res.json(await sf.reorder(req.store, req.params.token));
});

//  ── حسابِ مشتری (۲۳، CHK-01/02/09، S134/S138/S140) ───────────────────
//  ساختن یا ورود فقط با بلیتِ «ایمیل تأیید شد» که همین چند دقیقه پیش صادر شده
//  (نه هر بلیتِ ۱۴ روزه) — وگرنه یک بلیت هر چند نشستِ ۱۸۰ روزه می‌ساخت
router.post('/:slug/account', checkoutLimit, store, async (req, res) => {
  const email = await sf.verifiedEmailOfTicket(ticketOf(req), { maxAgeMs: config.storefront.accountTicketMaxMs });
  if (!email) throw new ApiError(401, 'verification_required', 'برای ورود به حساب، همین حالا ایمیلِ خود را با کد تأیید کنید');
  const out = await customers.signIn(email, { name: req.body && req.body.name });
  await audit.log({
    shopId: req.store.shop_id, actorType: 'customer', action: 'store_customer.sign_in',
    targetType: 'store_customer', targetId: out.customer.id, detail: {}, ip: clientIp(req),
  });
  res.status(201).json({ session: out.token, expiresAt: out.expiresAt, customer: out.customer });
});

router.get('/:slug/account', readLimit, store, customer, async (req, res) => {
  res.json({
    customer: customers.view(req.customer), expiresAt: req.session.expiresAt,
    addresses: await customers.addresses(req.customer, await pinOpt(req)),
  });
});

router.put('/:slug/account', checkoutLimit, store, customer, async (req, res) => {
  res.json({ customer: await customers.rename(req.customer, req.body) });
});

router.delete('/:slug/account', checkoutLimit, store, customer, async (req, res) => {
  const out = await customers.remove(req.customer);
  await audit.log({
    shopId: req.store.shop_id, actorType: 'customer', action: 'store_customer.delete',
    targetType: 'store_customer', targetId: req.customer.id, detail: {}, ip: clientIp(req),
  });
  res.json(out);
});

//  SEC-10: حذفِ دادهٔ شخصیِ خودِ مشتری در **همین** دکان (`lib/customer-erasure.js`)؛ حساب می‌ماند
//  (پاک کردنش همان `DELETE /:slug/account`). پرچمِ `shop.customer_erasure` خاموش یا نشانیِ ناشناس ⇒
//  `next('route')`، همان پاسخِ امروز. اجرای واقعی بلیتِ تازهٔ «ایمیل تأیید شد» ِ **همان** ایمیلِ حساب
//  می‌خواهد؛ `dryRun: true` فقط شمارش‌ها (بی نوشتن).
const erasureOn = async (req, res, next) => {
  next((await erasure.flagOnSlug(req.params.slug)) ? undefined : 'route');
};
router.post('/:slug/account/erase', checkoutLimit, erasureOn, store, customer, async (req, res) => {
  const dryRun = req.body && req.body.dryRun === true;
  if (!dryRun) {
    const email = await sf.verifiedEmailOfTicket(ticketOf(req), { maxAgeMs: config.storefront.accountTicketMaxMs });
    if (!email) throw new ApiError(401, 'verification_required', 'برای حذفِ داده‌ها، همین حالا ایمیلِ خود را با کد تأیید کنید');
    if (email !== req.customer.email) {
      throw new ApiError(403, 'email_mismatch', 'کدِ تأیید باید برای همان ایمیلِ این حساب باشد');
    }
  }
  res.json(await erasure.erase(req.store.shop_id, erasure.targetOfCustomer(req.customer), { dryRun, by: 'customer' }));
});

router.post('/:slug/account/logout', checkoutLimit, store, async (req, res) => {
  res.json(await customers.signOut(sessionOf(req)));
});

//  «خروج از همه‌جا»: همهٔ نشست‌های حساب + همهٔ بلیت‌های ایمیلش
router.post('/:slug/account/logout-all', checkoutLimit, store, customer, async (req, res) => {
  const out = await customers.signOutAll(req.customer);
  await audit.log({
    shopId: req.store.shop_id, actorType: 'customer', action: 'store_customer.sign_out_all',
    targetType: 'store_customer', targetId: req.customer.id, detail: { sessions: out.signedOut }, ip: clientIp(req),
  });
  res.json(out);
});

//  §۲۳.۴ ⇐ «فقط ایمیل» (۱۴۰۵/۰۸/۲۳) — درهای حساب پشتِ پرچمِ `shop.storefront.web_account` (`store/phone.js` ِ دیربار از acct.js
//  و «حسابِ من» ِ برنامهٔ خرید). ⛔ پرچمِ خاموش ⇒ `next('route')` پیش از سقف و نشست: همان درِ ناشناخته.
//   • `POST /:slug/account/phone` — شمارهٔ تماس برای پیک: فقط نشستِ همین حساب؛ بی کد، فقط شکل؛ "" ⇒ پاک. (کدِ پیامکیِ
//     شمارهٔ نو ِ دیروز ⇐ به‌جایش همین ویرایشِ ساده.) تکرار ⇒ ۲۰۰ ِ `unchanged`.
//   • `POST /:slug/account/email` — تغییرِ ایمیل (یا وصلِ نخستینِ ایمیل به حسابِ کهنهٔ فقط‌شماره): دو اثبات — نشستِ
//     همین حساب و بلیتِ **تازهٔ** ایمیلِ نو (کدِ همان `verify/start|check`، ≤ `accountTicketMaxMs`) که با `email` ِ بدنه
//     یکی است. «حسابِ دیگری دارد» فقط پس از کد (به دارندهٔ همان ایمیل)؛ تکرار یا هم‌زمانی ⇒ ۲۰۰ ِ `unchanged`.
//     سفارش‌های پیشین در «سفارش‌های من» می‌مانند (`store_customer_id`).
const phoneStore = async (req, res, next) => {
  const s = await sf.open(req.params.slug);
  if (!(await orders.flagOf(s.shop_id, WEB_ACCOUNT_FLAG))) return next('route');
  req.store = s;
  res.set('Cache-Control', 'no-store');
  next();
};
router.post('/:slug/account/phone', phoneStore, checkoutLimit, customer, async (req, res) => {
  const out = await customers.setContactPhone(req.customer, req.body && req.body.phone);
  if (!out.unchanged) {
    await audit.log({
      shopId: req.store.shop_id, actorType: 'customer', action: 'store_customer.contact_phone',
      targetType: 'store_customer', targetId: req.customer.id, detail: { cleared: !out.customer.phone }, ip: clientIp(req),
    });
  }
  res.json(out.unchanged ? { customer: out.customer, unchanged: true } : { customer: out.customer });
});

router.post('/:slug/account/email', phoneStore, checkoutLimit, customer, async (req, res) => {
  const want = validEmail(req.body && req.body.email, { required: true });
  const email = await sf.verifiedEmailOfTicket(ticketOf(req), { maxAgeMs: config.storefront.accountTicketMaxMs });
  if (!email || email !== want) {
    throw new ApiError(401, 'verification_required', 'ایمیلِ تازه را همین حالا با کد تأیید کنید');
  }
  let out;
  try {
    out = await customers.changeEmail(req.customer, req.session.sessionId, email);
  } catch (err) {
    if (!err || err.code !== 'same_email') throw err;
    const a = await customers.auth(sessionOf(req));
    if (!a) throw new ApiError(401, 'session_required', 'برای این کار وارد حسابِ خود شوید');
    return res.json({ customer: customers.view(a.customer), sessionsRevoked: 0, unchanged: true });
  }
  await audit.log({
    shopId: req.store.shop_id, actorType: 'customer', action: out.linked ? 'store_customer.email_linked' : 'store_customer.email_change',
    targetType: 'store_customer', targetId: req.customer.id,
    detail: { orders: out.orders, conversations: out.conversations, sessionsRevoked: out.sessionsRevoked }, ip: clientIp(req),
  });
  res.json({ customer: out.customer, sessionsRevoked: out.sessionsRevoked, ...(out.linked ? { linked: true } : {}) });
});

router.get('/:slug/account/orders', readLimit, store, customer, async (req, res) => {
  res.json(await sf.ordersOfCustomer(req.store, { email: req.customer.email || '', customerId: req.customer.id },
    { cursor: req.query.cursor, limit: req.query.limit }));
});

router.get('/:slug/account/addresses', readLimit, store, customer, async (req, res) => {
  const list = await customers.addresses(req.customer, await pinOpt(req));
  //  CRM-09: `media: {gatePhoto, voiceNote}` فقط با پرچمِ `shop.storefront.address_media`
  if (!(await addrMedia.flagOn(req.store.shop_id))) return res.json({ addresses: list });
  res.json({ addresses: await addrMedia.withMedia(req.customer, list), mediaLimits: addrCore.caps() });
});

router.post('/:slug/account/addresses', checkoutLimit, store, customer, async (req, res) => {
  res.status(201).json({ address: await customers.addAddress(req.customer, req.body, await pinOpt(req)) });
});

router.put('/:slug/account/addresses/:id', checkoutLimit, store, customer, async (req, res) => {
  res.json({ address: await customers.updateAddress(req.customer, req.params.id, req.body, await pinOpt(req)) });
});

router.delete('/:slug/account/addresses/:id', checkoutLimit, store, customer, async (req, res) => {
  res.json(await customers.removeAddress(req.customer, req.params.id));
});

//  ── CRM-09: عکسِ دروازه و یادداشتِ صوتیِ نشانیِ حساب (`lib/store-address-media.js`، طراحیِ مشترکِ `lib/address-media.js`؛
//  پرچمِ خاموش ⇒ ۴۰۴). بدنهٔ بزرگ‌تر از سقف پیش از خواندن ۴۱۳.
const addrMediaOn = async (req, res, next) => {
  if (!(await addrMedia.flagOn(req.store.shop_id))) throw notFound('این بخش در این ویترین نیست', 'address_media_disabled');
  next();
};

router.put('/:slug/account/addresses/:id/media/:kind', checkoutLimit, store, customer, addrMediaOn, addrCore.rawBody, async (req, res) => {
  const out = await addrMedia.put(req.customer, req.params.id, req.params.kind, req.body);
  res.status(out.replaced ? 200 : 201).json(out);
});

router.get('/:slug/account/addresses/:id/media/:kind', readLimit, store, customer, addrMediaOn, async (req, res) => {
  addrCore.send(res, await addrMedia.get(req.customer, req.params.id, req.params.kind));
});

router.delete('/:slug/account/addresses/:id/media/:kind', checkoutLimit, store, customer, addrMediaOn, async (req, res) => {
  res.json(await addrMedia.remove(req.customer, req.params.id, req.params.kind));
});

//  ── WEB-11: علاقه‌مندی‌های حسابِ مشتری (پرچمِ خاموشِ `shop.storefront.favorites` ⇒ ۴۰۴) ──
const favoritesOn = async (req, res, next) => {
  if (!(await extras.favoritesOn(req.store.shop_id))) throw notFound('این بخش در این ویترین نیست', 'favorites_disabled');
  next();
};

router.get('/:slug/account/favorites', readLimit, store, customer, favoritesOn, async (req, res) => {
  res.json(await extras.favorites(req.store.shop_id, req.customer));
});

router.put('/:slug/account/favorites/:productId', syncLimit, store, customer, favoritesOn, async (req, res) => {
  res.json(await extras.addFavorite(req.store.shop_id, req.customer, req.params.productId));
});

router.delete('/:slug/account/favorites/:productId', syncLimit, store, customer, favoritesOn, async (req, res) => {
  res.json(await extras.removeFavorite(req.store.shop_id, req.customer, req.params.productId));
});

//  WEB-11: «فهرستِ خرید» ِ حساب (`lib/store-shopping-list.js`) — همان پرچمِ ♥؛ نوشتن با نسخهٔ دیده‌شده، تکرار بی‌اثر
router.get('/:slug/account/shopping-list', readLimit, store, customer, favoritesOn, async (req, res) => {
  res.json({ list: await shoppingList.get(req.store, req.customer) });
});

router.put('/:slug/account/shopping-list', syncLimit, store, customer, favoritesOn, async (req, res) => {
  res.json({ list: await shoppingList.replace(req.store, req.customer, req.body) });
});

//  فهرستِ همین دستگاه پس از ورود — تکرارش اثرِ دوم ندارد
router.post('/:slug/account/shopping-list/merge', syncLimit, store, customer, favoritesOn, async (req, res) => {
  res.json({ list: await shoppingList.merge(req.store, req.customer, req.body) });
});

//  ── WEB-24: بنرهای همین لحظه برای ناحیهٔ مشتری (پرچمِ خاموشِ `shop.storefront.banners` ⇒ ۴۰۴) ──
router.get('/:slug/banners', readLimit, store, async (req, res) => {
  if (!(await extras.bannersOn(req.store.shop_id))) throw notFound('این بخش در این ویترین نیست', 'banners_disabled');
  res.json({ banners: await extras.activeBanners(req.store.shop_id, { zone: req.query.zone }) });
});

//  ── CHK-03: سبدِ ماندگارِ حساب روی سرور (S140) ─────────────────────
//  ⛔ ویترینِ نبوده یا بسته (اشتراکِ منقضی/معلق/لغو) ⇒ همان ۴۰۴ `store_not_found` ِ درهای دیگرِ ویترین
//  (SUB-10، مثلِ #684)، پیش از نشست؛ پرچمِ خاموشِ `shop.storefront.cart` ⇒ `next('route')`: این در نیست.
const cartStore = async (req, res, next) => {
  const s = await sf.open(req.params.slug);
  if (!(await cart.flagOn(s.shop_id))) return next('route');
  req.store = s;
  res.set('Cache-Control', 'no-store');
  next();
};

router.get('/:slug/account/cart', cartStore, readLimit, customer, async (req, res) => {
  res.json({ cart: await cart.get(req.store, req.customer) });
});

//  جایگزینیِ کامل با نسخهٔ دیده‌شده؛ فهرستِ خالی = خالی کردن (پس از ثبتِ سفارش هم)
router.put('/:slug/account/cart', cartStore, syncLimit, customer, async (req, res) => {
  res.json({ cart: await cart.replace(req.store, req.customer, req.body) });
});

//  سبدِ مهمانِ همین مرورگر پس از ورود — تکرارش اثرِ دوم ندارد
router.post('/:slug/account/cart/merge', cartStore, syncLimit, customer, async (req, res) => {
  res.json({ cart: await cart.merge(req.store, req.customer, req.body) });
});

router.post('/:slug/orders/:token/cancel', checkoutLimit, store, async (req, res) => {
  const out = await sf.cancel(req.store, req.params.token);
  res.json({ ...out, order: await orderView.customerOrder(req.store, req.params.token) });
});

//  CHK-24: ویرایشِ دستورِ تحویل تا پیش از ارسال (پرچمِ خاموشِ `shop.orders.delivery_prefs`)
router.post('/:slug/orders/:token/delivery', checkoutLimit, store, async (req, res) => {
  const P = require('../lib/delivery-prefs');
  const out = await P.editByToken(req.store, req.params.token, req.body);
  const prefs = await P.customerPrefs(req.store.shop_id, sf.orderIdOf(req.store.shop_id, req.params.token));
  if (prefs !== undefined) out.order.deliveryPrefs = prefs;
  res.json(out);
});

/** خطایی که دادهٔ همراه دارد (برگهٔ قیمتِ تازه، کالای ناموجود، …) — همه‌اش برود. */
// eslint-disable-next-line no-unused-vars
router.use((err, req, res, next) => {
  if (!err || !err.data || err.expose !== true) return next(err);
  res.status(err.status).json({ error: { code: err.code, message: err.message, ...err.data } });
});

module.exports = router;
