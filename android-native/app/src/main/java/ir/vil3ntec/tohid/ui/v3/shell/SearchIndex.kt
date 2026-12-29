package ir.vil3ntec.tohid.ui.v3.shell

import ir.vil3ntec.tohid.LocaleText
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrHome
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrSearch
import ir.vil3ntec.tohid.data.Sale
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.data.invoiceLabel
import ir.vil3ntec.tohid.displayDate
import ir.vil3ntec.tohid.latinDigits
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.ui.v3.account.AccountPaths
import ir.vil3ntec.tohid.ui.v3.analytics.AnalyticsPaths
import ir.vil3ntec.tohid.ui.v3.money.MoneyPaths
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths
import ir.vil3ntec.tohid.ui.v3.sales.SalesPaths
import ir.vil3ntec.tohid.ui.v3.settings.SettingsPaths
import ir.vil3ntec.tohid.ui.v3.stock.StockPaths

/**
 *  جست‌وجوی برنامه — **یک** پیاده‌سازی برای جست‌وجوی گوشی (`search`) و فهرستِ فرمانِ
 *  کامپیوتر (`palette`). روی دادهٔ همین دستگاه، بی اینترنت هم. قاعده‌های تطبیق همان‌اند که
 *  بودند (`paletteSearch` و `invoiceSearch` ِ پیشین): کالا با نام یا بارکد، قرض‌دار با نام یا
 *  تلفن، فاکتور با شماره، نامِ مشتری یا مبلغِ نهایی؛ نوعِ نتیجهٔ تازه‌ای نیست.
 *
 *  هر نتیجه مسیرِ **همان سند** را دارد: کالا ⇐ `products/{id}`، قرض‌دار ⇐ `debtors/{id}`،
 *  فاکتور ⇐ `sales/{saleId}` (پیش‌تر فهرست‌ها). `match` بازهٔ متنِ پیداشده در عنوان است تا
 *  صفحه همان را برندرنگ کند. آزمون: `SearchIndexTest`.
 */
object SearchIndex {
  enum class Kind { PRODUCT, DEBTOR, INVOICE, SECTION }

  data class Hit(
    val kind: Kind,
    val id: String,
    val title: String,
    val hint: String?,
    val route: String,
    /** بازهٔ تطبیق در `title` (برای برجسته کردن)، یا null */
    val match: IntRange? = null,
  )

  /** یک بخشِ برنامه برای میان‌بُر؛ `keys` واژه‌های دیگرِ همان بخش (نامِ قدیم، شناسه) */
  data class Section(val route: String, val label: String, val keys: List<String> = emptyList())

  data class Group(val kind: Kind, val hits: List<Hit>, val total: Int)

  data class Results(val query: String, val groups: List<Group>) {
    val isEmpty: Boolean get() = groups.all { it.hits.isEmpty() }
    fun of(kind: Kind): Group? = groups.firstOrNull { it.kind == kind }
    /** نخستین سند (نه بخش) — Enter ِ صفحه‌کلید همین را باز می‌کند */
    val first: Hit? get() = groups.filter { it.kind != Kind.SECTION }.firstNotNullOfOrNull { it.hits.firstOrNull() }
  }

  /** بیشترِ نتیجه که از هر گروه ساخته می‌شود (شمارِ کل جدا شمرده می‌شود) */
  const val CAP = 60

  /**
   *  بخش‌های برنامه (همان فهرستِ پیشینِ «برو به…» با مسیرهای نوع‌دار). نوشته در زبانِ جاری؛
   *  دسترسی را صفحه با مسیریاب می‌سنجد.
   */
  fun sections(): List<Section> = listOf(
    Section(ShellPaths.HOME, Str.home, listOf("dashboard", Str.dashboard)),
    Section(SalesPaths.SALE, Str.sale, listOf("sale")),
    Section(SalesPaths.QUICK, StrSearch.quickSale, listOf("quick")),
    Section(MoneyPaths.DEBTORS, Str.debtors, listOf("debtors")),
    Section(ProductsPaths.LIST, Str.products, listOf("products", StrHome.tileProducts)),
    Section(StockPaths.LIST, Str.warehouse, listOf("warehouse", "stock")),
    Section(SalesPaths.HISTORY, Str.salesHistory, listOf("sales")),
    Section(MoneyPaths.PURCHASING, Str.purchasing, listOf("purchasing")),
    Section(AnalyticsPaths.REPORTS, Str.reports, listOf("reports")),
    Section(MoneyPaths.EXPENSES, Str.expenses, listOf("expenses")),
    Section(MoneyPaths.RECEIPTS, Str.receipts, listOf("receipts")),
    Section(AccountPaths.TEAM, Str.staff, listOf("team")),
    Section(AnalyticsPaths.ADMIN, Str.adminCenter, listOf("admin")),
    Section(SettingsPaths.DEVICES, Str.devices, listOf("devices")),
    Section(SettingsPaths.ROOT, Str.settings, listOf("settings")),
    Section(AccountPaths.SUBSCRIPTION, Str.mySubscription, listOf("myplan", "subscription")),
    Section(AccountPaths.SUPPORT, Str.support, listOf("support")),
    Section(ShellPaths.notifications(), StrKit.notifications, listOf("notifications", Str.alerts)),
    Section("more", Str.more, listOf("more")),
  )

