package ir.vil3ntec.tohid.ui.v3.money

import ir.vil3ntec.tohid.core.product.PurchaseUnits
import ir.vil3ntec.tohid.core.purchase.PurchaseOrderCore
import ir.vil3ntec.tohid.data.*
import kotlinx.serialization.Serializable

// Targets and receipts stay in base thousandths. Only input and display use the selected pack.
@Serializable
internal data class ShoppingUnit(
  val name: String, val factor: Long, val manual: Boolean = false,
  // Only when the stock unit itself is a carton. Its contents must not multiply the carton stock.
  val inside: Long? = null,
) {
  fun describe(count: String, base: String, quantity: Double?): String {
    val multiplier = inside?.times(1000) ?: factor
    val unit = if (inside == null) base else DEFAULT_UNITS.first()
    if (quantity == null || multiplier <= 0 || (name == unit && multiplier == 1000L)) return count
    val total = runCatching { PurchaseUnits.baseQtyMilli(PurchaseOrderBook.milli(quantity), multiplier) }.getOrNull() ?: return count
    return count + " × " + decimal(multiplier, 1000) + " = " + decimal(total, 1000) + " " + unit
  }
  fun exactCount(base: Long): Long? = runCatching {
    val count = PurchaseOrderCore.mulDivRound(base, 1000, factor)
    count.takeIf { PurchaseUnits.baseQtyMilli(it, factor) == base }
  }.getOrNull()
}

internal fun shoppingUnits(product: Product): List<ShoppingUnit> = buildList {
  product.purchaseUnits.orEmpty().forEach { add(ShoppingUnit(it.name, it.factorMilli)) }
  product.packs.orEmpty().forEach { add(ShoppingUnit(it.name, it.sizeMilli)) }
  if (product.saleUnit.isNotBlank() && product.unitFactor.isFinite())
    add(ShoppingUnit(product.saleUnit, PurchaseOrderBook.milli(product.unitFactor)))
}.filter { it.factor in 1..PurchaseUnits.MAX_FACTOR_MILLI && it.name.isNotBlank() && it.name != product.unit }.distinct()

// Unit identifiers are the names stored in the catalog, including the localized carton alias.
internal fun shoppingOptions(p: Product, extra: List<String>): List<ShoppingUnit> {
  val configured = shoppingUnits(p)
  val names = (DEFAULT_UNITS + extra).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
  return configured + names.filter { name ->
    !sameShoppingUnit(name, p.unit) && configured.none { sameShoppingUnit(name, it.name) }
  }.map { name ->
    val factor = shoppingFactor(name, p.unit)
    ShoppingUnit(name, factor, manual = factor == 0L)
  }
}

internal fun ShoppingPlan.Need.withContents(text: String): ShoppingPlan.Need {
  val u = pack ?: ShoppingUnit(unit, 1000)
  val raw = ir.vil3ntec.tohid.latinDigits(text)
  val size = if (isCarton(u.name)) PurchasePackaging(carton = true, pieces = raw).factor()
    else ShoppingPlan.number(raw, 3)?.let(PurchaseOrderBook::milli)?.takeIf { it <= PurchaseUnits.MAX_FACTOR_MILLI }
  val next = if (isCarton(unit) && isCarton(u.name)) u.copy(inside = size?.div(1000))
    else u.copy(factor = size ?: 0L, manual = true)
  return copy(pack = next, priceMinor = priceMinor.takeIf { next.factor == u.factor })
}

internal fun ShoppingPlan.Need.remaining(base: Long): ShoppingPlan.Need {
  if (pack == null || pack.exactCount(base)?.let { it % 1000 == 0L || SalesEngine.isFractionalUnit(pack.name) } == true) return copy(target = base)
  return copy(target = base, pack = null, priceMinor = priceMinor?.let { PurchaseOrderCore.mulDivRound(it, 1000, pack.factor) })
}

internal fun ShoppingPlan.Need.displayCount() = pack?.exactCount(target) ?: target

internal fun ShoppingPlan.Need.baseAmount(product: Product, quantity: Double): Long? {
  val u = pack ?: return PurchaseOrderBook.milli(quantity)
  if (u.factor !in 1..PurchaseUnits.MAX_FACTOR_MILLI) return null
  val input = PurchaseBook.inUnitOf(product, u.name, u.factor, quantity, 0.0) ?: return null
  val base = PurchaseUnits.baseQtyMilli(input.qtyMilli, input.factorMilli)
  return base.takeIf { u.exactCount(it) == input.qtyMilli }
}

internal fun ShoppingPlan.Need.line(quantity: Double, price: Double) =
  PurchaseBook.Line(item, quantity, price, unit, unitName = pack?.name, factorMilli = pack?.factor)

// A clerk enters the total paid for this item on this receipt, never a historical price.
// Use the ledger's exact pack path when a fractional base total would otherwise round to AFN.
internal data class ShoppingDelivery(val need: ShoppingPlan.Need, val quantity: Double) {
  fun priced(text: String): PurchaseBook.Line? {
    val paid = ShoppingPlan.number(text, 2) ?: return null
    if (!quantity.isFinite() || quantity <= 0.0) return null
    val line = need.line(quantity, paid / quantity)
    val exact = if (line.factorMilli == null &&
      (PurchaseBook.lineTotal(line) != paid || PurchaseOrderBook.minor(line.price) / 100.0 != line.price))
      line.copy(unitName = need.unit, factorMilli = 1000L) else line
    return exact.takeIf { PurchaseOrderBook.minor(PurchaseBook.lineTotal(it)) == PurchaseOrderBook.minor(paid) &&
      it.stockCost() != null }
  }
}

// Preview the same conversion used when the ledger receives this line.
internal fun PurchaseBook.Line.stockCost(): Double? {
  val factor = factorMilli ?: return price
  return runCatching {
    PurchaseUnits.baseCost(PurchaseOrderBook.milli(quantity), factor, PurchaseOrderBook.minor(PurchaseBook.lineTotal(this))).unitCostMinor / 100.0
  }.getOrNull()
}

// Preserve list order in the review. Split the receipt only when posting.
// A registered supplier has an account. Unlinked purchases are settled in cash.
internal fun shoppingBatches(
  deliveries: List<ShoppingDelivery>, priced: Map<String, PurchaseBook.Line>,
): List<ShoppingPlan.Batch> = deliveries.groupBy { it.need.vendor to it.need.mark }.map { (key, entries) ->
  val (vendor, mark) = key
  ShoppingPlan.Batch(vendor, entries.map { priced.getValue(it.need.item) },
    credit = vendor != null, walkIn = vendor == null, note = mark)
}
