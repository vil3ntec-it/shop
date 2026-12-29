package ir.vil3ntec.tohid

import ir.vil3ntec.tohid.core.calendar.LunarHijri
import ir.vil3ntec.tohid.core.calendar.SolarHijri
import ir.vil3ntec.tohid.core.text.LocaleFormat

/**
 *  سیم‌کشیِ `core/text` و `core/calendar` به صفحه و فاکتور (LOC-01، ‎-05، ‎-07، ‎-09).
 *
 *  همه‌اش تابعِ خالص است (بی Context، بی Compose) تا آزمونِ واحد مستقیم
 *  بسنجدش. انتخابِ دکان در `LocaleChoice` نگه داشته می‌شود.
 *
 *  ⛔ دادهٔ ذخیره‌شده همیشه ASCII است. رقمِ فارسیِ **صفحه** از ویژگیِ `ss01`ِ
 *  فونتِ وزیرمتن می‌آید (همان رقمِ لاتین، با شکلِ ۱۲۳)، نه از عوض‌کردنِ متن —
 *  `money()` و `qty()` و `formatDate()` در یادداشتِ سابقه، CSV و کادرهای
 *  ویرایش هم به کار می‌روند و نباید رقمِ فارسی در آن‌ها بنشیند. فقط فاکتورِ
 *  چاپی (تصویری که خودمان می‌کشیم) متنِ رقم‌فارسی می‌سازد.
 */
object LocaleText {

  const val MONTHS_DARI = "fa"
  const val MONTHS_PASHTO = "ps"

  /** هر مقدارِ ناشناخته ⇒ رقمِ لاتین، یعنی رفتارِ امروز */
  fun digitsOf(value: String?): String =
    if (value == LocaleFormat.DIGITS_FA) LocaleFormat.DIGITS_FA else LocaleFormat.DIGITS_LATN

  /** هر مقدارِ ناشناخته ⇒ دری، یعنی رفتارِ امروز */
  fun monthsOf(value: String?): String = if (value == MONTHS_PASHTO) MONTHS_PASHTO else MONTHS_DARI

  /** نامِ دوازده ماهِ خورشیدی به زبانِ انتخاب‌شده */
  fun monthNames(lang: String): List<String> =
    if (lang == MONTHS_PASHTO) SolarHijri.MONTHS_PS else SolarHijri.MONTHS_FA

  /**
   *  ویژگیِ فونت برای رقمِ صفحه. `ss01`ِ وزیرمتن فقط ۰-۹ و ٠-٩ را به ۰-۹
   *  می‌کشد (با fontTools سنجیده شد؛ هیچ نویسهٔ دیگری در آن نیست). لاتین ⇒ null،
   *  یعنی همان سبکِ امروز بی هیچ تغییری.
   */
  fun fontFeatures(digits: String): String? = if (digits == LocaleFormat.DIGITS_FA) "ss01" else null

  /* ------------------------------ فاکتورِ چاپی ------------------------------ */

  /** عدد یا مبلغ بی نماد — در حالتِ لاتین دقیقاً همان `money()` */
  fun amount(value: Double, digits: String): String =
    LocaleFormat.formatAfghani(value, LocaleFormat.SYMBOL_NONE, digits)

  /**
   *  قیمتِ واحد بی نماد — مثلِ `amount`، ولی اعشارِ واقعی (۳۳۳٫۳۳، قلمِ تخفیفِ خودکار)
   *  با دو رقم (`unitMoney`) تا «مقدار × قیمت» با جمعِ قلم بخواند. عددِ کامل همان `amount`.
   */
  fun unitAmount(value: Double, digits: String): String {
    if (value.isNaN() || value.isInfinite() || Math.round(value * 100) % 100 == 0L) return amount(value, digits)
    val text = LocaleFormat.displayDigits(unitMoney(value), digits)
    return if (digits == LocaleFormat.DIGITS_FA) text.replace(',', '٬').replace('.', '٫') else text
  }

  /** نمادِ پول (LOC-07): «؋» یا «افغانی»؛ هر مقدارِ ناشناخته ⇒ «افغانی»، یعنی رفتارِ امروز */
  fun symbolOf(value: String?): String =
    if (value == LocaleFormat.SYMBOL_SIGN) LocaleFormat.SYMBOL_SIGN else LocaleFormat.SYMBOL_WORD

