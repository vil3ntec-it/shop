package ir.vil3ntec.tohid.ui.screens

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ShopDayChoice
import ir.vil3ntec.tohid.core.calendar.ShopDay
import ir.vil3ntec.tohid.core.cost.CostMethod
import ir.vil3ntec.tohid.core.cost.CostPolicy
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrBranches
import ir.vil3ntec.tohid.core.i18n.StrHome
import ir.vil3ntec.tohid.core.i18n.StrInvoices
import ir.vil3ntec.tohid.core.i18n.StrMoney
import ir.vil3ntec.tohid.core.i18n.StrOnline
import ir.vil3ntec.tohid.core.i18n.StrReach
import ir.vil3ntec.tohid.core.i18n.StrReportPages
import ir.vil3ntec.tohid.core.i18n.StrReports
import ir.vil3ntec.tohid.core.i18n.StrRisk
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.core.i18n.StrSimpleAsk
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.core.i18n.StrStockPages
import ir.vil3ntec.tohid.core.keymap.KeyMap
import ir.vil3ntec.tohid.core.report.ReportBoard
import ir.vil3ntec.tohid.core.report.ReportCore
import ir.vil3ntec.tohid.core.report.ReportTables
import ir.vil3ntec.tohid.core.calendar.CivilDays
import ir.vil3ntec.tohid.core.risk.Anomalies
import ir.vil3ntec.tohid.core.risk.CashierAlerts
import ir.vil3ntec.tohid.data.AnomalyBook
import ir.vil3ntec.tohid.data.ReportBridge
import ir.vil3ntec.tohid.data.ReportCsv
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.Xlsx
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.ui.Platform
import ir.vil3ntec.tohid.ui.components.common.PillTone
import ir.vil3ntec.tohid.ui.components.common.ScreenKind
import ir.vil3ntec.tohid.ui.components.common.SegmentTab
import ir.vil3ntec.tohid.ui.components.common.SegmentedTabs
import ir.vil3ntec.tohid.ui.components.common.StatCard
import ir.vil3ntec.tohid.ui.components.common.Metric
import ir.vil3ntec.tohid.ui.components.common.MetricRows
import ir.vil3ntec.tohid.ui.components.common.StatDelta
import ir.vil3ntec.tohid.ui.components.common.StatusPill
import ir.vil3ntec.tohid.ui.components.common.Trend
import ir.vil3ntec.tohid.ui.components.common.ViewMode
import ir.vil3ntec.tohid.ui.components.common.ViewModeToggle
import ir.vil3ntec.tohid.ui.components.common.rememberViewMode
import ir.vil3ntec.tohid.ui.theme.Shape
import ir.vil3ntec.tohid.ui.theme.Shop
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.InsertChart
import ir.vil3ntec.tohid.ui.desk.rememberDeskLoad
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/**
 *  «گزارشِ تازه» — صفحه‌های گزارش و کارت‌های خانه روی هستهٔ مشترکِ گزارش
 *  (`core/report`، همان منطقِ وب) — RPT-01/02/03/06/09/11، v3 §۱۹.۵ بند ۲.
 *
 *  پشتِ تنظیمِ «گزارشِ تازه» ِ هر دستگاه (همگام نمی‌شود؛ دفتر دست نمی‌خورد)؛ تصمیمِ ۳-۲۲: **پیش‌فرض روشن** ([stored])، خاموشِ
 *  خودِ دستگاه می‌ماند. خاموش ⇒ همان صفحه‌های `ReportEngine` و داشبوردِ پیشین، بی هیچ تغییری.
 */
object ReportFresh {
  private const val PREFS = "tohid-ui"
  private const val KEY = "report_fresh"
  private const val COST_KEY = "report_cost"

  val on = mutableStateOf(true)
  fun stored(saved: Boolean?): Boolean = saved ?: true // تصمیمِ ۳-۲۲: هرگز ذخیره نشده (نصبِ تازه یا پیش از این نسخه) ⇒ روشن

  /**
   *  RPT-03: روشِ بهای سود و حاشیه (`CostPolicy` ِ core) — همین دستگاه، همگام نمی‌شود؛ پیش‌فرض
   *  روشِ مصوبِ D-23 (میانگینِ موزون)؛ «قیمت خرید روی قلم» انتخابی و «تقریبی».
   */
  val cost = mutableStateOf(CostPolicy.DEFAULT)
  private var saveCost: (CostMethod) -> Unit = {}

  /** مقصدِ کلیکِ کارت/نشانِ خانه — صفحهٔ گزارش آن را برمی‌دارد و پاک می‌کند */
  val preset = mutableStateOf<ReportBoard.Preset?>(null)
  private var loaded = false

  fun load(context: android.content.Context) {
    if (loaded) return
    loaded = true
    on.value = runCatching { context.getSharedPreferences(PREFS, 0).let { stored(if (it.contains(KEY)) it.getBoolean(KEY, true) else null) } }.getOrDefault(true)
    val app = context.applicationContext
    cost.value = CostPolicy.parse(runCatching { app.getSharedPreferences(PREFS, 0).getString(COST_KEY, null) }.getOrNull())
    saveCost = { m -> runCatching { app.getSharedPreferences(PREFS, 0).edit().putString(COST_KEY, m.id).apply() } }
  }

  fun setCost(m: CostMethod) {
    cost.value = m
    saveCost(m)
  }

  fun set(context: android.content.Context, value: Boolean) {
    on.value = value
    runCatching { context.getSharedPreferences(PREFS, 0).edit().putBoolean(KEY, value).apply() }
  }

