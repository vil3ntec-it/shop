package ir.vil3ntec.tohid.ui.v3.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.core.i18n.StrHome
import ir.vil3ntec.tohid.core.sync.SyncOutage
import ir.vil3ntec.tohid.data.CashShift
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.sync.v1.SyncDot
import ir.vil3ntec.tohid.ui.OrdersLive
import ir.vil3ntec.tohid.ui.screens.HomeAlerts

/**
 *  حالت‌های ثابت برای پیش‌نمایش و عکسِ خودکار — برنامهٔ دستِ کاربر همیشه `NONE` می‌فرستد.
 *  `alerts` = هشدارهای نمایشی (عکسِ «۶ هشدار»/«بی هشدار»)، `null` یعنی همان دادهٔ واقعی.
 */
data class HomeShot(
  /** کادرِ پنهان: ۰ بسته، بینِ ۰ و ۱ نیمه‌کشیده (همان کسر از بلندیِ باز)، ۱ باز */
  val reveal: Float = 0f,
  /** صفحهٔ کادرِ پنهان: ۰ صندوق، ۱ گاوصندوق */
  val drawerPage: Int = 0,
  /** بازهٔ نمودارِ کادرِ بالا (HOME-V3) — پیش‌فرضِ برنامه هم «هفته» است، مثلِ تصویرِ صاحب‌کار */
  val range: HomeHero.Range = HomeHero.Range.WEEK,
  val page: Int = 0,
  /** نامِ بلندِ دکان و عددهای درشت — آزمونِ جا شدن */
  val big: Boolean = false,
  val alerts: List<HomeAlerts.Alert>? = null,
) {
  companion object { val NONE = HomeShot() }
}

/** هر چیزی که خانه و کادرِ بزرگ نشان می‌دهند — یک بار به ازای هر دفتر */
data class HomeView(
  val shopName: String,
  val todaySales: Double,
  val todayCount: Int,
  private val drawer: Lazy<Pair<Double, Boolean>>,
  /** `null` = این نقش عددِ سود را نمی‌بیند */
  val profit: Double?,
  val alerts: List<HomeAlerts.Alert>,
  val sync: HomeAlerts.Sync,
  val queued: Int,
  val canSeeMoney: Boolean,
  /** نقطهٔ زنگ: هشدارِ فوری یا خبرِ دیده‌نشده */
  val bellDot: Boolean,
) {
  val cash: Double get() = drawer.value.first
  val shiftOpen: Boolean get() = drawer.value.second

  fun big(): HomeView = copy(
    shopName = "سوپرمارکت و عمده‌فروشیِ برادرانِ محمدی و شرکا",
    todaySales = 12_345_678.0,
    drawer = lazy { 98_765_432.0 to shiftOpen },
    profit = profit?.let { 4_321_987.0 },
  )
}

/**
 *  عددها و هشدارهای خانه از موتورهای امروز (`DashboardNumbers`، `CashShift`،
 *  `SyncV1Engine.status`، `SoftLock`، `OrdersLive`) — هیچ حسابِ تازه‌ای این‌جا نیست.
 */
