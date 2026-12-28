package ir.vil3ntec.tohid.desktop

import androidx.compose.foundation.layout.*
import ir.vil3ntec.tohid.ui.components.pos.PhoneTile
import ir.vil3ntec.tohid.ui.components.pos.PhoneCatalogItem
import ir.vil3ntec.tohid.ui.components.pos.PhoneSaleText
import ir.vil3ntec.tohid.ui.v3.stock.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ui.v3.account.support.*
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths
import ir.vil3ntec.tohid.ui.screens.layoutWidthDp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.*
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.desktop.shots.V3RoutePreview
import ir.vil3ntec.tohid.ui.desk.DeskMoreScreen
import ir.vil3ntec.tohid.ui.theme.*
import ir.vil3ntec.tohid.ui.v3.money.*
import ir.vil3ntec.tohid.ui.v3.nav.*
import ir.vil3ntec.tohid.ui.v3.sales.checkout.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
class ShopPanelsUiTest {
  private fun scene(width: Int, run: ComposeUiTest.() -> Unit) =
    runDesktopComposeUiTest(width, 740, testTimeout = 2.minutes) {
      val role = ShopRole.current(DesktopContext)
      val lang = I18n.source
      try {
        I18n.source = { Lang.FA }
        ShopRole.remember(DesktopContext, ShopRole.OWNER)
        run()
      } finally {
        I18n.source = lang
        ShopRole.remember(DesktopContext, role)
      }
    }

  private fun ComposeUiTest.showPanel(width: Int, dark: Boolean, body: @Composable () -> Unit) = setContent {
    CompositionLocalProvider(
      LocalContext provides DesktopContext,
      LocalView provides remember { android.view.View(DesktopContext) },
      LocalConfiguration provides Configuration(width, 740),
      LocalDensity provides Density(1f, 1f),
      LocalLayoutDirection provides LayoutDirection.Rtl,
    ) {
      TohidTheme(if (dark) ThemeChoice.DARK else ThemeChoice.LIGHT) {
        val foreground = LocalContentColor.current.luminance()
        val background = Shop.colors.bg.luminance()
        assertTrue((maxOf(foreground, background) + .05f) / (minOf(foreground, background) + .05f) >= 4.5f)
        body()
      }
    }
  }

  private fun ComposeUiTest.shot(name: String, root: SemanticsMatcher = isRoot()) {
    val dir = System.getenv("KARMOD_LIST_SHOTS") ?: return
    waitForIdle()
    javax.imageio.ImageIO.write(onNode(root).captureToImage().toAwtImage(), "png", java.io.File(dir, "$name.png"))
  }

  @Test fun hiddenBranchesRejectSavedPathsEvenWhenRemoteNavigationAllowsThem() {
    val app = SectionAvailability(mapOf("branches" to "available")).forApplication()
    for (path in listOf("branches", "branches/report", "branches/transfers/new", "branches/transfers/123/edit", "reports/branches?days=7")) {
      assertFalse(path, app.visible(path))
      assertFalse(path, app.enabled(path))
    }
    for (path in listOf("reports", "stock", MoneyPaths.LISTS)) assertTrue(path, app.enabled(path))
  }

  @Test fun listsUseTheDarkThemeAndReadableActions() = scene(390) {
    val store = RouteUiHarness.memoryStore(PurchaseDemo.full())
    showPanel(390, true) { V3RoutePreview(MoneyPaths.LISTS, store, dark = true) }
    waitUntil(timeoutMillis = 12_000) { onAllNodes(hasText(StrShoppingLists.create)).fetchSemanticsNodes().isNotEmpty() }
    onNode(hasContentDescription(StrShoppingLists.tools)).assertIsDisplayed()
    shot("lists-dark")
  }

  @Test fun vendorsAreCardsAndTheWholeTileSelectsTheSupplier() = scene(390) {
    val entries = listOf("پخش البرز", "بازار مرکزی", "احمدی", "پامیر", "رحیمی", "فروشگاه مواد غذایی آفتاب")
      .mapIndexed { index, name -> Supplier("v$index", name, "070000000$index") }
    var chosen: String? = null
    showPanel(390, true) {
      Surface(Modifier.fillMaxSize(), color = Shop.colors.bg) {
        VendorPicker(entries.associateBy { it.id }, 3, null, "", {}, { id, _, _ -> chosen = id }, {})
      }
    }
    val one = onNode(hasText(entries[0].name))
    val two = onNode(hasText(entries[1].name))
    assertEquals(one.fetchSemanticsNode().boundsInRoot.top, two.fetchSemanticsNode().boundsInRoot.top, 1f)
    shot("suppliers-dark", isDialog())
    two.performClick()
    runOnIdle { assertEquals("v1", chosen) }
  }

