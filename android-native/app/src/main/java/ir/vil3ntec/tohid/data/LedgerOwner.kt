package ir.vil3ntec.tohid.data

import android.content.Context
import ir.vil3ntec.tohid.sync.SyncStore

/**
 *  دفترِ روی گوشی، مالِ کدام حساب و کدام دکان است.
 *
 *  ── اشکالی که این می‌بندد ─────────────────────────────────────────
 *  سرور حساب‌ها را کاملاً جدا نگه می‌دارد؛ آن سمت درست بود. خرابی این
 *  طرف بود: روی گوشی فقط **یک** دفتر وجود داشت و به هیچ حسابی بسته
 *  نبود. خروج از حساب توکن را پاک می‌کرد و دفتر را دست‌نخورده می‌گذاشت.
 *
 *      ۱) احمد وارد می‌شود، ۵۰۰ فروش ثبت می‌کند، خارج می‌شود
 *      ۲) محمود روی همان گوشی وارد می‌شود
 *      ۳) سایه خالی است ← همگام‌سازی همهٔ ۵۰۰ فروشِ احمد را
 *         «تغییرِ تازهٔ محمود» می‌بیند
 *      ۴) همه‌شان می‌روند داخلِ دکانِ محمود
 *
 *  یک گوشیِ مشترک در دکان، یا فروختنِ گوشی، یا حتی امتحان کردنِ دو حساب
 *  کافی بود.
 *  ──────────────────────────────────────────────────────────────────
 *
 *  ## چرا دکان هم در شناسه هست، نه فقط حساب
 *
 *  سرور نمی‌گذارد یک حساب هم‌زمان عضو دو دکان باشد؛ ولی «همیشه همان
 *  دکان» را هم تضمین نمی‌کند: اگر صاحبِ دکان شاگردی را بردارد، آن حساب
 *  می‌تواند با کدِ دکانِ دیگری وارد شود. آن‌وقت حساب عوض نشده و اگر
 *  شناسه فقط حساب بود، هیچ جابه‌جایی‌ای رخ نمی‌داد — و دفترِ دکانِ قبلی
 *  صاف می‌رفت داخلِ دکانِ تازه. همان اشکال، از درِ دیگر.
 *
 *  ## قاعده
 *
 *  • **همان حساب و همان دکان** → هیچ اتفاقی نمی‌افتد.
 *  • **دفترِ بی‌صاحب** (کسی که آفلاین شروع کرده و حالا اولین بار وارد
 *    می‌شود) → همین دفتر به نامِ او سند می‌خورد و بالا می‌رود. این همان
 *    چیزی است که باید بشود؛ کارِ چند هفته‌اش را از دست نمی‌دهد.
 *  • **حسابی که تازه دکان ساخته یا به دکانی پیوسته** (از بی‌دکان به
 *    بادکان) → باز هم سند خوردن است، نه جابه‌جایی: همان دفتر مالِ همان
 *    دکان می‌شود.
 *  • **حسابِ دیگر، یا دکانِ دیگر** → دفترِ قبلی زیرِ نامِ صاحبش بایگانی
 *    می‌شود، سایه و شمارهٔ تغییر و مجوز صفر می‌شوند، و دفترِ خودِ این
 *    حساب باز می‌شود (اگر روی این گوشی سابقه داشته باشد) یا دفتری خالی.
 *
 *  هیچ داده‌ای پاک نمی‌شود: دفترِ احمد همان‌جا می‌ماند و اگر دوباره وارد
 *  شود، سرِ جایش برمی‌گردد.
 */
object LedgerOwner {

  private const val PREFS = "tohid-ledger"
  private const val OWNER = "owner_user_id"
  private const val SHOP = "owner_shop_id"

  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  /** شناسهٔ حسابی که دفترِ روی میز مالِ اوست — خالی یعنی بی‌صاحب */
  fun currentUser(context: Context): String = prefs(context).getString(OWNER, "").orEmpty()

  /** دکانی که دفترِ روی میز مالِ اوست — خالی یعنی هنوز دکانی نداشته */
  fun currentShop(context: Context): String = prefs(context).getString(SHOP, "").orEmpty()

