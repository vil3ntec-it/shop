package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.LocaleText
import ir.vil3ntec.tohid.core.i18n.StrLedger
import ir.vil3ntec.tohid.core.shopper.AddressRules
import ir.vil3ntec.tohid.core.shopper.GeoPin
import ir.vil3ntec.tohid.core.shopper.PinText
import ir.vil3ntec.tohid.core.text.LocaleFormat
import ir.vil3ntec.tohid.core.text.TextNormalizer

/**
 *  پروندهٔ مشتری — v3 §۶.۷: شمارهٔ دوم (CRM-02)، گروه و لیستِ قیمتِ پیش‌فرض (CRM-08)،
 *  برچسب (CRM-11) و رضایت برای پیامِ تبلیغاتی (CRM-12).
 *
 *  ── چیزی را که بود عوض نمی‌کند ───────────────────────────────────────
 *  `DebtorEngine.add/edit` همان می‌مانند (نام، تلفن، یادداشت، سقف) و `edit` با `copy`
 *  فیلدهای این‌جا را دست نمی‌زند. این پرونده فقط فیلدهای تازهٔ `Debtor` را می‌نویسد و
 *  همه‌شان `null`‌پذیرند: مشتریِ قدیمی همان است که بود.
 *
 *  ── «فعال» ─────────────────────────────────────────────────────────────
 *  مشتریِ ادغام‌شده (`mergedInto`) پاک نمی‌شود ولی فعال نیست — فهرست، جست‌وجو و
 *  انتخابِ مشتری باید از `active` بخوانند (CRM-10، `CustomerMerge`).
 */
object CustomerCrm {

  const val PRICE_RETAIL = "retail"
  const val PRICE_WHOLESALE = "wholesale"

  const val MAX_TAGS = 12
  const val MAX_TAG_LENGTH = 30
  const val MAX_GROUP_LENGTH = 40
  /** PRM-11/CRM-13: همان سقف و شکلِ `validate.email` ِ سرور — ایمیلی که سرور نمی‌پذیرد هرگز پیوندی نمی‌سازد */
  const val MAX_EMAIL_LENGTH = 190
  private val EMAIL = Regex("^[^\\s@]+@[^\\s@.]+(\\.[^\\s@.]+)+$")

  /* ------------------------------ فعال و ادغام ------------------------------ */

  fun isActive(debtor: Debtor): Boolean = debtor.mergedInto.isNullOrBlank()

  /** مشتریانِ فعال — همان ترتیبِ دفتر */
  fun active(d: ShopData): List<Debtor> =
    if (d.debtors.all(::isActive)) d.debtors else d.debtors.filter(::isActive)

  /**
   *  شناسهٔ ماندگار: زنجیرهٔ `mergedInto` را دنبال می‌کند. مقصدِ ناپیدا ⇒ آخرین شناسهٔ
   *  موجود؛ شناسهٔ ناپیدا همان برمی‌گردد.
   *
   *  حلقه (دو دستگاهِ آفلاین یکی X را در Y و دیگری Y را در X ادغام کرد): **کوچک‌ترین
   *  شناسهٔ حلقه** — روی هر دستگاه همان، تا `CustomerMerge.sweep` همان را دوباره فعال کند
   *  و بقیه را به آن ببرد و دو دستگاه به یک نتیجه برسند.
   */
  fun resolve(d: ShopData, id: String): String = resolve(d.debtors.associateBy { it.id }, id)

  /** همان، با نقشهٔ آماده — برای حلقه‌هایی که برای هر ردیف می‌پرسند */
  fun resolve(byId: Map<String, Debtor>, id: String): String {
    val path = ArrayList<String>()
    var cur = id
    while (true) {
      val next = byId[cur]?.mergedInto?.takeIf { it.isNotBlank() } ?: return cur
      if (byId[next] == null) return cur
      path += cur
      val at = path.indexOf(next)
      if (at >= 0) return path.subList(at, path.size).minOf { it }
      cur = next
    }
  }

  /* --------------------------------- تلفن --------------------------------- */

  /** همهٔ شماره‌های مشتری — اول، سپس دوم؛ خالی بیرون */
  fun phones(debtor: Debtor): List<String> =
    listOfNotNull(debtor.phone.takeIf { it.isNotBlank() }, debtor.phone2?.takeIf { it.isNotBlank() })

  /**
   *  کلیدِ مقایسهٔ شماره: ‎+93 / 0093 / 07… همه یک کلید. چیزی که کمتر از ۷ رقم دارد
   *  کلید ندارد (`null`) — «۱۲۳» دو مشتری را یکی نمی‌کند.
   */
  fun phoneKey(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    LocaleFormat.normalizePhone(raw)?.let { return it }
    val digits = LocaleFormat.asciiDigits(raw).filter { it in '0'..'9' }
    return digits.takeIf { it.length >= 7 }
  }

