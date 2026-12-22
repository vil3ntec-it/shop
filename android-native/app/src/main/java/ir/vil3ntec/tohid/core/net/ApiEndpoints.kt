package ir.vil3ntec.tohid.core.net

/**
 *  مسیرهای API — همه در یک جا.
 *
 *  هیچ رشتهٔ مسیری جای دیگری در برنامه نوشته نمی‌شود. تا دیروز مسیرها
 *  داخلِ `ServerClient` پخش بودند و `/api/v1/` بیست‌وچند بار تکرار شده
 *  بود؛ یعنی رفتن به `v2` یعنی بیست‌وچند ویرایش و یکی‌اش حتماً فراموش
 *  می‌شد. حالا نسخه در `ApiConfig.API_VERSION` است و اینجا فقط مسیرِ
 *  بعد از آن نوشته می‌شود.
 *
 *  هر مسیری که اینجا نیست، صدا زده نمی‌شود. اگر قابلیتی مسیرِ تازه لازم
 *  دارد، اول قرارِ API نوشته می‌شود و بعد اینجا یک خط اضافه می‌شود — نه
 *  اینکه یک صفحه برای خودش نشانی بسازد.
 */
object ApiEndpoints {

  /* ------------------------------ عمومی ------------------------------ */

  const val HEALTH = "/health"

  /** تنظیماتِ باز سرور: کدام راهِ ورود روشن است، کمینهٔ نسخه، … */
  const val CONFIG = "/config"
  const val PLANS = "/plans"

  /** گزارشِ خطای برنامه — با اجازهٔ کاربر (بندِ ۲۰.۸). توکن اختیاری است. */
  const val ERRORS = "/errors"

  /** LOC-04: جدولِ تعطیلاتِ رسمی — بی‌توکن، روزی یک بار (`ShopDayChoice.refreshHolidays`) */
  object Calendar {
    const val HOLIDAYS = "/calendar/holidays"
  }

  /** POS-04: فهرستِ مرکزیِ مترادف برای جست‌وجوی صندوق — بی‌توکن، روزی یک بار (`TillSynonyms.refresh`) */
  object Search {
    const val SYNONYMS = "/search/synonyms"
  }

  /* ------------------------------ ورود ------------------------------ */

  object Auth {
    const val REGISTER = "/auth/register"
    const val LOGIN = "/auth/login"
    //  ورود شاگرد فقط با کد — نه ایمیل، نه شماره، نه رمز
    const val STAFF = "/auth/staff"
    /** رازِ دستگاهِ شاگرد برای نشستِ بازی که پیش از ۲.۱۴.۵ وارد شد (`AuthRepository.ensureStaffDeviceKey`) */
    const val STAFF_DEVICE_KEY = "/auth/staff/device-key"
    const val GOOGLE = "/auth/google"
    const val GOOGLE_LINK_CODE = "/auth/google/link-code"
    //  ورود با اپل (فقط آیفون): nonce ِ یک‌بارمصرفِ سرور ⇐ پنجرهٔ اپل ⇐ توکن + nonce
    const val APPLE_NONCE = "/auth/apple/nonce"
    const val APPLE = "/auth/apple"
    const val APPLE_LINK_CODE = "/auth/apple/link-code"
    const val REFRESH = "/auth/refresh"
    const val LOGOUT = "/auth/logout"
    /** AUTH-06: «خروج از همهٔ دستگاه‌ها» ِ خودِ کاربر — همهٔ نشست‌های همین حساب در همین بخش (تأییدِ دوبارهٔ ورود در سرور) */
    const val LOGOUT_ALL = "/auth/logout-all"
    const val OTP_REQUEST = "/auth/otp/request"
    const val OTP_VERIFY = "/auth/otp/verify"
    const val PASSWORD = "/auth/password"
    //  تأییدِ دوبارهٔ هویت پیش از کارِ حساس (بندِ ۲۱.۱ — سرور: `lib/reauth.js`)
    const val REAUTH = "/auth/reauth"
    //  کدِ تأییدِ دوباره به ایمیل/شمارهٔ خودِ حساب — برای حسابِ بی‌رمز
    const val REAUTH_CODE = "/auth/reauth/code"
    const val PASSWORD_FORGOT = "/auth/password/forgot"
    const val PASSWORD_RESET = "/auth/password/reset"