  /** درونی تا هنگامِ عوض شدنِ سرور (`ServerSwitchAndroid.applyPending`) صاحبِ دفترِ بازشدهٔ آن سرور را بنویسد */
  internal fun remember(context: Context, userId: String, shopId: String) {
    check(prefs(context).edit().putString(OWNER, userId).putString(SHOP, shopId).commit())
  }

  /**
   *  نامِ بایگانی.
   *
   *  دکان در شناسه هست ولی حساب همیشه هم هست، پس دفترِ دو حساب حتی اگر
   *  به یک دکان وصل شوند هم قاطی نمی‌شود.
   */
  private fun key(scope: String, userId: String, shopId: String): String =
    //  سرورِ پیش‌فرض (و پرچمِ خاموشِ `app.multi_server`) ⇒ همان نامِ امروز؛ سرورِ دیگر ⇒ نامِ جدای خودش
    ir.vil3ntec.tohid.core.server.DataPartition.keyIn(scope, userId, shopId)

  /** دفترِ روی میز بایگانی نشد ⇒ جابه‌جایی انجام نشد و هیچ چیزی عوض نشد (ورود باید برگردد) */
  class NotArchived : java.io.IOException("ledger not archived")

  /** نتیجهٔ ورود — برای اینکه صفحه بداند چه چیزی به کاربر بگوید */
  enum class Result {
    /** همان حساب و همان دکان؛ دست نخورد */
    SAME,

    /** دفترِ بی‌صاحب (یا بی‌دکان) به نامِ این حساب خورد */
    ADOPTED,

    /** حساب یا دکان عوض شد؛ دفترِ قبلی بایگانی و دفترِ این یکی باز شد */
    SWITCHED,
  }

  /**
   *  بعد از هر ورودِ موفق، پیش از اینکه همگام‌سازی راه بیفتد.
   *
   *  ترتیب مهم است: اگر `AutoSync` زودتر از این اجرا شود، همان نشتی که
   *  این تابع جلویش را می‌گیرد یک بار اتفاق افتاده است.
   *
   *  @param shopId اگر هنوز معلوم نیست خالی بگذارید؛ بعداً که دکان ساخته
   *    یا پیوسته شد، `shopChanged` همان را ثبت می‌کند.
   */
  suspend fun signedIn(
    context: Context,
    store: ShopStore,
    userId: String,
    shopId: String = "",
  ): Result {
    val user = userId.trim()
    if (user.isBlank()) return Result.SAME   // شناسه نداریم؛ چیزی را خراب نمی‌کنیم
    return align(context, store, user, shopId.trim()).also { afterAlign(context, it) }
  }

  /**
   *  وقتی همان حساب دکانش عوض می‌شود — دکان تازه ساخته یا به یکی پیوسته.
   *
   *  از بی‌دکان به بادکان، سند خوردن است. از دکانی به دکانِ دیگر،
   *  جابه‌جایی.
   */
  suspend fun shopChanged(context: Context, store: ShopStore, shopId: String): Result {
    val user = currentUser(context)
    if (user.isBlank()) return Result.SAME
    return align(context, store, user, shopId.trim()).also { afterAlign(context, it) }
  }

  /**
   *  S1 — تخفیف‌های حافظه (`PromoLive`) فقط وقتی دور ریخته می‌شوند که دفتر واقعاً به حساب یا
   *  دکانِ دیگری رسید؛ شروعِ سردِ همان حساب (`SAME`) کدهای سبد و پیش‌نویس را نگه می‌دارد.
   *  **پس از** `align` تا «حساب@دکان» ِ تازه همان لحظه خوانده شود.
   */
  internal fun promoReset(r: Result): Boolean = r == Result.SWITCHED || r == Result.ADOPTED

  private fun afterAlign(context: Context, r: Result) {
    if (promoReset(r)) runCatching { ir.vil3ntec.tohid.ui.PromoLive.reset(context) }
    //  پرچمِ `shop.stock_v2` مالِ دکان است ⇒ با هر هم‌ترازی همان دکانِ تازه خوانده شود
    runCatching { StockFlag.load(context) }
  }

