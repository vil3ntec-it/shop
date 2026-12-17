package ir.vil3ntec.tohid.ui.v3.shell

import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.Sale
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class DashboardNumbersTest {
  @Test fun totalsRespectCancellationDayMonthAndShop() {
    val day = "2026-12-04"
    val data = ShopData(sales = listOf(
      Sale("first", date = day, finalTotal = 12.5),
      Sale("cancel", date = day, finalTotal = 400.0, status = "cancelled"),
      Sale("other", date = "2026-12-02", finalTotal = 17.0),
      Sale("last", date = day, finalTotal = 7.5),
      Sale("nov", date = "2026-11-30", finalTotal = 4.0),
      Sale("prev", date = "2026-11-25", finalTotal = 8.0),
    ))
    val numbers = DashboardNumbers.of(data, day)
    assertSame(numbers, DashboardNumbers.of(data, day))
    assertEquals(listOf("first", "last"), numbers.todaySales.map { it.id })
    assertEquals(20.0, numbers.todayTotal, 0.0)
    assertEquals(37.0, numbers.monthSalesTotal, 0.0)
    assertEquals(20.0, numbers.bestDay, 0.0)
    assertEquals(41.0, numbers.weekTotal, 0.0)
    assertEquals(8.0, numbers.prevWeekTotal, 0.0)
    assertEquals(0.0, DashboardNumbers.of(ShopData(), day).monthSalesTotal, 0.0)
    assertEquals(17.0, DashboardNumbers.of(data, "2026-12-02").todayTotal, 0.0)
  }

  @Test fun stockMatchesShopRulesAndOrder() {
    val data = ShopData(products = listOf(Product("b"), Product("a", minStock = 2.0)))
    val totals = DashboardNumbers.of(data, "2026-12-04", datedStock = false)
    assertEquals(data.products.filter { ShopStore.stockStatus(data, it) == "low" }, totals.lowStock)
    assertEquals(data.products.filter { ShopStore.stockStatus(data, it) == "out" }, totals.outOfStock)
  }
}