  fun open(target: ReportBoard.Preset, onOpen: (String) -> Unit) {
    preset.value = target
    onOpen("reports")
  }
}

/** کلیدِ «گزارشِ تازه» — روی صفحهٔ گزارشِ قدیم و تازه، همان یک تنظیم */
@Composable
fun ReportFreshSwitch(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  LaunchedEffect(Unit) { ReportFresh.load(context) }
  Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.padding(end = 8.dp)) {
      Text(StrReach.freshOn, style = MaterialTheme.typography.labelLarge, color = Shop.colors.text, fontWeight = FontWeight.SemiBold)
      Text(StrReportPages.trialThisDevice, style = MaterialTheme.typography.labelSmall, color = Shop.colors.muted)
    }
    Switch(
      checked = ReportFresh.on.value,
      onCheckedChange = { ReportFresh.set(context, it) },
      modifier = Modifier.semantics { contentDescription = StrReach.freshOn },
    )
  }
}

private fun tone(t: String) = when (t) {
  "success" -> PillTone.SUCCESS
  "warning" -> PillTone.WARNING
  "danger" -> PillTone.DANGER
  else -> PillTone.NEUTRAL
}

private fun kpiText(k: ReportBoard.Kpi) = if (k.kind == "money") "${money(k.value / 100.0)} ؋" else k.value.toString()

private fun kpiDelta(k: ReportBoard.Kpi): StatDelta? {
  val text = k.deltaText ?: return null
  val trend = when (k.trend) { "up" -> Trend.UP; "down" -> Trend.DOWN; else -> Trend.FLAT }
  return StatDelta(text, trend, good = k.good == true)
}

/** گوشی: چند عددِ اصلیِ امروز پیدا (فروشِ خالص، فاکتورها، سود، میانگین)؛ بقیه با «بیشتر» */
private const val PHONE_KPIS = 4

/** تابلوی امروز از همان هسته — یک بار به ازای هر دفتر و روز */
@Composable
private fun rememberHome(d: ShopData, showMoney: Boolean): ReportBoard.Home {
  val today = ir.vil3ntec.tohid.todayIso()
  val cost = ReportFresh.cost.value
  return remember(d, today, showMoney, cost) {
    ReportBoard.build(ReportBridge.ledgerOf(d), today, ReportBridge.deviceClock(), ReportFreshModel.costingOf(cost), CostPolicy.approved(cost), money = showMoney)
  }
}

/**
 *  کارت‌های آماری و نشان‌های وضعیتِ خانه (v3 §۱۹.۵ بند ۲). هر کارت و نشان با کلیک
 *  صفحهٔ گزارش را روی همان فهرستِ فیلترشده باز می‌کند؛ عددِ کارت همان جمعِ آن فهرست است.
 *  دفترِ خالی ⇒ صفر، نه عددِ نمونه.
 */
@Composable
fun HomeKpis(d: ShopData, onOpen: (String) -> Unit, showMoney: Boolean, columns: Int, modifier: Modifier = Modifier) {
  val home = rememberHome(d, showMoney)
  Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    //  ۶۳w (صاحب‌کار: «کادرهای بزرگ نه»): فهرستِ فشرده — گوشی چهار عددِ اصلی و بقیه زیرِ «… عددِ دیگر»؛ پهن همه
    MetricRows(
      home.kpis.map { k -> Metric(k.title, kpiText(k), k.period, kpiDelta(k), onClick = { ReportFresh.open(k.target, onOpen) }) },
      top = if (columns <= 2) PHONE_KPIS else Int.MAX_VALUE,
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      home.pills.forEach { p ->
        StatusPill(
          p.text, tone(p.tone),
          Modifier.clip(Shape.badge).clickable(role = Role.Button, onClickLabel = Str.showList) { ReportFresh.open(p.target, onOpen) },
        )
      }
    }
  }
}

/* ══════════════════════════ کامپیوتر ══════════════════════════ */

/** نتیجهٔ یک بارِ «گزارشِ تازه» ِ کامپیوتر — همه بیرون از رشتهٔ صفحه ساخته می‌شوند (`claude/e-desk-d3b`) */
private class FreshLoad(
  val tab: String,
  val ledger: ir.vil3ntec.tohid.core.report.ReportLedger,
  val view: ReportFreshModel.View,
  val dayEnd: DayEndModel.Built?,
  val heat: ir.vil3ntec.tohid.core.report.SalesHeatmap?,
  val gaps: List<ReportTables.Table>?,
  val promo: PromoFresh.View?,
  val stockCost: ReportCore.StockCost?,
  /** روندِ فروشِ خالصِ بازه (برچسب، افغانی) — نمودارِ کنارِ جدول */
  val trend: List<Pair<String, Double>>,
)

/**
 *  صفحهٔ گزارشِ تازه — کامپیوتر. زبانه‌ها: امروز، فروش (شش تفکیک)، سود و حاشیه (تقریبی)، سنِ بدهی، ضدتقلب، …؛ جدول
 *  (مرتب‌شدنی با کلیک روی سرستون) یا کارت، اکسل و چاپ با همان کلیدهای مرکزی (Ctrl+E / Ctrl+P).
 *  «گزارش‌ها» ِ کامپیوتر (گزارشِ تازه، پیش‌فرض روشن) — صفحهٔ داشبوردی (`claude/e-desk-d3b`): یک نوارِ ابزار (گزارش، دوره،
 *  تفکیک و روزِ «پایانِ روز» همه کادرِ کشویی؛ نما، چاپ، PDF و اکسل)، ردیفِ کارت‌های KPI ِ همان زبانه، و جدول با نمودارِ
 *  روند و سهمِ روش‌های پرداخت در کنار (فروش و سود). دفتر، جدول‌ها و همهٔ زبانه‌های سنگین بیرون از رشتهٔ صفحه.
 */
