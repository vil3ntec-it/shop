package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.i18n.StrGoods
import ir.vil3ntec.tohid.core.i18n.StrPurchasePages
import ir.vil3ntec.tohid.core.money.Currency
import ir.vil3ntec.tohid.core.money.Money
import ir.vil3ntec.tohid.core.money.Qty
import ir.vil3ntec.tohid.core.stock.StockAnalysis

/**
 *  گزارش‌ها.
 *
 *  همان فرمول‌های نسخهٔ وب، مو به مو. جایی که می‌شد ساده‌ترش نوشت هم عوض
 *  نشده: عددِ سودِ ماه گذشته نباید با آمدنِ این نسخه فرق کند، وگرنه معلوم
 *  نیست کدام‌یک درست بوده.
 */
object ReportEngine {

  data class SalesReport(
    /** تعدادِ فاکتورهای فعال در بازه */
    val count: Int,
    /** جمعِ اقلام، پیش از تخفیف */
    val gross: Double,
    val discount: Double,
    /** مبلغِ نهاییِ فاکتورها */
    val net: Double,
    /** بهای تمام‌شدهٔ کالای فروخته‌شده */
    val cogs: Double,
    val grossProfit: Double,
    val expenses: Double,
    val netProfit: Double,
    /** مبلغِ مرجوعیِ مؤثر در این بازه — فقط برای نمایش */
    val returnAmount: Double,
    /** PAY-09 — جمعِ ردیف‌های «گردکردنِ نقدی» (علامت‌دار)؛ `net` = `gross − discount` + همین */
    val rounding: Double = 0.0,
    val collectedTax: Double = 0.0,
    val refundedTax: Double = 0.0,
  )

  /**
   * سودِ یک بازه.
   *
   * هر مرجوعی در بازهٔ تاریخِ **خودش** اثر می‌کند: مبلغی که پس داده شد منهای
   * بهای کالایی که به انبار برگشت. `cogs` کلِ مقدارِ فروخته‌شده است.
   *
   * پیش‌تر `cogs` مقدارِ مرجوعی را از بازهٔ فروش کم می‌کرد؛ کالایی که ماهِ
   * بعد کامل برمی‌گشت، در ماهِ فروش به‌اندازهٔ کلِ مبلغ سود نشان می‌داد و
   * جمعِ ماه‌ها با «همه» یکی درنمی‌آمد. فروشِ لغوشده کلاً بیرون است و
   * مرجوعی‌اش شمرده نمی‌شود.
   */
  fun sales(d: ShopData, from: String, to: String): SalesReport {
    //  جدولِ فروش یک بار ساخته و بارها خوانده می‌شود؛ شرحش سرِ `SalesIndex`.
    //  پیش از این، این تابع برای هر فاکتور کلِ اقلامِ فروش را می‌گشت.
    val index = ShopStore.salesIndex(d)

    val active = d.sales.filter { it.date in from..to && it.status != "cancelled" }

    val gross = active.sumOf { it.total }
    val discount = active.sumOf { it.discount }
    val tax = active.sumOf { SaleTaxWiring.collected(it) }
    val net = active.sumOf { SaleTaxWiring.revenue(it) }
    val refundTax = SaleTaxWiring.refunds(d)
    var refunded = 0L

    var cogs = 0.0
    active.forEach { sale ->
      index.itemsBySale[sale.id]?.forEach { item ->
        cogs += item.quantity * item.purchasePrice
      }
    }

    var returnAmount = 0.0
    var returnProfitImpact = 0.0
    d.saleReturns.filter { it.date in from..to }.forEach { r ->
      val sale = index.saleById[r.saleId]
      if (sale != null && sale.status == "cancelled") return@forEach
      val part = refundTax[r.id] ?: 0L
      refunded += part
      val reversal = if (part == 0L) r.amount else PayFlow.major(PayFlow.minor(r.amount) - part)
      returnAmount += reversal
      val item = index.itemById[r.saleItemId]
      val cost = if (item != null) item.purchasePrice * r.quantity else 0.0
      returnProfitImpact += reversal - cost
    }

    val grossProfit = net - cogs - returnProfitImpact
    val expenses = d.expenses.filter { it.date in from..to }.sumOf { it.amount }

    return SalesReport(
      count = active.size,
      gross = gross,
      discount = discount,
      net = net,
      cogs = cogs,
      grossProfit = grossProfit,
      collectedTax = PayFlow.major(tax), refundedTax = PayFlow.major(refunded),
      expenses = expenses,
      netProfit = grossProfit - expenses,
      returnAmount = returnAmount,
      rounding = active.sumOf { it.roundingMinor ?: 0L } / 100.0,
    )
  }