  /** همان یکسان‌سازیِ پیشین: رقمِ لاتین، ی/ک ِ فارسی، حروفِ کوچک — طول ثابت می‌ماند */
  fun norm(s: String): String {
    // The common stored forms already consist of normalized Arabic letters
    // and ASCII digits. Keep the original string, including UTF-16 offsets.
    if (s.all { it in '0'..'9' || it == ' ' || it in 'a'..'z' ||
        (it in '\u0600'..'\u06ff' && it != 'ي' && it != 'ك' && it !in '۰'..'۹' && it !in '٠'..'٩' && it != '٫' && it != '٬') }) return s
    return latinDigits(s).replace('ي', 'ی').replace('ك', 'ک').lowercase()
  }

  /** بازهٔ `q` (یکسان‌شده) در `text`، یا null */
  fun matchIn(text: String, q: String): IntRange? {
    if (q.isEmpty()) return null
    val at = norm(text).indexOf(q)
    return if (at < 0 || at + q.length > text.length) null else at until at + q.length
  }

  fun search(
    d: ShopData, query: String, sections: List<Section> = sections(),
    availability: ir.vil3ntec.tohid.ui.v3.nav.SectionAvailability = ir.vil3ntec.tohid.ui.v3.nav.SectionAvailability(),
  ): Results {
    val q = norm(query).trim()
    val pages = sections.filter { s ->
      availability.visible(s.route) && (q.isEmpty() || norm(s.label).contains(q) || s.keys.any { norm(it).contains(q) })
    }
      .map { Hit(Kind.SECTION, it.route, it.label, null, it.route, matchIn(it.label, q)) }
    if (q.isEmpty()) return Results(query, listOf(Group(Kind.SECTION, pages, pages.size)))
    return Results(
      query,
      buildList {
        if (availability.visible(ProductsPaths.LIST)) add(products(d, q))
        if (availability.visible(MoneyPaths.DEBTORS)) add(debtors(d, q))
        if (availability.visible(SalesPaths.HISTORY)) add(invoices(d, q))
        add(Group(Kind.SECTION, pages, pages.size))
      },
    )
  }

  /** بارکدِ اسکن‌شده: کالای ثبت‌شده ⇐ همان کالا؛ ناشناس ⇐ فرمِ کالای تازه با همین بارکد */
  fun scanTarget(d: ShopData, code: String): String =
    ShopStore.barcodeIndex(d)[code]?.let(ShellTargets::product) ?: ShellTargets.newProduct(code)

  /*
   *  PERF-DESK: نوشته‌های یکسان‌شدهٔ دفتر — نامِ هر کالا، نام و تلفنِ هر مشتری، شماره و نامِ مشتریِ هر فاکتور و مبلغِ هر
   *  فاکتور — یک بار برای هر فهرست، نه با هر کلید. پیش‌تر هر حرفِ کادرِ جست‌وجو (Ctrl+K ِ کامپیوتر، جست‌وجوی گوشی)
   *  برای ۲۰ هزار کالا و همهٔ فاکتورها `norm` (با `latinDigits` ِ نویسه‌به‌نویسه)، `invoiceLabel` و `money` را از نو
   *  می‌ساخت. همان تابع‌ها روی همان ردیف‌ها، همان مقایسه و همان ترتیب؛ فهرستِ تازه (دفترِ عوض‌شده) ⇒ جدولِ تازه.
   *  آزمونِ هم‌ارزی: `DeskSpeedEquivalenceTest`.
   */
  /** جدولِ یک‌خانه‌ای: کلیدِ همانی ([a]، [b]) ⇒ همان [value]؛ رشتهٔ پس‌زمینه و رشتهٔ صفحه هر دو می‌خوانند (`@Volatile`) */
  private class Memo<T>(val a: Any?, val b: Any?, val value: T) {
    fun of(a: Any?, b: Any?): T? = if (this.a === a && this.b === b) value else null
  }

  private class DebtorKeys(val names: Array<String>, val phones: Array<String>, val byId: Map<String, String>)
  private class InvoiceKeys(val labels: Array<String?>, val customers: Array<String?>)

  @Volatile private var productMemo: Memo<Array<String>>? = null
  @Volatile private var debtorMemo: Memo<DebtorKeys>? = null
  @Volatile private var invoiceMemo: Memo<InvoiceKeys>? = null
  @Volatile private var amountMemo: Memo<Array<String>>? = null

  private fun productNames(d: ShopData): Array<String> = productMemo?.of(d.products, null)
    ?: Array(d.products.size) { norm(d.products[it].name) }.also { productMemo = Memo(d.products, null, it) }

