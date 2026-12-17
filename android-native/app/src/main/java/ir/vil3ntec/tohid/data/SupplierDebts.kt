package ir.vil3ntec.tohid.data

/**
 *  PERF-SCREEN — بدهیِ ما به **هر** تأمین‌کننده در یک گذر، با همان قاعدهٔ یک‌خانه‌ایِ `DebtRows` روی همان دو فهرست
 *  (`purchases`، `supplierPayments`). پیش‌تر `ShopStore.supplierDebt` برای هر تأمین‌کننده هر دو فهرست را می‌گشت و خانه
 *  (عددها و هشدارها) و «خرید» آن را برای همهٔ تأمین‌کنندگان صدا می‌زدند (۲۰۰ × ۶ هزار، دو بار در هر باز شدنِ خانه).
 *
 *  جمع‌ها همان جمعِ `filter { … }.sumOf { … }` اند: ردیف‌های هر تأمین‌کننده به همان ترتیبِ دفتر، از ۰ و پشتِ هم (بیت‌به‌بیت
 *  همان عدد، `ScreenSpeedEquivalenceTest`). تأمین‌کننده‌ای که ردیفی ندارد ⇒ صفر، همان `0.0 − (0.0 + 0.0)`.
 */
internal object SupplierDebts {

  data class Summary(val payable: Double, val receivable: Double, val net: Double,
                     val outstanding: Map<String, Double>, val missingRates: Set<String>)

  // Purchase and payment amounts are AFN snapshots. Never substitute a current rate.
  fun summary(d: ShopData): Summary {
    val ids = d.suppliers.mapTo(hashSetOf()) { it.id }
    val balances = of(d).filterKeys { it in ids }
    val missing = buildSet {
      for (row in d.purchases) if (SupplierFx.cur(row.currency) != null && SupplierFx.rateOf(row) == null) add(row.supplierId)
      for (row in d.supplierPayments) if (SupplierFx.cur(row.currency) != null && SupplierFx.rateOf(row) == null) add(row.supplierId)
    }
    val owe = balances.filterValues { it > 0.0 }
    val pay = owe.values.sumOf { PayFlow.minor(it) }
    val receive = balances.values.filter { it < 0 }.sumOf { PayFlow.minor(-it) }
    return Summary(PayFlow.major(pay), PayFlow.major(receive), PayFlow.major(pay - receive), owe, missing)
  }

  private class Key(val purchases: List<Purchase>, val payments: List<SupplierPayment>, val debts: Map<String, Double>)

  @Volatile private var last: Key? = null

  fun of(d: ShopData): Map<String, Double> {
    last?.let { if (it.purchases === d.purchases && it.payments === d.supplierPayments) return it.debts }
    val sum = HashMap<String, Long>()
    fun add(id: String, amount: Long) { sum[id] = (sum[id] ?: 0L) + amount }
    for (p in d.purchases) {
      if (SupplierFx.cur(p.currency) != null && SupplierFx.rateOf(p) == null) continue
      add(p.supplierId, PayFlow.minor(p.totalAmount) - PayFlow.minor(p.paidAmount))
    }
    for (x in d.supplierPayments) {
      if (SupplierFx.cur(x.currency) != null && SupplierFx.rateOf(x) == null) continue
      add(x.supplierId, -PayFlow.minor(x.amount))
    }
    val out = sum.mapValues { PayFlow.major(it.value) }
    return out.also { last = Key(d.purchases, d.supplierPayments, it) }
  }
}