  /* ----------------------------- خرید ----------------------------- */

  data class PurchaseReport(
    val count: Int,
    val total: Double,
    val paid: Double,
    val debt: Double,
    /** نامِ تأمین‌کننده ⇒ جمعِ خرید در بازه، بیشترین اول */
    val bySupplier: List<Pair<String, Double>>,
    val rows: List<Purchase>,
    /**
     *  PUR-11: خریدهای ارزیِ بازه به تفکیکِ ارز (کد ⇒ جمع به واحدِ کوچکِ همان ارز؛ عددهای بالا معادلِ افغانی‌اند) و جمعِ اختلافِ
     *  نرخِ پرداخت‌های بازه به پول (مثبت = زیان). دکانِ فقط‌افغانی ⇒ خالی و ۰.
     */
    val byCurrency: List<Pair<String, Long>> = emptyList(),
    val fxDiff: Long = 0,
  )

  /** خریدهای یک بازه — جمع، پرداخت‌شده، بدهیِ به‌جامانده و سهمِ هر تأمین‌کننده */
  fun purchases(d: ShopData, from: String, to: String): PurchaseReport {
    val rows = d.purchases.filter { it.date in from..to }.sortedByDescending { it.date }
    val names = d.suppliers.associate { it.id to it.name }
    val bySupplier = rows.groupBy { names[it.supplierId] ?: StrPurchasePages.noSupplier }
      .mapValues { (_, list) -> list.sumOf { it.totalAmount } }
      .toList().sortedByDescending { it.second }
    return PurchaseReport(
      count = rows.size,
      total = rows.sumOf { it.totalAmount },
      paid = rows.sumOf { it.paidAmount },
      debt = rows.sumOf { it.debt },
      bySupplier = bySupplier,
      rows = rows,
      byCurrency = rows.mapNotNull { p -> SupplierFx.cur(p.currency)?.let { it to (p.fxTotalMinor ?: 0L) } }
        .groupBy({ it.first }, { it.second }).map { (c, l) -> c to l.sum() }.sortedBy { it.first },
      fxDiff = SupplierFx.diff(d, from, to),
    )
  }

  /* ---------------------------- محصولات ---------------------------- */

  data class ProductStat(val product: Product, val quantity: Double, val profit: Double)

  /**
   * فروش و سودِ یک کالا، از آغاز تا حالا.
   *
   * سود از قیمتِ ثبت‌شده روی هر قلمِ فروش حساب می‌شود، نه از قیمتِ امروزِ
   * کالا — وگرنه با هر تغییرِ قیمت، سودِ گذشته هم عوض می‌شد.
   */
  fun productStat(d: ShopData, productId: String): Pair<Double, Double> {
    val sold = ShopStore.salesIndex(d).product(productId)
    return sold.quantity to sold.profit
  }

  /**
   *  آمارِ همهٔ کالاها.
   *
   *  پیش از این برای هر کالا کلِ اقلامِ فروش پیمایش می‌شد و برای هر قلم
   *  هم کلِ فاکتورها — ضربِ سه فهرست. حالا جدول یک بار ساخته می‌شود و
   *  هر کالا یک خواندن است.
   */
  fun productStats(d: ShopData): List<ProductStat> {
    val index = ShopStore.salesIndex(d)
    return d.products.map { p ->
      val sold = index.product(p.id)
      ProductStat(p, sold.quantity, sold.profit)
    }
  }

