package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.purchase.DemandForecast
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.displayDate
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.v3.products.ProductsListModel
import ir.vil3ntec.tohid.ui.v3.products.ProductsListModel.Filter

/** The grid, list and export all use the same ordered, filtered snapshot. */
internal data class ManagementItem(
  val product: Product,
  val metric: String,
  val value: String,
  val detail: String = "",
  val extra: List<String> = emptyList(),
)

internal fun managementSheet(rows: List<ManagementItem>, today: String): ReportCsv.Sheet {
  val table = buildList {
    add(listOf(StrProducts.sortName, StrStockDecisions.reportMetric, StrMoney.details))
    rows.forEachIndexed { index, row ->
      val name = "${index + 1}. ${row.product.name}"
      val first = listOf(row.metric, row.value).filter { it.isNotBlank() }.joinToString(" · ")
      add(listOf(name, first, row.detail))
      // Keep each batch on its own printable line even for products with many shipments.
      row.extra.forEach { add(listOf(name, "", it)) }
    }
  }
  return ReportCsv.Sheet("KARMOD3-$today", table)
}

private fun Product.units(n: Double) = (qty(n) + " " + unit).trimEnd()

internal fun catalogItems(d: ShopData, filter: Filter): List<ManagementItem> {
  val stock = ShopStore.index(d)::stock
  return ProductsListModel.rows(d.products, stock, ProductsListModel.Query(filter = filter)).map { p ->
    ManagementItem(p, StrStockDecisions.stock, p.units(stock(p.id)),
      if (filter == Filter.LOW) StrStockDecisions.minimumStock + " · " + p.units(p.minStock)
      else if (!p.active) StrProducts.statusInactive else "")
  }
}

internal fun decisionItem(row: StockDecision, group: StockGroup): ManagementItem {
  val p = row.product
  val stock = p.units(row.stock)
  val sales = p.units(row.sold)
  return when (group) {
    StockGroup.FAST, StockGroup.SLOW, StockGroup.SOLD ->
      ManagementItem(p, StrStockDecisions.netSales, sales, StrStockDecisions.stock + " · " + stock)
    StockGroup.LOW -> ManagementItem(p, StrStockDecisions.stock, stock, StrStockDecisions.minimumStock + " · " + p.units(p.minStock))
    StockGroup.IDLE -> ManagementItem(p, StrStockDecisions.stock, stock, "${row.daysSinceMovement} ${StrStockDecisions.daysSinceMovement}")
    StockGroup.EXPIRY -> expiryItem(row.lots, stock)
    StockGroup.STOCK, StockGroup.UNSOLD -> ManagementItem(p, StrStockDecisions.stock, stock, StrStockDecisions.netSales + " · " + sales)
    StockGroup.BUY -> error("Purchase suggestions use the order planning snapshot")
  }
}

internal fun expiryItem(lots: List<ExpiryEngine.Lot>, stock: String? = null): ManagementItem {
  val sorted = lots.sortedBy { it.daysLeft }
  val first = sorted.first()
  fun state(lot: ExpiryEngine.Lot) = when {
    lot.expired -> StrStockDecisions.expired
    lot.daysLeft == 0L -> StrStockDecisions.expiresToday
    else -> "${lot.daysLeft} ${StrStockDecisions.daysToExpiry}"
  }
  fun line(lot: ExpiryEngine.Lot) = listOf(displayDate(lot.entry.expiryDate), lot.entry.batch, lot.product.units(lot.remaining))
    .filter { it.isNotBlank() }.joinToString(" · ")
  return ManagementItem(first.product, state(first), displayDate(first.entry.expiryDate),
    listOfNotNull(first.entry.batch.takeIf { it.isNotBlank() }, first.product.units(first.remaining),
      stock?.let { StrStockDecisions.stock + " " + it }).joinToString(" · "),
    sorted.drop(1).map { state(it) + " · " + line(it) })
}

internal fun purchaseItem(row: PurchaseSuggest.Row): ManagementItem {
  val f = row.forecast
  val cover = if (f.daysLeft == null) StrStockDecisions.insufficientSales
    else StrStockDecisions.estimatedCover + " " + DemandForecast.coverText(f)
  return ManagementItem(row.product, if (row.due) StrStockDecisions.suggestedPurchase else "",
    if (row.due) row.product.units(f.qtyMilli / 1000.0) else StrStockDecisions.hold,
    cover, listOf(DemandForecast.confidenceText(f.confidence) + " · " + DemandForecast.why(f)))
}

internal fun listText(title: String, sheet: ReportCsv.Sheet) = buildString {
  append(title)
  for (row in sheet.rows) {
    append('\n')
    append(row.filter { it.isNotBlank() }.joinToString("  ·  "))
  }
}

internal fun datedRows(d: ShopData, today: String, expired: Boolean) =
  ExpiryEngine.alerts(d, today).filter { it.product.active && it.expired == expired }
    .groupBy { it.product.id }.values.map { expiryItem(it) }
