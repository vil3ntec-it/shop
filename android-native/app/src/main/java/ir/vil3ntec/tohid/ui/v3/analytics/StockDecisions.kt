package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.core.calendar.CivilDays
import ir.vil3ntec.tohid.data.*

internal enum class StockGroup(val fa: String, val en: String) {
  BUY("پیشنهاد خرید", "Purchase advice"), FAST("پرفروش‌ها", "Best sellers"),
  SLOW("کم‌فروش‌ها", "Slow sellers"), UNSOLD("بدون فروش در ۳۰ روز", "No sales in 30 days"),
  IDLE("موجودی راکد", "Dormant stock"), EXPIRY("انقضای نزدیک یا گذشته", "Expiry alerts"),
  LOW("موجودی کم یا تمام‌شده", "Low or empty stock"), STOCK("موجودی دکان", "Stock on hand")
}

internal data class StockDecision(
  val product: Product, val stock: Double, val sold: Double, val idle: Boolean,
  val low: Boolean, val lots: List<ExpiryEngine.Lot>
)

internal fun stockDecisions(d: ShopData, today: String): List<StockDecision> {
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
  val lots = ExpiryEngine.alerts(d, today).groupBy { it.product.id }
  val index = ShopStore.index(d)
  return d.products.filter { it.active }.map { p ->
    val stock = index.stock(p.id)
    val movement = listOfNotNull(lastSale[p.id], lastReceipt[p.id]).maxOrNull()
    StockDecision(p, stock, sold[p.id] ?: 0.0, stock > 0 && movement != null && end - movement >= 90,
      index.status(p) in setOf("low", "out"), lots[p.id].orEmpty())
  }
}

internal fun StockGroup.select(rows: List<StockDecision>): List<StockDecision> = when (this) {
  StockGroup.FAST -> rows.filter { it.sold > 0 }.sortedByDescending { it.sold }
  StockGroup.SLOW -> rows.filter { it.sold > 0 }.sortedBy { it.sold }
  StockGroup.UNSOLD -> rows.filter { it.stock > 0 && it.sold == 0.0 }
  StockGroup.IDLE -> rows.filter { it.idle }
  StockGroup.LOW -> rows.filter { it.low }.sortedBy { it.stock }
  StockGroup.EXPIRY -> rows.filter { it.lots.isNotEmpty() }.sortedBy { r -> r.lots.minOf { it.daysLeft } }
  StockGroup.STOCK -> rows.filter { it.stock > 0 }
  StockGroup.BUY -> rows
}
