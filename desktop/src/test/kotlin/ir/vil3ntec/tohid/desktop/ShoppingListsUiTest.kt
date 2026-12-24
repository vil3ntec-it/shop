package ir.vil3ntec.tohid.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.i18n.StrShoppingLists as S
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.ui.v3.money.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ShoppingListsUiTest {
  @get:Rule val rule = createComposeRule()
  private lateinit var h: RouteUiHarness

  @Before fun start() {
    ShopRole.remember(DesktopContext, ShopRole.OWNER)
    h = RouteUiHarness(rule)
  }

  @After fun stop() { h.close() }

  private fun capture(name: String) {
    val root = System.getenv("KARMOD_LIST_SHOTS") ?: return
    rule.waitForIdle()
    javax.imageio.ImageIO.write(rule.onRoot().captureToImage().toAwtImage(), "png", java.io.File(root, name + ".png"))
  }

  @Test fun listsHubHasInventoryAndFreePurchase() {
    h.show(MoneyPaths.LISTS, PurchaseDemo.full())
    h.await(S.free)
    capture("lists")
    h.click(S.free)
    h.await(S.amount)
    h.await(S.cost)
    h.await(S.search)
    capture("buy")
  }

  @Test fun enteringOneQuantityBuildsSingleCashReceiptWithoutSelectingEachProduct() {
    val base = PurchaseDemo.full()
    h.show(MoneyPaths.lists("FREE"), base.copy(products = base.products.take(1)))
    h.await(S.amount)
    rule.onNode(hasSetTextAction() and hasText(S.amount)).performTextReplacement("2")
    h.click(S.review, substring = true)
    h.await(S.post)
    h.await(StrMoney.edit)
    h.click(StrMoney.edit)
    assertFalse(h.has(S.post))
  }
}
