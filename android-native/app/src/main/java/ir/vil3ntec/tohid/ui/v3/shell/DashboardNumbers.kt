package ir.vil3ntec.tohid.ui.v3.shell

import ir.vil3ntec.tohid.data.ReportEngine
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.data.WarehouseEngine
import ir.vil3ntec.tohid.isoMillis

/**
 *  عددهای صفحهٔ خانه، یک‌جا و یک‌بار.
 *
 *  بیرونِ `@Composable` نوشته شده تا هم داخلِ `remember` بنشیند و هم
 *  بشود بدونِ گوشی سنجیدش. همهٔ فرمول‌ها همان‌اند که بودند؛ فقط جایشان
 *  عوض شده و از جدول‌های آمادهٔ `ShopStore` استفاده می‌کنند به‌جای
 *  پیمایشِ دوباره.
 */
data class DashboardNumbers(
  val todaySales: List<ir.vil3ntec.tohid.data.Sale>,
  val todayTotal: Double,
  val todayExpense: Double,
  val todayProfit: Double,
  val owing: List<Pair<ir.vil3ntec.tohid.data.Debtor, Double>>,
  val totalDebt: Double,
  val expenseMonth: Double,
  val supplierDebt: Double,
  val lowStock: List<ir.vil3ntec.tohid.data.Product>,
  val outOfStock: List<ir.vil3ntec.tohid.data.Product>,
  /** محموله‌های منقضی و نزدیک به انقضا — شرح سرِ `ExpiryEngine` */
  val expiring: List<ir.vil3ntec.tohid.data.ExpiryEngine.Lot> = emptyList(),
  val warehouse: WarehouseEngine.Summary,
  val monthSalesTotal: Double,
  val bestDay: Double,
  /** فروشِ هفت روزِ گذشته و هفت روزِ پیش از آن — برای جمله‌ی روایتِ داده */
  val weekTotal: Double,
  val prevWeekTotal: Double,
  /** سودِ خالصِ همین ماه */
  val monthNet: Double,
  /** قرض‌هایی که بیش از یک ماه است حرکتی نکرده‌اند */
  val overdue: List<Pair<ir.vil3ntec.tohid.data.Debtor, Double>>,
  val overdueTotal: Double,
  val overdueOldestDays: Long,
) {
  companion object {
    /**
     *  PERF (#1056): عددها فقط تابعِ (همان دفتر، همان روز)‌اند (`nowMs` هم از همان `today`)؛ خانه با هر بار کشیدنِ دوباره
     *  بی تغییرِ دفتر همان نتیجه را می‌گیرد — مثلِ جدول‌های یک‌خانه‌ایِ دیگر (`DebtRows`، `ShopStore.index`).
     */
    private class Snapshot(val data: ShopData, val day: String, val datedStock: Boolean, val result: DashboardNumbers)
    @Volatile private var memo: Snapshot? = null

    fun of(d: ShopData, today: String, datedStock: Boolean = true): DashboardNumbers {
      memo?.let { if (it.data === d && it.day == today && it.datedStock == datedStock) return it.result }
      return compute(d, today, datedStock).also { memo = Snapshot(d, today, datedStock, it) }
    }

    private fun compute(d: ShopData, today: String, datedStock: Boolean): DashboardNumbers {
      val monthPrefix = today.take(7)
      val stock = ShopStore.index(d)

      val todaySales = ArrayList<ir.vil3ntec.tohid.data.Sale>()
      val monthByDay = LinkedHashMap<String, Double>()
      val lowStock = ArrayList<ir.vil3ntec.tohid.data.Product>()
      val outOfStock = ArrayList<ir.vil3ntec.tohid.data.Product>()
      for (product in d.products) {
        when (stock.status(product)) {
          "low" -> lowStock.add(product)
          "out" -> outOfStock.add(product)
        }
      }

      //  یک گذر روی تراکنش‌ها، نه یک پیمایش به ازای هر قرض‌دار
      val byDebtor = ir.vil3ntec.tohid.data.DebtRows.of(d)  // CRM-10: کلیدِ ماندگار
      val owing = d.debtors
        .map { debtor ->
          var amount = 0.0
          byDebtor[debtor.id]?.forEach { amount += if (it.type == "give") it.amount else -it.amount }
          debtor to amount
        }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }

      /*
       *  دو هفته‌ی گذشته، برای جمله‌ای که زیرِ عددِ قهرمان می‌نشیند.
       *
       *  محلی حساب می‌شود و از همان فاکتورهای روی گوشی — نه اینترنت،
       *  نه موتورِ تازه.
       */
      val nowMs = isoMillis(today)
      val dayMs = 24L * 60 * 60 * 1000
      //  PERF-SCREEN: هر رشتهٔ تاریخ یک بار در همین فراخوانی (همان `isoMillis`، همان منطقهٔ زمانی) — دفترِ چندساله
      //  صدها هزار ردیف و فقط چند صد روزِ جدا دارد؛ پیش‌تر برای هر ردیف یک `Calendar` ِ تازه ساخته می‌شد
      val dayMillis = HashMap<String, Long>()
      fun millisOf(iso: String): Long = dayMillis.getOrPut(iso) { isoMillis(iso) }
      var weekTotal = 0.0
      var prevWeekTotal = 0.0
      // Preserve sale order and the daily subtotal order without allocating per-day lists.
      for (sale in d.sales) {
        if (sale.status == "cancelled") continue
        if (sale.date == today) todaySales.add(sale)
        if (sale.date.startsWith(monthPrefix)) {
          monthByDay[sale.date] = (monthByDay[sale.date] ?: 0.0) + sale.finalTotal
        }
        val age = (nowMs - millisOf(sale.date)) / dayMs
        when {
          age in 0..6 -> weekTotal += sale.finalTotal
          age in 7..13 -> prevWeekTotal += sale.finalTotal
        }
      }

      /*
       *  «عقب‌افتاده» یعنی چه، وقتی وعده‌ای ثبت نمی‌شود؟
       *
       *  دفترِ قرض تاریخِ وعده ندارد. پس ملاک، سکوت است: قرضی که هنوز
       *  باز است و بیش از سی روز هیچ حرکتی — نه قرضِ تازه، نه پرداخت —
       *  روی آن نبوده. همان چیزی که دکاندار هم با آن حساب می‌کند.
       */
      val lastMove = byDebtor
        .mapValues { (_, list) -> list.maxOf { millisOf(it.date) } }
      val overdue = owing.filter { (debtor, _) ->
        val seen = lastMove[debtor.id] ?: 0L
        seen > 0L && (nowMs - seen) / dayMs > 30
      }
      val overdueOldest = overdue.maxOfOrNull { (debtor, _) ->
        ((nowMs - (lastMove[debtor.id] ?: nowMs)) / dayMs).coerceAtLeast(0)
      } ?: 0L

      return DashboardNumbers(
        todaySales = todaySales,
        todayTotal = todaySales.sumOf { it.finalTotal },
        todayExpense = d.expenses.filter { it.date == today }.sumOf { it.amount },
        todayProfit = ReportEngine.sales(d, today, today).netProfit,
        owing = owing,
        totalDebt = owing.sumOf { it.second },
        expenseMonth = d.expenses.filter { it.date.startsWith(monthPrefix) }.sumOf { it.amount },
        supplierDebt = d.suppliers.sumOf { ShopStore.supplierDebt(d, it.id) }.coerceAtLeast(0.0),
        lowStock = lowStock,
        outOfStock = outOfStock,
        expiring = if (datedStock) ir.vil3ntec.tohid.data.ExpiryEngine.alerts(d, today) else emptyList(),
        warehouse = WarehouseEngine.summary(d),
        monthSalesTotal = monthByDay.values.sum(),
        bestDay = monthByDay.values.maxOrNull() ?: 0.0,
        weekTotal = weekTotal,
        prevWeekTotal = prevWeekTotal,
        monthNet = ReportEngine.sales(d, monthPrefix + "-01", today).netProfit,
        overdue = overdue,
        overdueTotal = overdue.sumOf { it.second },
        overdueOldestDays = overdueOldest,
      )
    }
  }
}
