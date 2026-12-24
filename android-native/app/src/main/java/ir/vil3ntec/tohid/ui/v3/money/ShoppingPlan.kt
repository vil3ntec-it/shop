package ir.vil3ntec.tohid.ui.v3.money

import android.content.Context
import ir.vil3ntec.tohid.core.i18n.StrShoppingLists as S
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.latinDigits
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Local planning metadata only. Receipts and balances always come from the ledger. */
@Serializable
internal data class ShoppingPlan(val id: String, val date: String, val source: String, val lines: List<Need>) {
  @Serializable
  data class Need(val item: String, val unit: String, val target: Long, val vendor: String?, val priceMinor: Long? = null)
  val prefix get() = "sl$id-"
  fun progress(receipts: List<Purchase>): Progress {
    val bought = mutableMapOf<String, Long>()
    val invoices = mutableSetOf<Int>()
    for (p in receipts) {
      if (!p.id.startsWith(prefix)) continue
      invoices += p.invoiceNo
      bought[p.productId] = bought.getOrElse(p.productId) { 0L } + PurchaseOrderBook.milli(p.quantity)
    }
    val pending = lines.mapNotNull { n ->
      val got = bought[n.item] ?: return@mapNotNull n
      if (got >= n.target) null else n.copy(target = n.target - got)
    }
    return Progress(invoices, pending)
  }

  data class Progress(val invoices: Set<Int>, val pending: List<Need>)
  data class Batch(val vendor: String?, val lines: List<PurchaseBook.Line>, val credit: Boolean, val walkIn: Boolean, val note: String) {
    val total get() = lines.sumOf(PurchaseBook::lineTotal)
  }

  /** Commit against the same revision the cashier reviewed. Partial deliveries leave a remainder. */
  fun receive(
    d: ShopData, expected: Progress, batches: List<Batch>, today: String, now: Long, newId: () -> String,
  ): PurchaseBook.Result {
    fun fail(message: String) = PurchaseBook.Result.Failed(message)
    if (batches.isEmpty() || progress(d.purchases) != expected) return fail(S.stale)
    val pending = expected.pending.associateBy { it.item }
    val products = d.products.associateBy { it.id }
    val seen = mutableSetOf<String>()
    var current = d
    var last = 0
    for ((index, batch) in batches.withIndex()) {
      if (batch.lines.isEmpty() || batch.total <= 0 || batch.total > 9_000_000_000_000.0) return fail(S.invalid)
      for (l in batch.lines) {
        val product = products[l.productId] ?: return fail(S.missing)
        val need = pending[l.productId] ?: return fail(S.stale)
        if (!product.active || product.unit != need.unit || l.unit != need.unit) return fail(S.missing)
        if (!seen.add(l.productId) || !l.quantity.isFinite() || l.quantity <= 0 || !l.price.isFinite() ||
          l.price <= 0 || PurchaseBook.lineTotal(l) <= 0) return fail(S.invalid)
      }
      val id = if (batch.walkIn && !batch.credit) {
        val shared = current.suppliers.find { isCash(it) }
        if (shared != null) shared.id else {
          val created = LedgerEngine.addSupplier(current, LedgerEngine.SupplierDraft(name = S.free), now) { CASH_ID }
          if (created !is LedgerEngine.Result.Ok) return fail(S.stale)
          current = created.data
          CASH_ID
        }
      } else {
        val supplier = current.suppliers.find { it.id == batch.vendor && !isCash(it) } ?: return fail(S.pick)
        if (batch.walkIn && supplier.phone.isBlank() && supplier.address.isBlank()) return fail(S.freeHint)
        supplier.id
      }
      val key = prefix + (expected.invoices.size + index)
      val note = listOf(if (batch.walkIn) S.free else S.shopping, batch.note.trim()).filter { it.isNotBlank() }.joinToString(" · ")
      when (val result = PurchaseBook.record(current, id, batch.lines, if (batch.credit) 0.0 else batch.total,
        today, note, today, now, newId, key = key)) {
        is PurchaseBook.Result.Failed -> return result
        is PurchaseBook.Result.Ok -> { current = result.data; last = result.invoiceNo }
      }
    }
    return PurchaseBook.Result.Ok(current, last)
  }

  companion object {
    private const val CASH_ID = "shopping-list-cash"
    fun isCash(s: Supplier) = s.id == CASH_ID
    fun number(raw: String, decimals: Int): Double? {
      val text = latinDigits(raw.trim()).replace('٫', '.')
      if (text.isEmpty() || text.length > 14 || text.any { it !in '0'..'9' && it != '.' } ||
        text.substringAfter('.', "").length > decimals) return null
      return text.toDoubleOrNull()?.takeIf { it > 0 && it <= 999_999_999.0 }
    }
  }
}

internal class ShoppingShelf(private val context: Context) {
  private val prefs = context.getSharedPreferences("shopping_lists_v1", Context.MODE_PRIVATE)
  private fun scope(): String {
    val shop = LedgerOwner.currentShop(context).ifBlank { ShopRole.shopId(context) }
    val owner = LedgerOwner.currentUser(context)
    return "${TrainingMode.on}:${shop.length}:$shop:$owner"
  }
  private val key = scope()
  fun current() = key == scope()
  fun load(): List<ShoppingPlan> {
    check(current())
    return Json.decodeFromString<List<ShoppingPlan>>(prefs.getString(key, null) ?: "[]")
  }
  fun save(plan: ShoppingPlan): Boolean {
    val old = load()
    if (old.any { it.id == plan.id }) return old.any { it == plan }
    val json = Json.encodeToString(listOf(plan) + old)
    return current() && prefs.edit().putString(key, json).commit()
  }
  fun unread(signature: String) = current() && prefs.getString("read:$key", null) != signature
  fun read(signature: String) {
    if (current()) prefs.edit().putString("read:$key", signature).apply()
  }
}
