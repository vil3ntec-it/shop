package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.pay.TillEcr
import ir.vil3ntec.tohid.pay.GpTerminal
import ir.vil3ntec.tohid.ui.components.pos.chooseTerminal
import androidx.compose.foundation.layout.requiredWidth
import ir.vil3ntec.tohid.ui.desk.DeskBrief
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.hasContentDescription
import ir.vil3ntec.tohid.ui.components.pos.HeldInvoicePrefs
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.height
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import ir.vil3ntec.tohid.core.i18n.I18n
import ir.vil3ntec.tohid.core.i18n.Lang
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrDeskWork
import ir.vil3ntec.tohid.core.i18n.StrPos
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.core.i18n.StrTillPay
import ir.vil3ntec.tohid.core.i18n.StrSalePages
import ir.vil3ntec.tohid.data.CartStore
import ir.vil3ntec.tohid.data.Debtor
import ir.vil3ntec.tohid.sync.v1.HeartbeatCache
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.SalesEngine
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopRole
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.sync.v1.SoftLock
import ir.vil3ntec.tohid.data.WarehouseEntry
import ir.vil3ntec.tohid.desktop.perf.PosSpeed
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.components.pos.PosProductCallbacks
import ir.vil3ntec.tohid.ui.screens.DeskCatalogGrid
import ir.vil3ntec.tohid.ui.screens.DeskCatalogTable
import ir.vil3ntec.tohid.ui.screens.DeskSaleScreen
import ir.vil3ntec.tohid.ui.theme.ThemeChoice
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.core.pay.CashKeys
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

/**
 *  صندوقِ **کامپیوتر** روی `ui/desk` (`claude/e-desk-d3a`): کارهای پیشین همه هنوز دیده و زده می‌شوند (کادرِ اسکن، نمای
 *  جدول/کارت، دسته، قلمِ آزاد، خالی کردن، مشتری، روشِ پرداخت، ثبت، چاپِ آخر، شمارنده و ویرایشِ ردیف، نوارِ کلیدها)، راهِ
 *  صفحه‌کلید «اسکن ⇐ ۳* ⇐ + ⇐ F9» یک فروشِ نقد می‌نویسد، کاتالوگِ ۲۰ هزار کالا تنبل کشیده می‌شود و کاشیِ کاتالوگ موجودیِ
 *  قابل‌فروش را با همان واژه‌های پیشین می‌گوید.
 */
@OptIn(ExperimentalTestApi::class)
class DeskSaleD3aUiTest {
  @Test fun desktopCardGridFitsMoreItemsWithoutReducingTouchTargets() {
    fun columns(width: Int, touch: Boolean = false): Int {
      val min = ir.vil3ntec.tohid.ui.components.pos.posCardMin(width.dp, touch).value
      return (width / (min + 8)).toInt() // 4dp outside each edge and 8dp between cards
    }
    assertEquals(6, columns(800))
    assertEquals(7, columns(880))
    assertEquals(8, columns(999))
    assertEquals(8, columns(1000))
    assertEquals(10, columns(1280))
    assertEquals(5, columns(800, touch = true))
  }