    /*
     *  ثبت‌نامِ سه‌مرحله‌ای — فقط با ایمیل.
     *
     *  شماره‌ی موبایل از این مسیر برداشته شد؛ قرارِ صاحب مخزن این بود.
     *  سه پله: نام و ایمیل و رمز، بعد کدِ شش‌رقمیِ همان ایمیل، بعد
     *  لوکیشن و پذیرشِ شرایط. حساب در پلهٔ سوم ساخته می‌شود، نه زودتر.
     */
    const val REGISTER_START = "/auth/register/start"
    const val REGISTER_VERIFY = "/auth/register/verify"
    const val REGISTER_COMPLETE = "/auth/register/complete"

    /*
     *  ورود با کدِ شش‌رقمیِ ایمیلی — قراردادِ `docs/LOGIN-fa.md`.
     *
     *  ⚠️ `{app}` همان `AppConfig.appId` است و داخلِ خودِ هشِ کد
     *  می‌نشیند: کدِ یک برنامه در برنامهٔ دیگر بی‌معناست.
     */
    fun requestCode(app: String) = "/auth/$app/request-code"
    fun requestStatus(app: String, requestId: String) =
      "/auth/$app/request-status?request_id=$requestId"
    fun verifyCode(app: String) = "/auth/$app/verify"
  }

  /* --------------------------- Sync v1 (بندِ ۲۰) --------------------------- */

  /**
   *  ⚠️ این‌ها با `Shop.Sync` یکی **نیستند**. آن یکی همگام‌سازیِ
   *  رکوردیِ امروز است (`rev` و «آخرین ویرایش برنده»)؛ این یکی
   *  پروتکلِ مشترکِ بندِ ۲۰ است با دفترِ تغییرات و تعارضِ سطحِ فیلد.
   *  هر دو می‌مانند تا هیچ مشتریِ امروزی نشکند.
   */
  object SyncV1 {
    const val PUSH = "/sync/v1/push"
    const val SNAPSHOT = "/sync/v1/snapshot"
    const val STATUS = "/sync/v1/status"
    fun pull(deviceId: String, since: Long) = "/sync/v1/pull?device_id=$deviceId&since=$since"
    /** «دورانِ» سرور پس از بازیابی (§۹.۵) — فقط دکان، جدا از مسیرهای مشترک با پمپ */
    const val EPOCH = "/shop/sync-epoch"
    /** از ردیف‌های تنهای دستگاه کدام روی سرور حذف‌شده است (§۹.۵، پیش از ساختنِ دوبارهٔ دفتر) */
    const val DELETED = "/shop/sync-epoch/deleted"
    /** مسیرِ سوکتِ زنده — نسبت به ریشهٔ سرور، نه به پیشوندِ API. */
    const val LIVE_PATH = "/api/sync/v1/live"
    /**
     *  بلیتِ یک‌بارمصرفِ ۶۰ ثانیه‌ای برای سوکت (F0-11) — توکن دیگر در آدرس نمی‌رود. نسبت به
     *  پیشوندِ API و از راهِ `ApiClient`، تا توکنِ پیر (۴۰۱) خودکار تازه شود (S78).
     */
    const val LIVE_TICKET = "/sync/v1/live/ticket"
  }

  /* ------------------------------ لوکیشن ------------------------------ */

  /**
   *  ثبتِ لوکیشن — بی‌نیاز از حساب.
   *
   *  قرارِ صاحب مخزن: «بدون اینکه برنامه برود ثبت‌نام کند هم لوکیشن باید
   *  روشن باشد و به سرور برسد.» پس این مسیر با توکن و بی‌توکن هر دو کار
   *  می‌کند؛ بی‌توکن، ردیف به شناسهٔ دستگاه بسته می‌شود.
   */
  object Location {
    const val ROOT = "/location"
    const val MINE = "/location/mine"
  }

  /* ------------------------------ حساب ------------------------------ */

  object Me {
    const val ROOT = "/me"
    const val DEVICES = "/me/devices"
    const val SUBSCRIPTION = "/me/subscription"
    const val PURCHASE_REQUEST = "/me/purchase-request"

    /** AUTH-08 ⇐ «فقط ایمیل»: کدِ یک‌بارمصرف به ایمیلی که به حسابِ بی‌ایمیل افزوده می‌شود (درِ کدِ پیامکیِ شماره رفت) */
    const val EMAIL_CODE = "/me/email/code"

