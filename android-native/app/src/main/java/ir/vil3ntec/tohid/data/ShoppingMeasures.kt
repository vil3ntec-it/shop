package ir.vil3ntec.tohid.data

// Stored product unit identifiers are independent of the UI language.
internal fun isCarton(name: String) = name.trim().lowercase() in setOf("کارتن", "کارتون", "کارټن", "carton")  // داده: نام واحد ذخیره‌شدهٔ کالا

internal fun sameShoppingUnit(name: String, base: String) =
  name == base || (isCarton(name) && isCarton(base)) || (name == "کیلوگرم" && base == "کیلو")  // داده: نام واحد ذخیره‌شدهٔ کالا

// A zero factor means the user must specify the conversion for this product.
internal fun shoppingFactor(name: String, base: String): Long = when {
  name == "گرم" && base in listOf("کیلو", "کیلوگرم") -> 1L  // داده: نام واحد ذخیره‌شدهٔ کالا
  name == "کیلوگرم" && base == "گرم" -> 1000000L  // داده: نام واحد ذخیره‌شدهٔ کالا
  name == "لیتر" && base == "میلی‌لیتر" -> 1000000L  // داده: نام واحد ذخیره‌شدهٔ کالا
  name == "میلی‌لیتر" && base == "لیتر" -> 1L  // داده: نام واحد ذخیره‌شدهٔ کالا
  name == "عدد" && base == "دانه" -> 1000L  // داده: نام واحد ذخیره‌شدهٔ کالا
  else -> 0L
}