  @Test fun paymentStartsCompactAndKeepsPrintAndDetails() = scene(390) {
    val sale = Sale("confirmed", invoiceNumber = 301, finalTotal = 3050.0, paidAmount = 3050.0, total = 3050.0)
    var printed = false
    var next = false
    showPanel(390, false) {
      Surface(Modifier.fillMaxSize(), color = Shop.colors.bg) {
        ReceiptDialog({ next = true }) {
          CheckoutReceipt(ShopData(), sale, "دکان آزمایشی", { printed = true }, null, { next = true })
        }
      }
    }
    onNode(hasText(StrSale.newSale)).assertIsDisplayed()
    assertTrue(onAllNodes(hasText("دکان آزمایشی")).fetchSemanticsNodes().isEmpty())
    shot("receipt", isDialog())
    onNode(hasText(StrSale.print)).performClick()
    onNode(hasContentDescription(StrSale.viewInvoice)).performClick()
    runOnIdle { assertTrue(printed) }
    onNode(hasText(StrSale.newSale)).performClick()
    runOnIdle { assertTrue(next) }
  }

  @Test fun directJUnitLaunchIsIsolatedFromTheInstalledShop() {
    val home = System.getProperty("user.home")
    val temp = DesktopContext.testRoot("Linux", home) { null }
    try {
      assertTrue(temp.isDirectory && temp.listFiles()?.isEmpty() == true)
      val live = DesktopContext.rootFor("Linux", home) { null }
      assertNotEquals(live.canonicalFile, temp.canonicalFile)
      val rejected = runCatching {
        DesktopContext.testRoot("Linux", home) { key -> if (key == "TOHID_DATA_DIR") live.path else null }
      }
      assertTrue(rejected.exceptionOrNull() is IllegalStateException)
    } finally { temp.delete() }
  }

  @Test fun rotationKeepsPhoneNavigationAtWideLandscapeSizes() {
    for ((short, long) in listOf(390 to 930, 600 to 960, 802 to 1280)) {
      val portrait = layoutWidthDp(short, short, false)
      assertEquals(portrait, layoutWidthDp(long, short, false))
      assertTrue(portrait < 900)
      assertEquals(long, layoutWidthDp(long, short, true))
    }
  }

  @Test fun longLedgerSwipeRequestsOnceAndCancellingLeavesTheRowInPlace() = scene(390) {
    var requests = 0
    var opened = 0
    showPanel(390, false) {
      Column(Modifier.fillMaxSize()) {
        LedgerRow("1405/08/24", "-150", "150", LedgerTone.OWE, true, StrMoney.giveTag,
          onClick = { opened++ }, onLongClick = null, onDelete = { requests++ })
      }
    }
    val row = onNode(hasText("-150") and hasClickAction())
    val before = row.fetchSemanticsNode().boundsInRoot
    row.performTouchInput { swipe(centerLeft + Offset(4f, 0f), centerRight - Offset(6f, 0f), 340) }
    waitForIdle()
    runOnIdle { assertEquals(1, requests) }
    assertEquals(before, row.fetchSemanticsNode().boundsInRoot)
    row.performTouchInput { down(center); moveBy(Offset(100f, 0f)); cancel() }
    row.performTouchInput { swipe(center, center - Offset(124f, 0f), 180) }
    row.performClick()
    runOnIdle { assertEquals(1, requests); assertEquals(1, opened) }
    row.performTouchInput { swipe(center, center + Offset(130f, 0f), 200) }
    runOnIdle { assertEquals(2, requests) }
  }

  @Test fun soldOutShortcutOpensTheMatchingPurchaseList() = scene(390) {
    val store = RouteUiHarness.loadedStore(ShopData(products = listOf(Product("rice", "برنج", unit = "کیلو"))))
    showPanel(390, false) { V3RoutePreview(ProductsPaths.LIST, store, dark = false) }
    val action = hasText(StrShoppingLists.title + " · " + StrShoppingLists.out)
    waitUntil(timeoutMillis = 12_000) { onAllNodes(action).fetchSemanticsNodes().isNotEmpty() }
    shot("products")
    onNode(action).performClick()
    waitUntil(timeoutMillis = 12_000) { onAllNodes(hasText(StrShoppingLists.out)).fetchSemanticsNodes().isNotEmpty() }
    waitUntil(timeoutMillis = 12_000) { onAllNodes(hasText("برنج")).fetchSemanticsNodes().isNotEmpty() }
    onNode(hasText("برنج")).assertIsDisplayed()
    shot("sold-out")
  }

