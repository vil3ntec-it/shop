package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.data.*
import org.junit.Assert.*
import org.junit.Test

class ManagementWeekTest {
  @Test fun weekUsesFinalInvoiceTotalsAndSevenCalendarDays() {
    fun sale(id: String, date: String, amount: Double, status: String = "completed") =
      Sale(id = id, date = date, total = 500.0, finalTotal = amount, status = status)
    val days = managementWeek(listOf(
      sale("old", "2026-11-30", 3.0), sale("first", "2026-12-01", 50.0),
      sale("cash", "2026-12-07", 100.0), sale("credit", "2026-12-07", 25.0),
      sale("cancel", "2026-12-07", 700.0, "cancelled"), sale("future", "2026-12-08", 12.0)
    ), "2026-12-07")
    assertEquals(7, days.size)
    assertEquals(listOf(50.0, 0.0, 0.0, 0.0, 0.0, 0.0, 125.0), days.map { it.amount })
    assertEquals(2, days.count { it.hasSales })
  }

  @Test fun distinguishesAZeroValueSaleFromAnEmptyWeek() {
    val day = "2026-12-01"
    assertFalse(managementWeek(emptyList(), day).any { it.hasSales })
    assertTrue(managementWeek(listOf(Sale(id = "free", date = day)), day).last().hasSales)
    assertTrue(managementWeek(emptyList(), "invalid").isEmpty())
  }

  @Test fun registerKeepsEveryRemainingDatedLotAndAlertsOnlyForTheConfiguredWindow() {
    val today = "2026-12-07"
    val p = Product("p", name = "Milk")
    fun lot(id: String, product: String, expiry: String) =
      WarehouseEntry(id, productId = product, units = 4.0, date = "2026-11-01", expiryDate = expiry, batch = id)
    val ledger = ShopData(products = listOf(p, p.copy(id = "retired", active = false)), warehouseEntries = listOf(
      lot("old", "p", "2026-12-01"), lot("near", "p", "2026-12-10"), lot("later", "p", "2027-06-01"),
      lot("unknown", "p", ""), lot("inactive", "retired", "2026-12-08")
    ))
    val register = currentLots(ledger, today)
    assertEquals(setOf("p"), register.keys)
    assertEquals(listOf("old", "near", "later"), register.getValue("p").map { it.entry.batch })
    assertEquals(listOf("old", "near"), ExpiryEngine.alerts(ledger, today, 30).filter { it.product.active }.map { it.entry.batch })
  }
}