  /** مشتریانِ فعالی که یکی از شماره‌هایشان همین است */
  fun findByPhone(d: ShopData, raw: String): List<Debtor> {
    val key = phoneKey(raw) ?: return emptyList()
    return active(d).filter { c -> phones(c).any { phoneKey(it) == key } }
  }

  /**
   *  جست‌وجوی مشتری: نام (با همان نرمال‌سازیِ برنامه)، هر دو شماره، برچسب و گروه.
   *  پرسشِ خالی همه را می‌پذیرد.
   */
  fun matches(debtor: Debtor, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    if (TextNormalizer.matches(debtor.name, q)) return true
    if (phones(debtor).any { LocaleText.phoneMatches(it, q) }) return true
    val key = TextNormalizer.searchKey(q.removePrefix("#"))
    if (key.isEmpty()) return false
    if (debtor.tags.orEmpty().any { TextNormalizer.searchKey(it).contains(key) }) return true
    return debtor.group?.let { TextNormalizer.searchKey(it).contains(key) } == true
  }

  /* -------------------------------- برچسب -------------------------------- */

  private fun clean(s: String): String =
    s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")

  /**
   *  برچسب‌ها ⇐ شکلِ ذخیره: «#» ِ اول برداشته، فاصله‌ها یکی، خالی بیرون، تکراری
   *  (با `compareKey`: ي/ی، ك/ک، نیم‌فاصله) فقط اولی. ترتیب همان ترتیبِ ورود.
   */
  fun normalizeTags(raw: List<String>): List<String> {
    val seen = HashSet<String>()
    return raw.map { clean(it.trim().trimStart('#')) }
      .filter { it.isNotEmpty() && seen.add(TextNormalizer.compareKey(it)) }
  }

  /** «عمده، همسایه #بدقول» ⇐ فهرست — جداکننده: ویرگولِ فارسی/لاتین یا سطرِ تازه */
  fun parseTags(text: String): List<String> = normalizeTags(text.split(',', '،', '\n', ';', '؛'))

  fun hasTag(debtor: Debtor, tag: String): Boolean {
    val k = TextNormalizer.compareKey(clean(tag.trimStart('#')))
    return k.isNotEmpty() && debtor.tags.orEmpty().any { TextNormalizer.compareKey(it) == k }
  }

  /** همهٔ برچسب‌های مشتریانِ فعال با شمار، پرتکرارترین اول */
  fun allTags(d: ShopData): List<Pair<String, Int>> {
    val first = LinkedHashMap<String, String>()
    val count = HashMap<String, Int>()
    for (c in active(d)) for (t in c.tags.orEmpty()) {
      val k = TextNormalizer.compareKey(t)
      first.putIfAbsent(k, t)
      count[k] = (count[k] ?: 0) + 1
    }
    return first.entries.map { (k, t) -> t to count.getValue(k) }
      .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
  }