  /** مبلغ با نماد — با رقمِ لاتین و «افغانی» دقیقاً همان `"${money(x)} افغانی"` ِ امروز */
  fun afghani(value: Double, digits: String, symbol: String = LocaleFormat.SYMBOL_WORD): String =
    LocaleFormat.formatAfghani(value, symbolOf(symbol), digits)

  /** متنی که رقم دارد (شمارهٔ فاکتور، ساعت) */
  fun digitsIn(text: String, digits: String): String = LocaleFormat.displayDigits(text, digits)

  /** تاریخِ خورشیدیِ عددی: `1405/07/22` یا `۱۴۰۵/۰۷/۲۲` */
  fun date(iso: String, digits: String): String = LocaleFormat.displayDigits(formatDate(iso), digits)

  /** جابه‌جاییِ تقویمِ قمری به روز (دیدنِ هلال): فقط −۲ تا +۲؛ هر چیزِ دیگر ۰ */
  const val LUNAR_ADJUST_MAX = 2

  fun lunarAdjustOf(value: Int?): Int = if (value != null && value in -LUNAR_ADJUST_MAX..LUNAR_ADJUST_MAX) value else 0

  /**
   *  تاریخِ قمری برای سند (LOC-01): `2 جمادی‌الاول 1448` یا `۲ جمادی‌الاول ۱۴۴۸`، با
   *  جابه‌جاییِ دکان؛ تاریخِ نادرست ⇒ null (چیزی چاپ نمی‌شود، نه خودِ رشتهٔ میلادی).
   */
  fun lunar(iso: String, digits: String, adjust: Int = 0): String? {
    val a = lunarAdjustOf(adjust)
    if (LunarHijri.toLunar(iso, a) == null) return null
    return LunarHijri.formatLong(iso, digitsOf(digits), a)
  }

  /* --------------------------------- تلفن --------------------------------- */

  /**
   *  تلفن به شکلِ ذخیره (LOC-09): شمارهٔ درست ⇒ ‎+93 و نُه رقم (یا E.164ِ کشورِ
   *  دیگر)، پیش‌شماره به اپراتور نگاشت نمی‌شود. چیزی که شماره نیست — کوتاه،
   *  ناقص، با حرف — **گم نمی‌شود**: همان‌طور که نوشته شده (با رقمِ ASCII) می‌ماند.
   */
  fun phoneForSave(raw: String): String {
    val t = raw.trim()
    if (t.isEmpty()) return ""
    return LocaleFormat.normalizePhone(t) ?: LocaleFormat.asciiDigits(t)
  }

  /**
   *  نمایشِ تلفن: ‎+93 7X XXX XXXX. نشانهٔ LRM اول می‌آید، وگرنه در صفحهٔ
   *  راست‌به‌چپ «+» به تهِ شماره می‌پرد (‎93…+). مقدارِ قدیمی (07…) همان‌طور
   *  که هست نشان داده می‌شود.
   */
  fun phoneDisplay(phone: String): String =
    if (phone.startsWith("+")) "‎" + LocaleFormat.formatPhone(phone) else phone

  /**
   *  جست‌وجوی تلفن. شرطِ اول همان `phone.contains(query)` ِ امروز است، پس
   *  هر چه امروز پیدا می‌شود باز پیدا می‌شود؛ بعد، شمارهٔ ذخیره‌شده با ‎+93
   *  با «07…» ِ عادتی و رقمِ فارسی هم پیدا می‌شود.
   */
  fun phoneMatches(phone: String, query: String): Boolean = PhoneQuery(query).matches(phone)

  /** Normalize the query once for an entire contacts list. */
  class PhoneQuery(private val query: String) {
    private val digits = LocaleFormat.asciiDigits(query).filter { it in '0'..'9' }
    fun matches(phone: String): Boolean {
      if (phone.contains(query)) return true
      if (digits.isEmpty()) return false
      if (phone.all { it in '0'..'9' }) return digits != query && phone.contains(digits)
      if (phone.startsWith("+93") && (3 until phone.length).all { phone[it] in '0'..'9' }) {
        if (phone.contains(digits)) return true
        return digits[0] == '0' && phone.regionMatches(3, digits, 1, digits.length - 1)
      }
      val p = LocaleFormat.asciiDigits(phone).filter { it in '0'..'9' }
      return p.contains(digits) || (phone.startsWith("+93") && ("0" + p.removePrefix("93")).contains(digits))
    }
  }
}
