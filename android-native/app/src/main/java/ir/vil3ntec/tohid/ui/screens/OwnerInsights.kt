package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.core.report.SimpleAsk
import ir.vil3ntec.tohid.core.i18n.StrSimpleAsk
import ir.vil3ntec.tohid.core.purchase.InvoiceOcr
import ir.vil3ntec.tohid.core.report.ReportDates
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.ui.v3.analytics.stockDecisions
import ir.vil3ntec.tohid.ui.v3.analytics.stockGroups
import ir.vil3ntec.tohid.ui.v3.analytics.StockGroup
import ir.vil3ntec.tohid.unitMoney

/** Explicit read-only owner tools. No SQL, external prompt, global ledger or mutation API. */
internal object OwnerInsights {
  private fun afn(m: Long?) = m?.let { unitMoney(PayFlow.major(it)) + " ؋" } ?: "—"
  private fun amount(x: Double) = afn(PayFlow.minor(x))
  private val dates = Regex("""\b\d{4}-\d{2}-\d{2}\b""")
  private val amountToken = Regex("""(?:\d{1,3}(?:[,٬]\d{3})+|\d+)(?:[.٫]\d{1,2})?""") // داده: واژگان تشخیص پرسش یا فرمان کاربر
  private val none get() = StrSimpleAsk.noEvidence
  private val checkAmount get() = StrSimpleAsk.enterPurchase
  val shortcuts get() = listOf(
    StrSimpleAsk.weekCash,
    StrSimpleAsk.monthCash,
    StrSimpleAsk.overdueQuery,
    StrSimpleAsk.idleQuery,
    StrSimpleAsk.reorderQuery,
    StrSimpleAsk.expiryQuery,
  )

  fun answer(d: ShopData, raw: String, today: String, now: Long, owner: Boolean): String? {
    if (!owner) return null
    val q = InvoiceOcr.latinDigits(raw.trim()).lowercase().replace('ي','ی').replace('ك','ک').replace('‌',' ')
    val words = SimpleAsk.tokens(q)
    fun has(vararg terms: String) = terms.any {
      it.replace('ي','ی').replace('ك','ک') in q || SimpleAsk.mentions(words, it)
    } // داده: یکسان‌سازی حرف‌های عربی و فارسی
    val month = today.take(7) + "-01"
    val result = when {
      has("نقدینگی","cash flow","نغدي بهیر","پول کافی","کافی دارم","can i afford","پیسې لرم") -> // داده: واژگان تشخیص پرسش یا فرمان کاربر
        return forecast(d, q, today, now)
      has("سررسید","موعد","overdue","ځنډېدلي") && !has("تأمین","تامین","supplier") -> { // داده: واژگان تشخیص پرسش یا فرمان کاربر
        val rows = DebtBook.aging(d,today).values.filter { it.overdue > 0 }.sortedByDescending { it.overdue }
        StrSimpleAsk.openLate +
          " · " + rows.size + " · " + afn(rows.sumOf { PayFlow.minor(it.overdue) }) +
          rows.take(10).joinToString("") { "\n${it.debtor.name} · ${it.oldest} · ${amount(it.overdue)}" }
      }
      has("نزد مشتری","customers owe","د پېرودونکو پور") -> { // داده: واژگان تشخیص پرسش یا فرمان کاربر
        val rows = DebtBook.aging(d,today).values
        StrSimpleAsk.customerBalance + " · " + afn(rows.sumOf { PayFlow.minor(it.balance) })
      }
      has("بیشترین فروش","best selling","ډېر پلور") -> { // داده: واژگان تشخیص پرسش یا فرمان کاربر
        StrSimpleAsk.netUnits + "\n" +
          (stockGroups(stockDecisions(d,today,false)).getValue(StockGroup.SOLD).firstOrNull()?.let { "${it.product.name} · ${it.sold} ${it.product.unit}" } ?: none)
      }
      has("سرمایه","راکد","idle stock","ولاړه پانګه","انقضا","expiry","ختمېدو") -> { // داده: واژگان تشخیص پرسش یا فرمان کاربر
        val exp = has("انقضا","expiry","ختمېدو") // داده: واژگان تشخیص پرسش یا فرمان کاربر
        val rows = stockGroups(stockDecisions(d,today,exp)).getValue(if (exp) StockGroup.EXPIRY else StockGroup.UNSOLD)
        val valuation = ReportEngine.stockValue(d).valuation
        val costs = valuation.lines.associateBy { it.id }
        val values = rows.map { r ->
          val cost = costs[r.product.id]?.costMinor?.takeIf { it > 0 && r.stock > 0 }
          val risk = if (exp) (r.lots.sumOf { it.remaining } / r.stock).coerceIn(0.0, 1.0) else 1.0
          r.product.name to cost?.let { Math.round(it * risk) }
        }.sortedByDescending { it.second }
        (if (exp) StrSimpleAsk.expiryEstimate
        else StrSimpleAsk.unsoldValue) +
          " · " + afn(values.mapNotNull { it.second }.takeIf { it.isNotEmpty() }?.sum()) +
          values.take(8).joinToString("") { "\n${it.first} · ${afn(it.second)}" } +
          if (values.any { it.second == null }) "\n" + StrSimpleAsk.excludedCosts else ""
      }
      has("پیشنهاد خرید","چه کالاهایی بخرم","چی بخرم","reorder","د پېر وړاندیز") -> { // داده: واژگان تشخیص پرسش یا فرمان کاربر
        val rows = PurchaseSuggest.rows(d, emptyList(), today, smart = true).filter { it.due }
        StrSimpleAsk.localForecast +
          if (rows.isEmpty()) "\n$none" else rows.take(8).joinToString("") {
            val f = it.forecast
            val days = f.daysLeft?.takeUnless { f.daysLeftBeyond }
            val conf = when (f.confidence.name) {
              "HIGH" -> StrSimpleAsk.highConfidence
              "MEDIUM" -> StrSimpleAsk.mediumConfidence
              else -> StrSimpleAsk.lowConfidence
            }
            val finish = days?.let { n -> ReportDates.addDays(today,n) } ?: "—"
            val order = days?.let { n -> ReportDates.addDays(today,(n-f.leadDaysUsed).coerceAtLeast(0)) } ?: "—"
            "\n${it.product.name} · ${f.qtyMilli / 1000.0} ${it.product.unit} · $finish / $order · $conf"
          }
      }
      has("تخفیف","discount","تخفیفونه") && has("کارمند","فروشنده","employee","seller","کارکوون") -> { // داده: واژگان تشخیص پرسش یا فرمان کاربر
        val high = ReportEngine.bySeller(d,month,today).maxByOrNull { it.discount }?.takeIf { it.discount > 0 }
        "$month — $today\n" + StrSimpleAsk.discountBySeller +
          "\n" + (high?.let { "${it.seller} · ${amount(it.discount)}" } ?: none)
      }
      has("چرا","why","ولې") && has("مفاد","سود","profit","ګټه") -> { // داده: واژگان تشخیص پرسش یا فرمان کاربر
        val priorEnd = ReportDates.addDays(month,-1)
        val priorStart = priorEnd.take(7) + "-01"
        val through = minOf(priorEnd,priorStart.take(8) + today.takeLast(2))
        val a = ReportEngine.sales(d,month,today)
        val b = ReportEngine.sales(d,priorStart,through)
        "$month — $today / $priorStart — $through\n" +
          StrSimpleAsk.profitChange +
          "\n${amount(a.netProfit-b.netProfit)} = ${amount(a.grossProfit-b.grossProfit)} − ${amount(a.expenses-b.expenses)}"
      }
      has("تأمین کننده","تامین کننده","supplier","برابروونک","حاشیه سود","margin","د ګټې کچه") -> return compare(d,q,today) // داده: واژگان تشخیص پرسش یا فرمان کاربر
      else -> return null
    }
    return "$today\n$result"
  }

