package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.core.product.ProductInfo

/** Business-specific inputs are saved through the ordinary product, pricing and search fields. */
object BusinessProducts {
  private val phone by lazy { linkedMapOf("brand" to "برند", "model" to "مدل گوشی", "imei" to "IMEI", "serial" to "شماره سریال", "specs" to "مشخصات گوشی", "warranty" to "گارانتی", "condition" to "وضعیت نو یا دست‌دوم") } // داده: stable catalog key persisted in existing ledgers
  private val parts by lazy { linkedMapOf("part" to "شماره فنی قطعه", "brand" to "برند قطعه", "model" to "مدل موتر", "year" to "سال ساخت موتر", "fit" to "مدل‌های سازگار", "shelf" to "موقعیت انبار") } // داده: stable catalog key persisted in existing ledgers
  private val wholesale by lazy { linkedMapOf("price" to "قیمت عمده", "perCarton" to "تعداد در کارتن") } // داده: stable catalog key persisted in existing ledgers
  fun fields(type: String): Map<String, String> = when(type) {
    "mobile" -> phone
    "auto_parts" -> parts
    "wholesale" -> wholesale
    else -> emptyMap()
  }

  fun digits(value: String): String = value.trim().map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
  fun matchesAttributes(p: Product, term: String): Boolean =
    p.sku?.contains(term, ignoreCase = true) == true ||
      p.brand?.contains(term, ignoreCase = true) == true ||
      p.keywords.orEmpty().any { it.contains(term, ignoreCase = true) } ||
      p.shelf?.contains(term, ignoreCase = true) == true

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
    if (type == "mobile" && imei.isNotBlank() && !validImei(imei)) return StrBusiness.badImei
    val year = values["year"].orEmpty()
    if (type == "auto_parts" && year.isNotBlank() && !digits(year).matches(Regex("[0-9]{4}"))) return StrBusiness.badYear
    if (type == "wholesale") {
      val raw = values["price"].orEmpty()
      if (raw.isNotBlank() && digits(raw).toDoubleOrNull()?.let { it.isFinite() && it >= 0 } != true) return StrBusiness.badPrice
      val pack = values["perCarton"].orEmpty()
      if (pack.isNotBlank() && digits(pack).toIntOrNull()?.let { it in 1..1000000 } != true) return StrBusiness.badCarton
    }
    return null
  }

  fun existing(product: Product, type: String): Map<String, String> {
    val custom = product.customFields.orEmpty()
    return fields(type).mapValues { (key, label) -> when (key) {
      "brand" -> product.brand.orEmpty()
      "part" -> product.sku.orEmpty()
      "shelf" -> product.shelf.orEmpty()
      "price" -> product.wholesalePrice.takeIf { it > 0 }?.toString().orEmpty()
      "perCarton" -> if (product.saleUnit == "کارتن") product.unitFactor.toLong().toString() else "" // داده: stable catalog key persisted in existing ledgers
      else -> custom[label].orEmpty()
    } }
  }

  fun apply(base: WarehouseEngine.ProductDraft, type: String, values: Map<String,String>, original: Product? = null): WarehouseEngine.ProductDraft {
    if (type == "retail" || (original != null && values == existing(original, type))) return base
    val entries = values.filter { it.key in fields(type) && it.value.isNotBlank() }.mapValues { it.value.trim() }
    if (entries.isEmpty() && original == null) return base
    if (type == "wholesale") {
      val carton = entries["perCarton"]?.let(::digits)?.toIntOrNull()
      return base.copy(wholesalePrice = entries["price"]?.let(::digits)?.toDoubleOrNull() ?: 0.0,
        saleUnit = if (carton != null) "کارتن" else if (original?.saleUnit == "کارتن") "" else base.saleUnit, // داده: stored carton unit
        unitFactor = carton?.toDouble() ?: base.unitFactor.takeUnless { original?.saleUnit == "کارتن" }) // داده: stable catalog key persisted in existing ledgers
    }
    val imei = entries["imei"]?.let(::digits)
    val serial = entries["serial"]
    val sku = entries["part"] ?: imei ?: serial.orEmpty()
    val custom = entries.filterKeys { it !in setOf("brand","shelf","part") }.map { (key,value) ->
      fields(type).getValue(key) to (if (key == "imei") imei.orEmpty() else value)
    }
    val previous = original?.let { existing(it, type) }.orEmpty()
    val info = original?.let(ProductInfoMap::of) ?: ProductInfo()
    val previousCodes = listOfNotNull(previous["imei"], previous["serial"])
    val previousWords = previous.filterKeys { it in setOf("model", "year", "fit", "part", "imei", "serial") }.values
    val identifier = imei ?: serial
    val oldIdentifier = previous["imei"]?.takeIf { it.isNotBlank() } ?: previous["serial"]?.takeIf { it.isNotBlank() }
    val phoneName = if (type == "mobile") {
      val name = (oldIdentifier?.let { base.name.removeSuffix(" · " + it) } ?: base.name).trim()
      if (identifier == null || name.endsWith(" · " + identifier)) name else name + " · " + identifier
    } else base.name
    return base.copy(
      name = phoneName,
      brand = entries["brand"].orEmpty(),
      barcodes = ((original?.barcodes.orEmpty() - previousCodes.toSet()) + listOfNotNull(base.barcode.takeIf { it.isNotBlank() && it !in previousCodes }, imei, serial)).distinct(),
      info = info.copy(sku = sku, serialTracked = info.serialTracked || (type == "mobile" && (imei != null || serial != null)), location = if (type == "auto_parts") info.location.copy(shelf = entries["shelf"].orEmpty()) else info.location,
        custom = info.custom.filterNot { it.first in fields(type).values } + custom,
        keywords = ((info.keywords - previousWords.toSet()) + listOfNotNull(entries["model"], entries["year"], entries["fit"], entries["part"], imei, serial)).distinct()),
    )
  }
}