@Composable
fun DeskFreshReports(d: ShopData, snackbar: SnackbarHostState) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val money = remember { ir.vil3ntec.tohid.data.ShopRole.canSeeMoney(context) }
  //  RPT-17: «شماره‌های جاافتاده» با همان تنظیمِ زبانهٔ «گزارش‌ها» (`DocGapsPref`)
  val gapsOn = remember { ir.vil3ntec.tohid.data.DocGapsPref.on(context) }
  //  PRM-16: «اثرِ تخفیف» فقط وقتی دفتر قلمِ تخفیفِ خودکار دارد؛ PRD-15: «بهای میانگین» — هر دو فقط برای کسی که پول را می‌بیند
  val promoHas = remember(d) { ir.vil3ntec.tohid.data.PromoEffectBook.has(d) }
  val tabs = remember(money, gapsOn, promoHas) {
    StockCostFresh.tabs(
      PromoFresh.tabs(DocGapsFresh.tabs(HeatmapModel.tabs(DayEndModel.tabs(ReportFreshModel.tabs(money), money), money), gapsOn), money, promoHas),
      money,
    )
  }
  val today = ir.vil3ntec.tohid.todayIso()
  val clock = remember { ReportBridge.deviceClock() }

  var tab by remember { mutableStateOf(tabs.first().id) }
  var day by remember { mutableStateOf(today) }
  var span by remember { mutableStateOf("month") }
  var dim by remember { mutableStateOf("product") }
  //  کلیکِ کارتِ خانه ⇒ همان زبانه، بازه و تفکیک
  val pending = ReportFresh.preset.value
  LaunchedEffect(pending) {
    if (pending != null) {
      if (tabs.any { it.id == pending.tab }) tab = pending.tab
      if (pending.span in ReportBoard.SPANS) span = pending.span
      if (pending.dim in ReportBoard.DIMS) dim = pending.dim
      ReportFresh.preset.value = null
    }
  }
  val def = tabs.firstOrNull { it.id == tab } ?: tabs.first()
  val cost = ReportFresh.cost.value
  val lineSeller = remember { ir.vil3ntec.tohid.data.LineSellerPref.on(context) } // POS-23: «کاربر» به فروشندهٔ هر ردیف
  //  RPT-13: − / + دوره و Ctrl+Shift+C «مقایسه با دورهٔ قبل» — همان `ReportKeysPref` ِ «گزارش‌ها» (کلاسِ A، پیش‌فرض روشن)؛
  //  فقط زبانه‌ای که بازه‌اش صریح ساخته می‌شود (`ReportFreshModel.SHIFTABLE`) و بازه‌ای که دورهٔ قبل دارد (نه سه‌ماهه و «همه»)
  val keys = remember { ir.vil3ntec.tohid.data.ReportKeysPref.on(context) }
  var shift by remember(span) { mutableStateOf(0) }
  var compare by remember { mutableStateOf(false) }
  val shifting = keys && def.ranged && def.id in ReportFreshModel.SHIFTABLE && ReportFreshModel.canShift(span, today, -1)
  val rng = remember(span, today, shift, shifting) { ReportFreshModel.rangeOf(span, today, if (shifting) shift else 0) }
  val comparing = keys && def.id in ReportFreshModel.COMPARABLE
  var showCharts by remember(def.id) { mutableStateOf(false) }
  fun step(by: Int) { if (ReportFreshModel.canShift(span, today, shift + by)) shift += by }
  //  PERF (e-desk-d3b): دفتر و هر زبانه بیرون از رشتهٔ صفحه — ۱۵۰ هزار قلمِ فروش صفحه را نمی‌خواباند
  val ledgerNow = rememberDeskLoad(d) { ReportBridge.ledgerOf(d) }
  val weekStart = ShopDayChoice.weekStart
  val load = rememberDeskLoad(ledgerNow, def.id, span, dim, today, cost, lineSeller, rng, day, weekStart) {
    val ledger = ledgerNow ?: return@rememberDeskLoad null
    val view = ReportFreshModel.view(ledger, def.id, span, dim, today, clock, ReportFreshModel.costingOf(cost), lineSeller, rng)
    FreshLoad(
      tab = def.id,
      ledger = ledger,
      view = view,
      //  RPT-04: «پایانِ روز» از شیفت‌ها و دفتر (نه فقط `ReportLedger`)
      dayEnd = if (def.id == DayEndModel.TAB_ID) DayEndModel.build(d, day, clock, ReportBridge.nowMs(), ReportBridge.offsetMinutes()) else null,
      //  RPT-08: «ساعت و روز» از فروش‌ها و برگشت‌های دفتر در همان بازه
      heat = if (def.id == HeatmapModel.TAB_ID) {
        HeatmapModel.build(d, rng, ReportBridge.offsetMinutes(), ShopDay.dayStartMinutes(ShopDayChoice.hours), ShopDayChoice.weekStart)
      } else null,
      gaps = if (def.id == DocGapsFresh.TAB_ID) DocGapsFresh.tables(d, today) else null,
      //  PRM-16: اثرِ هر تخفیف با همان روشِ بهای «سود و حاشیه» (`ReportFresh.cost`)
      promo = if (def.id == PromoFresh.TAB_ID) PromoFresh.view(d, ledger, span, today, clock, cost) else null,
      //  PRD-15: بهای میانگینِ هر کالا و ارزشِ موجودی از همان بازپخشِ میانگینِ موزون؛ فقط خواندنی
      stockCost = if (def.id == StockCostFresh.TAB_ID) ir.vil3ntec.tohid.core.report.ReportCore.stockCost(ledger) else null,
      trend = if (view.sales != null) DeskReportTrend.of(d, view.sales, rng.from, rng.to, today) else emptyList(),
    )
  }?.takeIf { it.tab == def.id }
  //  RPT-04 / S48: ریزِ تراکنش‌های یک روش (کلیک یا Enter روی ردیفِ «نقد» ِ «پایانِ روز»)
  var drill by remember(day) { mutableStateOf<String?>(null) }
  //  RPT-13: ریزِ ردیفِ تفکیکِ فروش («فروش» و «سود و حاشیه»؛ کلیک یا Enter) ⇐ فاکتورهای همان ردیف
  var salesDrill by remember(def.id, span, dim) { mutableStateOf<ReportTables.Table?>(null) }
  //  RPT-13: ریزِ ردیفِ «امروز» (فاکتورهای همان روز)، «بدهی‌ها» (سندهای باز) و «تقلب» (رویدادهای همان کاربر)؛ جدول و یادداشت
  var rowDrill by remember(def.id, span) { mutableStateOf<Pair<ReportTables.Table, String>?>(null) }
  fun saleDoc(id: String) = DayEndModel.docLabel(d, "sale:$id")
  fun debtDoc(id: String): String =
    d.transactions.find { it.id == id }?.let { t -> t.refId?.let { r -> d.sales.find { it.id == r } }?.let { saleDoc(it.id) } ?: t.notes.trim().ifEmpty { StrReportPages.docDebt } }
      ?: d.purchases.find { it.id == id }?.let { p -> StrReportPages.docPurchase + p.notes.trim().let { if (it.isEmpty()) "" else " — $it" } }
      ?: ""
  val tables = load?.let { l -> l.dayEnd?.tables ?: l.heat?.let { HeatmapModel.tables(it) } ?: l.gaps ?: l.promo?.let { PromoFresh.tables(it) } ?: l.stockCost?.let { StockCostFresh.tables(it) } ?: l.view.tables }.orEmpty()
  val viewMode = rememberViewMode("report-fresh", ScreenKind.MANAGEMENT, ViewMode.CARD)
  val name = "گزارش-${def.label}-${if (def.id == DayEndModel.TAB_ID) day else today}".replace(' ', '-') // داده: نامِ پروندهٔ خروجی

  fun sheet() = ReportCsv.Sheet(name, ReportFreshModel.exportRows(tables))
  fun print() = ir.vil3ntec.tohid.print.ReportPrint.print(context, sheet(), name)
  fun excel() { Platform.saveFile("$name.xlsx", Xlsx.of(sheet()))?.let { scope.launch { snackbar.showSnackbar(StrSale.savedTo(it)) } } }
  //  RPT-11: PDF ِ مستقیم — همان جدول‌های چاپ، بی پنجرهٔ چاپ (فقط در «گزارشِ تازه»، پشتِ `report_fresh`)
  //  کامپیوتر: پنجرهٔ ذخیره؛ گوشی: «فرستادن» (همان راهِ PDF ِ فاکتور). ساختنِ صفحه‌ها بیرون از نخِ صفحه.
  fun pdf() {
    val s = sheet()
    scope.launch {
      val msg = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ir.vil3ntec.tohid.print.ReportPrint.savePdf(context, s, name) }
      snackbar.showSnackbar(msg)
    }
  }

  ir.vil3ntec.tohid.ui.desk.DeskPage(
    Modifier
      .onPreviewKeyEvent { e ->
        when {
          e.matches(KeyMap.GLOBAL_PRINT) -> { print(); true }
          e.matches(KeyMap.GLOBAL_EXPORT) -> { excel(); true }
          shifting && e.matches(KeyMap.REPORTS_PREV_PERIOD) -> { step(-1); true }
          shifting && e.matches(KeyMap.REPORTS_NEXT_PERIOD) -> { step(1); true }
          comparing && e.matches(KeyMap.REPORTS_COMPARE) -> { compare = !compare; true }
          else -> false
        }
      },
  ) {
    /* ۱ ─ نوارِ ابزار: گزارش، روز، دوره، تفکیک | گزارشِ تازه، نما، چاپ، PDF، اکسل — همه کادرِ کشویی، می‌پیچد */
    DeskReportToolbar(
      tabs = tabs.map { it.id to it.label }, tab = def.id, onTab = { tab = it },
      days = if (def.id == DayEndModel.TAB_ID) DayEndModel.days(today).map { it to DayEndModel.dayLabel(it, today, ::formatDate) } else null, day = day, onDay = { day = it },
      spans = if (def.ranged) ReportBoard.SPANS.map { it to ReportBoard.SPAN_LABELS.getValue(it) } else null, span = span, onSpan = { span = it },
      dims = if (def.id == "sales" || def.id == "profit") ReportBoard.DIMS.map { it to ReportBoard.DIM_LABELS.getValue(it) } else null, dim = dim, onDim = { dim = it },
      view = viewMode, onPrint = ::print, onPdf = ::pdf, onExcel = ::excel,
      charts = showCharts.takeIf { (def.id == "sales" || def.id == "profit") && money },
      onCharts = { showCharts = it },
      period = {
        if (shifting || comparing) FreshPeriodBar(shifting, comparing, compare, rng, onStep = ::step, onCompare = { compare = !compare })
      },
    )
    if (shifting && shift != 0) ir.vil3ntec.tohid.ui.desk.DeskNote(StrSimpleAsk.range(formatDate(rng.from), formatDate(rng.to)))
    if (comparing && compare) ReportCompareLine(d, def.id, ReportFreshModel.keysSpan(span), rng.from, rng.to, today)

    val l = load
    if (l == null) {
      ir.vil3ntec.tohid.ui.desk.DeskSkeleton(Modifier.fillMaxWidth().weight(1f))
    } else {
      val ledger = l.ledger
      val view = l.view
      val dayEnd = l.dayEnd
      /* ۲ ─ کارت‌های KPI ِ همین زبانه */
      when {
        dayEnd != null -> DayEndSummary(dayEnd)
        l.heat != null -> HeatmapSummary(l.heat)
        l.gaps != null -> Unit   // RPT-17: شمارها در خودِ جدول‌اند
        l.promo != null -> PromoSummary(l.promo)
        l.stockCost != null -> StockCostSummary(l.stockCost)
        else -> Summary(view, def.id, d, money)
      }

      /* ۳ ─ جدول‌ها؛ فروش و سود: نمودارِ روند و سهمِ روش‌ها در کنار */
      val charts = showCharts && view.sales != null && (def.id == "sales" || def.id == "profit") && money
      BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val chartWidth = (maxWidth * .34f).coerceIn(230.dp, 380.dp)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(ir.vil3ntec.tohid.ui.desk.DeskSpace.gap)) {
          Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(ir.vil3ntec.tohid.ui.desk.DeskSpace.x3)) {
            if (tables.isEmpty()) ir.vil3ntec.tohid.ui.desk.DeskNote(StrReportPages.noReport)
            var tableIndex by remember(def.id) { mutableStateOf(0) }
            val current = tables.getOrNull(tableIndex) ?: tables.firstOrNull()
            if (current != null && tables.size > 1) ReportMenu(current.title, tables.map { it.title }) { tableIndex = it }
            current?.let { t ->
              val sales = view.sales
              val onRow: ((List<JsonPrimitive>) -> Unit)? = when {
                dayEnd != null && t.id == DayEndModel.METHODS_ID -> { row -> DayEndModel.methodOf(dayEnd.report, row.first().content)?.let { drill = it } }
                sales != null && (t.id.startsWith("sales.") || t.id == "profit") -> { row ->
                  val dimNow = if (dim in ReportBoard.DIMS) dim else "product"
                  //  POS-23: «فروشندهٔ هر ردیف» ⇒ ریزِ «کاربر» به فروشندهٔ ردیف؛ خاموش ⇒ همان فراخوانِ امروز
                  salesDrill = if (lineSeller) ReportFreshModel.drill(ledger, sales, dimNow, t.rows.indexOf(row), row.first().content, clock, lineSeller = true, doc = ::saleDoc)
                  else ReportFreshModel.drill(ledger, sales, dimNow, t.rows.indexOf(row), row.first().content, clock, ::saleDoc)
                }
                t.id == "today" -> { row ->
                  ReportFreshModel.dayDrill(ledger, row, clock, ::saleDoc)?.let { rowDrill = it to StrReportPages.dayDrillNote }
                }
                view.debts != null && t.id.startsWith("debts.") -> { row ->
                  ReportFreshModel.debtDrill(ledger, view.debts, t.id == "debts.suppliers", t.rows.indexOf(row), row.first().content, clock, ::debtDoc)
                    ?.let { rowDrill = it to StrReportPages.debtDrillNote }
                }
                view.fraud != null && t.id == "fraud" -> { row ->
                  ReportFreshModel.fraudDrill(ledger, view.fraud, t.rows.indexOf(row), clock, ::saleDoc)
                    ?.let { rowDrill = it to StrReportPages.fraudDrillNote }
                }
                else -> null
              }
              if (viewMode.mode == ViewMode.TABLE) FreshTable(t, Modifier.weight(1f, fill = false).fillMaxWidth(), onRow)
              else ReportTiles(t, Modifier.weight(1f).fillMaxWidth(), onRow)
            }
            ir.vil3ntec.tohid.ui.desk.DeskNote(StrReportPages.sourceNote)
          }
          if (charts) DeskReportCharts(l.trend, view.sales!!, Modifier.width(chartWidth).fillMaxHeight())
        }
      }
    }
  }
  drill?.let { m ->
    val detail = remember(d, day, m) { DayEndModel.details(d, day, m, clock, ReportBridge.offsetMinutes()) }
    DayEndDetailDialog(detail) { drill = null }
  }
  salesDrill?.let { t ->
    DayEndDetailDialog(t, note = StrReportPages.salesDrillNote) { salesDrill = null }
  }
  rowDrill?.let { (t, note) -> DayEndDetailDialog(t, note = note) { rowDrill = null } }
}