  data class ProductsReport(
    val low: List<Product>,
    val out: List<Product>,
    /** ۳-۱۶ (۲): به بهای میانگینِ موزونِ D-23 ([stockValue])، فقط موجودیِ مثبت، بی کیت */
    val inventoryValue: Double,
    val topSelling: List<ProductStat>,
    val slowest: List<ProductStat>,
    val mostProfitable: List<ProductStat>,
    val leastProfitable: List<ProductStat>,
    /** ۳-۱۶ (۲): کالایی بی بهای بازپخش‌شده به «قیمتِ خرید» ِ کارت شمرده شد ⇒ «تقریبی» */
    val inventoryApprox: Boolean = false,
    /** ۳-۱۶ (۲): کالاهای با موجودیِ منفی — در ارزش نیستند */
    val inventoryNegative: Int = 0,
    /** ۳-۱۶ (۲): کیت‌ها — موجودیِ خودشان را ندارند، اجزایشان شمرده شد */
    val inventoryKits: Int = 0,
  )

  fun products(d: ShopData): ProductsReport {
    val stats = productStats(d)
    val stock = ShopStore.index(d)
    val value = stockValue(d)
    return ProductsReport(
      low = d.products.filter { stock.status(it) == "low" },
      out = d.products.filter { stock.status(it) == "out" },
      // ۳-۱۶ (۲): ارزشِ موجودی به بهای میانگینِ موزون (D-23) — همان «ارزش موجودی» ِ گزارشِ تازه؛ نه قیمتِ فروش
      inventoryValue = value.valuation.costMinor / 100.0,
      inventoryApprox = value.approximate,
      inventoryNegative = value.valuation.negative.size,
      inventoryKits = value.kits,
      topSelling = stats.sortedByDescending { it.quantity }.take(5),
      // «کم‌فروش‌ها» فقط بین آن‌هایی که اصلاً فروش داشته‌اند معنی دارد
      slowest = stats.filter { it.quantity > 0 }.sortedBy { it.quantity }.take(5),
      mostProfitable = stats.sortedByDescending { it.profit }.take(5),
      leastProfitable = stats.sortedBy { it.profit }.take(5),
    )
  }

  /* ----------------------- ارزشِ موجودی (۳-۱۶ پرسشِ ۲، D-23) ----------------------- */

  /** ارزشِ موجودی به بهای میانگینِ موزون: جمع‌ها، «تقریبی» و شمارِ کیت‌ها */
  data class StockValue(val valuation: StockAnalysis.Valuation, val approximate: Boolean, val kits: Int)

  @Volatile private var lastValue: Pair<ShopData, StockValue>? = null

  /**
   *  ۳-۱۶ ِ صاحب‌کار (پرسشِ ۲ الف): «ارزشِ موجودی (به بهای خرید)» ِ گزارش‌ها و مرکزِ مدیریت = همان «ارزش موجودی» ِ
   *  گزارشِ تازه — دوقلوی `fromLedger` ِ `license/stock-value-core.js` روی همان بازپخشِ میانگینِ موزون
   *  (`ReportBridge.stockCostOf` = `report-core.stockCost`):
   *   • مقدار و ارزشِ هر کالا از دفترِ میانگینِ موزون (ارزش = جمعِ دفتر، نه مقدار × بهای گردشدهٔ واحد)؛
   *   • بهای بازپخش‌نشده (نامعلوم یا صفر) ⇒ `purchasePrice` ِ کالا و «تقریبی»؛
   *   • کیت موجودیِ خودش را ندارد (اجزایش شمرده می‌شوند) ⇒ بیرون، فقط شمرده ([StockValue.kits])؛ کالای غیرفعالِ بی موجودی
   *     و کالای پاک‌شده نه؛ موجودیِ منفی در جمع نیست (`valuation.negative`).
   *  هم‌ارزیِ عدد با هم‌زادِ JS: `StockValueBridgeTest` (همان دفترِ `server/test/stock-value-core.test.js`). فقط خواندن؛ آخرین
   *  نتیجه برای همان دفتر (همانیِ شیء) دوباره حساب نمی‌شود.
   */
  fun stockValue(d: ShopData): StockValue {
    lastValue?.let { (k, v) -> if (k === d) return v }
    val by = ReportBridge.stockCostOf(d).rows.associateBy { it.productId }
    val seen = HashSet<String>()
    val kitIds = HashSet<String>()
    val lines = ArrayList<StockAnalysis.ValueLine>()
    var approx = false
    for (p in d.products) {
      val id = p.id
      if (id.isEmpty() || id in seen) continue
      if (!p.kit.isNullOrEmpty()) { kitIds += id; continue }
      val r = by[id] ?: continue
      if (!p.active && r.qtyMilli <= 0) continue
      seen += id
      val replayed = r.unitCostMinor != null && r.unitCostMinor > 0
      val unit = if (replayed) r.unitCostMinor!! else minorOf(p.purchasePrice)
      if (r.qtyMilli > 0 && (r.approximate || !replayed)) approx = true
      lines += StockAnalysis.ValueLine(id, r.qtyMilli, unit, minorOf(p.salePrice), if (replayed && r.qtyMilli > 0) r.valueMinor else null)
    }
    val out = StockValue(StockAnalysis.valuation(lines), approx, kitIds.size)
    lastValue = d to out
    return out
  }