  @Test fun desktopSaleFitsSevenOriginalCardsAcrossAn880dpCatalog() {
    val showPhotos = androidx.compose.runtime.mutableStateOf(false)
    val products = (1..8).map { Product(id = "tea$it", name = "Tea $it", unit = "box", salePrice = 320.0, photo = it == 1) }
    val cb = PosProductCallbacks(stockOf = { 20.0 }, qtyOf = { 0.0 }, onAdd = {}, onMinus = {})
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext) {
        TohidTheme(ThemeChoice.LIGHT) {
          DeskCatalogGrid(products, -1, cb, androidx.compose.foundation.lazy.grid.rememberLazyGridState(),
            ir.vil3ntec.tohid.ui.components.pos.posCardMin(880.dp, touch = false),
            Modifier.requiredWidth(880.dp).height(400.dp), showPhotos = showPhotos.value)
        }
      }
    }
    rule.waitForIdle()
    fun top(i: Int) = rule.onNode(hasText("Tea $i"), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
    assertEquals(top(1), top(7))
    assertTrue(top(8) > top(7))
    val compactHeight = top(8) - top(1)
    assertTrue(compactHeight / rule.density.density < 120f)
    rule.runOnIdle { showPhotos.value = true }
    rule.waitForIdle()
    assertTrue(top(8) - top(1) > compactHeight + 40 * rule.density.density)
    rule.runOnIdle { showPhotos.value = false }
    rule.waitForIdle()
    assertEquals(compactHeight, top(8) - top(1), 1f)
  }

  @Test fun phoneCardsFitTheAvailableWidthAndRespectLargerText() {
    fun count(width: Int, scale: Float = 1f) = ir.vil3ntec.tohid.ui.components.pos.phoneProductColumns(width.dp, scale)
    assertEquals(3, count(320))
    assertEquals(4, count(390))
    assertEquals(5, count(600))
    assertEquals(2, count(320, 1.5f))
    assertEquals(1, count(100, 2f))
  }


  @get:Rule val rule = createComposeRule()

  private val ctx = DesktopContext
  private val draft get() = File(ctx.filesDir, CartStore.FILE)
  private val roles get() = ctx.getSharedPreferences("tohid-ledger", 0)
  private var roleWas: String? = null

  private fun clean() {
    CartStore.awaitWrites()
    draft.delete()
    HeartbeatCache(ctx).forget()
    SoftLock.refresh(ctx)
    ctx.filesDir.listFiles().orEmpty().filter { it.name.startsWith("shop-data.json") }.forEach { it.deleteRecursively() }
  }

  @Before fun before() {
    clean()
    I18n.source = { Lang.FA }
    roleWas = roles.getString("shop_role", null)
    ShopRole.remember(ctx, ShopRole.OWNER)
  }

  @After fun after() {
    roles.edit().apply { if (roleWas == null) remove("shop_role") else putString("shop_role", roleWas) }.commit()
    ShopRole.policyVersion.value++
    clean()
  }

  private val milk = Product(id = "d3-milk", name = "شیرِ پاکتیِ آزمون", unit = "عدد", salePrice = 45.0, category = "لبنیات", barcodes = listOf("6261000000011"))
  private val tea = Product(id = "d3-tea", name = "چای سبزِ آزمون", unit = "بسته", salePrice = 80.0, category = "خوراکی", barcodes = listOf("6261000000028"))
  private val rice = Product(id = "d3-rice", name = "برنجِ آزمون", unit = "کیلو", salePrice = 120.0, category = "خوراکی", barcodes = listOf("6261000000035"))

  private fun shop(): ShopData = ShopData(
    products = listOf(milk, tea, rice),
    productCategories = listOf("خوراکی", "لبنیات"),
    warehouseEntries = listOf(milk, tea, rice).map { WarehouseEntry(id = "w-${it.id}", productId = it.id, units = 50.0, unit = it.unit, date = "2026-11-01") },
    debtors = listOf(Debtor(id = "d3-c1", name = "مشتریِ آزمون")),
  )

  private class Till(val store: ShopStore, val cart: CartStore, val snackbar: SnackbarHostState)

  /**
   *  [memory]: دفترِ حافظه‌ای (`RouteUiHarness.loadedStore`)، بی ذخیره روی دیسک — برای کاتالوگِ ۲۰ هزار کالا که فقط کشیدن را
   *  می‌سنجد. ذخیرهٔ آن روی `ShopStore` ِ مشترکِ آزمون‌ها ~۱۲۳ هزار INSERT (و با ذخیرهٔ بعدی همان‌قدر DELETE) در صفِ همگام‌سازیِ
   *  مشترک می‌گذاشت (فایلِ ۸۰ مگابایتی) و `push` ِ آزمون‌های بعدی (`TillReceiveStaleTest`) دیگر روی حافظه نمی‌نشست.
   */
  @Test fun catalogueTableKeepsPricesAndBarcodesAlignedAcrossWidths() {
    val product = Product(id = "oil", name = "روغن", unit = "عدد", salePrice = 70.0, barcodes = listOf("321789654"))
    var added = 0
    val callbacks = PosProductCallbacks(stockOf = { 4.0 }, qtyOf = { 0.0 }, onAdd = { added++ }, onMinus = {})
    val width = androidx.compose.runtime.mutableStateOf(900.dp)
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext) {
        TohidTheme(ThemeChoice.LIGHT) {
          DeskCatalogTable(listOf(product), -1, false, callbacks, androidx.compose.foundation.lazy.rememberLazyListState(),
            Modifier.requiredWidth(width.value).height(180.dp))
        }
      }
    }
    fun center(label: String) = rule.onAllNodes(hasText(label), useUnmergedTree = true)
      .fetchSemanticsNodes().single().boundsInRoot.center.x
    fun priceAligned() = assertTrue(kotlin.math.abs(center(StrSale.price) - center(ir.vil3ntec.tohid.money(70.0) + " ؋")) < 2f)
    rule.waitForIdle()
    assertTrue(kotlin.math.abs(center(StrDeskWork.colCode) - center("321789654")) < 2f)
    priceAligned()
    rule.runOnIdle { width.value = 620.dp }
    rule.waitForIdle()
    assertEquals(0, count(hasText(StrDeskWork.colCode)))
    assertEquals(1, count(hasText("321789654", substring = true)))
    priceAligned()
    tap(clickLabel(StrSale.addToCart))
    assertEquals(1, added)
  }

  @Test fun clippedDesktopTextOpensOnlyWhenItDoesNotFit() {
    val full = "برنج هندی سفید دانه بلند ممتاز، کیسهٔ بیست و پنج کیلویی"
    rule.setContent {
      TohidTheme(ThemeChoice.LIGHT) {
        androidx.compose.foundation.layout.Column(Modifier.width(118.dp)) {
          DeskBrief(full)
          DeskBrief("کالا")
        }
      }
    }
    rule.waitForIdle()
    assertEquals(0, count(clickLabel("کالا")))
    assertEquals(1, count(hasText(full)))
    tap(clickLabel(full))
    assertEquals(2, count(hasText(full)))
  }

  private fun open(d: ShopData, memory: Boolean = false, width: Int? = null): Till {
    val store = if (memory) RouteUiHarness.loadedStore(d)
    else ShopStore(ctx).also { runBlocking { it.load() } }.also { assertTrue(runBlocking { it.save(d) }) }
    val t = Till(store, CartStore(ctx), SnackbarHostState())
    rule.setContent {
      CompositionLocalProvider(
        LocalContext provides DesktopContext,
        LocalView provides remember { android.view.View(DesktopContext) },
        LocalConfiguration provides Configuration(1366, 768),
      ) {
        TohidTheme(ThemeChoice.LIGHT) {
          val live by t.store.data.collectAsState()
          androidx.compose.foundation.layout.Box(if (width == null) Modifier else Modifier.requiredWidth(width.dp)) {
            DeskSaleScreen(store = t.store, cartStore = t.cart, d = live, snackbar = t.snackbar) {}
          }
        }
      }
    }
    rule.waitForIdle()
    return t
  }

  private fun scanBox(): SemanticsNodeInteraction {
    val box = hasSetTextAction() and (hasText(StrSale.deskSearchHint) or hasAnyDescendant(hasText(StrSale.deskSearchHint)))
    rule.waitUntil(10_000) { rule.onAllNodes(box, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    val id = rule.onAllNodes(box, useUnmergedTree = true).fetchSemanticsNodes().first().id
    val scan = rule.onNode(SemanticsMatcher("کادرِ اسکن") { it.id == id })
    scan.performClick()
    rule.waitForIdle()
    scan.assertIsFocused()
    return scan
  }

  /** گره‌ای با کنشِ زدن به همین نامِ دسترسی */
  private fun clickLabel(label: String) = SemanticsMatcher("زدن: $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

  private fun count(m: SemanticsMatcher) = rule.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().size

  private fun tap(m: SemanticsMatcher) {
    rule.onAllNodes(m, useUnmergedTree = true)[0].performSemanticsAction(SemanticsActions.OnClick)
    rule.waitForIdle()
  }

  private fun openCart() {
    val details = clickLabel(ir.vil3ntec.tohid.core.i18n.StrMoney.details)
    tap(if (count(details) > 0) details else clickLabel(StrSale.openCart))
  }
  private fun openCatalogue() = tap(clickLabel(Str.products))

  private fun shown(text: String) = rule.onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

  @Test fun wideCatalogHasOneReceiptAndGoesStraightToPaymentWithoutPosting() {
    val t = open(shop(), width = 1340)
    val scan = scanBox()
    scan.performTextInput(milk.barcodes.single())
    scan.performKeyInput { pressKey(Key.Enter) }
    rule.waitForIdle()
    for (view in listOf(Str.cardView, Str.tableView)) {
      tap(hasText(view) and hasClickAction())
      val filters = listOf(Str.all, milk.category, tea.category).map {
        rule.onAllNodes(clickLabel(it), useUnmergedTree = true)[0].fetchSemanticsNode().positionInRoot.y
      }
      assertTrue(filters.max() - filters.min() < 2f)
      assertEquals(0, count(clickLabel(StrSale.openCart)))
      assertEquals(0, count(clickLabel(Str.products)))
      assertEquals(1, count(clickLabel(StrTillPay.payTitle)))
      assertEquals(1, count(clickLabel(ir.vil3ntec.tohid.core.i18n.StrMoney.details)))
      assertEquals(1, count(clickLabel(StrSale.cancelCart)))
    }
    tap(clickLabel(StrTillPay.payTitle))
    rule.waitUntil(10_000) { shown(StrTillPay.tileCash) }
    assertEquals(listOf(milk.id), t.cart.lines.value.map { it.productId })
    assertTrue(t.store.data.value.sales.isEmpty())
  }

  @Test fun pairedCardSelectionDoesNotChargeAndExactCashStartsAnotherSale() {
    val old = roles.getString("owner_shop_id", null)
    val shopId = "test-terminal-" + java.util.UUID.randomUUID()
    try {
      val t = open(shop())
      roles.edit().putString("owner_shop_id", shopId).commit()
      val terminal = GpTerminal("reader.invalid", "T001", "M001")
      assertTrue(runBlocking { TillEcr(ctx, "setup").configure(listOf(terminal)) })
      val box = scanBox()
      box.performTextInput(milk.barcodes.single())
      box.performKeyInput { pressKey(Key.Enter) }
      rule.waitForIdle()
      box.performKeyInput { pressKey(Key.F9) }
      rule.waitUntil(10_000) { rule.onAllNodes(hasText(StrTillPay.tileCard) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
      rule.onNode(hasText(StrTillPay.tileCard) and hasClickAction()).performClick()
      rule.onNode(hasText("$chooseTerminal (Enter)") and hasClickAction()).performClick()
      rule.waitUntil(10_000) { shown("T001") }
      assertTrue(t.store.data.value.sales.isEmpty())
      assertTrue(!TillEcr(ctx, t.cart.saleKey()).open())
      rule.onNode(hasText("بازگشت") and hasClickAction()).performClick()
      rule.onNode(hasText(StrPos.cancelEsc) and hasClickAction()).performClick()
      rule.waitForIdle()
      scanBox().performKeyInput { pressKey(Key.F12) }
      rule.waitUntil(15_000) { t.store.data.value.sales.size == 1 && t.cart.lines.value.isEmpty() }
      assertEquals("cash", t.store.data.value.sales.single().paymentMethod)
      box.assertIsFocused()
      box.performTextInput(tea.barcodes.single())
      box.performKeyInput { pressKey(Key.Enter) }
      rule.waitForIdle()
      assertEquals(listOf(tea.id), t.cart.lines.value.map { it.productId })
    } finally {
      ctx.getSharedPreferences("counter-ecr", 0).edit().remove("devices:$shopId").commit()
      roles.edit().apply { if (old == null) remove("owner_shop_id") else putString("owner_shop_id", old) }.commit()
    }
  }

  @Test fun parkFirstCustomerPaySecondAndScanAnotherItemForFirst() {
    HeldInvoicePrefs.load(ctx)
    val wasOn = HeldInvoicePrefs.on.value
    HeldInvoicePrefs.on.value = true
    try {
      val t = open(shop())
      fun scan(p: Product) {
        val box = scanBox()
        box.performTextInput(p.barcodes.single())
        box.performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
      }
      scan(milk)
      val first = t.cart.snapshot().key
      openCart()
      rule.onNode(hasText(StrPos.nextCustomer) and hasClickAction()).performClick()
      rule.waitUntil(10_000) { t.cart.lines.value.isEmpty() && shown(StrPos.waitingCarts(ir.vil3ntec.tohid.plain(1))) }
      assertTrue(t.store.data.value.sales.isEmpty())
      scan(tea)
      scanBox().performKeyInput { pressKey(Key.F9) }
      rule.waitUntil(10_000) { shown("${StrTillPay.received} (Enter)") }
      Thread.sleep(CashKeys.ENTER_GUARD_MS + 60)
      val cash = rule.onAllNodes(hasSetTextAction() and hasText(StrPos.cashReceived))[0]
      cash.performClick()
      repeat(2) { cash.performKeyInput { pressKey(Key.Enter) }; rule.waitForIdle() }
      rule.waitUntil(30_000) { t.cart.lines.value.isEmpty() && t.store.data.value.sales.size == 1 }
      assertEquals(tea.salePrice, t.store.data.value.sales.single().finalTotal, 0.001)
      rule.onNode(hasContentDescription(StrPos.held, substring = true) and hasClickAction()).performClick()
      rule.waitUntil(10_000) { t.cart.snapshot().key == first }
      scan(rice)
      assertEquals(listOf(milk.id, rice.id), t.cart.lines.value.map { it.productId })
      assertEquals(1, t.store.data.value.sales.size)
    } finally {
      HeldInvoicePrefs.on.value = wasOn
    }
  }

  @Test fun scanningPricedMeasuredItemsKeepsTheScannerReadyForTheNextProduct() {
    val t = open(shop())
    val scan = scanBox()
    for (code in listOf("3*" + rice.barcodes.single(), milk.barcodes.single())) {
      scan.performTextInput(code)
      scan.performKeyInput { pressKey(Key.Enter) }
      rule.waitForIdle()
      scan.assertIsFocused()
    }
    assertEquals(listOf(rice.id to 3.0, milk.id to 1.0), t.cart.lines.value.map { it.productId to it.quantity })
  }

  @Test fun catalogQuantityButtonsChangeJustTheSelectedLineByOne() {
    val view = ir.vil3ntec.tohid.ui.components.pos.PosShot.view
    val previous = view.value
    try {
      view.value = ir.vil3ntec.tohid.ui.components.common.ViewMode.CARD
      val t = open(shop().let { it.copy(products = listOf(milk)) })
      tap(clickLabel(StrSale.addToCart))
      fun adjust(current: Int, action: String) {
        tap(clickLabel(StrSale.inCartQty(current.toString())))
        tap(clickLabel(action))
      }
      adjust(1, StrSale.oneMore(milk.name))
      adjust(2, StrSale.oneMore(milk.name))
      assertEquals(3.0, t.cart.lines.value.single().quantity, 0.0)
      adjust(3, StrSale.oneLess(milk.name))
      assertEquals(2.0, t.cart.lines.value.single().quantity, 0.0)
      adjust(2, StrSale.oneLess(milk.name))
      assertEquals(1.0, t.cart.lines.value.single().quantity, 0.0)
      adjust(1, StrSale.oneLess(milk.name))
      assertTrue(t.cart.lines.value.isEmpty())
    } finally {
      view.value = previous
    }
  }

  @Test fun measuredSaleWithoutBarcodeUsesStockAndRequiresExplicitConfirmation() {
    val t = open(shop().let { it.copy(products = listOf(rice.copy(barcodes = emptyList()))) })
    tap(clickLabel(StrSale.addToCart))
    val weight = rule.onNode(androidx.compose.ui.test.hasContentDescription(ir.vil3ntec.tohid.core.i18n.StrSalePages.qtyIn(rice.unit)))
    weight.performTextInput("۱٫۵+۱٫۵")
    rule.waitForIdle()
    assertTrue(shown(ir.vil3ntec.tohid.money(360.0)))
    assertTrue(t.cart.lines.value.isEmpty())
    weight.performKeyInput { pressKey(Key.Enter) }
    rule.waitForIdle()
    assertEquals(3.0, t.cart.lines.value.single().quantity, 0.0)
    assertTrue(t.cart.lines.value.single().unitPrice == null)
    assertEquals(360.0, SalesEngine.cartTotal(t.store.data.value, t.cart.lines.value), 0.0)
  }

  @Test fun unpricedItemRequiresAnExplicitPriceAndDoesNotEditTheCatalog() {
    val t = open(shop().let { it.copy(products = listOf(rice.copy(salePrice = 0.0, barcodes = emptyList()))) })
    tap(clickLabel(StrSale.addToCart))
    val weight = rule.onNode(androidx.compose.ui.test.hasContentDescription(ir.vil3ntec.tohid.core.i18n.StrSalePages.qtyIn(rice.unit)))
    weight.performTextInput("3")
    weight.performKeyInput { pressKey(Key.Enter) }
    rule.waitForIdle()
    assertTrue(t.cart.lines.value.isEmpty())
    val price = rule.onNode(androidx.compose.ui.test.hasContentDescription(ir.vil3ntec.tohid.core.i18n.t("قیمت هر کیلو", "Price per کیلو", "د هر کیلو بیه")) and androidx.compose.ui.test.isFocused())
    price.performTextInput("125")
    price.performKeyInput { pressKey(Key.Enter) }
    rule.waitForIdle()
    assertEquals(375.0, SalesEngine.cartTotal(t.store.data.value, t.cart.lines.value), 0.0)
    assertEquals(0.0, t.store.data.value.products.single().salePrice, 0.0)
  }

  @Test fun `صفحه‌کلید — اسکن، ۳ ضرب، + و F9 ⇒ فروشِ نقد ثبت و سبد خالی و فوکوس در کادر`() {
    val t = open(shop())
    val scan = scanBox()
    val before = t.store.data.value.sales.size
    scan.performTextInput(milk.barcodes.single()); scan.performKeyInput { pressKey(Key.Enter) }
    scan.performTextInput("3*" + tea.barcodes.single()); scan.performKeyInput { pressKey(Key.Enter) }
    rule.waitForIdle()
    //  کادر خالی و ردیفِ چای انتخاب‌شده ⇒ «+» یکی بیشتر (همان `PosKeys.field`)
    scan.performKeyInput { pressKey(Key.NumPadAdd) }
    rule.waitForIdle()
    assertEquals(listOf(milk.id to 1.0, tea.id to 4.0), t.cart.lines.value.map { it.productId to it.quantity })
    //  جدولِ سبد: نام، جمعِ ردیف و «مبلغِ قابلِ پرداخت»
    assertTrue(!shown(StrTillPay.tileCredit))
    openCart()
    assertTrue(shown(tea.name))
    assertTrue(shown(ir.vil3ntec.tohid.money(4 * 80.0)))
    assertTrue(shown(StrSale.payable))
    //  e-paystep: F9 ⇒ گامِ پرداخت (هنوز هیچ ثبت نشده)؛ Enter ِ کادرِ نقدِ خالی ⇒ نقدِ دقیق، Enter ِ دوم ⇒ «دریافت شد» و ثبت
    openCatalogue()
    val activeScan = scanBox()
    activeScan.performKeyInput { pressKey(Key.F9) }
    rule.waitUntil(10_000) { shown("${StrTillPay.received} (Enter)") }
    assertEquals(before, t.store.data.value.sales.size)
    Thread.sleep(CashKeys.ENTER_GUARD_MS + 60) // PAY-04: Enter ِ همان دمِ باز شدن خورده می‌شود
    val cash = rule.onAllNodes(hasSetTextAction() and hasText(StrPos.cashReceived))[0]
    cash.performClick()
    rule.waitForIdle()
    cash.performKeyInput { pressKey(Key.Enter) }
    rule.waitForIdle()
    assertEquals(before, t.store.data.value.sales.size)
    cash.performKeyInput { pressKey(Key.Enter) }
    rule.waitUntil(20_000) { t.store.data.value.sales.size == before + 1 }
    val sale = t.store.data.value.sales.last()
    assertEquals(45.0 + 4 * 80.0, sale.finalTotal, 0.001)
    assertEquals("cash", sale.paymentMethod)
    rule.waitUntil(30_000) { t.cart.lines.value.isEmpty() }
    rule.waitForIdle()
    activeScan.assertIsFocused()
    activeScan.performTextInput(milk.barcodes.single())
    activeScan.performKeyInput { pressKey(Key.Enter) }
    rule.waitForIdle()
    assertEquals(listOf(milk.id), t.cart.lines.value.map { it.productId })
    assertEquals(before + 1, t.store.data.value.sales.size)
    openCart()
    //  «چاپِ فاکتورِ آخر» پس از فروش زدنی است و فاکتور را باز می‌کند
    tap(clickLabel(StrPos.printLastInvoice))
    assertTrue("فاکتورِ آخر باز نشد", shown(tea.name))
  }

  @Test fun `هر کارِ پیشینِ صندوق هنوز دیده و زده می‌شود`() {
    val t = open(shop())
    assertTrue(t.cart.set(listOf(SalesEngine.CartLine(milk.id, 2.0))))
    rule.waitForIdle()
    scanBox()
    val filters = clickLabel(StrSale.categories)
    assertEquals(1, count(clickLabel(StrSale.cancelCart)))
    tap(clickLabel(milk.category))
    assertEquals(1, count(clickLabel(StrSale.addToCart)))
    tap(filters)
    assertEquals(0, count(clickLabel(milk.category)))
    assertEquals(3, count(clickLabel(StrSale.addToCart)))
    tap(filters)
    assertEquals(1, count(clickLabel(milk.category)))
    //  نمای جدول/کارت، دسته‌ها و نوارِ کلیدها
    val shortcuts = clickLabel(ir.vil3ntec.tohid.core.i18n.StrShell.keyboardShortcuts)
    assertTrue(!shown(StrDeskWork.keyFreeItem))
    tap(shortcuts)
    for (label in listOf(Str.tableView, Str.cardView, Str.all, StrDeskWork.keyCustomer, StrDeskWork.keyFreeItem, StrDeskWork.keyEditRow, StrDeskWork.keyAll)) {
      assertTrue("«$label» نیست", shown(label))
    }
    openCart()
    //  دکمه‌های سبد، مشتری، روش‌ها، ثبت و چاپ — هر کدام با نامِ دسترسی و زدنی
    //  e-paystep: «ثبت فروش» ⇒ «پرداخت ‹مبلغ›» (گامِ پرداخت)؛ «نقدی | نسیه» ⇒ کاشی‌های همهٔ روش‌ها
    val tools = clickLabel(ir.vil3ntec.tohid.core.i18n.StrA11y.moreActions)
    assertEquals(1, count(clickLabel(StrSale.cancelCart)))
    tap(tools)
    for (label in listOf(StrSale.freeItemAlt, StrSale.cancelCart, StrTillPay.payAmount("${ir.vil3ntec.tohid.money(2 * 45.0)} ؋"), StrPos.printLastInvoice, StrSale.oneMore(milk.name), StrSale.oneLess(milk.name), StrSale.editQtyPrice)) {
      assertTrue("«$label» زدنی نیست", count(clickLabel(label)) > 0)
    }
    assertTrue(shown(StrTillPay.tileCash) && shown(StrTillPay.tileCredit))
    //  + شمارنده ⇒ ۳
    tap(clickLabel(StrSale.oneMore(milk.name)))
    assertEquals(3.0, t.cart.lines.value.single().quantity, 0.0)
    //  نمای کارتی ⇒ کارت‌ها با «افزودن به سبد»؛ زدنِ کارتِ چای ⇒ ردیفِ تازه
    openCatalogue()
    tap(hasText(Str.cardView) and hasClickAction())
    tap(SemanticsMatcher("کارتِ چای") { n -> n.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith(tea.name) } == true && n.config.getOrNull(SemanticsActions.OnClick)?.label == StrSale.addToCart })
    assertEquals(setOf(milk.id, tea.id), t.cart.lines.value.map { it.productId }.toSet())
    tap(hasText(Str.tableView) and hasClickAction())
    openCart()
    //  قلمِ آزاد ⇒ پنجرهٔ خودش
    assertEquals(1, count(clickLabel(StrSale.cancelCart)))
    tap(tools)
    tap(clickLabel(StrSale.freeItemAlt))
    assertTrue(shown(StrSale.freeItem))
    rule.onAllNodes(hasText(Str.cancel) and hasClickAction())[0].performClick(); rule.waitForIdle()
    //  ویرایشِ ردیف (زدنِ قیمت) ⇒ برگهٔ تعداد/قیمت
    tap(clickLabel(StrSale.editQtyPrice))
    assertTrue(shown(milk.name))
    rule.onAllNodes(hasText(Str.cancel) and hasClickAction())[0].performClick(); rule.waitForIdle()
    //  مشتری ⇒ فهرستِ مشتری‌ها
    rule.onNode(hasText(StrTillPay.tileCredit) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
    rule.waitForIdle()
    assertTrue(shown(StrSalePages.chooseDebtor))
    rule.onAllNodes(hasText("مشتریِ آزمون", substring = true) and hasClickAction())[0].performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
    rule.waitUntil(5_000) { t.cart.debtorId.value == "d3-c1" }
    assertTrue(shown("${StrTillPay.toAccountButton} (Enter)"))
    rule.onNode(hasText(StrPos.cancelEsc) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
    rule.waitForIdle()
    //  خالی کردنِ سبد ⇒ پرسشِ تأیید
    tap(clickLabel(StrSale.cancelCart))
    assertTrue(shown(StrSale.newCartQ))
    rule.onAllNodes(hasText(Str.cancel) and hasClickAction())[0].performClick()
    rule.waitForIdle()
    assertEquals(setOf(milk.id, tea.id), t.cart.lines.value.map { it.productId }.toSet())
    tap(clickLabel(StrSale.cancelCart))
    rule.onAllNodes(hasText(StrSale.clearIt) and hasClickAction())[0].performClick()
    rule.waitForIdle()
    assertTrue(t.cart.lines.value.isEmpty())
    assertEquals(0, count(clickLabel(StrSale.cancelCart)))
  }

  @Test fun `کاتالوگِ ۲۰ هزار کالا تنبل کشیده می‌شود`() {
    val s = PosSpeed.shop(products = 20_000, sales = 10)
    open(s.d, memory = true)
    scanBox()
    rule.waitForIdle()
    val rows = count(clickLabel(StrSale.addToCart))
    assertTrue("ردیف‌های کشیده‌شده: $rows", rows in 1..120)
  }

  @Test fun `کاشی و ردیفِ کاتالوگ موجودیِ قابل‌فروش را با همان واژه‌ها می‌گویند`() {
    val d = ShopData(
      products = listOf(Product(id = "cola", name = "نوشابه", unit = "عدد", salePrice = 60.0), Product(id = "rice", name = "برنج", unit = "کیلو", salePrice = 120.0, minStock = 5.0)),
      warehouseEntries = listOf(WarehouseEntry(id = "w1", productId = "cola", units = 5.0), WarehouseEntry(id = "w2", productId = "rice", units = 4.0)),
    )
    //  دو نوشابه کنار رفته (نگه‌داشته/رزرو) ⇒ سه؛ برنج زیرِ حد ⇒ «کم»
    val cb = PosProductCallbacks(stockOf = { if (it == "cola") 3.0 else ShopStore.stock(d, it) }, qtyOf = { 0.0 }, onAdd = {}, onMinus = {})
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext) {
        TohidTheme(ThemeChoice.LIGHT) {
          androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.height(androidx.compose.ui.unit.Dp(240f))) {
              DeskCatalogGrid(d.products, -1, cb, androidx.compose.foundation.lazy.grid.rememberLazyGridState(), androidx.compose.ui.unit.Dp(160f))
            }
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.height(androidx.compose.ui.unit.Dp(240f))) {
              DeskCatalogTable(d.products, -1, false, cb, androidx.compose.foundation.lazy.rememberLazyListState())
            }
          }
        }
      }
    }
    rule.waitForIdle()
    //  هر دو نما (کارت و جدول) همان واژه را دارند
    assertEquals(2, rule.onAllNodes(hasText(StrSale.inStockQty(qty(3.0) + " عدد")), useUnmergedTree = true).fetchSemanticsNodes().size)
    assertEquals(2, rule.onAllNodes(hasText(StrSale.lowQty(qty(4.0) + " کیلو")), useUnmergedTree = true).fetchSemanticsNodes().size)
  }
}