@Composable
fun rememberHomeView(d: ShopData): HomeView {
  val context = LocalContext.current
  val today = ir.vil3ntec.tohid.todayIso()
  val shopName = remember(d) {
    context.getSharedPreferences("tohid", android.content.Context.MODE_PRIVATE).getString("store_name", "").orEmpty()
  }
  val canSeeMoney = ir.vil3ntec.tohid.data.ShopRole.canSeeMoney(context)
  val dated = ir.vil3ntec.tohid.data.BusinessProfile.of(ir.vil3ntec.tohid.data.BusinessDesks.type(context)).datedStock
  val nums = remember(d, today, dated) { DashboardNumbers.of(d, today, dated) }
  //  نقدِ دخل: صندوقِ باز ⇐ «باید باشد»ِ همان صندوق؛ بسته ⇐ گردشِ نقدِ امروز
  // Only views displaying cash need the ledger-wide shift calculation.
  val drawer = remember(d, today) { lazy { drawerBalance(d) } }
  val signedIn = remember { ir.vil3ntec.tohid.data.repo.Backend.isReady(context) }
  //  PERF-LEDGER: موتور بیرون از رشتهٔ صفحه ساخته می‌شود (`rememberSyncV1Status`)؛ تا آن وقت هشداری نیست
  val status = ir.vil3ntec.tohid.sync.v1.rememberSyncV1Status(context)
  val sync = when {
    !signedIn -> HomeAlerts.Sync.LOCAL_ONLY
    status == null -> HomeAlerts.Sync.OK
    //  SYN-12: قطعیِ ماندگار (شبکه هست و سرور نه، یا سرورِ گرفتار) ⇒ کارتِ آرام، نه «خطا»
    status.outage == SyncOutage.Kind.UNREACHABLE || status.outage == SyncOutage.Kind.SERVER -> HomeAlerts.Sync.OUTAGE
    status.dot == SyncDot.RED -> HomeAlerts.Sync.ERROR
    status.dot == SyncDot.YELLOW -> HomeAlerts.Sync.QUEUED
    status.dot == SyncDot.GREY -> HomeAlerts.Sync.OFFLINE
    else -> HomeAlerts.Sync.OK
  }
  val locked by ir.vil3ntec.tohid.sync.v1.SoftLock.locked.collectAsState()
  LaunchedEffect(context) {
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      runCatching { ir.vil3ntec.tohid.sync.v1.SoftLock.refresh(context) }
    }
  }
  val warnDays = remember(locked) { runCatching { ir.vil3ntec.tohid.sync.v1.SoftLock.warnDays(context) }.getOrNull() }
  val ordersLive = OrdersLive.enabled && ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability.current.visible(ShellTargets.ORDERS)
  val newOrders = OrdersLive.newCount
  //  یک هشدار برای هر محموله، «منقضی‌شده» جدا از «نزدیکِ انقضا» — از همان محموله‌های `DashboardNumbers`
  val expiry = remember(nums) { ir.vil3ntec.tohid.data.ExpiryAlerts.counts(ir.vil3ntec.tohid.data.ExpiryAlerts.of(nums.expiring)) }
  val alerts = HomeAlerts.build(
    HomeAlerts.Input(
      ordersLive = ordersLive, newOrders = newOrders,
      subscriptionLocked = locked, subscriptionDaysLeft = warnDays,
      sync = sync, queued = status?.queued ?: 0, syncError = status?.lastError.orEmpty(),
      outOfStock = nums.outOfStock.size, lowStock = nums.lowStock.size,
      overdueDebtors = nums.overdue.size, overdueTotal = "${money(nums.overdueTotal)} ؋",
      expiring = expiry.near, expired = expiry.expired,
      expiringNames = ShopAlerts.names(expiry.nearNames), expiredNames = ShopAlerts.names(expiry.expiredNames),
      taxDue = rememberTaxDue(canSeeMoney, today),
    ),
  )
  LaunchedEffect(signedIn) { if (signedIn) ShopFeed.refresh(context) else ShopFeed.load(context) }
  return HomeView(
    shopName = shopName.ifBlank { StrHome.myShop },
    todaySales = nums.todayTotal,
    todayCount = nums.todaySales.size,
    drawer = drawer,
    profit = if (canSeeMoney) nums.todayProfit else null,
    alerts = alerts,
    sync = sync,
    queued = status?.queued ?: 0,
    canSeeMoney = canSeeMoney,
    bellDot = alerts.any { it.urgent } || ShopFeed.unseen,
  )
}

private fun drawerBalance(d: ShopData): Pair<Double, Boolean> {
  val now = System.currentTimeMillis()
  val shift = CashShift.current(d)
  return if (shift != null) CashShift.totalsOf(d, shift, now).expected to true
  else {
    val start = java.util.Calendar.getInstance().apply {
      set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
      set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    CashShift.totals(d, start, now, 0.0).expected to false
  }
}
