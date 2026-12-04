package ir.vil3ntec.tohid.ui.v3.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.core.i18n.StrSafe
import ir.vil3ntec.tohid.core.safe.SafeCore
import ir.vil3ntec.tohid.core.safe.SafeCurrency
import ir.vil3ntec.tohid.data.CashShift
import ir.vil3ntec.tohid.data.BusinessDesks
import ir.vil3ntec.tohid.data.PayFlow
import ir.vil3ntec.tohid.data.SafeBook
import ir.vil3ntec.tohid.data.SafeBookPref
import ir.vil3ntec.tohid.data.SafeCurrencies
import ir.vil3ntec.tohid.data.SafeCurrencyPref
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopPolicy
import ir.vil3ntec.tohid.data.ShopRole
import ir.vil3ntec.tohid.isoMillis
import ir.vil3ntec.tohid.sync.SyncStore
import ir.vil3ntec.tohid.sync.v1.Ulid
import ir.vil3ntec.tohid.todayIso
import ir.vil3ntec.tohid.ui.screens.safeErrorText
import ir.vil3ntec.tohid.ui.theme.V3Tone
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import ir.vil3ntec.tohid.ui.v3.sales.SalesPaths
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 *  کادرِ بالای خانه — مرزِ دستگاه (تنظیم، نقش، ساعت، نامِ حساب، دفتر). منطق در `HomeHero`/`HeroMoney` (خالص و مشترک)؛
 *  این‌جا فقط خواندن و ثبت از همان راه‌های امروز.
 */

/** هرچه کادر از دستگاه می‌خواهد — یک بار برای هر دفتر و هر ساعت */
data class HeroInput(
  val today: String,
  /** آغازِ روزِ کاریِ امروز (نیمه‌شبِ محلیِ همان تاریخ) */
  val dayStartMs: Long,
  val nowMs: Long,
  /** ساعتِ همین حالا از آغازِ روز — کلیدِ تازه شدنِ نمودارِ «امروز» */
  val hour: Int,
  /** صفحهٔ «گاوصندوق»: `null` یعنی نیست (تنظیمِ خاموش یا بی مجوز — همان سدِ `SafePanel`)؛ دفترِ ارزِ [safeCurrency] */
  val safe: SafeCore.View?,
  /** شاگردِ صندوقِ شیفت با شمارشِ کور (PAY-13، همان `DrawerRoute`): نقدِ موردِ انتظار دیده نمی‌شود */
  val blind: Boolean,
  /** ارزِ نمودار و ماندهٔ گاوصندوق (آخرین ارزِ دیده‌شدهٔ همین دستگاه، `SafeCurrencyPref.viewed`؛ نبودش در دفتر ⇒ افغانی) */
  val safeCurrency: String = SafeCurrency.AFN,
  /** ارزهای دفترِ گاوصندوق، افغانی اول — بیش از یکی ⇒ تراشهٔ ارز در گوشهٔ نمودار */
  val safeCurrencies: List<String> = listOf(SafeCurrency.AFN),
  /** نامِ هر ارز («دالر (USD)»، ارزِ افزودهٔ دکان با نامِ خودش) */
  val safeNames: Map<String, String> = emptyMap(),
  /** برگزیدنِ ارزِ نمودار (و نگه‌داشتنش برای همین دستگاه) */
  val pickSafe: (String) -> Unit = {},
)

/** گاوصندوق برای همین کاربر: تنظیمِ همین دستگاه (`SafeBookPref`) + `safe.move` + نوشتنِ `safeEntries` */
private fun safeAllowed(context: android.content.Context): Boolean =
  SafeBookPref.on(context) && ShopRole.allows(context, "safe.move") && ShopRole.canWrite(context, "safeEntries")

@Composable
private fun rememberSafeAllowed(context: android.content.Context): Boolean {
  val business by BusinessDesks.revision.collectAsState()
  val policy by ShopRole.policyVersion.collectAsState()
  return remember(context, business, policy) { safeAllowed(context) }
}