  private fun forecast(d: ShopData, q: String, today: String, now: Long): String {
    val bounds = dates.findAll(q).map { it.value }.toList()
    val custom = bounds.size == 2
    val from = bounds.firstOrNull() ?: today
    val duration = Regex("""(?<![0-9])([0-9]+)\s*(?:روز|days?\b|ورځ)""").findAll(q).toList() // داده: واژگان بازهٔ زمانی
    if (duration.size > 1 || (custom && duration.isNotEmpty())) return StrSimpleAsk.dateFormat
    val days = duration.firstOrNull()?.groupValues?.get(1) ?: "7"
    if (days !in setOf("7","30")) return StrSimpleAsk.dateFormat
    val last = if (custom) bounds.last() else ReportDates.addDays(today, days.toInt()) // داده: واژگان تشخیص پرسش یا فرمان کاربر
    val horizon = (ReportDates.epochDay(last) ?: -1L) - (ReportDates.epochDay(today) ?: 0L)
    if ((bounds.isNotEmpty() && !custom) || ReportDates.epochDay(from) == null || from < today || last < from || horizon !in 0L..365L)
      return StrSimpleAsk.dateFormat
    val buying = listOf("خرید","afford","پېر","پول کافی","پیسې لرم").any { it in q } // داده: واژگان تشخیص پرسش یا فرمان کاربر
    val purchase = if (!buying) 0L else {
      val body = dates.replace(duration.firstOrNull()?.let { q.removeRange(it.range) } ?: q,"").replace("پنجاه هزار","50000") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      if (listOf("-", "−", "دالر","دلار","usd","pkr","هزار","میلیون").any { it in body }) return checkAmount // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val value = amountToken.findAll(body).singleOrNull()?.value?.replace(",","")?.replace("٬","")?.replace('٫','.')?.toDoubleOrNull() // داده: واژگان تشخیص پرسش یا فرمان کاربر
      if (value == null || value <= 0 || value > 1e12) return checkAmount
      PayFlow.minor(value)
    }
    val cash = CashShift.current(d)?.let { PayFlow.minor(CashShift.totalsOf(d,it,now).expected) }
    val w = CashProjection.project(d,today,from,last,cash,purchase)
    return buildString {
      appendLine("$from — $last")
      appendLine(StrSimpleAsk.drawerCash + " · " + afn(w.cash))
      if (cash == null) appendLine(StrSimpleAsk.unknownDrawer)
      if (purchase > 0) appendLine(StrSimpleAsk.plannedPurchase + " · " + afn(purchase))
      appendLine(StrSimpleAsk.promised + " · " + afn(w.customer))
      appendLine(StrSimpleAsk.supplierTiming +
        " · ${afn(w.supplier)} / ${afn(w.lateSupplier)} / ${afn(w.undatedSupplier)}")
      appendLine(StrSimpleAsk.scheduledCosts +
        " · ${afn(w.scheduled)} / ${afn(w.estimate)}")
      appendLine(StrSimpleAsk.expenseBasis)
      if (w.historicalDays == 0) appendLine(none)
      if (w.missingFx) appendLine(ir.vil3ntec.tohid.core.i18n.StrLedger.missingSupplierRate)
      appendLine(StrSimpleAsk.scenarios)
      w.scenarios.forEachIndexed { i, scenario ->
        appendLine("${50*i}% · ${afn(scenario.ending)} / ${afn(scenario.reserve)} / ${afn(scenario.shortage)}")
      }
    }.trim()
  }

