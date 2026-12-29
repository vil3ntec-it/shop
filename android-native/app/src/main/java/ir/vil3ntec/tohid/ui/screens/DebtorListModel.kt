package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.core.text.TextNormalizer
import ir.vil3ntec.tohid.data.CustomerCrm
import ir.vil3ntec.tohid.data.Debtor
import ir.vil3ntec.tohid.data.DebtorEngine
import ir.vil3ntec.tohid.data.DebtMinorFlag
import ir.vil3ntec.tohid.data.DebtReverse
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore

/**
 *  منطقِ خالصِ فهرستِ قرض‌داران (`DebtorsScreen`) — بی Compose، زیرِ آزمون.
 *
 *  جست‌وجو، چهار ترتیبِ تراشه‌ها، سه عددِ کارتِ بالا، متنِ زیرِ مبلغ و
 *  «چند روز» از همین‌جا می‌آیند تا ظاهرِ گوشی (`PhoneDebtors.kt`) فقط بکشد.
 *  مانده هیچ‌جا ذخیره نمی‌شود: همان `ShopStore.debt` (گرفته منهای پس‌داده).
 */
object DebtorListModel {

  /** یک کارت: خودِ قرض‌دار، مانده‌اش، و چند روز است که بدهکار است */
  data class Row(
    val debtor: Debtor,
    val balance: Double,
    /** `null` یعنی بدهکار نیست — قرصِ «N روز» کشیده نمی‌شود */
    val days: Long?,
  ) {
    /** قرمز (بدهکار) یا سبز (صاف یا پیش ما موجودی دارد) */
    val owes: Boolean get() = balance > 0
  }

  /** سه عددِ کارتِ بالا — از همهٔ دفتر، نه فقط آنچه جست‌وجو نشان می‌دهد */
  data class Summary(
    /** «تعداد قرض‌داران» */
    val people: Int,
    /** «جمع تمام قرض‌ها» — فقط مانده‌های بدهکار؛ موجودیِ یکی از قرضِ دیگری کم نمی‌شود */
    val owed: Double,
    /** «رسیدهای همه» — جمعِ همهٔ پول‌هایی که پس گرفته شده */
    val received: Double,
  )

  /**
   *  ترتیبِ فهرست — چهار تا، نه بیشتر: هر ترتیبِ اضافه یک تراشهٔ دیگر در
   *  ردیف است و انتخاب را سخت‌تر می‌کند.
   *
   *  هر ترتیب تا آخر یکتاست (مانده ⇐ نام ⇐ شناسه): با دو قرض‌دارِ هم‌مبلغ،
   *  جای کارت‌ها با هر بار باز شدنِ صفحه عوض نمی‌شود.
   */
  enum class Sort {
    /** بیشترین مبلغ اول — همان ترتیبی که فهرست از روزِ اول داشت */
    MOST,

    /** کمترین اول؛ کسی که پیشِ ما موجودی دارد (مانده‌ی منفی) سرِ فهرست */
    LEAST,

    /** قرضی که بیشتر مانده اول؛ کسی که بدهکار نیست ته می‌رود */
    OLDEST,

    /** الفبای فارسی (و پشتو)، بعد لاتین — نه ترتیبِ کدِ یونی‌کد */
    NAME;

    /** برچسبِ تراشه — از جدولِ نوشته‌ها (`StrMoney`) */
    val label: String get() = when (this) {
      MOST -> ir.vil3ntec.tohid.core.i18n.StrMoney.sortMost
      LEAST -> ir.vil3ntec.tohid.core.i18n.StrMoney.sortLeast
      OLDEST -> ir.vil3ntec.tohid.core.i18n.StrMoney.sortOldest
      NAME -> ir.vil3ntec.tohid.core.i18n.StrMoney.sortName
    }

    companion object {
      /** نامِ ذخیره‌شده ⇐ ترتیب؛ نامِ ناشناس (نسخهٔ دیگر) همان پیش‌فرض */
      fun parse(name: String?): Sort = entries.firstOrNull { it.name == name } ?: MOST
    }
  }

  private const val EPSILON = 0.001

  /* ------------------------------ جست‌وجو ------------------------------ */

  /**
   *  نام یا شماره. «contains» ِ دیروز هنوز شرطِ اول است (هر چه پیدا می‌شد
   *  باز پیدا می‌شود)؛ بعد کلیدِ نرمال‌شده — «علي» = «علی»، نیم‌فاصله و
   *  اعراب بی‌اثر — که جست‌وجوی صوتی بیشتر از همه به آن نیاز دارد.
   */
  fun matches(debtor: Debtor, term: String): Boolean {
    val q = term.trim()
    if (q.isEmpty()) return true
    //  نام، هر دو شماره، برچسب و گروه (`CustomerCrm.matches`، #330) — و همان «بخشی از نام» ِ قبلی
    return debtor.name.contains(q, ignoreCase = true) || CustomerCrm.matches(debtor, q)
  }