  private fun debtorKeys(d: ShopData): DebtorKeys = debtorMemo?.of(d.debtors, null)
    ?: DebtorKeys(Array(d.debtors.size) { norm(d.debtors[it].name) }, Array(d.debtors.size) { norm(d.debtors[it].phone) }, d.debtors.associate { it.id to it.name })
      .also { debtorMemo = Memo(d.debtors, null, it) }

  private fun invoiceKeys(d: ShopData): InvoiceKeys = invoiceMemo?.of(d.sales, d.debtors) ?: run {
    val names = debtorKeys(d).byId
    InvoiceKeys(
      Array(d.sales.size) { d.sales[it].invoiceLabel()?.lowercase() },
      Array(d.sales.size) { i -> d.sales[i].debtorId?.let { names[it] }?.let(::norm) },
    ).also { invoiceMemo = Memo(d.sales, d.debtors, it) }
  }

  private fun invoiceAmounts(d: ShopData): Array<String> = amountMemo?.of(d.sales, null)
    ?: Array(d.sales.size) { money(d.sales[it].finalTotal).replace(",", "") }.also { amountMemo = Memo(d.sales, null, it) }

  /** جدول‌های همین دفتر را از پیش می‌سازد (بیرون از رشتهٔ صفحه، با باز شدنِ جست‌وجو) تا نخستین کلید هم تند باشد */
  fun warm(d: ShopData) {
    productNames(d); invoiceKeys(d)
  }

  private fun products(d: ShopData, q: String): Group {
    val names = productNames(d)
    val found = ArrayList<ir.vil3ntec.tohid.data.Product>(CAP)
    var count = 0
    d.products.forEachIndexed { i, p ->
      if (names[i].contains(q) || p.barcodes.any { it.contains(q) }) {
        count++
        if (found.size < CAP) found.add(p)
      }
    }
    if (found.isEmpty()) return Group(Kind.PRODUCT, emptyList(), 0)
    val stock = ShopStore.index(d)
    return Group(Kind.PRODUCT, found.map { p ->
      Hit(Kind.PRODUCT, p.id, p.name, StrSearch.productHint(money(stock.stock(p.id)), money(p.salePrice)), ShellTargets.product(p.id), matchIn(p.name, q))
    }, count)
  }

  private fun debtors(d: ShopData, q: String): Group {
    val keys = debtorKeys(d)
    val contacts = LocaleText.PhoneQuery(q)
    val found = ArrayList<ir.vil3ntec.tohid.data.Debtor>(CAP)
    var count = 0
    d.debtors.forEachIndexed { i, person ->
      if (keys.names[i].contains(q) || keys.phones[i].contains(q) ||
        contacts.matches(person.phone)) {
        count++
        if (found.size < CAP) found.add(person)
      }
    }
    return Group(Kind.DEBTOR, found.map { b ->
      Hit(Kind.DEBTOR, b.id, b.name, StrSearch.debtorHint(money(ShopStore.debt(d, b.id))), ShellTargets.debtor(b.id), matchIn(b.name, q))
    }, count)
  }

  /** فاکتورها: شماره (`B1-154` یا `154`)، نامِ مشتری، یا مبلغِ نهایی — تازه‌ترین اول */
  private fun invoices(d: ShopData, q: String): Group {
    val names = debtorKeys(d).byId
    val digits = q.all { it.isDigit() || it == ',' }
    val keys = invoiceKeys(d)
    val amounts = if (digits) invoiceAmounts(d) else null
    val plain = q.replace(",", "")
    // Keep only the newest CAP. Insertion after ties preserves source order.
    val found = ArrayList<Sale>(CAP + 1)
    var count = 0
    d.sales.forEachIndexed { i, sale ->
      if (keys.labels[i]?.contains(q) == true || keys.customers[i]?.contains(q) == true ||
        (amounts != null && amounts[i] == plain)) {
        count++
        if (found.size < CAP || sale.createdAt > found.last().createdAt) {
          var low = 0
          var high = found.size
          while (low < high) {
            val mid = (low + high) ushr 1
            if (found[mid].createdAt >= sale.createdAt) low = mid + 1 else high = mid
          }
          found.add(low, sale)
          if (found.size > CAP) found.removeAt(CAP)
        }
      }
    }
    return Group(Kind.INVOICE, found.map { s -> invoiceHit(s, names[s.debtorId], q) }, count)
  }

  private fun invoiceHit(s: Sale, customer: String?, q: String): Hit {
    val title = StrSearch.invoiceTitle(s.invoiceLabel() ?: "—")
    val hint = "${displayDate(s.date)} · ${money(s.finalTotal)} ؋" + (customer?.let { " · $it" } ?: "")
    return Hit(Kind.INVOICE, s.id, title, hint, ShellTargets.invoice(s.id), matchIn(title, q))
  }
}
