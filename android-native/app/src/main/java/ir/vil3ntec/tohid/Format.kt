package ir.vil3ntec.tohid

import ir.vil3ntec.tohid.core.i18n.Str

/**
 *  عددها.
 *
 *  رقم‌ها **لاتین** نوشته می‌شوند: 123 نه ۱۲۳. متنِ برنامه فارسی است ولی
 *  عدد لاتین؛ همان چیزی که در دکان روی ماشین‌حساب و روی خودِ اسکناس هم
 *  دیده می‌شود، و رقمی که کاربر روی صفحه‌کلید می‌زند هم همین است.
 *
 *  جداکنندهٔ هزارگان کاما است و اعشار نقطه — هر دو لاتین، تا عددِ روی
 *  فاکتورِ کاغذی و عددِ روی صفحه یکی باشند و کپی‌کردنش هم عدد بماند.
 *
 *  همه‌چیز از همین چند تابع می‌گذرد. هر جای برنامه که عدد نشان می‌دهد،
 *  یکی از این‌ها را صدا می‌زند؛ پس شکلِ عدد یک جا تعریف شده، نه صد جا.
 */

fun Int.fa(): String = toString()
fun Long.fa(): String = toString()

/** مبلغ — رُند شده، با جداکنندهٔ هزارگان. واحد (افغانی) را صدازننده می‌گذارد. */
fun money(value: Double): String {
  val n = if (value.isNaN() || value.isInfinite()) 0L else Math.round(value)
  val negative = n < 0
  val digits = kotlin.math.abs(n).toString()
  val out = StringBuilder()
  digits.forEachIndexed { i, c ->
    if (i > 0 && (digits.length - i) % 3 == 0) out.append(',')
    out.append(c)
  }
  return if (negative) "-$out" else out.toString()
}

/**
 *  قیمتِ واحد — مثلِ `money`، ولی اعشارِ واقعی (۳۳۳٫۳۳) گرد نمی‌شود تا «مقدار ×
 *  قیمت» با جمعِ ردیف بخواند (۳ × 333.33 = 1,000، نه ۳ × ۳۳۳). قیمتِ کامل همان `money`.
 */
fun unitMoney(value: Double): String {
  if (value.isNaN() || value.isInfinite()) return money(0.0)
  val cents = Math.round(value * 100)
  if (cents % 100 == 0L) return money(cents / 100.0)
  val a = kotlin.math.abs(cents)
  val out = money((a / 100).toDouble()) + "." + (a % 100).toString().padStart(2, '0')
  return if (cents < 0) "-$out" else out
}

/**
 * مقدار — کیلو و لیتر و گرم اعشار دارند، دانه ندارد. تا سه رقمِ اعشار،
 * بدونِ صفرهای اضافی؛ همان `formatCartQty` نسخهٔ وب.
 */
fun qty(value: Double): String {
  val rounded = Math.round(value * 1000) / 1000.0
  return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
  else rounded.toString().trimEnd('0').trimEnd('.')
}

/** عددِ ساده — سال و شمارهٔ فاکتور که پول نیستند و جداکننده نمی‌خواهند */
fun plain(value: Int): String = value.toString()

/**
 *  یک شمارِ روز به متن — «۱۲ روز»، «۳ ماه»، «۲ سال و ۴ ماه».
 *
 *  ماه ۳۰ روز و سال ۳۶۵ روز حساب می‌شود: اینجا حرفِ «چقدر شده» است، نه
 *  تاریخِ دقیق — و تاریخِ دقیق را همان کنارش می‌نویسیم.
 */
fun daysText(days: Long): String {
  val d = days.coerceAtLeast(0)
  return when {
    d < 1 -> Str.today
    d < 31 -> Str.days(d.fa())
    d < 365 -> Str.months((d / 30).fa())
    else -> {
      val years = d / 365
      val months = (d % 365) / 30
      if (months == 0L) Str.years(years.fa()) else Str.yearsMonths(years.fa(), months.fa())
    }
  }
}

/**
 *  «چقدر گذشته» — برای مدتِ عضویت و مدتِ قرض.
 *
 *  یک جا نوشته شده چون چند جای برنامه همین را می‌خواهند و اگر هر کدام
 *  خودش حساب می‌کرد، یکی «۲ ماه» می‌گفت و دیگری «۶۵ روز».
 */
fun spanText(from: Long, now: Long = System.currentTimeMillis()): String {
  if (from <= 0) return "—"
  return daysText((now - from) / 86_400_000L)
}

/**
 *  رقمِ فارسی و عربی به لاتین.
 *
 *  بعضی صفحه‌کلیدها رقمِ فارسی می‌فرستند و `toDouble` آن را نمی‌شناسد —
 *  عددی که کاربر دیده و نوشته نباید بی‌صدا صفر حساب شود. جداکنندهٔ
 *  اعشارِ عربی (`٫`) هم به نقطه تبدیل می‌شود.
 *
 *  یک جا نوشته شده تا همه‌جای برنامه یک‌شکل رفتار کند: کادرِ عدد، کادرِ
 *  تاریخ، جستجوی شمارهٔ فاکتور، و بارکدِ دستی.
 */
internal fun latinDigit(c: Char): Char =
  when (c) {
    in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')   // ۰..۹
    in '\u0660'..'\u0669' -> '0' + (c - '\u0660')   // ٠..٩
    '\u066B', '\u066C' -> '.'                       // ٫ و ٬
    else -> c
  }

fun latinDigits(text: String): String {
  val first = text.indexOfFirst { latinDigit(it) != it }
  if (first < 0) return text
  return buildString(text.length) {
    append(text, 0, first)
    for (i in first until text.length) append(latinDigit(text[i]))
  }
}

/**
 *  F0-06 — نامی که مشخصات به کار می‌برد؛ همان `latinDigits`. هر parseِ
 *  عددی (مبلغ، تعداد، درصد، بارکد، تلفن) اول از این می‌گذرد. یک نویسه به
 *  یک نویسه است، پس جای حرف‌ها در متن عوض نمی‌شود.
 */
fun normalizeDigits(text: String): String = latinDigits(text)

/**
 *  F0-06 — پالایشِ کادرِ عدد هنگامِ تایپ: اول رقمِ فارسی/عربی لاتین می‌شود،
 *  بعد فقط `0-9` و نقطه می‌ماند.
 *
 *  ⚠️ `isDigit()` تنها کافی نیست: «۵» را رقم می‌داند و نگه می‌دارد، ولی
 *  `toDoubleOrNull()` آن را نمی‌خواند و `?: 0.0` صفرش می‌کرد.
 */
fun numericInput(raw: String): String = normalizeDigits(raw).filter { it in '0'..'9' || it == '.' }

/**
 *  F0-06 — عددِ نوشته‌شده در کادر.
 *
 *  @return `null` یعنی «عدد نیست» (خالی هم `null` است). صدازننده کنارِ
 *    کادر خطا نشان می‌دهد — **هرگز** بی‌صدا صفرش نمی‌کند.
 */
fun parseNumber(text: String): Double? =
  normalizeDigits(text).trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it.isFinite() }

/** F0-06 — نوشته‌ای که خالی نیست ولی عدد هم نیست: کادر باید خطا نشان دهد */
fun numberInvalid(text: String): Boolean = text.isNotBlank() && parseNumber(text) == null