  /* ------------------------------ ترتیب ------------------------------ */

  /**
   *  الفبا. کلید از `TextNormalizer.compareKey` می‌آید (ي/ی، ك/ک، آ/ا یکی؛
   *  نیم‌فاصله و فاصله بی‌اثر)، بعد هر حرف جایِ خودش را در الفبا می‌گیرد:
   *  رقم، حروفِ فارسی/پشتو به ترتیبِ الفبا، لاتین، و بقیه به ترتیبِ کد.
   */
  private const val ALPHABET =
    "ءابپتټثجځچڅحخدډذرړزژږسشښصضطظعغفقکګگلمنڼوهۀةیيېۍئ" // داده: ترتیبِ حرف‌ها برای مرتب‌سازیِ نام‌ها

  private fun rank(c: Char): Int = when {
    c in '0'..'9' -> c - '0'
    ALPHABET.indexOf(c) >= 0 -> 100 + ALPHABET.indexOf(c)
    c in 'a'..'z' -> 200 + (c - 'a')
    else -> 1000 + c.code
  }

  /** مقایسهٔ دو نام به الفبا — خالی (بی‌نام) آخر */
  val byName: Comparator<String> = Comparator { a, b ->
    compareNames(TextNormalizer.compareKey(a), TextNormalizer.compareKey(b))
  }

  private fun compareNames(ka: String, kb: String): Int {
    if (ka === kb) return 0
    if (ka.isEmpty() != kb.isEmpty()) return if (ka.isEmpty()) 1 else -1
    val n = minOf(ka.length, kb.length)
    for (i in 0 until n) {
      val d = rank(ka[i]).compareTo(rank(kb[i]))
      if (d != 0) return d
    }
    return ka.length.compareTo(kb.length)
  }

  private val tieBreak: Comparator<Row> =
    Comparator<Row> { a, b -> byName.compare(a.debtor.name, b.debtor.name) }.thenBy { it.debtor.id }

  fun comparator(sort: Sort): Comparator<Row> = when (sort) {
    Sort.MOST -> compareByDescending<Row> { it.balance }.then(tieBreak)
    Sort.LEAST -> compareBy<Row> { it.balance }.then(tieBreak)
    //  `-1` کسی را که بدهکار نیست از هر مدتی (حتی «امروز» = ۰) کوچک‌تر می‌کند
    Sort.OLDEST -> compareByDescending<Row> { it.days ?: -1L }.thenByDescending { it.balance }.then(tieBreak)
    Sort.NAME -> tieBreak.thenByDescending { it.balance }
  }

  fun sorted(rows: List<Row>, sort: Sort): List<Row> = rows.sortedWith(comparator(sort))

  /* ------------------------------ ردیف‌ها ------------------------------ */

  /** چند روز است که بدهکار است (قدیمی‌ترین قرضِ پس‌نداده، اول‌آمده اول‌رفته) — `null` یعنی نیست */
  fun days(d: ShopData, debtorId: String, now: Long): Long? = DebtorEngine.debtDays(d, debtorId, now)

  /** کسری‌های ریزِ اعشار (۰٫۱+۰٫۲−۰٫۳) «صفر»اند: کارتِ سبز و «حساب صاف است»، نه «۰ افغانی بدهکار» */
  fun row(d: ShopData, debtor: Debtor, now: Long): Row {
    val balance = ShopStore.debt(d, debtor.id).let { if (kotlin.math.abs(it) < EPSILON) 0.0 else it }
    return Row(debtor, balance, days(d, debtor.id, now))
  }

  /** کارت‌های صفحه: جست‌وجو و صافیِ برچسب (CRM-11، `CustomerCrm.hasTag`؛ `null` ⇒ همه)، بعد ترتیب */
  private class Snapshot(val data: ShopData, val minor: Boolean) {
    val active by lazy { CustomerCrm.active(data) }
    val tags by lazy { CustomerCrm.allTags(data) }
    val balances by lazy {
      val accounts = ir.vil3ntec.tohid.data.DebtRows.of(data)
      active.map { person ->
        val balance = accounts[person.id]?.let { DebtMinorFlag.balance(it, minor) } ?: 0.0
        Row(person, balance, null)
      }
    }
    val summary by lazy {
      val received = DebtReverse.effective(data.transactions).sumOf {
        if (it.type == "receive" && !DebtReverse.isReversal(it)) it.amount else 0.0
      }
      Summary(active.size, balances.sumOf { it.balance.coerceAtLeast(0.0) }, received)
    }
    @Volatile var ordered: Pair<Sort, List<Row>>? = null

