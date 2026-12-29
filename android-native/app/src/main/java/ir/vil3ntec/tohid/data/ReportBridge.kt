package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.report.ReportClock
import ir.vil3ntec.tohid.core.report.ReportCore
import ir.vil3ntec.tohid.core.report.ReportLedger
import ir.vil3ntec.tohid.core.text.JsText
import ir.vil3ntec.tohid.core.debt.DebtReversal

/**
 *  پلِ دفترِ برنامه (`ShopData`) به هستهٔ گزارش — RPT-01/02/03/06/09/11.
 *
 *  تبدیل مستقیم با همان قواعد ReportLedger.parse، بدون کپی JSON کل دفتر.
 *
 *  ⚠️ فیلدهایی که مدلِ امروزِ برنامه ندارد به هسته نمی‌رسند (`approvedBy` و `user` ِ برگشتیِ دفترِ وب)؛ هسته آن‌ها را
 *  «نامعلوم» می‌شمارد. تأییدکنندهٔ تخفیفِ بیش از سقف (S08) از برگهٔ امضاشدهٔ خودِ فاکتور (`Sale.approval.by`) می‌رسد
 *  (`ReportLedger.slipBy`). کانالِ فروش (`Sale.channel`) از #275،
 *  و `by`/`approvedBy` ِ برگشتی و `by` ِ سابقه (لغو، حذفِ ردیف — «سابقهٔ ضدتقلب»، RPT-09) در مدل
 *  هستند و عیناً می‌رسند. آزمونِ `ReportBridgeParityTest` همین را با عدد می‌پاید.
 */
object ReportBridge {
  // Keep the same rounding and iteration order as the web ledger parser.
  private fun minor(v: Double) = Math.round(v * 100)
  private fun milli(v: Double) = Math.round(v * 1000)

  fun ledgerOf(d: ShopData): ReportLedger {
    val l = ReportLedger()
    for (p in d.products) l.products[p.id] = ReportLedger.Product(p.id, p.name, JsText.trim(p.category))
    val splits = HashMap<String, ReportLedger.TaxSplit>()
    for (s in d.sales) {
      val total = minor(s.finalTotal)
      val x = ReportLedger.Sale(
        s.id, minor(s.total), minor(s.discount), total, s.paymentMethod,
        (s.taxMinor ?: 0L).coerceIn(0L, total.coerceAtLeast(0L)),
        s.status == "cancelled", JsText.trim(s.seller), "", ReportLedger.slipBy(s.approval),
        s.channel.orEmpty().ifEmpty { "pos" }, s.date, s.createdAt,
      )
      l.sales.add(x)
      l.saleById[x.id] = x
      if (x.tax > 0) splits[x.id] = ReportLedger.TaxSplit(x.tax, x.total - x.discount + x.tax)
    }
    for (i in d.saleItems) {
      val x = ReportLedger.Item(i.id, i.saleId, i.productId, i.name, milli(i.quantity), minor(i.purchasePrice), minor(i.totalPrice), i.seller.orEmpty().trim())
      l.items.add(x)
      l.itemById[x.id] = x
      l.itemsBySale.getOrPut(x.saleId) { ArrayList(1) }.add(x)
    }
    for (r in d.saleReturns) {
      val amount = minor(r.amount)
      l.returns.add(ReportLedger.Return(r.id, r.saleId, r.saleItemId, r.productId, milli(r.quantity),
        splits[r.saleId]?.refund(amount) ?: 0L, amount, JsText.trim(r.by.orEmpty()), JsText.trim(r.approvedBy.orEmpty()), r.date, r.createdAt))
    }
    val into = HashMap<String, String>()
    for (person in d.debtors) {
      l.debtors[person.id] = person.name
      person.mergedInto?.takeIf { it.isNotBlank() }?.let { into[person.id] = it }
    }
    val neutral = if (d.transactions.none(DebtReverse::isReversal)) emptySet() else DebtReversal.neutral(
      d.transactions.map { DebtReversal.Row(it.id, it.type, minor(it.amount), it.kind?.ifEmpty { null }, it.refId?.ifEmpty { null }) },
    )
    for (t in d.transactions) {
      if (t.id in neutral) continue
      val who = if (into.isEmpty()) t.debtorId else ReportLedger.keeper(into, l.debtors, t.debtorId)
      l.transactions.add(ReportLedger.Tx(t.id, who, t.type == "give", minor(t.amount), t.date, t.createdAt))
    }
    for (s in d.suppliers) l.suppliers[s.id] = s.name
    for (p in d.purchases) l.purchases.add(ReportLedger.Purchase(p.id, p.supplierId, minor(p.totalAmount), minor(p.paidAmount), p.date, p.createdAt))
    for (p in d.supplierPayments) l.supplierPayments.add(ReportLedger.Payment(p.id, p.supplierId, minor(p.amount), p.date, p.createdAt))
    for (e in d.warehouseEntries) {
      val qty = milli(e.units)
      val cost = minor(e.price)
      val landed = e.landedCostMinor?.takeIf { it in 0L..9_007_199_254_740_991L } ?: minor(e.landedCost ?: 0.0).coerceAtLeast(0L)
      val value = ReportLedger.exactValue(e.costMinor, qty, cost)?.takeIf { !e.isAdjustment || e.adjKind == "repack" }
      l.entries.add(ReportLedger.Entry(e.id, e.productId, qty, cost, e.isAdjustment, e.date, e.createdAt, landed, value))
    }
    for (a in d.auditLog) l.audit.add(ReportLedger.Audit(a.id, a.type, a.refId.orEmpty(), JsText.trim(a.by.orEmpty()), JsText.trim(a.approvedBy.orEmpty()), minor(a.amount), a.date, a.createdAt))
    return l
  }