  @Test fun productWithoutPhotoShowsStockAndPricesAboveTheFold() = scene(390) {
    val p = Product("rice", "برنج روشنا", "مواد غذایی", "کیلو", 320.0, 380.0,
      minStock = 10.0, barcodes = listOf("889900123456"), notes = "بسته‌بندی ده کیلویی")
    val store = RouteUiHarness.memoryStore(ShopData(products = listOf(p)))
    showPanel(390, false) { V3RoutePreview(ProductsPaths.item(p.id), store, dark = false) }
    waitUntil(timeoutMillis = 12_000) { onAllNodes(hasText(StrProducts.stockNow)).fetchSemanticsNodes().isNotEmpty() }
    onNode(hasText(StrProducts.purchasePrice)).assertIsDisplayed()
    onNode(hasText(p.barcodes.first())).assertIsDisplayed()
    shot("product")
  }

  @Test fun chatLabelsAndActiveTabStayTogether() = scene(390) {
    showPanel(390, true) {
      var bot by remember { mutableStateOf(false) }
      val tabs: @Composable () -> Unit = { SupportModes(bot, true) { bot = it } }
      val message = SupportModel.Item.Bubble("demo", SupportModel.Kind.THEIRS, Str.support, "سلام، چطور کمک‌تان کنم؟", "10:35")
      if (!bot) SupportContent(SupportUi(listOf(message)), {}, {}, {}, switchMode = tabs)
      else Surface(Modifier.fillMaxSize(), color = Shop.colors.bg) {
        Column { tabs(); ir.vil3ntec.tohid.ui.screens.AssistantChat(ShopData(), Modifier.weight(1f).padding(horizontal = 12.dp), { error("No redemption") }, {}) }
      }
    }
    onNode(hasText(Str.support) and isSelected()).assertIsDisplayed()
    shot("support")
    onNode(hasText(StrSimpleAsk.assistant)).performClick()
    onNode(hasText(StrSimpleAsk.assistant) and isSelected()).assertIsDisplayed()
    shot("bot")
  }

  @Test fun homeKeepsTheBellAndOmitsTheGuide() = scene(390) {
    val store = RouteUiHarness.loadedStore(ShopData(products = listOf(Product("out", "شیر"))))
    showPanel(390, false) { V3RoutePreview("home", store, dark = false) }
    waitUntil(timeoutMillis = 12_000) { onAllNodes(hasContentDescription(StrKit.notifications)).fetchSemanticsNodes().isNotEmpty() }
    assertEquals(0, onAllNodes(hasContentDescription(StrKit.guide)).fetchSemanticsNodes().size)
    onNode(hasText(Str.support) or hasText(StrSimpleAsk.assistant)).assertIsDisplayed()
    shot("home")
  }

  @Test fun dashboardRespectsAssistantOptOut() = scene(360) {
    val before = SimpleAskPref.on(DesktopContext)
    try {
      SimpleAskPref.set(DesktopContext, false)
      showPanel(360, false) {
        ir.vil3ntec.tohid.ui.v3.shell.DashboardChat({}, true, ShopData())
      }
      onNode(hasText(Str.support)).assertIsDisplayed()
      onNode(hasText(StrSimpleAsk.assistant)).assertDoesNotExist()
    } finally {
      SimpleAskPref.set(DesktopContext, before)
    }
  }

  @Test fun dashboardLabelsOpenTheDisplayedDestination() = scene(802) {
    val destinations = mutableListOf<String>()
    val before = SimpleAskPref.on(DesktopContext)
    try {
      SimpleAskPref.set(DesktopContext, true)
      showPanel(802, true) {
        Surface(Modifier.fillMaxSize(), color = Shop.colors.bg) {
          Row(Modifier.padding(12.dp)) {
            CompositionLocalProvider(ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability provides
              SectionAvailability(mapOf("reports" to "hidden"))) {
              ir.vil3ntec.tohid.ui.v3.shell.DashboardChat({ destinations.add(it) }, true, ShopData())
            }
          }
        }
      }
      onNode(hasText(StrSimpleAsk.assistant)).assertDoesNotExist()
      onNode(hasText(Str.support)).assertIsDisplayed().performClick()
      mainClock.advanceTimeBy(5400)
      onNode(hasText(Str.support)).assertDoesNotExist()
      onNode(hasText(StrSimpleAsk.assistant)).assertIsDisplayed().performClick()
      shot("assistant")
      mainClock.advanceTimeBy(5000)
      onNode(hasText(StrSimpleAsk.assistant)).assertDoesNotExist()
      onNode(hasText(Str.support)).assertIsDisplayed()
      val support = ir.vil3ntec.tohid.ui.v3.account.AccountPaths.SUPPORT
      assertEquals(listOf(support, "$support?mode=assistant"), destinations)
    } finally {
      SimpleAskPref.set(DesktopContext, before)
    }
  }

