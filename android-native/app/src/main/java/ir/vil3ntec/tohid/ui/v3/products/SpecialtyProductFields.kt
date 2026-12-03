package ir.vil3ntec.tohid.ui.v3.products

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import ir.vil3ntec.tohid.core.i18n.BusinessFieldLabels
import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.core.i18n.StrNewProduct
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.data.BusinessProducts
import ir.vil3ntec.tohid.ui.v3.*
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Field
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Problem

@Composable
internal fun SpecialtyProductFields(type: String, row: ProductRowDraft, errors: Map<Field, Problem>, hooks: FieldHooks, openingStock: Boolean) {
  val focus = LocalFocusManager.current
  val next = { focus.moveFocus(FocusDirection.Next); Unit }
  val fields = BusinessProducts.fields(type)
  V3FieldGrid { width, _ ->
    val cell = Modifier.width(width)
    val phone = type == "mobile"
    val label = when (type) {
      "mobile" -> StrBusiness.phoneModel
      "auto_parts" -> StrBusiness.partName
      else -> StrProducts.name
    }
    V3TextField(if (phone) row.businessFields["model"].orEmpty().ifBlank { row.name } else row.name,
      { value -> hooks.onChange { draft ->
        if (phone) draft.copy(name = value, businessFields = draft.businessFields + ("model" to value))
        else draft.copy(name = value)
      } }, label, cell.field(Field.NAME, hooks), required = true, error = errors[Field.NAME]?.let(::problemText), onImeAction = next)
    for ((key, fieldLabel) in fields) {
      if (phone && key == "model") continue
      val kind = when (key) {
        "price" -> V3FieldKind.MONEY
        "perCarton", "imei", "year" -> V3FieldKind.NUMBER
        else -> V3FieldKind.TEXT
      }
      V3TextField(row.businessFields[key].orEmpty(), { value ->
        hooks.onChange { it.copy(businessFields = it.businessFields + (key to value.take(100))) }
      }, BusinessFieldLabels.of(fieldLabel), cell, kind = kind, onImeAction = next)
    }
    V3TextField(row.purchase, { v -> hooks.onChange { it.copy(purchase = v) } }, StrProducts.purchasePrice,
      cell.field(Field.PURCHASE, hooks), kind = V3FieldKind.MONEY, error = errors[Field.PURCHASE]?.let(::problemText), onImeAction = next)
    V3TextField(row.sale, { v -> hooks.onChange { it.copy(sale = v) } }, StrProducts.salePrice,
      cell.field(Field.SALE, hooks), kind = V3FieldKind.MONEY, required = true, error = errors[Field.SALE]?.let(::problemText), onImeAction = next)
    if (openingStock) V3TextField(row.stock, { v -> hooks.onChange { it.copy(stock = v) } }, StrNewProduct.stock,
      cell.field(Field.STOCK, hooks), kind = V3FieldKind.NUMBER, error = errors[Field.STOCK]?.let(::problemText), onImeAction = next)
  }
}
