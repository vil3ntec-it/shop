package ir.vil3ntec.tohid.desktop

import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import ir.vil3ntec.tohid.ui.screens.DeskReportGrid
import ir.vil3ntec.tohid.ui.screens.reportColumns
import ir.vil3ntec.tohid.ui.screens.ReportField
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import ir.vil3ntec.tohid.ui.DesktopNotification
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.outlined.MoreHoriz
import ir.vil3ntec.tohid.core.i18n.I18n
import ir.vil3ntec.tohid.core.i18n.Lang
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrCustomerPages
import ir.vil3ntec.tohid.core.i18n.StrDeskData
import ir.vil3ntec.tohid.core.i18n.StrHistory
import ir.vil3ntec.tohid.core.i18n.StrInvoices
import ir.vil3ntec.tohid.core.i18n.StrLook
import ir.vil3ntec.tohid.core.i18n.StrMoney
import ir.vil3ntec.tohid.core.i18n.StrPurchaseWorkflow
import ir.vil3ntec.tohid.data.PurchaseBook
import ir.vil3ntec.tohid.core.i18n.StrPurchasePages
import ir.vil3ntec.tohid.core.i18n.StrReports
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.data.ReportBridge
import ir.vil3ntec.tohid.data.SalesPeriods
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopRole
import ir.vil3ntec.tohid.desktop.shots.D3bDemo
import ir.vil3ntec.tohid.desktop.shots.MoneyDemo
import ir.vil3ntec.tohid.ui.desk.DeskCalmRow
import ir.vil3ntec.tohid.ui.desk.DeskIconButton
import ir.vil3ntec.tohid.ui.screens.DeskCustomersScreen
import ir.vil3ntec.tohid.ui.screens.DeskFreshReports
import ir.vil3ntec.tohid.ui.screens.DeskHistoryPage
import ir.vil3ntec.tohid.ui.screens.DeskPurchasingScreen
import ir.vil3ntec.tohid.ui.screens.ReportFresh
import ir.vil3ntec.tohid.ui.screens.deskDebtTone
import ir.vil3ntec.tohid.ui.theme.PhoneV3DebtDark
import ir.vil3ntec.tohid.ui.theme.PhoneV3DebtLight
import ir.vil3ntec.tohid.ui.theme.ThemeChoice
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.ui.v3.money.DeskExpensesScreen
import ir.vil3ntec.tohid.ui.v3.money.DeskReceiptsScreen
import ir.vil3ntec.tohid.ui.v3.money.ExpensesActions
import ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout
import ir.vil3ntec.tohid.ui.v3.sales.history.HistoryActions
import ir.vil3ntec.tohid.ui.v3.sales.history.HistoryBook
import ir.vil3ntec.tohid.ui.v3.sales.history.HistoryFilter
import ir.vil3ntec.tohid.ui.v3.sales.history.HistoryQuery
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

/**
 *  صفحه‌های داده‌ایِ کامپیوتر (`claude/e-desk-d3b`) در پنجرهٔ ۱۳۶۶×۷۶۸ ِ واقعیِ Compose با دفترِ نمایشیِ [D3bDemo]:
 *   • تاریخچه: پنج کارتِ دوره، کادرِ کشوییِ دوره، زدنِ ردیف ⇐ پنلِ فاکتور با «نمایش و چاپ»، برگشت و لغو، و «…» با دیدنِ فاکتور،
 *     چاپِ A4 و اصلاح — هر کار به همان `HistoryActions` (همان مسیرهای نسخهٔ ۳) می‌رسد؛ ۳۰ هزار فاکتور تنبل کشیده می‌شوند؛
 *   • مشتری‌ها: سه جعبهٔ رنگیِ قرض‌داران، پرونده با «برد»/«رسید»، رنگِ سرخ/سبزِ حساب همان `PhoneV3Debt`؛ ۵ هزار مشتری تنبل؛
 *   • خرید، مصارف، رسیدها و گزارش‌ها: کارت‌ها، نوارِ ابزار، پنل و کارهای هر ردیف؛
 *   • ردیفِ آرام: یک خطِ عنوان، یک خطِ کم‌رنگ، مبلغ و وضعیت به واژه، دست‌بالا یک کارِ خنثی.
 */
@OptIn(ExperimentalTestApi::class)
class DeskDataScreensUiTest {

  @Before fun up() { I18n.source = { Lang.FA }; ShopRole.remember(DesktopContext, ShopRole.OWNER) }
  @After fun down() { I18n.source = { Lang.FA } }