  @Test fun cartKeepsMeasuredQuantityWithItsUnit() = scene(360) {
    val lines = listOf("کیلو" to 10.0, "گرم" to 250.0, "لیتر" to 1.5, "" to 2.0)
    val products = lines.mapIndexed { index, (unit, _) ->
      Product(index.toString(), listOf("برنج", "چای", "شیر", "نان")[index], unit = unit, salePrice = 20.0)
    }
    val rows = ir.vil3ntec.tohid.ui.components.pos.CartSummary.rows(
      lines.mapIndexed { index, (_, count) -> SalesEngine.CartLine(index.toString(), count) }, products)
    assertEquals(200.0, rows.first().lineTotal, 0.0)
    showPanel(360, false) {
      Surface(Modifier.fillMaxSize(), color = Shop.colors.surface) {
        Column(Modifier.padding(12.dp)) {
          rows.forEach { ir.vil3ntec.tohid.ui.v3.sales.cart.TillCartRow(it, {}, {}, {}) }
        }
      }
    }
    for (expected in listOf("10 کیلو", "250 گرم", "1.5 لیتر")) {
      onNode(hasText(expected, substring = true)).assertIsDisplayed()
    }
    assertEquals("2", rows.last().quantityText)
    shot("cart")
  }

  @Test fun plainPricesStayLeftOfTheCountAndStockCardsOpen() {
    for ((width, dark) in listOf(390 to false, 802 to false, 390 to true)) scene(width) {
      val items = listOf(
        PhoneCatalogItem("rice", "برنج", 380.0, "کیلو", 10.0, false, 4.0, true),
        PhoneCatalogItem("tea", "چای", 320.0, "عدد", 19.0, false, 2.0, false),
        PhoneCatalogItem("milk", "شیر", 75.0, "لیتر", 3.0, false, 0.0, true),
      )
      val rows = items.mapIndexed { index, it ->
        StockRowUi(Product(it.id, it.name, unit = it.unit, salePrice = it.price), it.stock, 0.0,
          if (index == 2) StockLevel.LOW else StockLevel.OK, false, null)
      }
      var opened = ""
      showPanel(width, dark) {
        CompositionLocalProvider(LocalDeskLayout provides false) {
          Surface(Modifier.fillMaxSize(), color = Shop.colors.bg) {
            Column {
              Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { item ->
                  Box(Modifier.widthIn(max = 150.dp).weight(1f, fill = false)) { PhoneTile(item, {}, {}, {}) }
                }
              }
              StockGrid(rows, null, StockListActions({ opened = it }, {}, {}, {}, {}, {}), PaddingValues(12.dp), false)
            }
          }
        }
      }
      val price = onNode(hasText(PhoneSaleText.amount(380.0)), useUnmergedTree = true)
      val count = onNode(hasContentDescription(StrSale.inCartQty("4")))
      price.assertIsDisplayed()
      count.assertIsDisplayed()
      assertTrue(price.fetchSemanticsNode().boundsInRoot.right <= count.fetchSemanticsNode().boundsInRoot.left)
      shot("cards-$width-" + if (dark) "dark" else "light")
      onAllNodes(hasText("برنج") and hasClickAction()).onLast().performClick()
      runOnIdle { assertEquals("rice", opened) }
    }
  }

  @Test fun moreFitsBothWidths() {
    for (width in listOf(390, 802, 1024)) scene(width) {
      showPanel(width, false) {
        Surface(Modifier.fillMaxSize(), color = Shop.colors.bg) {
          CompositionLocalProvider(LocalDeskLayout provides (width > 900)) {
            if (width > 900) DeskMoreScreen(ShopData()) {}
            else ir.vil3ntec.tohid.ui.screens.PhoneMoreScreen(ShopData()) {}
          }
        }
      }
      waitUntil(timeoutMillis = 10_000) { onAllNodes(hasClickAction()).fetchSemanticsNodes().size > 2 }
      if (width <= 900) {
        val groups = ir.vil3ntec.tohid.ui.screens.MoreLayout.groups(true, false, 0, false)
        for (g in groups.take(2)) onNode(hasText(g.title)).assertExists()
        assertEquals(1, onAllNodes(hasText(Str.more)).fetchSemanticsNodes().size)
      }
      shot("more-$width")
    }
  }
}
