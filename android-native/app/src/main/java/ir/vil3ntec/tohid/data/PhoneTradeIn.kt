package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.core.pay.GiftCard

/** Receive one used handset in exchange for non-cash credit on its owner's customer account. */
internal object PhoneTradeIn {
  data class Offer(val customer: String, val model: String, val imei: String, val creditMinor: Long, val retailMinor: Long)

  fun record(book: ShopData, key: String, offer: Offer, date: String, now: Long, user: String): WarehouseEngine.Result {
    val imei = BusinessProducts.digits(offer.imei)
    val model = offer.model.trim()
    if (!BusinessProducts.validImei(imei)) return WarehouseEngine.Result.Failed(StrBusiness.badImei)
    if (model.isEmpty() || key.isBlank() || book.debtors.none { it.id == offer.customer && CustomerCrm.isActive(it) } ||
        offer.creditMinor !in 1..GiftCard.MAX_AMOUNT || offer.retailMinor !in 1..GiftCard.MAX_AMOUNT)
      return WarehouseEngine.Result.Failed(StrBusiness.reviewOffer)
    val receipt = key + "-credit"
    val paid = PayFlow.major(offer.creditMinor)
    val sale = PayFlow.major(offer.retailMinor)
    book.transactions.firstOrNull { it.id == receipt }?.let { old ->
      val entry = book.warehouseEntries.firstOrNull { it.id == old.refId }
      val product = book.products.firstOrNull { it.id == entry?.productId }
      val same = old.kind == GiftCards.CREDIT && old.debtorId == offer.customer && old.amount == paid &&
        product != null && imei in product.barcodes.orEmpty() && product.salePrice == sale && product.name == model + " · " + imei
      return if (same) WarehouseEngine.Result.Ok(book, receipt) else WarehouseEngine.Result.Failed(StrBusiness.reviewOffer)
    }
    var sequence = 0
    val next = { key + "-" + (++sequence) }
    val draft = BusinessProducts.apply(WarehouseEngine.ProductDraft(name = model + " · " + imei,
      purchasePrice = paid, salePrice = sale), "mobile", mapOf("imei" to imei, "model" to model, "condition" to StrBusiness.used))
    val product = WarehouseEngine.addProduct(book, draft, now, next)
    if (product !is WarehouseEngine.Result.Ok) return product
    val incoming = WarehouseEngine.addEntry(product.data, WarehouseEngine.EntryDraft(productId = product.id, units = 1.0,
      price = paid, date = date, notes = StrBusiness.tradeIn), date, now, next)
    if (incoming !is WarehouseEngine.Result.Ok) return incoming
    val credit = DebtTransaction(id = receipt, debtorId = offer.customer, type = "receive", kind = GiftCards.CREDIT,
      amount = paid, date = date, refId = incoming.id, notes = StrBusiness.tradeIn, createdAt = now)
    val log = AuditEntry(id = key + "-audit", type = "phone_trade_in", refId = incoming.id, date = date,
      notes = model + " · " + imei, amount = paid, by = user, createdAt = now)
    return WarehouseEngine.Result.Ok(incoming.data.copy(transactions = incoming.data.transactions + credit,
      auditLog = incoming.data.auditLog + log), receipt)
  }
}