    fun order(sort: Sort): List<Row> {
      ordered?.let { if (it.first == sort) return it.second }
      val names = HashMap<String, String>()
      val rows = balances.mapTo(ArrayList(balances.size)) {
        if (kotlin.math.abs(it.balance) < EPSILON && it.balance.toBits() != 0L) it.copy(balance = 0.0) else it
      }
      fun key(row: Row): String = names.getOrPut(row.debtor.name) { TextNormalizer.compareKey(row.debtor.name) }
      rows.sortWith { a, b ->
        val cmp = when (sort) {
          Sort.MOST -> b.balance.compareTo(a.balance)
          Sort.LEAST -> a.balance.compareTo(b.balance)
          else -> 0
        }
        if (cmp != 0) cmp else {
          val name = compareNames(key(a), key(b))
          if (name != 0) name else {
            val id = a.debtor.id.compareTo(b.debtor.id)
            if (id != 0) id else b.balance.compareTo(a.balance)
          }
        }
      }
      ordered = sort to rows
      return rows
    }
  }

  @Volatile private var last: Snapshot? = null
  private fun snapshot(d: ShopData): Snapshot {
    val minor = DebtMinorFlag.on
    last?.let { if (it.data.debtors === d.debtors && it.data.transactions === d.transactions && it.minor == minor) return it }
    return Snapshot(ShopData(debtors = d.debtors, transactions = d.transactions), minor).also { last = it }
  }

  fun rows(d: ShopData, term: String, sort: Sort, now: Long, tag: String? = null): List<Row> =
    rows(d, term, sort, now, tag, emptySet())

  internal fun rows(d: ShopData, term: String, sort: Sort, now: Long, tag: String?, hidden: Set<String>): List<Row> {
    val q = term.trim()
    val key = TextNormalizer.searchKey(q)
    val compact = key.replace(" ", "")
    val words = key.split(' ')
    val tagKey = TextNormalizer.searchKey(q.removePrefix("#"))
    val numeric = ir.vil3ntec.tohid.core.text.LocaleFormat.asciiDigits(q).any { it in '0'..'9' }
    fun phone(raw: String?): Boolean = !raw.isNullOrBlank() &&
      (if (numeric) ir.vil3ntec.tohid.LocaleText.phoneMatches(raw, q) else raw.contains(q))
    fun match(person: Debtor): Boolean {
      if (key.isEmpty()) return true
      val name = TextNormalizer.compareKey(person.name)
      if (name.contains(compact) || words.all { name.contains(it) } || person.name.contains(q, ignoreCase = true)) return true
      if (phone(person.phone) || phone(person.phone2)) return true
      if (tagKey.isEmpty()) return false
      return person.tags.orEmpty().any { TextNormalizer.searchKey(it).contains(tagKey) } ||
        person.group?.let { TextNormalizer.searchKey(it).contains(tagKey) } == true
    }
    fun included(person: Debtor) = person.id !in hidden && match(person) && (tag.isNullOrBlank() || CustomerCrm.hasTag(person, tag))
    val snapshot = snapshot(d)
    if (sort == Sort.OLDEST) return sorted(snapshot.active.filter(::included).map { row(d, it, now) }, sort)
    val ordered = snapshot.order(sort)
    val selected = if (hidden.isEmpty() && term.isBlank() && tag.isNullOrBlank()) ordered else ordered.filter { included(it.debtor) }
    if (d.transactions.isEmpty()) return selected
    // Age depends on the current instant. FIFO is only needed for visible rows, except OLDEST.
    return object : AbstractList<Row>() {
      override val size get() = selected.size
      override fun get(index: Int): Row {
        val r = selected[index]
        return r.copy(days = days(d, r.debtor.id, now))
      }
    }
  }

  fun tagChips(d: ShopData): List<Pair<String, Int>> = snapshot(d).tags
  fun keptTag(d: ShopData, tag: String?): String? =
    tag?.takeIf { t -> CustomerCrm.active(d).any { CustomerCrm.hasTag(it, t) } }

  fun summary(d: ShopData): Summary = snapshot(d).summary

  /* ------------------------------ متنِ کارت ------------------------------ */

  /** زیرِ مبلغ: شماره اگر هست، وگرنه «۱٬۰۰۰ افغانی بدهکار» / «حساب صاف است» */
  /** @param contacts CRM-15 — بی مجوزِ `customers.contact` شماره پوشیده است */
  fun subtitle(row: Row, contacts: Boolean = true): String =
    if (row.debtor.phone.isNotBlank()) ir.vil3ntec.tohid.ui.components.customerPhone(row.debtor.phone, contacts)
    else ir.vil3ntec.tohid.ui.v3.money.MoneyText.state(row.balance)

  /** قرصِ ساعت: فقط وقتی بدهکار است */
  fun daysLabel(row: Row): String? = row.days?.takeIf { row.owes }?.let { ir.vil3ntec.tohid.daysText(it) }
}
