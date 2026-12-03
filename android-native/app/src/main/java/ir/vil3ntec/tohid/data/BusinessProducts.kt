package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.product.ProductInfo
import ir.vil3ntec.tohid.core.product.ShelfLocation

/** Business-specific inputs are saved through the ordinary product, pricing and search fields. */
object BusinessProducts {
  private val phone by lazy { linkedMapOf("brand" to "برند", "model" to "مدل گوشی", "imei" to "IMEI", "serial" to "شماره سریال", "specs" to "مشخصات گوشی", "warranty" to "گارانتی", "condition" to "وضعیت نو یا دست‌دوم") }
  private val parts by lazy { linkedMapOf("part" to "شماره فنی قطعه", "brand" to "برند قطعه", "model" to "مدل موتر", "year" to "سال ساخت موتر", "fit" to "مدل‌های سازگار", "shelf" to "موقعیت انبار") }
  private val wholesale by lazy { linkedMapOf("price" to "قیمت عمده", "perCarton" to "تعداد در کارتن") }
  fun fields(type: String): Map<String, String> = when(type) {
    "mobile" -> phone
    "auto_parts" -> parts
    "wholesale" -> wholesale
    else -> emptyMap()
  }

  fun digits(value: String): String = value.trim().map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
  fun validImei(value: String): Boolean {
    val n = digits(value)
    if (n.length != 15 || n.any { it !in '0'..'9' } || n.all { it == '0' }) return false
    val sum = n.mapIndexed { index, c ->
      val digit = c.digitToInt()
      val doubled = digit * 2
      if (index % 2 == 0) digit else doubled / 10 + doubled % 10
    }.sum()
    return sum % 10 == 0
  }

  fun problem(type: String, values: Map<String, String>): String? {
    val imei = values["imei"].orEmpty()
    if (type == "mobile" && imei.isNotBlank() && !validImei(imei)) return "IMEI باید ۱۵ رقم معتبر داشته باشد."
    if (type == "wholesale") {
      val raw = values["price"].orEmpty()
      if (raw.isNotBlank() && digits(raw).toDoubleOrNull()?.let { it.isFinite() && it >= 0 } != true) return "قیمت عمده معتبر نیست."
      val pack = values["perCarton"].orEmpty()
      if (pack.isNotBlank() && digits(pack).toIntOrNull()?.let { it in 1..1000000 } != true) return "تعداد در کارتن باید یک عدد صحیح مثبت باشد."
    }
    return null
  }

  fun apply(base: WarehouseEngine.ProductDraft, type: String, values: Map<String,String>): WarehouseEngine.ProductDraft {
    val entries = values.filter { it.key in fields(type) && it.value.isNotBlank() }.mapValues { it.value.trim() }
    if (entries.isEmpty()) return base
    if (type == "wholesale") {
      val carton = entries["perCarton"]?.let(::digits)?.toIntOrNull()
      return base.copy(wholesalePrice = entries["price"]?.let(::digits)?.toDoubleOrNull(),
        saleUnit = if (carton != null) "کارتن" else base.saleUnit, unitFactor = carton?.toDouble() ?: base.unitFactor)
    }
    val imei = entries["imei"]?.let(::digits)
    val serial = entries["serial"]
    val sku = entries["part"] ?: imei ?: serial.orEmpty()
    val custom = entries.filterKeys { it !in setOf("brand","shelf","part") }.map { (key,value) ->
      fields(type).getValue(key) to (if (key == "imei") imei.orEmpty() else value)
    }
    return base.copy(
      brand = entries["brand"],
      barcodes = (listOfNotNull(base.barcode.takeIf { it.isNotBlank() }, imei, serial)).distinct(),
      info = ProductInfo(sku = sku, location = ShelfLocation(shelf = entries["shelf"].orEmpty()), custom = custom,
        keywords = listOfNotNull(entries["model"], entries["year"], entries["fit"], entries["part"], imei, serial)),
    )
  }
}