    /** «حذفِ حساب» ِ خودِ کاربر: GET پیش‌نمایش، POST {confirm} حذف (پرچمِ سراسریِ `account.self_delete`) */
    const val ACCOUNT_DELETION = "/me/account/deletion"

    /**
     *  تپشِ هر پانزده دقیقه — بندِ ۲۰.۷.
     *
     *  همهٔ آن‌چه «اشتراکِ من» لازم دارد در یک درخواست: پلن، روزهای
     *  مانده، رنگ، قابلیت‌ها، اعلان‌های نخوانده و ساعتِ سرور. نتیجه کش
     *  می‌شود تا آن صفحه آفلاین هم چیزی برای نشان دادن داشته باشد.
     */
    const val HEARTBEAT = "/me/heartbeat"
    const val NOTICES = "/me/notices"
    const val PAYMENTS = "/me/payments"

    fun device(id: String) = "$DEVICES/${enc(id)}"
  }

  /* ------------------------------ دکان ------------------------------ */

  object Shop {
    const val ME = "/shop/me"
    const val CREATE = "/shop/create"
    const val JOIN = "/shop/join"
    const val MEMBERS = "/shop/members"
    const val STAFF_CODE = "/shop/staff-code"
    const val STAFF_CODE_ROTATE = "/shop/staff-code/rotate"
    const val STAFF_CODES = "/shop/staff-codes"
    /** «سری سند»ِ این دستگاه (F0-03) — `POST {deviceId}` ⇒ `{series}` */
    const val SERIES = "/shop/series"

    fun member(id: String) = "$MEMBERS/${enc(id)}"
    fun staffCode(id: String) = "$STAFF_CODES/${enc(id)}"

    /*  کارمندان، مجوزها و دستگاه‌ها — STF-01..03، STF-10، STF-11 */
    const val STAFF_CODE_DISABLE = "/shop/staff-code/disable"
    const val PERMISSIONS = "/shop/permissions"
    /** کلیدِ عمومیِ تأییدِ همین دستگاه (STF-02، بخشِ ۱۰.۱) */
    const val APPROVER_KEYS = "/shop/approver-keys"
    const val DEVICES = "/shop/devices"
    fun memberPerms(id: String) = "$PERMISSIONS/members/${enc(id)}"
    /** STF-06: محدودهٔ مکانِ کارمندان (پرچمِ خاموشِ `shop.staff_scope`) */
    const val STAFF_SCOPE_CONFIG = "/shop/staff-scope/config"
    const val STAFF_SCOPE_MEMBERS = "/shop/staff-scope/members"
    fun staffScope(id: String) = "$STAFF_SCOPE_MEMBERS/${enc(id)}"
    /** STF-01: نقشِ سفارشی (پرچمِ خاموشِ `shop.custom_roles`) */
    const val CUSTOM_ROLES = "/shop/custom-roles"
    fun customRole(id: String) = "$CUSTOM_ROLES/${enc(id)}"
    fun customRoleMember(id: String) = "$CUSTOM_ROLES/members/${enc(id)}"
    fun approverKey(id: String) = "$APPROVER_KEYS/${enc(id)}"
    fun deviceDisable(id: String) = "$DEVICES/${enc(id)}/disable"
    fun deviceEnable(id: String) = "$DEVICES/${enc(id)}/enable"
    /** دستگاه‌های شناختهٔ کارمندان (رازِ ورود با کد، مهاجرتِ ۳۴۵): فهرست، «باطل کردنِ این دستگاه»، «خروج از همه» ِ یک عضو */
    const val STAFF_KEYS = "/shop/staff-keys"
    fun staffKeyRevoke(id: String) = "$STAFF_KEYS/${enc(id)}/revoke"
    fun staffKeysLogoutAll(memberId: String) = "$STAFF_KEYS/members/${enc(memberId)}/logout-all"

    /**
     *  وضعیتِ تحویل و پیکِ دکان (`readable`/`entitled`) — صفحهٔ کارمندان با
     *  همین «دعوتِ پیک» را نشان می‌دهد (DLV-01، پشتِ پرچمِ `shop.delivery`).
     */
    const val DELIVERY_CONFIG = "/shop/delivery/config"
  }

  /* ------------------------------ میزِ تحویلِ دکان ------------------------------ */