  /** همهٔ گروه‌های به‌کاررفته با شمار، پرتکرارترین اول */
  fun groups(d: ShopData): List<Pair<String, Int>> =
    active(d).mapNotNull { it.group?.takeIf { g -> g.isNotBlank() } }
      .groupBy { TextNormalizer.compareKey(it) }
      .map { (_, l) -> l.first() to l.size }
      .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })

  /* ----------------------------- لیستِ قیمت ----------------------------- */

  /** لیستِ قیمتِ پیش‌فرضِ مشتری — بی مشتری یا بی انتخاب: خرده */
  fun priceListOf(debtor: Debtor?): String =
    if (debtor?.priceList == PRICE_WHOLESALE) PRICE_WHOLESALE else PRICE_RETAIL

  /**
   *  قیمتِ واحدِ این کالا برای این مشتری (CRM-08، پایهٔ POS-18): عمده فقط وقتی کالا
   *  قیمتِ عمدهٔ مثبت دارد؛ وگرنه همان قیمتِ فروش. ⚠️ هنوز به صندوق وصل نیست.
   */
  fun unitPrice(product: Product, debtor: Debtor?): Double =
    if (priceListOf(debtor) == PRICE_WHOLESALE && product.wholesalePrice > 0) product.wholesalePrice
    else ProductPlansMap.price(product) // PRD-13

  /* ------------------------------ ویرایشِ پرونده ------------------------------ */

  /** فیلدهای تازهٔ پرونده — ورودیِ فرم. خالی یعنی «ندارد». */
  data class Profile(
    val phone2: String = "",
    val tags: List<String> = emptyList(),
    val group: String = "",
    /** `retail` (یا خالی) | `wholesale` */
    val priceList: String = PRICE_RETAIL,
    /** ایمیلِ مشتری (PRM-11/CRM-13)؛ خالی ⇒ بی ایمیل */
    val email: String = "",
  )

  fun profileOf(debtor: Debtor): Profile = Profile(
    phone2 = debtor.phone2.orEmpty(),
    tags = debtor.tags.orEmpty(),
    group = debtor.group.orEmpty(),
    priceList = priceListOf(debtor),
    email = debtor.email.orEmpty(),
  )

  /**
   *  ایمیلِ پرونده (`Debtor.email`، PRM-11/CRM-13) ⇐ متنِ کادر: خالی ⇒ null؛ کوچک‌حرف و بی فاصلهٔ دو سر (همان کلیدِ سرور).
   *  نوشتن فقط از [setProfile]. «حسابِ من» و گروهِ تخفیفِ ویترین (`Debtor.group`) فقط وقتی به این پرونده می‌رسند که مشتری
   *  **همین** ایمیل را در ویترین با کد تأیید کند (سرور: `store-account-history.debtorRowsOf`، تطبیقِ دقیق) — ایمیلِ نوشتهٔ
   *  کارمند به‌تنهایی هیچ دری باز نمی‌کند. `null` = بی ایمیل، همان رفتارِ همیشه.
   */
  fun emailOf(text: String): String? = text.trim().lowercase().ifEmpty { null }

  /** همان شکلِ پذیرفتهٔ سرور (`validate.email`): یک «@»، دامنهٔ نقطه‌دار، بی فاصله، حداکثر [MAX_EMAIL_LENGTH] */
  fun emailOk(email: String): Boolean = email.length <= MAX_EMAIL_LENGTH && EMAIL.matches(email)

  /**
   *  شمارهٔ دوم، برچسب، گروه، لیستِ قیمت و ایمیل — همه یا هیچ. تغییرِ لیستِ قیمت (پول) در
   *  دفترچهٔ ثبت ردی می‌گذارد؛ بقیه مثلِ یادداشت بی رد.
   */
  fun setProfile(
    d: ShopData,
    id: String,
    p: Profile,
    today: String = ir.vil3ntec.tohid.todayIso(),
    now: Long = System.currentTimeMillis(),
    newId: () -> String = ::auditId,
  ): DebtorEngine.Result {
    val c = d.debtors.find { it.id == id } ?: return DebtorEngine.Result.Failed(StrLedger.customerNotFound)
    if (!isActive(c)) return DebtorEngine.Result.Failed(StrLedger.customerMerged)

    val phone2 = LocaleText.phoneForSave(p.phone2).ifBlank { null }
    if (phone2 != null) {
      val k = phoneKey(phone2)
      if (phone2 == c.phone || (k != null && k == phoneKey(c.phone))) return DebtorEngine.Result.Failed(StrLedger.secondPhoneSame)
    }
    val tags = normalizeTags(p.tags)
    if (tags.size > MAX_TAGS) return DebtorEngine.Result.Failed(StrLedger.maxTags(MAX_TAGS))
    if (tags.any { it.length > MAX_TAG_LENGTH }) return DebtorEngine.Result.Failed(StrLedger.tagTooLong(MAX_TAG_LENGTH))
    val group = clean(p.group).ifEmpty { null }
    if (group != null && group.length > MAX_GROUP_LENGTH) return DebtorEngine.Result.Failed(StrLedger.groupTooLong(MAX_GROUP_LENGTH))
    val priceList = when (p.priceList.trim()) {
      "", PRICE_RETAIL -> null
      PRICE_WHOLESALE -> PRICE_WHOLESALE
      else -> return DebtorEngine.Result.Failed(StrLedger.unknownPriceList)
    }
    val email = emailOf(p.email)
    if (email != null && !emailOk(email)) return DebtorEngine.Result.Failed(StrLedger.emailBad)

    val next = c.copy(phone2 = phone2, tags = tags.ifEmpty { null }, group = group, priceList = priceList, email = email)
    if (next == c) return DebtorEngine.Result.Ok(d, id)
    fun label(v: String?) = if (v == PRICE_WHOLESALE) "عمده" else "خرده"  // داده: برچسبِ درونِ یادداشتِ سابقه
    val trace = if (priceList != c.priceList) AuditEntry(
      id = newId(), type = "price_list_set", date = today, refId = id, createdAt = now,
      notes = "لیستِ قیمتِ «${c.name}»: ${label(c.priceList)} ⇐ ${label(priceList)}",  // داده: یادداشتِ سابقهٔ دفتر (ذخیره و همگام می‌شود)
    ) else null
    return DebtorEngine.Result.Ok(
      d.copy(
        debtors = d.debtors.map { if (it.id == id) next else it },
        auditLog = if (trace != null) d.auditLog + trace else d.auditLog,
      ),
      id = id,
    )
  }

  /* ------------------------------ نشانیِ تحویل (CRM-09) ------------------------------ */

  const val MAX_ADDRESS_PART = 120
  const val MAX_GATE = 40
  const val MAX_FLOOR = 20
  /** Open Location Code: کدِ کامل (`8FW4V75V+8Q`) یا کوتاهِ محله‌ای (`V75V+8Q`)؛ فقط حروفِ الفبای کد */
  private val PLUS_CODE = Regex("^[23456789CFGHJMPQRVWX]{2,8}\\+[23456789CFGHJMPQRVWX]{0,3}$")
  private val POSTAL = Regex("^[0-9]{4,10}$")

  /**
   *  نشانیِ تحویلِ مشتری: هر بخش پاک‌سازی و سنجیده؛ همه خالی ⇒ برداشتنِ نشانی. Plus Code بزرگ و بی فاصله، کدِ پستی
   *  رقمِ لاتین. بی ردیفِ سابقه (مثلِ شمارهٔ دوم) — پول را عوض نمی‌کند. همان نشانی ⇒ همان دفتر (بی op).
   */
  fun setDeliveryAddress(d: ShopData, id: String, a: DeliveryAddress): DebtorEngine.Result {
    val c = d.debtors.find { it.id == id } ?: return DebtorEngine.Result.Failed(StrLedger.customerNotFound)
    if (!isActive(c)) return DebtorEngine.Result.Failed(StrLedger.customerMerged)
    val area = clean(a.area)
    val landmark = clean(a.landmark)
    val gate = clean(a.gate)
    val floor = clean(a.floor)
    val plus = ir.vil3ntec.tohid.latinDigits(a.plusCode).filterNot { it.isWhitespace() }.uppercase()
    val postal = ir.vil3ntec.tohid.latinDigits(a.postalCode).filterNot { it.isWhitespace() }
    if (area.length > MAX_ADDRESS_PART || landmark.length > MAX_ADDRESS_PART) return DebtorEngine.Result.Failed(StrLedger.addressPartTooLong(MAX_ADDRESS_PART))
    if (gate.length > MAX_GATE) return DebtorEngine.Result.Failed(StrLedger.gateTooLong(MAX_GATE))
    if (floor.length > MAX_FLOOR) return DebtorEngine.Result.Failed(StrLedger.floorTooLong(MAX_FLOOR))
    if (plus.isNotEmpty() && !PLUS_CODE.matches(plus)) return DebtorEngine.Result.Failed(StrLedger.plusCodeBad)
    if (postal.isNotEmpty() && !POSTAL.matches(postal)) return DebtorEngine.Result.Failed(StrLedger.postalDigitsOnly)
    val next = DeliveryAddress(area, landmark, gate, floor, plus, postal).takeIf { it != DeliveryAddress() }
    if (next == c.deliveryAddress) return DebtorEngine.Result.Ok(d, id)
    return DebtorEngine.Result.Ok(d.copy(debtors = d.debtors.map { if (it.id == id) it.copy(deliveryAddress = next) else it }), id)
  }

  /** یک سطرِ نشانی برای پرونده و پیک: «نشانه · ناحیه · دروازه · طبقه · Plus Code · کدِ پستی»؛ بی نشانی ⇒ "" */
  fun addressLine(a: DeliveryAddress?): String = if (a == null) "" else
    listOf(a.landmark, a.area, a.gate, a.floor, a.plusCode, a.postalCode).filter { it.isNotBlank() }.joinToString(" · ")

  /** همان سطرِ [addressLine] با پینِ مشتری (پنج رقمِ اعشار) در پایان */
  fun addressLineOf(c: Debtor): String =
    (listOf(addressLine(c.deliveryAddress)) + listOfNotNull(pinOf(c)?.let { PinText.short(it) })).filter { it.isNotBlank() }.joinToString(" · ")

  /**
   *  پینِ نشانیِ تحویل (CRM-09، `Debtor.deliveryPin`): هر دو یا هیچ؛ در بازه و نه (۰، ۰) (`AddressRules.validPin`)؛ شش رقمِ
   *  اعشار با همان گردِ سرور. هیچ ⇒ برداشتنِ پین. همان پین ⇒ همان دفتر (بی op). بی ردیفِ سابقه — پول را عوض نمی‌کند.
   */
  fun setDeliveryPin(d: ShopData, id: String, lat: Double?, lng: Double?): DebtorEngine.Result {
    val c = d.debtors.find { it.id == id } ?: return DebtorEngine.Result.Failed(StrLedger.customerNotFound)
    if (!isActive(c)) return DebtorEngine.Result.Failed(StrLedger.customerMerged)
    if ((lat == null) != (lng == null)) return DebtorEngine.Result.Failed(StrLedger.addressPinBad)
    val next = if (lat != null && lng != null) {
      if (!AddressRules.validPin(lat, lng)) return DebtorEngine.Result.Failed(StrLedger.addressPinBad)
      DeliveryPin(AddressRules.round6(lat), AddressRules.round6(lng))
    } else null
    if (next == c.deliveryPin) return DebtorEngine.Result.Ok(d, id)
    return DebtorEngine.Result.Ok(d.copy(debtors = d.debtors.map { if (it.id == id) it.copy(deliveryPin = next) else it }), id)
  }

  /** پینِ مشتری یا null */
  fun pinOf(c: Debtor?): GeoPin? = c?.deliveryPin?.let { GeoPin(it.lat, it.lng) }

  /** پین در کادرِ برگه: شش رقمِ اعشار (همان که ذخیره شده؛ دوباره خواندنش همان پین است) */
  fun pinText(c: Debtor?): String = c?.deliveryPin?.let { "${fixed6(it.lat)}, ${fixed6(it.lng)}" }.orEmpty()

  private fun fixed6(v: Double): String {
    val neg = v < 0
    val scaled = Math.round(kotlin.math.abs(v) * 1e6)
    val body = "${scaled / 1_000_000}.${(scaled % 1_000_000).toString().padStart(6, '0')}"
    return if (neg) "-$body" else body
  }

  /* ------------------------- رضایتِ پیامِ تبلیغاتی ------------------------- */

  fun consentText(v: Boolean?): String = when (v) { true -> "بله"; false -> "نه"; null -> "نپرسیده" }  // داده: برچسبِ درونِ یادداشتِ سابقه

  /**
   *  رضایت برای پیامِ تبلیغاتی (CRM-12). هر تغییر در دفترچهٔ ثبت با تاریخ و منبع
   *  (`source`: «حضوری»، «تلفنی»…) می‌ماند — همان سندِ رضایت. «بله» بی منبع پذیرفته
   *  نیست (سند ندارد)؛ «نه» و «نپرسیده» منبع نمی‌خواهند.
   */
  fun setMarketingConsent(
    d: ShopData,
    id: String,
    consent: Boolean?,
    source: String = "",
    today: String = ir.vil3ntec.tohid.todayIso(),
    now: Long = System.currentTimeMillis(),
    newId: () -> String = ::auditId,
  ): DebtorEngine.Result {
    val c = d.debtors.find { it.id == id } ?: return DebtorEngine.Result.Failed(StrLedger.customerNotFound)
    if (!isActive(c)) return DebtorEngine.Result.Failed(StrLedger.customerMerged)
    val from = clean(source).take(60)
    if (consent == true && from.isEmpty()) return DebtorEngine.Result.Failed(StrLedger.consentSourceNeeded)
    if (c.marketingConsent == consent) return DebtorEngine.Result.Ok(d, id)
    val trace = AuditEntry(
      id = newId(), type = "marketing_consent", date = today, refId = id, createdAt = now,
      notes = "رضایتِ «${c.name}» برای پیامِ تبلیغاتی: ${consentText(c.marketingConsent)} ⇐ ${consentText(consent)}" +  // داده: یادداشتِ سابقهٔ دفتر (ذخیره و همگام می‌شود)
        (if (from.isNotEmpty()) " — $from" else ""),
    )
    return DebtorEngine.Result.Ok(
      d.copy(
        debtors = d.debtors.map { if (it.id == id) it.copy(marketingConsent = consent) else it },
        auditLog = d.auditLog + trace,
      ),
      id = id,
    )
  }

  /**
   *  گیرندگانِ پیامِ تبلیغاتی: فقط مشتریِ فعال با رضایتِ **صریح** (`true`) و شماره‌ای
   *  که کلید دارد. «نپرسیده» یعنی نه. یادآوریِ بدهی تبلیغ نیست و از این‌جا نمی‌گذرد.
   */
  fun promoRecipients(d: ShopData): List<Debtor> =
    active(d).filter { it.marketingConsent == true && phones(it).any { p -> phoneKey(p) != null } }
}