@Composable
private fun Summary(view: ReportFreshModel.View, tab: String, d: ShopData, showMoney: Boolean) {
  //  کامپیوتر (`claude/e-desk-d3b`): کارتِ KPI ِ کامپیوتر با رنگ‌های آرامِ همان نقشه (بی صورتی)، به ترتیبِ ثابت
  val hues = listOf(ir.vil3ntec.tohid.ui.v3.V3Hue.BRAND, ir.vil3ntec.tohid.ui.v3.V3Hue.SKY, ir.vil3ntec.tohid.ui.v3.V3Hue.MINT, ir.vil3ntec.tohid.ui.v3.V3Hue.AMBER, ir.vil3ntec.tohid.ui.v3.V3Hue.VIOLET)
  val order = intArrayOf(0)
  @Composable fun card(title: String, value: String, period: String, m: Modifier) {
    val hue = hues[order[0]++ % hues.size]
    DeskReportMetric(title, value, ir.vil3ntec.tohid.ui.desk.DeskHues.tone(hue).ink, m) {
      if (period.isNotBlank() && period.none { it.isDigit() }) ir.vil3ntec.tohid.ui.desk.DeskNote(period)
    }
  }
  fun af(v: Long) = "${money(v / 100.0)} ؋"
  when (tab) {
    //  کامپیوتر (`claude/e-desk-d3b`): همان تابلوی «امروز» با کارتِ KPI ِ کامپیوتر، بیرون از رشتهٔ صفحه
    "today" -> DeskTodayKpis(d, showMoney)
    "sales" -> view.sales?.let { s ->
      val p = if (s.from == s.to) formatDate(s.from) else if (s.from == "0000-01-01") StrReports.allDates else StrSimpleAsk.range(formatDate(s.from), formatDate(s.to))
      DeskReportStrip {
        card(StrReports.netSales, af(s.totals.netSales), p, Modifier.weight(1f))
        card(StrInvoices.colInvoice, s.totals.invoices.toString(), p, Modifier.weight(1f))
        card(Str.discount, af(s.totals.discount), p, Modifier.weight(1f))
        card(StrBranches.returns, af(s.totals.returns), p, Modifier.weight(1f))
        card(StrReportPages.avgTicket, af(s.totals.avgTicket), p, Modifier.weight(1f))
      }
    }
    "profit" -> view.sales?.let { s ->
      val p = if (s.from == s.to) formatDate(s.from) else if (s.from == "0000-01-01") StrReports.allDates else StrSimpleAsk.range(formatDate(s.from), formatDate(s.to))
      //  RPT-03: روشِ بها همان که هسته با آن حساب کرد (`s.costing`)، نه حدسِ صفحه
      val m = CostPolicy.parse(s.costing)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DeskReportStrip {
          card(StrReports.netSales, af(s.totals.netSales), p, Modifier.weight(1f))
          card(CostPolicy.label(StrReportPages.cogs, m), af(s.totals.cogs), p, Modifier.weight(1f))
          card(CostPolicy.label(StrReports.grossProfit, m), af(s.totals.grossProfit), p, Modifier.weight(1f))
          card(CostPolicy.label(StrReportPages.margin, m), s.totals.marginBp?.let(ReportFreshModel::percent) ?: "—", p, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(StrReportPages.costMethod, style = MaterialTheme.typography.labelLarge, color = Shop.colors.text)
          SegmentedTabs(CostMethod.entries.map { SegmentTab(it, it.label) }, m, { ReportFresh.setCost(it) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (s.totals.profitApproximate) StatusPill(StrReportPages.profitApprox, PillTone.WARNING) else StatusPill(StrReportPages.profitFinal, PillTone.SUCCESS)
          Spacer(Modifier.width(8.dp))
          Text(
            CostPolicy.explain(m) + " " +
              (if (s.totals.costEstimatedLines > 0) StrReportPages.noCostLines(s.totals.costEstimatedLines) else ""),
            style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted,
          )
        }
      }
    }
    "debts" -> view.debts?.let { x ->
      val late = x.customers.rows.count { (it.buckets.lastOrNull() ?: 0L) > 0 }
      DeskReportStrip {
        card(StrHome.receivablesCustomers, af(x.customers.totals.balance), StrReportPages.untilToday, Modifier.weight(1f))
        card(StrReportPages.owingCustomers, x.customers.rows.count { it.balance > 0 }.toString(), StrReportPages.untilToday, Modifier.weight(1f))
        card(StrReportPages.creditOver(x.buckets.lastOrNull() ?: 0), late.toString(), StrOnline.customer, Modifier.weight(1f))
        card(StrReportPages.owedToSuppliers, af(x.suppliers.totals.balance), StrReportPages.untilToday, Modifier.weight(1f))
      }
    }
    "fraud" -> view.fraud?.let { f ->
      val p = if (f.from == f.to) formatDate(f.from) else if (f.from == "0000-01-01") StrReports.allDates else StrSimpleAsk.range(formatDate(f.from), formatDate(f.to))
      val alerts = remember(f) { ReportBoard.alertsOf(f) }
      //  AI-08: تنظیمِ خاموشِ «تشخیصِ ناهنجاری» (`AnomalyPref`) ⇒ `null` و همان کادرِ RSK-10
      val anomalyOn = rememberAnomalyOn()
      val findings = remember(d, f, alerts, anomalyOn) {
        AnomalyBook.view(anomalyOn, d, f.from, f.to, alerts, ReportBridge.offsetMinutes(), ir.vil3ntec.tohid.todayIso())
      }
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DeskReportStrip {
          card(StrReportPages.invoiceVoids, f.totals.voidCount.toString(), p, Modifier.weight(1f))
          card(StrBranches.returns, f.totals.returnCount.toString(), p, Modifier.weight(1f))
          card(StrStock.removeRow, f.totals.lineDeleteCount.toString(), p, Modifier.weight(1f))
          card(StrSale.noSaleOpens, f.totals.noSaleCount.toString(), p, Modifier.weight(1f))
          card(StrReportPages.needApproval, f.totals.overrideCount.toString(), p, Modifier.weight(1f))
        }
        if (findings != null) AnomalyBox(findings) else if (alerts.isNotEmpty()) CashierAlertBox(alerts)
      }
    }
  }
}

/** RSK-10 — هشدارِ رفتارِ غیرعادیِ صندوقدار: فقط نشان می‌دهد، چیزی را نمی‌بندد */
@Composable
private fun CashierAlertBox(alerts: List<CashierAlerts.Alert>) {
  fun kind(k: CashierAlerts.Kind) = when (k) {
    CashierAlerts.Kind.VOID -> StrRisk.voids
    CashierAlerts.Kind.DISCOUNT -> StrRisk.discounts
    CashierAlerts.Kind.NO_SALE -> StrRisk.noSales
  }
  Column(
    Modifier.fillMaxWidth().clip(Shape.card).border(1.dp, Shop.colors.danger, Shape.card).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      StatusPill(StrRisk.title(alerts.size), PillTone.DANGER)
      Spacer(Modifier.width(8.dp))
      Text(StrRisk.rule, style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted)
    }
    alerts.forEach { a ->
      Text(
        StrRisk.line(a.key, kind(a.kind), a.count, a.invoices, a.peerCount, a.peerInvoices),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

/** AI-08 — یافته‌های تشخیصِ ناهنجاری (`core/risk/Anomalies`، هشدارهای RSK-10 هم در همین فهرست): فقط «نیازمندِ بررسی» */
@Composable
private fun AnomalyBox(findings: List<Anomalies.Finding>) {
  val shown = 40
  fun tone(s: Anomalies.Severity) = when (s) {
    Anomalies.Severity.HIGH -> PillTone.DANGER
    Anomalies.Severity.MEDIUM -> PillTone.WARNING
    Anomalies.Severity.LOW -> PillTone.INFO
  }
  Column(
    Modifier.fillMaxWidth().clip(Shape.card).border(1.dp, if (findings.isEmpty()) Shop.colors.border else Shop.colors.warning, Shape.card).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      StatusPill(if (findings.isEmpty()) StrReportPages.nothingToReview else StrReportPages.needReview(findings.size), if (findings.isEmpty()) PillTone.SUCCESS else PillTone.WARNING)
      Spacer(Modifier.width(8.dp))
      Text(
        StrReportPages.anomalyNote,
        style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted,
      )
    }
    findings.take(shown).forEach { x ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        StatusPill(Anomalies.severityText(x.severity), tone(x.severity))
        Spacer(Modifier.width(8.dp))
        Text(
          (x.dayJdn?.let { formatDate(CivilDays.isoOf(it)) + " · " } ?: "") + x.reason,
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }
    if (findings.size > shown) Text(StrReportPages.andMore(findings.size - shown), style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted)
  }
}

internal fun Modifier.reportDrillKey(open: (() -> Unit)?): Modifier =
  if (open == null) this else onPreviewKeyEvent { e ->
    if (e.matches(KeyMap.REPORTS_DRILL)) { open(); true } else false
  }

@Composable
internal fun FreshTable(t: ReportTables.Table, modifier: Modifier, onRow: ((List<JsonPrimitive>) -> Unit)? = null) {
  if (ir.vil3ntec.tohid.ui.Platform.DESKTOP) DeskFreshTable(t, modifier, onRow)
  else ReportTiles(t, modifier, onRow)
}

@Composable
fun PhoneFreshReports(d: ShopData) {
  val context = LocalContext.current
  val money = remember { ir.vil3ntec.tohid.data.ShopRole.canSeeMoney(context) }
  val today = ir.vil3ntec.tohid.todayIso()
  val clock = remember { ReportBridge.deviceClock() }
  val cost = ReportFresh.cost.value
  val fresh = rememberOffMainFor(listOf(money, today, cost), d) { step ->
    PhoneFresh.build(d, today, clock, money, cost, ReportBridge.nowMs(), ReportBridge.offsetMinutes(), step)
  }
  if (fresh == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ir.vil3ntec.tohid.ui.v3.V3LiveSpinner(Modifier.size(24.dp)) }
    return
  }
  val debts = fresh.debts
  val todayTables = fresh.todayTables
  val dayEnd = fresh.dayEnd
  val stockCost = fresh.stockCost
  val promo = fresh.promo
  var heatSpan by remember { mutableStateOf(HeatmapModel.PHONE_SPANS.first()) }
  val labels = buildList {
    add(Str.today)
    add(StrReportPages.customerAging)
    if (money) add(HeatmapModel.TAB.label)
    if (stockCost != null) add(StrStockPages.stockValueAvg)
    if (promo != null) add(StrReportPages.promoTab)
  }
  var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
  val active = labels.getOrNull(section) ?: Str.today
  val heat = if (money && active == HeatmapModel.TAB.label) {
    val start = ShopDay.dayStartMinutes(ShopDayChoice.hours)
    rememberOffMainFor(heatSpan, d, today, start, ShopDayChoice.weekStart) {
      if (money) HeatmapModel.build(d, ReportBoard.range(heatSpan, today), ReportBridge.offsetMinutes(), start, ShopDayChoice.weekStart)
      else null
    }
  } else null
  LaunchedEffect(ReportFresh.preset.value) { ReportFresh.preset.value = null }

  LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(StrReportPages.todayAging, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Shop.colors.text)
        ReportFreshSwitch()
      }
      Spacer(Modifier.height(8.dp))
      OutlinedButton(
        onClick = {
          val name = "گزارش-امروز-و-بدهی-$today" // داده: نامِ پروندهٔ خروجی
          ir.vil3ntec.tohid.print.ReportPrint.print(context, ReportCsv.Sheet(name, ReportFreshModel.exportRows(todayTables + debts.tables + dayEnd?.tables.orEmpty())), name)
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) { Text(StrMoney.printPdf) }
    }
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.chunked(2).forEachIndexed { group, pair ->
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEachIndexed { index, label ->
              val selected = label == active
              val shape = androidx.compose.foundation.shape.RoundedCornerShape(15.dp)
              Box(Modifier.weight(1f).clip(shape)
                .background(if (selected) MaterialTheme.colorScheme.primary else Shop.colors.surfaceSolid)
                .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else Shop.colors.border, shape)
                .clickable(role = Role.Button) { section = group * 2 + index }
                .heightIn(min = 51.dp).padding(10.dp), contentAlignment = Alignment.Center) {
                Text(label, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
                  color = if (selected) MaterialTheme.colorScheme.onPrimary else Shop.colors.text)
              }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
          }
        }
      }
    }
    when (active) {
      StrReportPages.customerAging -> phoneDebts(this, debts)
      HeatmapModel.TAB.label -> heat?.let { h -> item { HeatmapPhone(h, heatSpan) { heatSpan = it } } }
      StrStockPages.stockValueAvg -> stockCost?.let { c -> item { StockCostPhone(c) } }
      StrReportPages.promoTab -> promo?.let { v -> item { PromoPhone(v) } }
      else -> {
        items(fresh.home.kpis.chunked(2)) { pair ->
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            pair.forEach { k ->
              Column(Modifier.weight(1f).clip(Shape.card).background(Shop.colors.surfaceSolid)
                .border(1.dp, Shop.colors.border, Shape.card).padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(k.title, color = Shop.colors.muted, style = MaterialTheme.typography.labelLarge)
                Text(kpiText(k), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                  color = if (k.value < 0) MaterialTheme.colorScheme.error else Shop.colors.text)
                Text(k.period, style = MaterialTheme.typography.labelSmall, color = Shop.colors.muted)
                k.deltaText?.let { delta ->
                  Text(delta, color = if (k.good == false) MaterialTheme.colorScheme.error else Shop.colors.muted)
                }
              }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
          }
        }
        item {
          FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            fresh.home.pills.forEach { pill -> StatusPill(pill.text, tone(pill.tone)) }
          }
        }
        dayEnd?.let { day -> item { DayEndPhone(day) } }
      }
    }
  }
}