  /* ----------------------- تحلیلِ موجودی (INV-15، INV-16) ----------------------- */

  /** یک کالا در تحلیل: موجودیِ امروز، فروشِ خالصِ بازه (افغانی) و ردهٔ ABC */
  data class InsightRow(
    val product: Product,
    val onHand: Double,
    val sales: Double,
    val abc: StockAnalysis.Abc,
    val shareBp: Long,
    val cumulativeBp: Long,
  )

  data class StockInsight(
    val from: String,
    val to: String,
    /** ارزش به بها و به قیمتِ فروش، و سودِ بالقوه — بها همان قیمتِ خریدِ ثبت‌شدهٔ کالا */
    val valuation: StockAnalysis.Valuation,
    val abc: StockAnalysis.AbcResult,
    /** همان ترتیبِ ABC: پرفروش اول */
    val rows: List<InsightRow>,
  ) {
    fun names(ids: List<String>): List<String> {
      val by = rows.associate { it.product.id to it.product.name }
      return ids.map { by[it] ?: it }
    }
  }

  /**
   *  ارزشِ موجودی و سودِ بالقوه (INV-16) و تحلیلِ ABC بر پایهٔ فروشِ خالصِ `from..to` (INV-15).
   *  حساب در `core` (`StockAnalysis`، commonMain) است؛ این‌جا فقط دفتر به ورودیِ آن تبدیل می‌شود.
   *
   *  - فروشِ خالصِ هر کالا = Σ (مقدار − برگشتی) × قیمتِ واحدِ قلم، فاکتورِ لغوشده بیرون — همان
   *    پایهٔ «پرفروش‌ترین» در `salesIndex`، ولی فقط در بازه. تخفیفِ کلِ فاکتور پخش نمی‌شود (برای
   *    رتبه‌بندی بس است و عددِ فروشِ گزارشِ فروش را عوض نمی‌کند).
   *  - کالاها: فعال‌ها، و غیرفعالی که در بازه فروش یا امروز موجودی دارد.
   *  - بها: موتورِ تازهٔ موجودی روشن ⇒ بهای میانگینِ موزونِ همان دفتر (D-23 = الف؛ نامعلوم ⇒ `purchasePrice`)؛
   *    خاموش ⇒ `purchasePrice` ِ کالا (همان پایهٔ «ارزش موجودی» ِ امروز)؛ صفحه عدد را «تقریبی» می‌گوید.
   *  - کیت موجودیِ خودش را ندارد (اجزایش شمرده می‌شوند) ⇒ در ارزش نمی‌آید؛ فروشش در ABC می‌ماند.
   *  - فقط خواندن؛ هیچ داده‌ای نوشته نمی‌شود.
   */
  fun stockInsight(d: ShopData, from: String, to: String): StockInsight {
    val stock = ShopStore.index(d)
    val salesById = d.sales.associateBy { it.id }
    val perProduct = HashMap<String, Double>()
    d.saleItems.forEach { item ->
      if (item.productId.isEmpty()) return@forEach
      val sale = salesById[item.saleId] ?: return@forEach
      if (sale.status == "cancelled" || sale.date !in from..to) return@forEach
      val net = item.quantity - item.returnedQty
      perProduct[item.productId] = (perProduct[item.productId] ?: 0.0) + net * item.unitPrice
    }
    val products = d.products.filter { it.active || (perProduct[it.id] ?: 0.0) > 0.0 || stock.stock(it.id) > 0.0 }
    val byId = products.associateBy { it.id }
    val abc = StockAnalysis.abc(products.map { StockAnalysis.AbcInput(it.id, minorOf(perProduct[it.id] ?: 0.0)) })
    val avg = if (StockLedger.isOn(d)) StockLedger.replay(d, products.map { it.id }) else null
    val valuation = StockAnalysis.valuation(
      products.map {
        val pv = avg?.let { v -> StockLedger.productView(v, it.id) }
        val onHand = if (it.kit.isNullOrEmpty()) milliOf(stock.stock(it.id)) else 0L
        //  ارزش = خودِ جمعِ دفترِ میانگینِ موزون (نه مقدار × بهای گردشدهٔ واحد)، وقتی مقدارِ دفتر همان موجودیِ دست است
        val exact = pv?.takeIf { p -> p.unitCostMinor != null && p.qtyMilli == onHand }?.valueMinor
        StockAnalysis.ValueLine(it.id, onHand, pv?.unitCostMinor ?: minorOf(it.purchasePrice), minorOf(it.salePrice), exact)
      },
    )
    val rows = abc.rows.mapNotNull { r ->
      val p = byId[r.id] ?: return@mapNotNull null
      InsightRow(p, stock.stock(p.id), perProduct[p.id] ?: 0.0, r.cls, r.shareBp, r.cumulativeBp)
    }
    return StockInsight(from, to, valuation, abc, rows)
  }