  /**
   *  میزِ تحویل (C01؛ DLV-03/11/12/13/15/19) — `server/src/routes/delivery.js`.
   *  بی پرچمِ `shop.delivery` همه ۴۰۴ است جز `CONFIG`.
   */
  object Delivery {
    const val ROOT = "/shop/delivery"
    const val CONFIG = "$ROOT/config"
    const val COURIERS = "$ROOT/couriers"
    const val EXTERNAL = "$ROOT/external"
    const val SETTLEMENTS = "$ROOT/settlements"

    fun board(scope: String) = "$ROOT/assignments?scope=${enc(scope)}"
    fun assign(orderId: String) = "$ROOT/orders/${enc(orderId)}/assign"
    fun status(assignmentId: String) = "$ROOT/assignments/${enc(assignmentId)}/status"
    fun code(assignmentId: String) = "$ROOT/assignments/${enc(assignmentId)}/code"
    fun recall(assignmentId: String) = "$ROOT/assignments/${enc(assignmentId)}/recall"
    /** «اصلاحِ نشانی» پس از ناموفق (DLV-09) */
    fun address(assignmentId: String) = "$ROOT/assignments/${enc(assignmentId)}/address"
    /** POST (همان PATCHِ سرور) — JVMِ کامپیوتر PATCH نمی‌فرستد */
    fun courier(id: String) = "$COURIERS/${enc(id)}"
    fun settlementPreview(courierId: String) = "$COURIERS/${enc(courierId)}/settlement-preview"
    fun settle(courierId: String) = "$COURIERS/${enc(courierId)}/settlements"
    fun settlements(courierId: String, limit: Int) = "$SETTLEMENTS?courierId=${enc(courierId)}&limit=$limit"
    /** RPT-15 — گزارشِ نقدِ پیک‌ها در [from، to) */
    fun cashReport(from: Long, to: Long) = "$ROOT/cash-report?from=$from&to=$to"
    /** DLV-18 — امتیازِ تحویل‌ها (۹۰ روزِ گذشته)، صاحب و مدیر */
    const val RATINGS = "$ROOT/ratings"
    fun statement(name: String, from: Long?, to: Long?) = buildString {
      append("$EXTERNAL/statement?name=").append(enc(name))
      if (from != null) append("&from=").append(from)
      if (to != null) append("&to=").append(to)
    }
  }

  /* ------------------------------ پیک ------------------------------ */

  /**
   *  درِ پیک — DLV-01، v3 §۳.۱۱. توکنِ پیک فقط همین‌ها را باز می‌کند؛ هر
   *  مسیرِ دیگر `403 courier_scope` است.
   */
  object Courier {
    const val ME = "/courier/me"
    const val MISSIONS = "/courier/missions"
    const val EVENTS = "/courier/events"
    //  مرزِ روز و هفته را سرور به وقتِ دکان می‌سازد؛ ساعتِ گوشی فرستاده نمی‌شود
    const val SUMMARY = "/courier/summary"
    /** S94: رضایتِ خودِ پیک برای موقعیتِ زنده (`PUT` با `{granted}`) — فقط خودِ پیک */
    const val LOCATION_CONSENT = "/courier/location-consent"
    fun missions(scope: String) = "$MISSIONS?scope=${enc(scope)}"
    fun photos(assignmentId: String) = "$MISSIONS/${enc(assignmentId)}/photos"
    /** «تماس با مشتری» (DLV-02): شمارهٔ کامل فقط برای همین یک تماس */
    fun call(assignmentId: String) = "$MISSIONS/${enc(assignmentId)}/call"
    /** امتیازِ پیک به تحویل (DLV-18) */
    fun rating(assignmentId: String) = "$MISSIONS/${enc(assignmentId)}/rating"
    /** آخرین نقطهٔ پیک «در راه» (DLV-16) — فقط با هر دو پرچمِ موقعیتِ دکان */
    fun location(assignmentId: String) = "$MISSIONS/${enc(assignmentId)}/location"
    /** «تقریباً کی می‌رسم» (DLV-06) — فقط «در راه» و با `etaEnabled` ِ `/courier/me` */
    fun eta(assignmentId: String) = "$MISSIONS/${enc(assignmentId)}/eta"
  }

  /* ------------------------------ همگام‌سازی ------------------------------ */

