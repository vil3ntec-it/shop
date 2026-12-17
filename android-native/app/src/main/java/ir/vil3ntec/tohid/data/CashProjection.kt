package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.report.ReportDates

/** AFN minor units. Forecast scenarios are assumptions, never posted to the store. */
internal object CashProjection {
  data class Case(val ending: Long?, val reserve: Long, val shortage: Long?)
  data class Window(
    val from: String, val to: String, val cash: Long?, val purchase: Long, val customer: Long,
    val supplier: Long, val lateSupplier: Long, val undatedSupplier: Long, val scheduled: Long,
    val estimate: Long, val historicalDays: Int, val missingFx: Boolean, val scenarios: List<Case>,
  )
  fun project(d: ShopData, today: String, from: String, to: String, cash: Long?, purchase: Long = 0L): Window {
    val day = requireNotNull(ReportDates.epochDay(today))
    val end = requireNotNull(ReportDates.epochDay(to))
    require(from >= today && from <= to && ReportDates.epochDay(from) != null && end - day in 0L..365L && purchase >= 0)
    val n = (end - day).toInt() + 1
    val start = (ReportDates.epochDay(from)!! - day).toInt()
    val incoming = LongArray(n)
    val outgoing = LongArray(n)
    val expenses = LongArray(n)
    fun index(date: String?) = date?.let { ReportDates.epochDay(it) }?.minus(day)
    for (row in DebtBook.aging(d, today).values) for ((date, amount) in row.due) {
      val i = index(date) ?: continue
      if (i in 0L until n.toLong()) incoming[i.toInt()] += PayFlow.minor(amount)
    }
    var overdue = 0L
    var undated = 0L
    for (inv in PurchaseBook.open(d)) {
      val i = index(inv.dueDate)
      val value = PayFlow.minor(inv.remaining)
      when {
        i == null -> undated += value
        i < 0 -> overdue += value
        i < n -> outgoing[i.toInt()] += value
      }
    }
    val days = hashSetOf<Long>()
    var historical = 0L
    for (e in d.expenses) {
      val i = index(e.date) ?: continue
      if (i in -30L..-1L) { historical += PayFlow.minor(e.amount); days += i }
      // Today's posted expenses are already included in the open drawer.
      if (i > 0 && i < n) expenses[i.toInt()] += PayFlow.minor(e.amount)
    }
    val daily = (historical.coerceAtLeast(0L) + 15L) / 30L
    val extra = LongArray(n) { if (it == 0) 0L else (daily - expenses[it]).coerceAtLeast(0L) }
    val missing = SupplierDebts.summary(d).missingRates.isNotEmpty()
    val cases = (0..2).map { half ->
      var change = -purchase - overdue
      var worst = minOf(0L, change)
      var promised = 0L
      for (i in incoming.indices) {
        // Pay obligations before assuming collection at the end of the same day.
        change -= outgoing[i] + expenses[i] + extra[i]
        worst = minOf(worst, change)
        val previous = promised
        promised += incoming[i]
        change += when (half) { 0 -> 0L; 1 -> promised / 2 - previous / 2; else -> incoming[i] }
      }
      Case(cash?.plus(change), -worst, cash?.let { (-worst - it).coerceAtLeast(0L) })
    }
    fun LongArray.windowSum() = (start until n).sumOf { this[it] }
    return Window(from, to, cash, purchase, incoming.windowSum(), outgoing.windowSum(), overdue,
      undated, expenses.windowSum(), extra.windowSum(), days.size, missing, cases)
  }
}