  /** افغانی (Double) ⇒ واحدِ کوچک با همان گردکردنِ `Money.fromLegacy`؛ نامعتبر ⇒ ۰، بیرون از بازه ⇒ سقف */
  private fun minorOf(v: Double): Long =
    if (!v.isFinite()) 0L
    else runCatching { Money.fromLegacy(v, Currency.AFN).minor }
      .getOrDefault(if (v > 0) Long.MAX_VALUE else Long.MIN_VALUE)

  /** مقدار (Double) ⇒ هزارم با همان `Qty.fromLegacy`؛ بیرون از بازه ⇒ سقف (تحلیل «حساب نشد» می‌گوید) */
  private fun milliOf(v: Double): Long =
    if (!v.isFinite()) 0L
    else runCatching { Qty.fromLegacy(v).milli }
      .getOrDefault(if (v > 0) Long.MAX_VALUE else Long.MIN_VALUE)

  /* ---------------------------- قرض‌داران ---------------------------- */

  data class DebtorStat(
    val debtor: Debtor,
    /** جمعِ فروشِ نسیه و قرضِ داده‌شده */
    val given: Double,
    /** جمعِ پولِ گرفته‌شده */
    val received: Double,
    val remaining: Double,
  )

  fun debtors(d: ShopData): List<DebtorStat> {
    //  یک گذر روی تراکنش‌ها، نه یک پیمایشِ کامل به ازای هر قرض‌دار
    val byDebtor = DebtRows.of(d)  // CRM-10: کلیدِ ماندگار
    return d.debtors.map { debtor ->
      //  S89: «داده/گرفته» بی جفتِ «اصل + سندِ معکوس» (همان حذفِ امروز؛ مانده همان جمع)
      val mine = DebtReverse.effective(byDebtor[debtor.id].orEmpty())
      //  `shop.debt_minor` (`DebtMinorFlag`): به پول، مثلِ `DebtBook` — «داده»، «گرفته» و «مانده» هم‌خوان و
      //  ماندهٔ حسابِ تسویه‌شده صفرِ دقیق (نه −9.09e-13 که «۰ ؋ موجودی» می‌شد)
      if (DebtMinorFlag.on) {
        val lb = ir.vil3ntec.tohid.core.money.LedgerBalance
        return@map DebtorStat(
          debtor = debtor,
          given = lb.sum(mine.filter { it.type == "give" }, plus = { true }, amount = { it.amount }),
          received = lb.sum(mine.filter { it.type != "give" }, plus = { true }, amount = { it.amount }),
          remaining = lb.sum(mine, plus = { it.type == "give" }, amount = { it.amount }),
        )
      }
      var given = 0.0
      var received = 0.0
      mine.forEach { if (it.type == "give") given += it.amount else received += it.amount }
      DebtorStat(
        debtor = debtor,
        given = given,
        received = received,
        remaining = given - received,
      )
    }
  }