  /*
   *  سرور هم `/sync` را دارد و هم `/shop/sync` را؛ دومی نامِ قدیمی است و
   *  هنوز روی همان کد سوار می‌شود. عمداً همان قدیمی نگه داشته شده تا
   *  نسخهٔ تازهٔ برنامه روی سروری که هنوز به‌روز نشده هم کار کند.
   */
  object Sync {
    const val PUSH = "/shop/sync/push"
    const val PULL = "/shop/sync/pull"
  }

  /* ------------------------------ خبرها ------------------------------ */

  /**
   *  خبرهای دکان — «در نبودِ من چه گذشت».
   *
   *  جدا از همگام‌سازی است، عمداً: همگام‌سازی دفترِ دکان را جابه‌جا
   *  می‌کند و پشتِ اشتراک است؛ خبر فقط یک پیام است و صاحب دکان باید
   *  حتی با اشتراکِ تمام‌شده هم ببیندش.
   */
  object Events {
    const val ROOT = "/events"
    const val SEEN = "/events/seen"
    const val SUBSCRIBER_GOAL = "/events/subscriber-goal"
  }

  /* ------------------------------ اشتراک ------------------------------ */

  object License {
    const val PUBLIC_KEY = "/license/public-key"
    const val SYNC = "/license/sync"
  }

  /* ------------------------------ کد اشتراک ------------------------------ */

  /**
   *  خرج کردنِ کدِ شش‌رقمی که صاحب سامانه به ایمیلِ کاربر فرستاده.
   *
   *  تا دیروز تنها راهِ گرفتنِ اشتراک این بود که طرف واتساپ بزند و
   *  صاحب سامانه هم همان لحظه پشتِ پنل باشد. حالا کد را می‌زند و
   *  اشتراکش همان‌جا فعال می‌شود.
   */
  object Vip {
    const val REDEEM = "/vip/redeem"
    /** کدِ اشتراکِ آفلاینِ بسته به کامپیوتر — ‎server/src/lib/shop-offline-codes.js‎ */
    const val OFFLINE_CODE = "/vip/offline-code"
    const val CHAT_OFFLINE_CODE = "/vip/offline-code/chat"
  }

  /* ------------------------------ پشتیبانِ ابری ------------------------------ */

  /**
   *  پشتیبانِ همین دکان، روی سرور.
   *
   *  ── چرا لازم شد ──────────────────────────────────────────────────
   *  `AutoBackup` هر شب سه نسخه روی **خودِ گوشی** می‌گذاشت. آن‌ها
   *  پاک شدنِ اشتباهی و خرابیِ دفتر را می‌گیرند — ولی گوشی که گم یا آب
   *  شود، با خودش می‌برَدشان. و پشتیبانِ دستی هم به حافظهٔ آدمی بسته
   *  بود که سرش شلوغ است.
   *
   *  ⚠️ فهرست **مالِ همین دکان** است و شناسه‌اش از توکن می‌آید، نه از
   *  درخواست — پس هیچ دکانی پشتیبانِ دکانِ دیگری را نمی‌بیند.
   */
  object Backups {
    const val ROOT = "/me/backups"
    fun one(id: String) = "/me/backups/$id"
  }

  /* ------------------------------ پوش ------------------------------ */

  /**
   *  توکنِ پوش — «برنامه بسته باشد هم خبر بگیرد».
   *
   *  ⚠️ تا امروز تنها جای ثبتش `/support/push` بود، یعنی برای گرفتنِ
   *  خبرِ «کالا تمام شد» باید از درِ **پشتیبانی** وارد می‌شدی. اسمش
   *  هیچ ربطی به کارش نداشت و هیچ برنامه‌ای پیدایش نکرده بود.
   */
  object Push {
    const val ROOT = "/me/push"
  }

  /* ------------------------------ پشتیبانی ------------------------------ */

  /**
   *  گفت‌وگو با پشتیبانی.
   *
   *  توکن اجباری نیست: کسی که هنوز حساب نساخته و همان اول کار گیر
   *  کرده، بیشتر از همه به این نیاز دارد. بی‌توکن، گفت‌وگو به شناسهٔ
   *  دستگاه بسته می‌شود و هر وقت حساب ساخت، به حسابش می‌چسبد.
   */
  object Support {
    const val THREAD = "/support/thread"
    const val MESSAGES = "/support/messages"
    const val READ = "/support/read"
    const val PUSH = "/support/push"
    /** «از پشتیبانی بخواه»: درخواستِ ساخت‌یافته در همان رشته (`routes/support-requests.js`) */
    const val REQUESTS = "/support/requests"
  }

