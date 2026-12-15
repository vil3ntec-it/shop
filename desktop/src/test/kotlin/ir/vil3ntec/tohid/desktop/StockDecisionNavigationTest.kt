package ir.vil3ntec.tohid.desktop

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollToNode
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.WarehouseEntry
import ir.vil3ntec.tohid.todayIso
import org.junit.Rule
import org.junit.Test

class StockDecisionNavigationTest {
  @get:Rule val rule = createComposeRule()

  @Test fun expiryCardOpensTheRemainingLot() {
    val today = todayIso()
    val milk = Product("milk", name = "شیر پاکتی", unit = "پاکت")
    val data = ShopData(products = listOf(milk), warehouseEntries = listOf(
      WarehouseEntry("lot", productId = milk.id, units = 4.0, date = today, expiryDate = today)
    ))
    RouteUiHarness(rule).use { h ->
      h.show("admin", RouteUiHarness.loadedStore(data))
      rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("انقضای نزدیک یا گذشته"))
      h.click("انقضای نزدیک یا گذشته")
      h.await("انقضا امروز", substring = true)
      h.await(milk.name)
    }
  }
}
