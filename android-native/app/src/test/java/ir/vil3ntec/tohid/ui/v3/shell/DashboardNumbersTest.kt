package ir.vil3ntec.tohid.ui.v3.shell

import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.data.Sale
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class DashboardNumbersTest {
  @Test fun dueIsIndependentOfActivityAndFollowsTheMergedLedger() {
    val day = "2026-12-04"
    val data = ShopData(
      debtors = listOf(Debtor("a", name = "A"), Debtor("b", name = "B", mergedInto = "a"), Debtor("c", name = "C")),
      transactions = listOf(
        DebtTransaction("1", "b", "give", 5000.0, "2026-09-10", dueDate = "2026-12-01"),
        DebtTransaction("2", "a", "receive", 1000.0, day),
        DebtTransaction("3", "c", "give", 200.0, "2026-04-01", dueDate = "2027-01-01"),
        DebtTransaction("4", "c", "give", 87.0, "2026-04-02"),
      ),
    )
    val n = DashboardNumbers.of(data, day)
    assertEquals(4000.0, n.overdueTotal, 0.0)
    assertEquals(3L, n.overdueOldestDays)
    assertEquals(4287.0, n.totalDebt, 0.0)
    assertEquals(listOf("a"), n.overdue.map { it.first.id })
    val c = DebtBook.aging(data, day).getValue("c")
    assertEquals(87.0, c.undated, 0.0)
    assertEquals(true, c.inactive)
    assertEquals(0.0, c.overdue, 0.0)
    assertEquals(n.overdueTotal, DashboardEngine.alerts(data, day, 7, 0).debtOverdue.single().balance, 0.0)
  }

  @Test fun unrelatedSupplierCreditDoesNotReducePayables() {
    val data = ShopData(suppliers = listOf(Supplier("A"), Supplier("B")), purchases = listOf(
      Purchase("a", supplierId = "A", totalAmount = 6000.0, paidAmount = 1000.0),
      Purchase("b", supplierId = "B", totalAmount = 1000.0, paidAmount = 3000.0),
    ))
    val totals = SupplierDebts.summary(data)
    assertEquals(5000.0, totals.payable, 0.0)
    assertEquals(2000.0, totals.receivable, 0.0)
    assertEquals(3000.0, totals.net, 0.0)
    assertEquals(totals.payable, DashboardNumbers.of(data, "2026-12-04").supplierDebt, 0.0)
  }

  @Test fun taxIsNotRevenueAndPartialRefundReversesOnlyItsShare() {
    val day = "2026-12-04"
    val d = ShopData(
      sales = listOf(Sale("s", date = day, total = 1000.0, finalTotal = 1100.0, taxMinor = 10000L)),
      saleItems = listOf(SaleItem("i", "s", "p", quantity = 1.0, purchasePrice = 800.0, totalPrice = 1000.0)),
    )
    val n = DashboardNumbers.of(d, day)
    assertEquals(200.0, n.todayProfit, 0.0)
    assertEquals(1000.0, n.todayTotal, 0.0)
    val returned = d.copy(saleReturns = listOf(SaleReturn("r", "s", "i", "p", quantity = 0.5, amount = 550.0, date = day)))
    val report = ReportEngine.sales(returned, day, day)
    assertEquals(100.0, report.grossProfit, 0.0)
    assertEquals(50.0, report.refundedTax, 0.0)
    assertEquals(1100.0, d.sales.single().finalTotal, 0.0)
  }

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