  private fun compare(d: ShopData, q: String, today: String): String {
    val p = d.products.singleOrNull { it.active && it.name.isNotBlank() && it.name.lowercase() in q }
      ?: return StrSimpleAsk.exactName
    val suppliers = d.suppliers.associateBy { it.id }
    val history = d.purchases.filter { it.productId == p.id && it.supplierId in suppliers &&
      it.date <= today && (it.unit.isBlank() || it.unit == p.unit) }
    val valid = history.filter { SupplierFx.cur(it.currency) == null || SupplierFx.rateOf(it) != null }
    val buys = valid.filter { it.quantity > 0 && it.totalAmount > 0 }.map {
      val total = PayFlow.minor(it.totalAmount) + (it.landedCostMinor ?: PayFlow.minor(it.landedCost ?: 0.0))
      ir.vil3ntec.tohid.core.purchase.SupplierPricing.Buy(it.supplierId, p.id, it.date, it.createdAt,
        PurchaseOrderBook.milli(it.quantity), Math.round(total / it.quantity))
    }
    val prices = ir.vil3ntec.tohid.core.purchase.SupplierPricing.bySupplier(buys, p.id).sortedBy { it.priceMinor }
    if (prices.isEmpty()) return none
    val groups = valid.groupBy { it.supplierId }
    val margin = Regex("""(?:^|\s)([0-9]{1,2})\s*[%٪]""").findAll(q).singleOrNull()
      ?.takeIf { q.count { ch -> ch == '%' || ch == '٪' } == 1 }?.groupValues?.get(1)?.toIntOrNull() // داده: واژگان تشخیص پرسش یا فرمان کاربر
    val latest = buys.maxWithOrNull(compareBy({ it.date }, { it.at }))!!.priceMinor
    return buildString {
      appendLine("${p.name} · ${p.unit} · $today")
      appendLine(StrSimpleAsk.landedHistory)
      prices.take(8).forEach { item ->
        val rows = groups.getValue(item.supplierId)
        val qty = rows.filter { it.quantity > 0 }.sumOf { PurchaseOrderBook.milli(it.quantity) }
        val returned = rows.filter { it.quantity < 0 }.sumOf { -PurchaseOrderBook.milli(it.quantity) }
        appendLine("${suppliers[item.supplierId]?.name} · ${item.date} · ${afn(item.priceMinor)} / ${afn(item.changeMinor)} / ${qty/1000.0} · ${returned/1000.0}")
      }
      if (valid.size != history.size) appendLine(ir.vil3ntec.tohid.core.i18n.StrLedger.missingSupplierRate)
      appendLine(StrSimpleAsk.prices +
        " · ${afn(latest)} / ${amount(p.salePrice)} · " + if (p.wholesalePrice > 0) amount(p.wholesalePrice) else "—")
      if (PayFlow.minor(p.salePrice) < latest || (p.wholesalePrice > 0 && PayFlow.minor(p.wholesalePrice) < latest))
        appendLine(StrSimpleAsk.belowCost)
      if (margin != null && latest in 1..(Long.MAX_VALUE - 99) / 100) {
        val target = (100 * latest + 99 - margin) / (100 - margin)
        append(StrSimpleAsk.suggested + " · $margin% · ${afn(target)}")
      } else append(StrSimpleAsk.requestMargin)
    }
  }
}