  /**
   *  PRD-15 — بهای میانگینِ موزونِ کالاها و ارزشِ موجودی از **همان** بازپخشِ هستهٔ گزارش (`ReportCore.stockCost`)، فقط
   *  خواندنی. [productIds] ⇒ فقط دفترِ همان کالاها (ورود، قلم، فاکتورِ قلم، برگشتیِ قلم) به هسته می‌رود: میانگینِ هر کالا
   *  مستقل است، پس عدد همان بازپخشِ کلِ دفتر است و صفحهٔ یک کالا کلِ دفتر را JSON نمی‌کند (`CostViewTest`).
   */
  fun stockCostOf(d: ShopData, productIds: Collection<String>? = null): ReportCore.StockCost {
    if (productIds == null) return ReportCore.stockCost(ledgerOf(d))
    val ids = productIds.toHashSet()
    val items = d.saleItems.filter { it.productId in ids }
    val saleIds = items.mapTo(HashSet()) { it.saleId }
    val itemIds = items.mapTo(HashSet()) { it.id }
    val slim = ShopData(
      products = d.products.filter { it.id in ids },
      warehouseEntries = d.warehouseEntries.filter { it.productId in ids },
      sales = d.sales.filter { it.id in saleIds },
      saleItems = items,
      saleReturns = d.saleReturns.filter { it.saleItemId in itemIds },
    )
    return ReportCore.stockCost(ledgerOf(slim), ids)
  }

  /**
   *  ساعتِ همین دستگاه: اختلافِ امروزش با UTC و روزِ کاری از «پایانِ روزِ کاری»
   *  (`ShopDayChoice`، LOC-03؛ پیش‌فرض نیمه‌شب). روزِ هر فاکتور همان تاریخی است که
   *  موقعِ ثبت روی همین دستگاه دیده شد (`todayIso` با همان پایان)؛ فقط تفکیکِ
   *  «ساعت» از آن درمی‌آید (بی ساعت، همه «نامعلوم» می‌شدند).
   */
  fun deviceClock(
    now: Long = nowMs(),
    dayEndHours: Int = ir.vil3ntec.tohid.ShopDayChoice.hours,
  ): ReportClock =
    ReportClock.fixed(offsetMinutes(now), ir.vil3ntec.tohid.core.calendar.ShopDay.dayStartMinutes(dayEndHours))

  /** همین لحظه (میلی‌ثانیهٔ UTC) — برای X ِ شیفتِ باز در «پایانِ روز» */
  fun nowMs(): Long = System.currentTimeMillis()

  /** اختلافِ این دستگاه با UTC در همان لحظه (دقیقه) — همان عددِ [deviceClock] */
  fun offsetMinutes(now: Long = nowMs()): Int = java.util.TimeZone.getDefault().getOffset(now) / 60_000
}
