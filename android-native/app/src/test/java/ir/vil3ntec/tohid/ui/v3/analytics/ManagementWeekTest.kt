package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.data.Sale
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
}