  /* ------------------------- فروشِ هر کاربر ------------------------- */

  /** [returns] (POS-23) فقط با فروشندهٔ هر ردیف پر می‌شود؛ خاموش ⇒ ۰ و همان سه عددِ پیشین */
  data class SellerStat(val seller: String, val count: Int, val net: Double, val discount: Double, val returns: Double = 0.0)

  /**
   *  فاکتورهای لغونشدهٔ بازه به تفکیکِ فروشنده — بیشترین فروش اول.
   *  [lineSeller] (POS-23، تنظیمِ خاموشِ دکان `LineSellerPref`): هر فاکتور میانِ فروشنده‌های ردیف‌هایش پخش می‌شود
   *  (`core/staff/LineSeller.split`: خالص پس از سهمِ تخفیفِ فاکتور، جمع همیشه همان `finalTotal`)، «تعدادِ فاکتور» یعنی
   *  فاکتورهایی که آن فروشنده در آن ردیفی دارد، و برگشتِ بازه (روزِ خودِ برگشت) از فروشندهٔ **ردیفِ اصل** کم می‌شود
   *  (`returns`)؛ برگشتِ فاکتورِ لغوشده بیرون است. `false` ⇒ بیت‌به‌بیت پیشین.
   */
  fun bySeller(d: ShopData, from: String, to: String, lineSeller: Boolean = false): List<SellerStat> {
    if (lineSeller) return byLineSeller(d, from, to)
    return d.sales.filter { it.status != "cancelled" && it.date >= from && it.date <= to }
      .groupBy { it.seller.trim().ifEmpty { StrGoods.unknownSeller } }
      .map { (who, rows) -> SellerStat(who, rows.size, rows.sumOf { SaleTaxWiring.revenue(it) }, rows.sumOf { it.discount }) }
      .sortedByDescending { it.net }
  }

  private class SellerAcc { val invoices = HashSet<String>(); var net = 0.0; var discount = 0.0; var returns = 0.0 }