@Composable
fun rememberHeroInput(d: ShopData): HeroInput {
  val context = LocalContext.current
  val today = todayIso()
  val safeOn = rememberSafeAllowed(context)
  val blind = remember { ShopPolicy.payV2(context) && ShopPolicy.blindHere(context) }
  //  هر دقیقه یک تیک؛ ورودی فقط با عوض شدنِ ساعت (یا دفتر) از نو ساخته می‌شود
  val tick = ir.vil3ntec.tohid.ui.v3.rememberV3LiveClock(60_000) { System.currentTimeMillis() } // PERF-SCREEN: فقط وقتی دیده می‌شود
  val start = remember(today) { isoMillis(today).let { if (it > 0L) it - 12 * HomeHero.HOUR_MS else tick } }
  val hour = HomeHero.hourOf(tick, start)
  //  ارز: هر ارز دفترِ جدای خودش است (`SafeCore.views`)؛ نمودار ارزِ برگزیدهٔ همین دستگاه را نشان می‌دهد
  val book = remember(d, safeOn) { if (safeOn) SafeBook.views(d) else null }
  var viewed by remember(context) { mutableStateOf(SafeCurrencyPref.viewed(context)) }
  val pick = remember(context) { { c: String -> viewed = c; SafeCurrencyPref.setViewed(context, c) } }
  val code = book?.let { if (viewed in it) viewed else SafeCurrency.AFN } ?: SafeCurrency.AFN
  val safe = book?.get(code)
  val codes = book?.keys?.toList() ?: listOf(SafeCurrency.AFN)
  val names = remember(codes) { SafeCurrencyPref.custom(context).let { c -> codes.associateWith { SafeCurrencies.name(it, c) } } }
  return remember(today, start, hour, safe, blind, code, codes, names, pick) {
    HeroInput(today, start, System.currentTimeMillis(), hour, safe, blind, code, codes, names, pick)
  }
}

/** کادرِ «ارز» ِ برگهٔ «+» ِ گاوصندوق: آخرین ارزِ همین دستگاه (یا افغانی)، فهرستِ دکان و ارزهای دفتر، «+ ارزِ دیگر» برای صاحب/مدیر */
@Composable
private fun rememberSafeCurrency(context: android.content.Context, d: ShopData): Pair<SafeCurrencyChoice, () -> Unit> {
  var custom by remember { mutableStateOf(SafeCurrencyPref.custom(context)) }
  val inLedger = remember(d) { SafeBook.views(d).keys.toList() }
  val choices = SafeCurrencies.all(custom, inLedger)
  var code by remember { mutableStateOf(SafeCurrencies.pick(SafeCurrencyPref.last(context), choices)) }
  //  فهرستِ ارزها تنظیمِ دکان است و فقط صاحب/مدیر آن را می‌فرستد (`ShopSettingsPlan`) ⇒ «+ ارزِ دیگر» فقط برای همان‌ها
  val canAdd = remember { !ShopRole.isStaff(context) }
  val choice = SafeCurrencyChoice(
    code = code, choices = choices, name = { SafeCurrencies.name(it, custom) }, onPick = { code = it },
    onAdd = if (!canAdd) null else { c, n ->
      when (val r = SafeCurrencies.add(custom, c, n)) {
        is SafeCurrencies.Added.Bad -> r.message
        is SafeCurrencies.Added.Ok -> { SafeCurrencyPref.saveCustom(context, r.list); custom = r.list; code = r.code; null }
      }
    },
  )
  return choice to { SafeCurrencyPref.setLast(context, code) }
}

/** خطای سه‌زبانهٔ ثبتِ صندوق؛ کدِ دیگر ⇒ همان پیامِ `PayFlow` ِ برگهٔ صندوق */
private fun tillError(p: PayFlow.Problem): String = when (p.code) {
  "INSUFFICIENT_CASH" -> StrSafe.insufficientCash
  "NOTE_REQUIRED" -> StrSafe.noteRequired
  "REASON_REQUIRED" -> StrSafe.reasonRequired
  "BAD_REASON" -> StrSafe.badReason
  HeroMoney.INVALID_AMOUNT -> StrSafe.invalidAmount
  HeroMoney.SHIFT_CLOSED -> StrSafe.shiftClosed
  else -> PayFlow.message(p)
}

