package ir.vil3ntec.tohid.ui.v3.money

import ir.vil3ntec.tohid.core.product.PurchaseUnits
import ir.vil3ntec.tohid.core.purchase.PurchaseOrderCore
import ir.vil3ntec.tohid.data.*
import kotlinx.serialization.Serializable

// Targets and receipts stay in base thousandths. Only input and display use the selected pack.
@Serializable
internal data class ShoppingUnit(val name: String, val factor: Long) {
  fun price(baseMinor: Long) = PurchaseOrderCore.mulDivRound(baseMinor, factor, 1000)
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