/** PRD-15 روی گوشی: ارزشِ موجودی به بهای میانگین و قاعده؛ ریزِ هر کالا در صفحهٔ همان کالا */
@Composable
private fun StockCostPhone(c: ReportCore.StockCost) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    MetricRows(listOf(Metric(StrStockPages.stockValueAvg, "${money(c.totals.valueMinor / 100.0)} ؋", if (c.totals.approximate) StrReportPages.colApprox else StrReportPages.untilToday)))
    Text(StockCostFresh.note(c), style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted)
  }
}

/** PRM-16 روی گوشی: هر تخفیفِ این ماه یک کارت (جدولِ عریض فقط کامپیوتر) */
@Composable
private fun PromoPhone(v: PromoFresh.View) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(StrReportPages.promoTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Shop.colors.text)
    v.report?.rows?.forEach { x ->
      Column(
        Modifier.fillMaxWidth().clip(Shape.card).background(Shop.colors.surfaceSolid).border(1.dp, Shop.colors.border, Shape.card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(x.name.ifEmpty { x.id }, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Shop.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text("${money(x.revenueMinor / 100.0)} ؋", fontWeight = FontWeight.Bold, color = Shop.colors.text)
        }
        Text(
          "${StrReportPages.colPromoDiscount}: ${money(x.discountMinor / 100.0)} ؋ · " +
            "${CostPolicy.label(StrReportPages.colProfit, v.method)}: ${x.profitMinor?.let { "${money(it / 100.0)} ؋" } ?: "—"}",
          style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted,
        )
        if (x.profitApproximate) StatusPill(StrReportPages.profitApprox, PillTone.WARNING)
      }
    }
    Text(PromoFresh.note(v), style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted)
  }
}

