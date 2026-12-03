package ir.vil3ntec.tohid.data.repo

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import ir.vil3ntec.tohid.core.config.AppConfig
import ir.vil3ntec.tohid.core.net.ApiClient
import ir.vil3ntec.tohid.core.net.HttpEngine
import ir.vil3ntec.tohid.core.net.TokenStore

/**
 *  نقطهٔ اتصال — تنها جایی که لایه‌ها به هم بسته می‌شوند.
 *
 *      صفحه‌ها  →  مخزن‌ها  →  ApiClient  →  HttpEngine  →  HTTPS
 *                                  ↑
 *                          پیکربندی و توکن
 *
 *  هیچ صفحه‌ای `HttpEngine` یا `TokenStore` نمی‌سازد و هیچ صفحه‌ای نشانیِ
 *  سرور را دست نمی‌زند. صفحه فقط `Backend.shop(context)` را می‌گیرد و
 *  کارش را می‌کند.
 *
 *  چرا یک نمونه برای کلِ برنامه: قفلِ تازه‌سازیِ توکن باید بینِ همهٔ
 *  صدازننده‌ها مشترک باشد. اگر هر صفحه `ApiClient` خودش را می‌ساخت، هر
 *  کدام قفلِ خودش را داشت و چند تازه‌سازیِ موازی، توکنِ همدیگر را باطل
 *  می‌کردند.
 */
object Backend {

  /** کلیدِ پیشوندِ کشف‌شدهٔ API روی همین گوشی */
  private const val PREFIX_KEY = "api-prefix"

  @Volatile private var wiring: Wiring? = null

  /** وقتی نشست از دست رفت — تا برنامه کاربر را به صفحهٔ ورود ببرد */
  @Volatile var onSessionLost: (() -> Unit)? = null

  private class Wiring(context: Context) {
    val app: Context = context.applicationContext
    val tokens = TokenStore(app)

    /*
     *  پیشوندی که روی این سرور جواب می‌دهد، روی گوشی می‌ماند.
     *
     *  بی این، هر بار باز شدنِ برنامه یک درخواستِ ۴۰۴ خرج می‌شد تا دوباره
     *  همان چیزی کشف شود که دیروز کشف شده بود.
     */
    private val prefs = app.getSharedPreferences("tohid-api", Context.MODE_PRIVATE)

    /*
     *  شناسهٔ دستگاه یک بار ساخته می‌شود و دیگر عوض نمی‌شود؛ همان که
     *  `SyncStore` نگه می‌دارد، تا سرور و برنامه یک «دستگاه» را
     *  بشناسند.
     */
    private val deviceUid: String by lazy {
      runCatching { ir.vil3ntec.tohid.sync.SyncStore(app).deviceUid }.getOrDefault("")
    }

    val engine = HttpEngine(
      baseUrl = { AppConfig.baseUrl(app) },
      allowInsecure = AppConfig.allowInsecure,
      online = { isOnline(app) },
      rememberedPrefix = prefs.getString(PREFIX_KEY, null),
      onPrefixFound = { found -> prefs.edit().putString(PREFIX_KEY, found).apply() },
      identity = {
        mapOf(
          "X-App" to AppConfig.appId,
          "X-App-Id" to AppConfig.appId,
          "X-Device" to deviceUid,
          "X-App-Version" to AppConfig.appVersion,
          "X-App-Store" to AppConfig.releaseChannel,
          //  شعبه درونِ یک دکان (فازِ ۲): شعبهٔ دفترِ روی میز؛ اصلی ⇒ هیچ (همان امروز) — `data/BranchDesk`
        ) + ir.vil3ntec.tohid.data.BranchDesk.headers(app) + ir.vil3ntec.tohid.data.BusinessDesks.headers(app)
      },
    )

    val api = ApiClient(engine, tokens, onSessionLost = { onSessionLost?.invoke() })

    //  O-01: پس از ورود توکنِ پوشِ این دستگاه ثبت می‌شود و پس از خروج باطل (`data/push/DevicePush`)
    val auth = AuthRepository(
      api, tokens,
      onSignedIn = { ir.vil3ntec.tohid.data.push.DevicePush.syncSoon(app, force = true) },
      onSignedOut = { ir.vil3ntec.tohid.data.push.DevicePush.signedOut(app) },
    )

    //  ورود با کدِ شش‌رقمیِ ایمیلی — کنارِ `auth`، نه جایش
    val codeLogin = CodeLoginRepository(api, tokens)
    val shop = ShopRepository(api, tokens)
    val courier = CourierRepository(api)
    val account = AccountRepository(api)
    val sync = SyncRepository(api)
    val events = EventsRepository(api)

    //  پشتیبانی و تپشِ بازدید بی‌حساب هم کار می‌کنند، پس باید بدانند
    //  همین حالا حسابی هست یا نه
    val support = SupportRepository(api) { tokens.signedIn }

    //  پشتیبانِ ابری — فهرست و فرستادنِ فایلِ همین دکان
    val backups = BackupRepository(api)

    /** چتِ مشتری ↔ دکان (v3 §۳۳) — پشتِ پرچمِ `shop.chat` */
    val shopChat = ShopChatRepository(api)
  }

  private fun of(context: Context): Wiring =
    wiring ?: synchronized(this) { wiring ?: Wiring(context).also { wiring = it } }

  /** پیشوندی که همین حالا روی این سرور کار می‌کند — برای برگهٔ وضعیت */
  fun apiPrefix(context: Context): String = of(context).engine.activePrefix

  /**
   *  کارگزارِ API — برای لایه‌هایی که مخزنِ آماده ندارند (Sync v1).
   *
   *  ⚠️ همان یک نمونه است، نه یکی تازه: قفلِ تازه‌سازیِ توکن باید بینِ
   *  همهٔ صدازننده‌ها مشترک بماند.
   */
  fun api(context: Context): ApiClient = of(context).api

  internal fun shopNavigationCacheKey(context: Context, account: String, shop: String): String =
    "${AppConfig.baseUrl(context)}|$account|$shop"

  fun tokens(context: Context): TokenStore = of(context).tokens
  fun auth(context: Context): AuthRepository = of(context).auth
  fun codeLogin(context: Context): CodeLoginRepository = of(context).codeLogin
  fun shop(context: Context): ShopRepository = of(context).shop
  fun courier(context: Context): CourierRepository = of(context).courier
  fun account(context: Context): AccountRepository = of(context).account
  fun sync(context: Context): SyncRepository = of(context).sync
  fun events(context: Context): EventsRepository = of(context).events
  fun support(context: Context): SupportRepository = of(context).support
  fun backups(context: Context): BackupRepository = of(context).backups
  fun shopChat(context: Context): ShopChatRepository = of(context).shopChat

  /** آیا برنامه هم نشانی دارد و هم حساب — یعنی اصلاً می‌شود به سرور زد */
  fun isReady(context: Context): Boolean =
    AppConfig.isConfigured(context) && of(context).tokens.signedIn

  /**
   *  آیا دستگاه نت دارد.
   *
   *  نبودنِ نت خطا نیست: برنامه آفلاین کار می‌کند و همگام‌سازی دفعهٔ بعد
   *  خودش می‌رود. این فقط جلوی انتظارِ بی‌فایده را می‌گیرد.
   */
  fun isOnline(context: Context): Boolean = runCatching {
    val manager = context.applicationContext
      .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }.getOrDefault(false)
}
