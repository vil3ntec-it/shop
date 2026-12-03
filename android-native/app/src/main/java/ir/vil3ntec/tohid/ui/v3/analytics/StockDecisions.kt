package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.core.calendar.CivilDays
import ir.vil3ntec.tohid.data.*

internal enum class StockGroup(val title: () -> String) {
  BUY({ StrStockDecisions.buyTitle }), FAST({ StrStockDecisions.fastTitle }),
  SLOW({ StrStockDecisions.slowTitle }), SOLD({ StrStockDecisions.soldTitle }), UNSOLD({ StrStockDecisions.unsoldTitle }),
  IDLE({ StrStockDecisions.idleTitle }), EXPIRY({ StrStockDecisions.expiryTitle }),
  LOW({ StrStockDecisions.lowTitle }), STOCK({ StrStockDecisions.stockTitle })
}

internal data class StockDecision(
  val product: Product, val stock: Double, val sold: Double, val daysSinceMovement: Int?,
  val low: Boolean, val lots: List<ExpiryEngine.Lot>
)

internal fun stockDecisions(d: ShopData, today: String, dated: Boolean = true): List<StockDecision> {
  val end = CivilDays.jdnOfIso(today) ?: return emptyList()
  val saleDays = d.sales.filter { it.status != "cancelled" }.associate { it.id to CivilDays.jdnOfIso(it.date) }
  val sold = mutableMapOf<String, Double>()
  val lastSale = mutableMapOf<String, Int>()
  for (item in d.saleItems) {
    val day = saleDays[item.saleId] ?: continue
    val units = item.quantity - item.returnedQty
    if (day > end || units <= 0) continue
    lastSale[item.productId] = maxOf(lastSale[item.productId] ?: day, day)
    if (end - day < 30) sold[item.productId] = sold.getOrElse(item.productId) { 0.0 } + units
  }
  val lastReceipt = mutableMapOf<String, Int>()
  for (entry in d.warehouseEntries) {
    val day = CivilDays.jdnOfIso(entry.date) ?: continue
    if (entry.units > 0 && !entry.isAdjustment && day <= end)
      lastReceipt[entry.productId] = maxOf(lastReceipt[entry.productId] ?: day, day)
  }
  val lots = if (dated) ExpiryEngine.alerts(d, today).groupBy { it.product.id } else emptyMap()
  val index = ShopStore.index(d)
  return d.products.filter { it.active }.map { p ->
    val stock = index.stock(p.id)
    val movement = listOfNotNull(lastSale[p.id], lastReceipt[p.id]).maxOrNull()
    StockDecision(p, stock, sold[p.id] ?: 0.0, movement?.let { end - it },
      index.status(p) in setOf("low", "out"), lots[p.id].orEmpty())
  }
}

internal fun stockGroups(rows: List<StockDecision>): Map<StockGroup, List<StockDecision>> {
  val sold = rows.filter { it.sold > 0 }.sortedByDescending { it.sold }
  val fast = mutableListOf<StockDecision>()
  val slow = mutableListOf<StockDecision>()
  for (peers in sold.groupBy { it.product.unit.trim() }.values) {
    val middle = peers.size / 2
    val median = (peers[middle].sold + peers[(peers.size - 1) / 2].sold) / 2
    fast.addAll(peers.filter { it.sold > median })
    slow.addAll(peers.filter { it.sold < median })
  }
  return mapOf(
    StockGroup.FAST to fast.sortedByDescending { it.sold },
    StockGroup.SLOW to slow.sortedBy { it.sold },
    StockGroup.SOLD to sold,
    StockGroup.UNSOLD to rows.filter { it.stock > 0 && it.sold == 0.0 },
    StockGroup.IDLE to rows.filter { it.stock > 0 && (it.daysSinceMovement ?: 0) >= 90 }.sortedByDescending { it.daysSinceMovement },
    StockGroup.LOW to rows.filter { it.low }.sortedBy { it.stock },
    StockGroup.EXPIRY to rows.filter { it.lots.isNotEmpty() }.sortedBy { row -> row.lots.minOf { it.daysLeft } },
    StockGroup.STOCK to rows.filter { it.stock > 0 }
  )
}