/**
 *  `home/money?page=till|safe` — برگهٔ «+». شناسهٔ ردیف هنگامِ باز شدن ساخته می‌شود (`key`) ⇒ دو ضربه یا تلاشِ دوباره
 *  یک ثبت است. صندوق: `HeroMoney.tillRow` روی دفترِ **همان لحظهٔ نوشتن** زیرِ قفلِ نوشتن (`ShopStore.appendAudits`،
 *  همان دری که برگهٔ «ورود/خروجِ نقد» با `appendAudit` می‌رود) و ردیفی با همان شناسه دوباره نوشته نمی‌شود.
 *  گاوصندوق: `SafeBookPref.record` (همان ثبتِ پنجرهٔ گاوصندوق: دفترِ دیسک، `AppendOnce`).
 */
@Composable
fun RouteScope.HeroMoneyRoute() {
  val context = LocalContext.current
  val page = if (args.query("page") == "safe") HomeHero.Page.SAFE else HomeHero.Page.TILL
  val allowed = page == HomeHero.Page.TILL || rememberSafeAllowed(context)
  if (!allowed) {
    LaunchedEffect(Unit) { back() }
    return
  }
  val me = remember { runCatching { SyncStore(context).accountName }.getOrDefault("") }
  val key = remember { Ulid.next() }
  val scope = rememberCoroutineScope()
  val shift = remember(data) { CashShift.current(data) }
  val closed = page == HomeHero.Page.TILL && shift == null
  val (currency, used) = rememberSafeCurrency(context, data)
  var busy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  HeroMoneySheet(
    page = page,
    shiftClosed = closed,
    busy = busy,
    error = error,
    onSubmit = submit@{ dir, text, reason, note ->
      if (busy) return@submit
      if (page == HomeHero.Page.SAFE && !safeAllowed(context)) {
        back()
        return@submit
      }
      val cur = if (page == HomeHero.Page.SAFE) currency.code else SafeCurrency.AFN
      val minor = when (val a = HeroMoney.amount(text, cur)) {
        is HeroMoney.Amount.Bad -> {
          error = if (a.code == HeroMoney.AMOUNT_REQUIRED) StrSafe.amountRequired else StrSafe.invalidAmount
          return@submit
        }
        is HeroMoney.Amount.Ok -> a.minor
      }
      busy = true
      error = null
      scope.launch {
        val now = System.currentTimeMillis()
        val result: Pair<String?, Boolean> = if (page == HomeHero.Page.TILL) {
          var w: HeroMoney.TillWrite? = null
          val ok = store.appendAudits { cur -> HeroMoney.tillWrite(cur, dir, minor, reason, note, me, now, todayIso(), key).also { w = it }.rows }
          val bad = w?.problem
          when {
            bad != null -> tillError(bad) to false
            !ok || w == null -> StrSafe.notSaved to false
            else -> null to w!!.again
          }
        } else {
          when (val r = SafeBookPref.record(store, key) { led, k -> HeroMoney.safeEntry(led, dir, minor, reason.orEmpty(), note, me, now, k, cur) }) {
            is SafeBookPref.Saved.Ok -> { used(); null to r.again }
            is SafeBookPref.Saved.Bad -> safeErrorText(r.failed) to false
            SafeBookPref.Saved.NotSaved -> StrSafe.notSaved to false
          }
        }
        busy = false
        val (message, again) = result
        if (message == null) {
          toasts.show(if (again) StrSafe.already else StrSafe.saved, V3Tone.SUCCESS)
          back()
        } else error = message
      }
    },
    onOpenDrawer = {
      back()
      nav.open(SalesPaths.DRAWER_OPEN)
    },
    onClose = { back() },
    currency = currency.takeIf { page == HomeHero.Page.SAFE },
  )
}
