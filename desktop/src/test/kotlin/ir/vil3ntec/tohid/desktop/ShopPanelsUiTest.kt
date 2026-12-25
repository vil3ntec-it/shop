package ir.vil3ntec.tohid.desktop

import androidx.compose.foundation.layout.*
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
    shot("home")
  }

  @Test fun moreFitsBothWidths() {
    for (width in listOf(390, 1024)) scene(width) {
      showPanel(width, false) {
        Surface(Modifier.fillMaxSize(), color = Shop.colors.bg) {
          CompositionLocalProvider(LocalDeskLayout provides (width > 600)) {
            DeskMoreScreen(ShopData()) {}
          }
        }
      }
      waitUntil(timeoutMillis = 10_000) { onAllNodes(hasClickAction()).fetchSemanticsNodes().size > 2 }
      shot("more-$width")
    }
  }
}
