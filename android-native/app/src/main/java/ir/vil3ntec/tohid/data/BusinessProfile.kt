package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.core.i18n.StrProducts

/** Presentation and stock capabilities only. Shop IDs, including two of the same type, own all data. */
enum class BusinessProfile(val key: String, val datedStock: Boolean, val cartons: Boolean, val scene: String) {
  RETAIL("retail", true, true, "storefront"),
  WHOLESALE("wholesale", true, true, "delivery"),
  MOBILE("mobile", false, false, "devices"),
  AUTO_PARTS("auto_parts", false, true, "inventory");

  val title: String get() = when (this) {
    RETAIL -> StrBusiness.retail
    WHOLESALE -> StrBusiness.wholesale
    MOBILE -> StrBusiness.mobile
    AUTO_PARTS -> StrBusiness.autoParts
  }
  val description: String get() = when (this) {
    RETAIL -> StrBusiness.retailDescription
    WHOLESALE -> StrBusiness.wholesaleDescription
    MOBILE -> StrBusiness.phoneDescription
    AUTO_PARTS -> StrBusiness.partsDescription
  }
  val catalogTitle: String get() = when (this) {
    MOBILE -> StrBusiness.handsets
    AUTO_PARTS -> StrBusiness.parts
    else -> StrProducts.listTitle
  }
  fun searchHint(default: String): String = when (this) {
    MOBILE -> StrBusiness.phoneSearch
    AUTO_PARTS -> StrBusiness.partSearch
    else -> default
  }

  val newItem: String get() = when (this) {
    MOBILE -> StrBusiness.newPhone
    AUTO_PARTS -> StrBusiness.newPart
    WHOLESALE -> StrBusiness.newWholesale
    RETAIL -> StrProducts.newProduct
  }
  companion object {
    // Server-defined trades can only reuse a shipped profile. Never interpret code or paths.
    private val extension = Regex("[a-z_]+[.][a-z][a-z0-9_-]{0,47}")
    fun supported(key: String): BusinessProfile? {
      val template = if (extension.matches(key)) key.substringBefore('.') else key
      return entries.firstOrNull { it.key == template }
    }
    fun current(context: android.content.Context) = of(BusinessDesks.type(context))
    fun of(key: String) = supported(key) ?: RETAIL
  }
}