private fun phoneDebts(scope: LazyListScope, v: ReportFreshModel.View) {
  val x = v.debts ?: return
  val labels = x.buckets.let { b -> var lo = 0L; b.map { hi -> StrReportPages.dayRange(lo, hi).also { lo = hi + 1 } } + StrReportPages.daysPlus(lo) }
  scope.item {
    Text(StrReportPages.customerAging, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Shop.colors.text)
    Spacer(Modifier.height(8.dp))
    MetricRows(labels.indices.map { i -> Metric(labels[i], "${money(x.customers.totals.buckets[i] / 100.0)} ؋", StrSimpleAsk.vDebtRemaining) }, top = Int.MAX_VALUE)
    Spacer(Modifier.height(10.dp))
  }
  if (x.customers.rows.isEmpty()) scope.item { Text(StrReportPages.noCustomerOwes, color = Shop.colors.muted) }
  scope.items(x.customers.rows, key = { it.id }) { r ->
    val lastBucket = r.buckets.lastOrNull() ?: 0L
    Column(
      Modifier.fillMaxWidth().clip(Shape.card).background(Shop.colors.surfaceSolid).border(1.dp, Shop.colors.border, Shape.card).padding(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(r.name.ifBlank { StrOnline.presShortUnknown }, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Shop.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${money(r.balance / 100.0)} ؋", fontWeight = FontWeight.Bold, color = Shop.colors.text)
      }
      Spacer(Modifier.height(6.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        when {
          r.balance <= 0 -> StatusPill(StrMoney.prepaid, PillTone.SUCCESS)
          lastBucket > 0 -> StatusPill(StrReports.laterThan(x.buckets.lastOrNull() ?: 0), PillTone.DANGER)
          else -> StatusPill(StrReportPages.onTime, PillTone.NEUTRAL)
        }
        Spacer(Modifier.width(8.dp))
        if ((r.oldestDays ?: -1) >= 0) Text(StrReportPages.oldestDays(r.oldestDays), style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted)
      }
    }
  }
}
