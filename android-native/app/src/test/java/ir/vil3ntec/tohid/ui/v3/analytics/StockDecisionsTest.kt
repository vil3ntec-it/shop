package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.data.*
import org.junit.Assert.assertEquals
import org.junit.Test

class StockDecisionsTest {
  @Test fun rankingsUseNetSalesAndDistinguishRecentReceiptsFromDormantStock() {
    val ids = listOf("fast", "slow", "old", "new")
    val ledger = ShopData(
      products = ids.map { Product(id = it, name = it) },
      warehouseEntries = ids.map { id -> WarehouseEntry(id, productId = id, units = 20.0,
        date = if (id == "new") "2026-11-30" else "2026-07-01") },
      sales = listOf(Sale("done", date = "2026-11-30"), Sale("void", date = "2026-12-01", status = "cancelled")),
      saleItems = listOf(
        SaleItem("1", saleId = "done", productId = "fast", quantity = 8.0, returnedQty = 2.0),
        SaleItem("2", saleId = "done", productId = "slow", quantity = 0.5),
        SaleItem("3", saleId = "void", productId = "old", quantity = 12.0))
    )
    val rows = stockDecisions(ledger, "2026-12-01")
    val groups = stockGroups(rows)
    fun idsFor(group: StockGroup) = groups.getValue(group).map { it.product.id }
    assertEquals(6.0, rows.first { it.product.id == "fast" }.sold, 0.0)
    assertEquals(listOf("fast"), idsFor(StockGroup.FAST))
    assertEquals(listOf("slow"), idsFor(StockGroup.SLOW))
    assertEquals(listOf("old", "new"), idsFor(StockGroup.UNSOLD))
    assertEquals(listOf("old"), idsFor(StockGroup.IDLE))
    val a = rows.first().copy(sold = 3.0)
    val b = rows.last().copy(sold = 3.0)
    val kg = b.copy(product = b.product.copy(id = "bulk", unit = "kg"), sold = 200.0)
    for (sample in listOf(listOf(a), listOf(a, b), listOf(a, kg))) {
      val result = stockGroups(sample)
      assertEquals(emptyList<StockDecision>(), result[StockGroup.FAST])
      assertEquals(emptyList<StockDecision>(), result[StockGroup.SLOW])
      assertEquals(sample.size, result.getValue(StockGroup.SOLD).size)
    }
  }
}