  /**
   *  چتِ مشتری ↔ دکان، سمتِ کارمند (v3 §۳۳؛ سرور: PR #259). ⛔ پشتِ پرچمِ
   *  `shop.chat`: تا `CONFIG` نگوید `enabled`، برنامه بخش را نشان نمی‌دهد.
   */
  object ShopChat {
    const val CONFIG = "/shop/chat/config"
    const val CONVERSATIONS = "/shop/chat/conversations"
    const val SEARCH = "/shop/chat/search"

    fun conversation(id: String): String = "$CONVERSATIONS/${enc(id)}"
    fun message(id: String, messageId: String): String = "${conversation(id)}/messages/${enc(messageId)}"
    fun pin(id: String, messageId: String): String = "${conversation(id)}/pins/${enc(messageId)}"
  }

  /* ------------------------------ خریدار (بی‌توکن) ------------------------------ */

  /**
   *  بازارچهٔ عمومی (`server/src/routes/market.js`). ⛔ پیش‌فرض خاموش: بی پرچمِ
   *  `market.directory` همه ۴۰۴ `market_not_found` است. «سفارش‌های من» فقط با
   *  بلیتِ شمارهٔ تأییدشده (سرآیندِ `X-Store-Ticket`).
   */
  object Market {
    const val HOME = "/market"
    const val SHOPS = "/market/shops"
    const val SEARCH = "/market/search"

    /** خانهٔ «اول کالا» — فقط سرورِ تازه‌تر؛ قدیمی ⇒ ۴۰۴ `not_found` */
    const val PRODUCTS = "/market/products"
    const val VERIFY_START = "/market/verify/start"
    const val VERIFY_CHECK = "/market/verify/check"
    const val ORDERS = "/market/orders"
  }

  /** ویترینِ هر دکان (`server/src/routes/storefront.js`) — همه با `slug`. */
  object Store {
    fun home(slug: String): String = "/store/${enc(slug)}"
    fun highlights(slug: String): String = home(slug) + "/highlights"
    fun delivery(slug: String): String = home(slug) + "/delivery"
    fun slots(slug: String): String = home(slug) + "/slots"
    fun products(slug: String): String = home(slug) + "/products"
    fun product(slug: String, id: String): String = products(slug) + "/" + enc(id)
    fun photo(slug: String, id: String): String = product(slug, id) + "/photo"
    fun thumb(slug: String, id: String): String = product(slug, id) + "/thumb"
    fun verifyStart(slug: String): String = home(slug) + "/verify/start"
    fun verifyCheck(slug: String): String = home(slug) + "/verify/check"
    fun checkout(slug: String): String = home(slug) + "/checkout"
    fun orders(slug: String): String = home(slug) + "/orders"
    fun order(slug: String, token: String): String = orders(slug) + "/" + enc(token)
    fun cancel(slug: String, token: String): String = order(slug, token) + "/cancel"
    fun reorder(slug: String, token: String): String = order(slug, token) + "/reorder"
  }

  /* ------------------------------ تپشِ بازدید ------------------------------ */

  /**
   *  «من آمدم» — بی‌توکن هم کار می‌کند.
   *
   *  بدونِ این، صاحب سامانه فقط کسانی را می‌دید که ثبت‌نام کرده بودند؛
   *  یعنی دقیقاً کسانی که دیگر لازم نبود دنبالشان برود.
   */
  const val VISIT = "/visit"

  /**
   *  چسباندنِ پرسمان به مسیر، با encode شدنِ مقدارها.
   *
   *  تا دیروز مقدارها با `+` به رشته چسبانده می‌شدند. شناسهٔ دستگاه
   *  همیشه شانزده‌تایی hex است و مشکلی پیش نمی‌آورد، ولی همان الگو
   *  روی هر مقدارِ دیگری (نامِ دکان، جست‌وجو) با `&` یا فاصله، پرسمان
   *  را می‌شکست.
   */
  fun withQuery(path: String, params: Map<String, Any?>): String {
    val query = params.entries
      .filter { it.value != null && it.value.toString().isNotEmpty() }
      .joinToString("&") { (key, value) -> "${enc(key)}=${enc(value.toString())}" }
    if (query.isEmpty()) return path
    return path + (if (path.contains('?')) "&" else "?") + query
  }

  private fun enc(value: String): String =
    java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