  /**
   *  دفترِ بایگانی‌شدهٔ ساخت‌های پیشین (`ShopStore.vaultLegacy`) باز می‌شود ⇒ کلیدِ همگام‌سازیِ همین حساب
   *  «بازیابیِ بایگانی» می‌خواهد پیش از هر تفاضل یا push (`SyncV1Engine.recoverArchived`). همان بایگانی‌ای
   *  است که اشکالِ کلیدها (پیش از `AccountBind`) دفترِ واقعیِ صاحب را در آن جا گذاشت.
   */
  private fun markRecovery(context: Context, store: ShopStore, user: String, key: String) {
    if (!store.vaultLegacy(key)) return
    runCatching {
      ir.vil3ntec.tohid.sync.v1.SyncStateV1(context, ir.vil3ntec.tohid.sync.v1.SyncV1Keys.scoped(context, user)).recoverArchive = true
    }
  }

  private suspend fun align(
    context: Context,
    store: ShopStore,
    user: String,
    shop: String,
  ): Result {
    //  OPS-07: در حالتِ آموزشی دفترِ واقعی جابه‌جا نمی‌شود (ورود و دکانِ تازه هم بی شبکه نمی‌رسند)
    if (TrainingMode.on) return Result.SAME
    val state = SyncStore(context)
    val previousUser = currentUser(context)
    val previousShop = currentShop(context)

    //  همان حساب و همان دکان — کارِ هر روز، و هیچ کاری ندارد
    if (previousUser == user && previousShop == shop) {
      state.accountId = user                  // نسخهٔ قبل این را ثبت نمی‌کرد
      return Result.SAME
    }

    /*
     *  سند خوردن، نه جابه‌جایی — دو حالت:
     *
     *   • دفتر اصلاً صاحبی نداشت (نصبِ تازه، یا کسی که آفلاین شروع کرده)
     *   • همان حساب است و تازه صاحبِ دکان شده؛ دفتری که آفلاین ساخته،
     *     دفترِ همان دکان است. اگر اینجا جابه‌جا می‌کردیم، کارش را
     *     همان لحظه از دستش می‌گرفتیم.
     */
    val adopting = previousUser.isBlank() || (previousUser == user && previousShop.isBlank())
    /*
     *  همان حساب از «بی‌دکان» به دکانی رسید که دفترش از پیش **بایگانی** شده (ورودی که دکان را نمی‌دانست
     *  `حساب@خالی` ِ خالی باز کرده بود) ⇒ دفترِ واقعیِ آن دکان باز می‌شود، نه آن‌که دفترِ خالی سندِ دکان بخورد
     *  و دفترِ واقعی برای همیشه در بایگانی بماند.
     */
    if (adopting && previousUser == user && shop.isNotBlank()) {
      val scope = ir.vil3ntec.tohid.platform.ServerSwitchAndroid.scope(context)
      val to = key(scope, user, shop)
      if (store.deskEmpty() && store.hasVault(to)) {
        markRecovery(context, store, user, to)
        store.openFrom(to)
        runCatching { PhotoStore.openFrom(context, to) }
        state.accountId = user
        remember(context, user, shop)
        BranchDesk.reset(context)
        return Result.SWITCHED
      }
    }
    if (adopting) {
      state.accountId = user
      remember(context, user, shop)
      return Result.ADOPTED
    }

    // حسابِ دیگری است، یا دکانِ دیگری — دفترِ قبلی می‌رود کنار
    val scope = ir.vil3ntec.tohid.platform.ServerSwitchAndroid.scope(context)
    val from = key(scope, previousUser, previousShop)
    val to = key(scope, user, shop)

    //  بایگانی ننشست (حافظهٔ پر…) ⇒ هیچ جابه‌جایی: دفترِ روی میز هرگز با دفترِ دیگری رونویسی نمی‌شود.
    //  شعبه (فازِ ۲): دفترِ روی میز زیرِ نامِ **شعبهٔ خودش** (`BranchDesk.vaultOf`؛ اصلی ⇒ همان [from]) — وگرنه دفترِ
    //  شعبهٔ دیگر جای دفترِ اصلیِ همان حساب@دکان می‌نشست. نام و عکس‌ها سطحِ دکان‌اند و همان [from].
    val separateQueues = ir.vil3ntec.tohid.core.server.DataPartition.isAdditionalBusiness(previousShop) ||
      ir.vil3ntec.tohid.core.server.DataPartition.isAdditionalBusiness(shop)
    if (separateQueues && previousUser == user) {
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        synchronized(ir.vil3ntec.tohid.sync.v1.SyncV1Engine.of(context)) {
          if (!DeskHandoff.pending(context)) DeskHandoff.prepare(context, store, user, from, to, previousShop, shop)
          DeskHandoff.resume(context, store)
        }
      }
      store.loadAndSummarize()
      return Result.SWITCHED
    }
    if (!store.stashTo(BranchDesk.vaultOf(context, from))) throw NotArchived()
    //  صاحبِ تازهٔ میز از شعبهٔ اصلیِ خودش شروع می‌کند («انتخابِ شعبه» پس از ورود) — پیش از بازکردنِ دفترش، تا هر چه هنگامِ
    //  بازکردن از موتور خوانده می‌شود همان رفتارِ امروز باشد
    BranchDesk.reset(context)
    state.forgetAccountState()
    //  همان حساب، دکانِ دیگر ⇒ صف/سایه/cursor ِ دکانِ پیشین هم کنارِ دفترش (کلیدِ v1 شناسهٔ حساب است، نه دکان)
    if (!separateQueues && previousUser == user) runCatching { ir.vil3ntec.tohid.sync.v1.SyncV1Keys.switchShop(context, user, previousShop, shop) }
    markRecovery(context, store, user, to)
    store.openFrom(to) {
      if (separateQueues) {
        remember(context, user, shop)
        ir.vil3ntec.tohid.sync.v1.SyncStateV1.setCurrentAccount(context, user)
        ir.vil3ntec.tohid.sync.v1.SyncV1Engine.of(context).rebind(force = true)
      }
    }