  private fun byLineSeller(d: ShopData, from: String, to: String): List<SellerStat> {
    fun minor(v: Double) = Money.fromLegacy(v, Currency.AFN).minor
    fun name(s: String) = s.trim().ifEmpty { StrGoods.unknownSeller }
    val acc = LinkedHashMap<String, SellerAcc>()
    fun of(who: String) = acc.getOrPut(name(who)) { SellerAcc() }
    val sales = d.sales.filter { it.status != "cancelled" && it.date >= from && it.date <= to }
    val ids = sales.mapTo(HashSet()) { it.id }
    val items = d.saleItems.filter { it.saleId in ids }.groupBy { it.saleId }
    for (s in sales) {
      val lines = items[s.id].orEmpty()
      val shares = ir.vil3ntec.tohid.core.staff.LineSeller.split(
        s.seller, minor(SaleTaxWiring.revenue(s)), minor(s.discount), lines.map { ir.vil3ntec.tohid.core.staff.LineSeller.Item(it.seller, minor(it.totalPrice)) },
      )
      if (shares.size == 1) {
        //  یک فروشنده ⇒ همان عددهای خودِ فاکتور، بی گردِ دوباره
        of(shares.single().seller).apply { invoices += s.id; net += SaleTaxWiring.revenue(s); discount += s.discount }
      } else {
        shares.forEach { sh -> of(sh.seller).apply { invoices += s.id; net += sh.net / 100.0; discount += sh.discount / 100.0 } }
      }
    }
    val saleById = d.sales.associateBy { it.id }
    val back = d.saleReturns.filter { it.date >= from && it.date <= to }
    val needed = back.mapTo(HashSet()) { it.saleItemId }
    val itemById = d.saleItems.filter { it.id in needed }.associateBy { it.id }
    val refunds = SaleTaxWiring.refunds(d)
    for (r in back) {
      val origin = saleById[r.saleId]
      if (origin?.status == "cancelled") continue
      of(ir.vil3ntec.tohid.core.staff.LineSeller.of(itemById[r.saleItemId]?.seller, origin?.seller.orEmpty())).returns += r.amount - PayFlow.major(refunds[r.id] ?: 0L)
    }
    return acc.map { (who, a) -> SellerStat(who, a.invoices.size, a.net, a.discount, a.returns) }.sortedByDescending { it.net }
  }

  /* ------------------------- گردشِ موجودی ------------------------- */

  /** حرکاتِ انبار، تازه‌ترین اول. مثل نسخهٔ وب حداکثر ۲۰۰ ردیف. */
  fun stockLedger(d: ShopData, productId: String? = null, limit: Int = 200): List<StockMovement> =
    d.stockMovements
      .filter { productId == null || it.productId == productId }
      .sortedByDescending { it.createdAt }
      .take(limit)

  /* --------------------------- بازه‌های آماده --------------------------- */

  /** `JMONTH`/`JYEAR` — ماه یا سالِ خورشیدیِ انتخاب‌شده (`jy`/`jm`) */
  enum class Range { TODAY, WEEK, MONTH, ALL, JMONTH, JYEAR }

  /** بازهٔ `from..to` برای هر انتخاب — همان بازه‌هایی که نسخهٔ وب داشت */
  fun rangeOf(choice: Range, today: String, jy: Int = 0, jm: Int = 1): Pair<String, String> = when (choice) {
    Range.JMONTH -> jalaliMonth(jy, jm)
    Range.JYEAR -> jalaliMonth(jy, 1).first to jalaliMonth(jy, 12).second
    Range.TODAY -> today to today
    Range.WEEK -> shiftDays(today, -6) to today
    // «این ماه» یعنی از اولِ همان ماهِ میلادیِ فایل، مثل نسخهٔ وب
    Range.MONTH -> today.take(7) + "-01" to today
    Range.ALL -> "0000-01-01" to "9999-12-31"
  }

  /**
   *  یک ماهِ خورشیدی به بازهٔ میلادیِ فایل. اسفند ۲۹ یا ۳۰ روز است —
   *  همان `Jalali.isValid` تصمیم می‌گیرد، نه عددِ ثابت.
   */
  fun jalaliMonth(jy: Int, jm: Int): Pair<String, String> {
    val last = (31 downTo 29).first { ir.vil3ntec.tohid.Jalali.isValid(jy, jm, it) }
    val from = ir.vil3ntec.tohid.Jalali.toIso(jy, jm, 1) ?: "0000-01-01"
    val to = ir.vil3ntec.tohid.Jalali.toIso(jy, jm, last) ?: "9999-12-31"
    return from to to
  }

  private fun shiftDays(iso: String, days: Int): String {
    val parts = iso.split('-').mapNotNull { it.toIntOrNull() }
    if (parts.size != 3) return iso
    val c = java.util.GregorianCalendar(parts[0], parts[1] - 1, parts[2])
    c.add(java.util.Calendar.DAY_OF_MONTH, days)
    val y = c.get(java.util.Calendar.YEAR)
    val m = (c.get(java.util.Calendar.MONTH) + 1).toString().padStart(2, '0')
    val day = c.get(java.util.Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
    return "$y-$m-$day"
  }
}
