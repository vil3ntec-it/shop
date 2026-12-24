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
    h.await(S.out)
    h.await(S.runningLow)
    h.await(StrStockDecisions.buyTitle)
    assertFalse(h.has(S.expired))
    assertFalse(h.has(S.free))
    capture("lists")
    rule.onNodeWithContentDescription(S.tools).performClick()
    h.await(S.free)
    h.click(S.free)
    h.await(S.search)
    assertFalse(h.has(S.amount))
    assertFalse(h.has(S.credit))
    capture("buy")
    h.click(S.all)
    assertFalse(h.has(S.amount))
    h.type(S.search, PurchaseDemo.FLOUR_CODE)
    h.await(PurchaseDemo.full().products.first().name)
    assertFalse(h.has(PurchaseDemo.full().products[1].name))
  }

  @Test fun cardTapAssignsOnlyThatProductAndAllowsALabelForAnother() {
    val base = PurchaseDemo.full()
    val a = base.products.first()
    val b = base.products[1]
    h.show(MoneyPaths.lists("FREE"), base.copy(products = listOf(a, b)))
    h.await(a.name)
    h.click(a.name)
    h.await(S.assign)
    h.click(S.assign)
    val first = base.suppliers.first()
    h.await(first.name)
    h.click(first.name)
    h.await(first.name)
    rule.onNodeWithText(S.without).performClick()
    h.await(S.unassign)
    rule.onNode(hasText(S.without) and hasAnyAncestor(isDialog())).performClick()
    h.await(S.label)
    h.type(S.label, "بازار")
    h.click(S.apply)
    h.await("بازار")
    h.await(first.name)
    rule.onAllNodes(hasSetTextAction() and hasText(S.amount))[0].performTextReplacement("2")
    rule.onNodeWithContentDescription(StrMoney.edit + " " + b.name).performClick()
    rule.onNodeWithContentDescription(S.unit).performClick()
    h.await("کارتن · 12", true)
    System.getenv("KARMOD_LIST_SHOTS")?.let { root ->
      javax.imageio.ImageIO.write(rule.onNode(isPopup()).captureToImage().toAwtImage(), "png", java.io.File(root, "units.png"))
    }
    h.click("کارتن · 12", true)
    h.await("1 کارتن = 12", true)
    rule.onNode(hasSetTextAction() and hasText(StrStock.cartonCount)).performTextReplacement("4")
    rule.onNode(hasSetTextAction() and hasText(S.contents)).performTextReplacement("10")
    h.await(S.unitsTotal + " 40 بوتل")
    capture("assigned")
    h.click(S.review)
    h.await(S.post)
    h.await(first.name + " · ", true)
    h.await("بازار · ", true)
  }

  @Test fun assigningAnotherGroupKeepsTheFirstSupplierAndTheirPaymentChoice() {
    val base = PurchaseDemo.full()
    val pair = base.products.take(2)
    h.show(MoneyPaths.lists("FREE"), base.copy(products = pair))
    h.await(pair[0].name)
    for (index in 0..1) {
      h.click(pair[index].name)
      h.click(S.assign)
      h.await(base.suppliers[index].name)
      h.click(base.suppliers[index].name)
      rule.onNode(hasSetTextAction() and hasText(S.amount)).performTextReplacement("3")
      if (index == 0) rule.onNodeWithContentDescription(S.clear).performClick()
    }
    h.await(base.suppliers.first().name)
    h.click(S.all)
    capture("suppliers")
    h.click(S.review)
    h.await(S.post)
    for (seller in base.suppliers.take(2)) h.await(seller.name + " · ", true)
    rule.onAllNodesWithText(S.credit)[0].performClick()
    rule.onAllNodesWithText(S.credit)[0].assertIsSelected()
    rule.onAllNodesWithText(S.cash)[1].assertIsSelected()
  }

  @Test fun enteringOneQuantityBuildsSingleCashReceiptWithoutSelectingEachProduct() {
    val base = PurchaseDemo.full()
    h.show(MoneyPaths.lists("FREE"), base.copy(products = base.products.take(1)))
    h.await(base.products.first().name)
    h.click(base.products.first().name)
    h.await(S.amount)
    rule.onNode(hasSetTextAction() and hasText(S.amount)).performTextReplacement("2")
    h.click(S.review, substring = true)
    h.await(S.post)
    h.await(StrMoney.edit)
    h.click(StrMoney.edit)
    assertFalse(h.has(S.post))
  }
}