    /*
     *  چیزهای دیگری هم به حسابِ قبلی بسته بودند و روی گوشی می‌ماندند:
     *
     *  • **نامِ دکان** — روی داشبورد، در تنظیمات، و بدتر از همه بالای
     *    **فاکتورِ چاپ‌شده**. محمود فاکتورهایش را با نامِ دکانِ احمد چاپ
     *    می‌کرد.
     *  • **عکسِ محصول‌ها** — پوشه‌شان مشترک بود و هیچ‌وقت خالی نمی‌شد.
     *  • **سبدِ نیمه‌کاره** — فروشی که احمد شروع کرده و تمام نکرده بود،
     *    جلوی محمود باز می‌شد.
     *  • **کلیدِ حساب و کدِ شاگرد** — محمود کلیدِ احمد را در تنظیمات
     *    می‌دید و می‌توانست کدِ شاگردِ او را به کسی بدهد.
     *
     *  مجوزِ اشتراک را `forgetAccountState` برداشته است؛ پس اشتراکِ
     *  خریده‌شدهٔ احمد برای محمود باز نمی‌ماند.
     *
     *  نام و عکس‌ها **بایگانی** می‌شوند، نه پاک: احمد که برگردد، دکانش
     *  دقیقاً همان‌طور که گذاشته بود برمی‌گردد.
     */
    if (separateQueues) {
      AccountVault.businessPrefs(context, from, restoring = false)
      AccountVault.businessPrefs(context, to, restoring = true)
    } else runCatching { AccountVault.switch(context, from, to) }
    if (!ir.vil3ntec.tohid.core.server.DataPartition.isAdditionalBusiness(previousShop)) runCatching { PhotoStore.stashTo(context, from) }
    if (!ir.vil3ntec.tohid.core.server.DataPartition.isAdditionalBusiness(shop)) runCatching { PhotoStore.openFrom(context, to) }
    else ir.vil3ntec.tohid.sync.PhotoSync.forget(context)
    runCatching { ShopRole.forget(context) }
    if (!separateQueues || previousUser != user) runCatching { CartStore(context).clear() }

    state.accountId = user
    remember(context, user, shop)
    return Result.SWITCHED
  }
}