  private fun ui(block: ComposeUiTest.(set: (@Composable () -> Unit) -> Unit) -> Unit) = runDesktopComposeUiTest(1366, 768, testTimeout = 3.minutes) {
    block { content ->
      setContent {
        CompositionLocalProvider(
          LocalDensity provides Density(1f, 1f),
          LocalContext provides DesktopContext,
          LocalView provides remember { android.view.View(DesktopContext) },
          LocalConfiguration provides Configuration(1366, 768),
          LocalDeskLayout provides true,
        ) {
          TohidTheme(ThemeChoice.LIGHT) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Box(Modifier.fillMaxSize()) { content() } }
          }
        }
      }
    }
  }

  @Test fun longSaleMessageFitsTheDesktopWindow() = ui { set ->
    val host = SnackbarHostState()
    val message = listOf(StrSale.payable, StrSale.viewInvoice, StrSale.returnOrExchange).joinToString("   ").repeat(4)
    set {
      androidx.compose.runtime.LaunchedEffect(host) {
        host.showSnackbar(message, duration = androidx.compose.material3.SnackbarDuration.Indefinite)
      }
      Box(Modifier.fillMaxSize()) { DesktopNotification(host) }
    }
    await(message)
    waitForIdle()
    val node = onAllNodes(hasText(message))[0].fetchSemanticsNode()
    val bounds = node.boundsInWindow
    assertTrue(bounds.toString(), bounds.top >= 8f && bounds.bottom <= 768f && bounds.height >= node.size.height - 1)
    assertTrue(bounds.toString(), bounds.width >= node.size.width - 1 && bounds.height > 30f)
  }

  private fun ComposeUiTest.has(text: String, substring: Boolean = false) = onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
  private fun ComposeUiTest.count(text: String, substring: Boolean = false) = onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().size
  private fun ComposeUiTest.await(text: String, substring: Boolean = false) = waitUntil(timeoutMillis = 20_000) { has(text, substring) }
  private fun ComposeUiTest.tap(text: String, substring: Boolean = false) {
    onAllNodes(hasText(text, substring = substring) and hasClickAction())[0].performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
  }
  private fun ComposeUiTest.tapDesc(desc: String) {
    onAllNodes(hasContentDescription(desc) and hasClickAction())[0].performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
  }

  private class Calls {
    val log = ArrayList<String>()
    fun actions() = HistoryActions(
      open = { log += "open:$it" }, ret = { log += "ret:$it" }, cancel = { log += "cancel:$it" }, fix = { log += "fix:$it" },
      returnReceipt = { log += "receipt:$it" }, drawer = { log += "drawer" }, noReceipt = { log += "none" }, scanReceipt = null,
      newSale = { log += "new" }, back = null, payReview = { log += "review" }, print = { log += "print:${it.key}" },
    )
  }

  private fun book(d: ShopData): HistoryBook {
    val now = ReportBridge.nowMs()
    return HistoryBook.build(d, ReportBridge.deviceClock(now), now, gregorian = false)
  }

  /* ------------------------------ تاریخچه ------------------------------ */

  @Test fun historyHasFiveKpisAPeriodDropdownAndTheInvoicePaneWithEveryAction() = ui { set ->
    val d = D3bDemo.full()
    val b = book(d)
    val calls = Calls()
    val store = RouteUiHarness.memoryStore(d)
    set {
      DeskHistoryPage(
        store = store, d = d, snackbar = remember { SnackbarHostState() }, book = b,
        query = remember { HistoryQuery(HistoryFilter.ALL, "", SalesPeriods.Unit.MONTH) }, actions = calls.actions(),
        returnsV2 = true, canCancel = true, askCancel = false, drawer = null, reviews = 2, showMoney = true, banner = null, shopTag = null,
      )
    }
    val summary = StrHistory.summary + " · "
    await(summary, substring = true)
    assertTrue(!has(StrReports.netSales))
    tap(summary, substring = true)
    await(StrReports.netSales)
    for (k in listOf(StrDeskData.kpiSales, Str.cash, Str.credit, StrHistory.returns, StrReports.netSales)) assertTrue(k, has(k))
    tap(summary, substring = true)
    waitUntil(timeoutMillis = 5_000) { !has(StrReports.netSales) }
    assertTrue("کادرِ کشوییِ دوره", has(StrLook.period + ":"))
    val sale = b.pick(SalesPeriods.Unit.MONTH, null).sales.first { it.status != "cancelled" && it.paymentMethod == "cash" }
    val number = "#" + ir.vil3ntec.tohid.ui.v3.sales.history.ReceiptModel.number(sale)
    tap(number, substring = true)
    await(StrDeskData.invoiceTitle(number))
    assertTrue(has(StrHistory.print))
    tap(StrSale.returnOrExchange)
    tap(StrSale.cancelSale)
    assertTrue(calls.log.toString(), "ret:${sale.id}" in calls.log && "cancel:${sale.id}" in calls.log)
    tapDesc(StrDeskData.moreForInvoice)
    for (k in listOf(StrSale.viewInvoice, StrInvoices.printA4, StrSale.fixInvoice)) assertTrue(k, has(k))
    tap(StrSale.fixInvoice)
    assertTrue("fix:${sale.id}" in calls.log)
    //  کارهای نوار: صندوق و «…» (چاپِ دوره، برگشتِ بی رسید، فروشِ تازه)
    assertTrue(!has(StrReports.netSales))
    tapDesc(Str.close)
    await(summary, substring = true)
    assertTrue(!has(StrReports.netSales))
    tap(StrSale.drawerWord)
    tapDesc(ir.vil3ntec.tohid.core.i18n.StrA11y.moreActions)
    tap(StrDeskData.printPeriod)
    tapDesc(ir.vil3ntec.tohid.core.i18n.StrA11y.moreActions)
    tap(StrSale.noReceiptReturn)
    assertTrue(calls.log.toString(), "drawer" in calls.log && calls.log.any { it.startsWith("print:") } && "none" in calls.log)
  }

  @Test fun historyWithThirtyThousandInvoicesDrawsOnlyTheVisibleRows() = ui { set ->
    val d = D3bDemo.big(customers = 50, lines = 150_000)
    val b = book(d)
    val store = RouteUiHarness.memoryStore(d)
    set {
      DeskHistoryPage(
        store = store, d = d, snackbar = remember { SnackbarHostState() }, book = b,
        query = remember { HistoryQuery(HistoryFilter.ALL, "", SalesPeriods.Unit.YEAR) }, actions = Calls().actions(),
        returnsV2 = false, canCancel = true, askCancel = false, drawer = null, reviews = 0, showMoney = true, banner = null, shopTag = null,
      )
    }
    await(StrHistory.summary + " · " + StrHistory.invoices(ir.vil3ntec.tohid.plain(b.pick(SalesPeriods.Unit.YEAR, null).sales.size)))
    val rows = onAllNodes(hasText("#1", substring = true) and hasClickAction()).fetchSemanticsNodes().size
    assertTrue("ردیف‌های ساخته‌شده: $rows", rows in 1..60)
  }

  /* ------------------------------ مشتری‌ها ------------------------------ */

  @Test fun customersKeepTheThreeColouredBoxesAndTheRedGreenLedger() = ui { set ->
    val d = D3bDemo.full()
    val store = RouteUiHarness.memoryStore(d)
    set { DeskCustomersScreen(store, d, remember { SnackbarHostState() }) }
    await(StrMoney.statOwed)
    for (k in listOf(StrMoney.statPeople, StrMoney.statOwed, StrMoney.statReceived)) assertTrue(k, has(k))
    assertTrue(!has(StrDeskData.pickCustomer))
    await("جلیل احمدی")
    val filters = ir.vil3ntec.tohid.core.i18n.StrHistory.filter
    tap(filters)
    await(StrCustomerPages.sortMostOwed, substring = true)
    tap(filters)
    assertTrue(!has(StrCustomerPages.sortMostOwed, substring = true))
    tap("جلیل احمدی")
    val details = ir.vil3ntec.tohid.core.i18n.StrDebtor.details
    await(details)
    assertTrue(!has(StrCustomerPages.tabStatement, substring = true))
    assertTrue(!has(StrCustomerPages.receivePayment) && !has(StrCustomerPages.manualCredit))
    tap(details)
    await(StrCustomerPages.tabStatement, substring = true)
    assertTrue(!has(StrMoney.statPeople))
    val tools = ir.vil3ntec.tohid.core.i18n.StrA11y.moreActions
    val limit = ir.vil3ntec.tohid.core.i18n.StrExpenses.auditCreditLimitSet
    assertTrue(!has(limit) && !has(StrHistory.print))
    tap(tools)
    await(limit)
    assertTrue(has(StrHistory.print))
    tap(tools)
    assertTrue(!has(limit) && !has(StrHistory.print))
    tap(details)
    assertTrue(!has(StrCustomerPages.manualCredit))
    assertTrue(has(StrMoney.given) && has(StrMoney.received) && has(StrMoney.balance) && !has(StrMoney.transactions))
    fun checkLedgerRow(tag: String, give: Boolean) {
      val pixels = onAllNodes(hasText(tag) and hasClickAction())[0].captureToImage().toPixelMap()
      // Require the colour on both sides of the row, beyond the type and amount labels.
      assertTrue(pixels.width > 600)
      for (x in listOf(6, pixels.width - 7)) {
        val sample = pixels[x, pixels.height / 2]
        assertTrue("${tag} at ${x}: ${sample}", if (give) sample.red > sample.green else sample.green > sample.red)
      }
    }
    assertTrue(has(StrMoney.giveTag))
    checkLedgerRow(StrMoney.giveTag, true)
    assertTrue(has("\u2066−", substring = true))
    //  «فاکتورها» فقط زبانه و پیوندِ ردیفِ «برد» (کهنه‌ترین ردیف، بالای دفتر) — فهرستِ جدای فاکتور نیست
    assertTrue(has("#12"))
    //  ردیفِ «رسید» پایین‌ترِ دفتر است (جدولِ تنبل) — تا آن پیمایش
    onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).fetchSemanticsNodes().indices.forEach { i ->
      runCatching { onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())[i].performScrollToNode(hasText(StrMoney.receiveTag)) }
    }
    waitForIdle()
    assertTrue(has(StrMoney.receiveTag))
    checkLedgerRow(StrMoney.receiveTag, false)
    assertTrue(has("\u2066+", substring = true))
    val transaction = ir.vil3ntec.tohid.core.i18n.StrDebtor.newTx
    tap(transaction)
    await(StrCustomerPages.amountAfn)
    assertTrue(has(StrCustomerPages.receivePayment) && has(StrCustomerPages.manualCredit))
    assertTrue(!has(StrMoney.dueField))
    tap(StrCustomerPages.manualCredit)
    await(StrMoney.dueField)
    tap(StrCustomerPages.receivePayment)
    assertTrue(!has(StrMoney.dueField))
    tap(Str.cancel)
    assertTrue(!has(StrCustomerPages.amountAfn))
    tap(details)
    tap(Str.invoices, substring = true)
    await(StrCustomerPages.payable)
    tapDesc(StrCustomerPages.escBack)
    await(StrMoney.statPeople)
  }

  @Test fun customerBalanceColoursDistinguishDebtZeroAndCredit() {
    for (c in listOf(PhoneV3DebtLight, PhoneV3DebtDark)) {
      assertEquals(c.owe to c.oweTint, deskDebtTone(250.0, c))
      for (balance in listOf(-0.5, 0.0, 0.5)) assertEquals(c.ink to c.surface, deskDebtTone(balance, c))
      assertEquals(c.settled to c.settledTint, deskDebtTone(-40.0, c))
    }
  }

  @Test fun fiveThousandCustomersAreLazy() = ui { set ->
    val d = D3bDemo.big(customers = 5_000, lines = 50)
    val store = RouteUiHarness.memoryStore(d)
    set { DeskCustomersScreen(store, d, remember { SnackbarHostState() }) }
    waitUntil(timeoutMillis = 60_000) { has("مشتری 0") || has("مشتری 1", substring = true) }
    val rows = onAllNodes(hasText("مشتری ", substring = true) and hasClickAction()).fetchSemanticsNodes().size
    assertTrue("ردیف‌های ساخته‌شده: $rows", rows in 1..40)
  }

  /* ------------------------------ خرید، مصارف، رسیدها ------------------------------ */

  @Test fun purchasingHasKpisInvoicePaneAndSupplierLedger() = ui { set ->
    val d = D3bDemo.full()
    val store = RouteUiHarness.memoryStore(d)
    set { DeskPurchasingScreen(store, d, remember { SnackbarHostState() }) }
    await(StrPurchasePages.weOweSuppliers)
    assertTrue(has(StrPurchasePages.thisMonthPurchases))
    tap(StrPurchasePages.suppliers)
    await("شرکت پخش البرز")
    assertTrue(!has(StrDeskData.pickSupplier))
    tap("شرکت پخش البرز")
    await(StrPurchasePages.paySupplierKey)
    assertTrue(!has(StrPurchasePages.thisMonthPurchases))
    tap(StrPurchasePages.paySupplierKey)
    await(StrCustomerPages.amountAfn)
  }

  @Test fun purchasingOpensTheSharedFormAndSupplierLedger() = ui { set ->
    val data = D3bDemo.full()
    val store = RouteUiHarness.memoryStore(data)
    val calls = ArrayList<String>()
    set {
      DeskPurchasingScreen(
        store, data, remember { SnackbarHostState() },
        onNewPurchase = { calls += "purchase:${it.orEmpty()}" },
        onSupplierLedger = { calls += "supplier:$it" },
      )
    }
    await(StrPurchasePages.newPurchaseKey)
    tap(StrPurchasePages.newPurchaseKey)
    tap(StrPurchasePages.suppliers)
    await("شرکت پخش البرز") // Supplier rows load off the UI thread.
    tap("شرکت پخش البرز")
    val statement = ir.vil3ntec.tohid.core.i18n.StrPurchaseWorkflow.statement
    await(statement)
    tap(statement)
    val supplier = data.suppliers.single { it.name == "شرکت پخش البرز" }
    assertEquals(listOf("purchase:", "supplier:${supplier.id}"), calls)
  }

  @Test fun desktopInvoicePaneOpensTheConfirmationForThePendingPurchase() = ui { set ->
    val base = PurchaseDemo.full()
    val today = ir.vil3ntec.tohid.todayIso()
    val result = PurchaseBook.record(
      base, PurchaseDemo.PAMIR, listOf(PurchaseBook.Line("salt", 2.0, 20.0)), 0.0, today, "", today,
      System.currentTimeMillis(), { "desk-receipt" }, key = "desk-in-transit", awaitDelivery = true,
    ) as PurchaseBook.Result.Ok
    val calls = ArrayList<String>()
    set {
      DeskPurchasingScreen(
        RouteUiHarness.memoryStore(result.data), result.data, remember { SnackbarHostState() },
        onConfirmDelivery = { calls += it },
      )
    }
    val label = StrPurchaseWorkflow.confirmDelivery
    await("#${result.invoiceNo}")
    tap("#${result.invoiceNo}")
    await(label)
    tap(label)
    assertEquals(listOf("delivery:desk-in-transit"), calls)
  }

  @Test fun expensesSelectAndDeleteWithTheSameQuestion() = ui { set ->
    val d = D3bDemo.full()
    val log = ArrayList<String>()
    val actions = ExpensesActions(
      onBack = null, onNew = { log += "new" }, onOpen = { log += "open:$it" }, onDelete = { log += "delete:$it" },
      onPickMonth = { _, _ -> log += "month" }, onBreakdown = { _, _, _ -> },
    )
    set { DeskExpensesScreen(d, null, null, actions) }
    await(StrMoney.byCategory)
    assertEquals(1, count(StrMoney.byCategory))
    tap(StrMoney.byCategory)
    waitUntil(timeoutMillis = 5_000) { count(StrMoney.byCategory) == 2 }
    tap(StrMoney.byCategory)
    waitUntil(timeoutMillis = 5_000) { count(StrMoney.byCategory) == 1 }
    tap("کرایهٔ دکان")
    await(StrMoney.edit)
    tap(StrMoney.edit)
    tap(StrMoney.delete)
    await(StrMoney.deleteExpenseTitle)
    onAllNodes(hasText(StrMoney.delete) and hasClickAction()).fetchSemanticsNodes().size.let { assertTrue(it >= 1) }
    tap(ir.vil3ntec.tohid.core.i18n.StrKit.cancel)
    tapDesc(Str.close)
    await(StrMoney.newExpense)
    tap(StrMoney.newExpense)
    assertTrue(log.toString(), "new" in log && log.any { it.startsWith("open:") })
  }

  @Test fun receiptsOpenTheDebtorOfARow() = ui { set ->
    val d = D3bDemo.full()
    val opened = ArrayList<String>()
    set { DeskReceiptsScreen(d, null, null, null, onOpenDebtor = { opened += it }, onOpenExpense = { opened += "x:$it" }) }
    await(StrMoney.tabDebtorReceipts)
    waitUntil(timeoutMillis = 10_000) { has("جلیل احمدی") }
    tap("جلیل احمدی")
    assertEquals(MoneyDemo.OWING, opened.firstOrNull())
  }

  /* ------------------------------ گزارش‌ها ------------------------------ */

  @Test fun hiddenReportFieldsOpenInPlaceWithoutTriggeringDrillDown() = ui { set ->
    val fields = listOf(ReportField("Item", "text"), ReportField("Cost", "money"), ReportField("Net", "money", "netSales"))
    val values = listOf("Product", "1,200", "1,800")
    var drilled = false
    set {
      DeskReportGrid(fields, 1, Modifier.width(348.dp), hasTotal = false, onRow = { drilled = true }) { _, col -> values[col] }
    }
    await("Product")
    assertTrue(has("1,800") && !has("1,200"))
    tapDesc(StrMoney.details + " · Product")
    await("1,200")
    assertTrue(!drilled)
    tapDesc(StrMoney.details + " · Product")
    assertTrue(!has("1,200"))
    tap("Product")
    assertTrue(drilled)
    drilled = false
    val product = onAllNodes(hasText("Product") and hasClickAction())[0]
    product.performSemanticsAction(SemanticsActions.RequestFocus)
    waitForIdle()
    product.performKeyInput { pressKey(Key.Enter) }
    waitForIdle()
    assertTrue(drilled)
  }

  @Test fun reportColumnsFitAndKeepFinancialResultsInView() {
    val fields = listOf(ReportField("product", "text"), ReportField("invoice", "count", "invoices"),
      ReportField("qty", "qty", "qty"), ReportField("cost", "money", "cogs"),
      ReportField("sales", "money", "netSales"), ReportField("profit", "money", "grossProfit"))
    for (width in 360..1400) {
      val main = reportColumns(fields, width)
      val details = if (main.size < fields.size) 64 else 0
      assertTrue(main.sumOf { fields[it].width } + details <= width)
      assertTrue(main.first() == 0 && 4 in main)
      if (width >= 418) assertTrue(5 in main)
    }
  }

  @Test fun reportsStartWithTheFullTableAndOpenToolsAndChartsOnDemand() = ui { set ->
    val d = D3bDemo.full()
    ReportFresh.on.value = true
    set { DeskFreshReports(d, remember { SnackbarHostState() }) }
    await(StrReports.reportType + ":")
    tap(StrReports.reportType + ":", substring = true)
    //  گزینهٔ کادرِ کشویی (`DeskMenuRow` حالتِ «انتخاب» دارد) — نه سرستونِ زدنیِ «فروش» ِ جدولِ «امروز» با همان نوشته، که
    //  اگر بارِ «امروز» پیش از این ضربه رسیده باشد نخستین گره است و فقط جدول را مرتب می‌کند
    onAllNodes(hasText(ReportFreshModelLabel.sales()) and hasClickAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))[0]
      .performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
    await(StrReports.netSales)
    val payment = ir.vil3ntec.tohid.core.report.ReportBoard.DIM_LABELS.getValue("payment")
    assertTrue(!has(payment) && !has("PDF"))
    tap(StrDeskData.printExport)
    await("PDF")
    tap(StrDeskData.printExport)
    tap(StrDeskData.reportTools)
    await(ir.vil3ntec.tohid.core.i18n.StrReach.freshOn)
    tap(StrDeskData.reportTools)
    tap(StrDeskData.reportCharts)
    waitUntil(timeoutMillis = 20_000) { has(ir.vil3ntec.tohid.core.i18n.StrDesk.salesChart) || has(StrDeskData.salesByHour) || has(StrDeskData.salesByMonth) }
    assertTrue(has(payment))
    tap(StrDeskData.reportCharts)
    waitUntil(timeoutMillis = 5_000) { !has(payment) }
  }

  /* ------------------------------ ردیفِ آرام ------------------------------ */

  @Test fun calmRowHasOneTitleOneMutedLineAmountStatusAndAtMostOneAction() = ui { set ->
    set {
      DeskCalmRow(
        title = "فاکتور ۱۲", sub = "امروز • ۱۴:۰۵", amount = "1,200 ؋", status = StrInvoices.recorded, selected = false, onClick = {},
        action = { DeskIconButton(androidx.compose.material.icons.Icons.Outlined.MoreHoriz, "کار", {}) },
      )
    }
    waitForIdle()
    for (t in listOf("فاکتور ۱۲", "امروز • ۱۴:۰۵", "1,200 ؋", StrInvoices.recorded)) assertEquals(t, 1, count(t))
    //  خودِ ردیف + یک کار
    assertEquals(2, onAllNodes(hasClickAction()).fetchSemanticsNodes().size)
  }
}

/** نامِ زبانهٔ «فروش» ِ گزارشِ تازه — همان برچسبِ مدل */
private object ReportFreshModelLabel {
  fun sales(): String = ir.vil3ntec.tohid.ui.screens.ReportFreshModel.tabs(true).first { it.id == "sales" }.label
}
