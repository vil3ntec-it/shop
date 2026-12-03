package ir.vil3ntec.tohid.ui.v3.products

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Modifier
import ir.vil3ntec.tohid.core.i18n.StrNewProduct
import ir.vil3ntec.tohid.data.ExpiryEngine
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3TextField
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Field
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Problem

/** تاریخِ جمع‌وجور: فقط رقم (صفحه‌کلیدِ عددی)، «۱۴۰۵/۰۸/۲۴» با جداکنندهٔ خودکار؛ نمونهٔ کادر تاریخِ امروز است */
@Composable
internal fun DateBox(
  value: String,
  onValue: (String) -> Unit,
  label: String,
  f: Field,
  errors: Map<Field, Problem>,
  hooks: FieldHooks,
  today: String,
  modifier: Modifier,
  helper: String? = null,
) {
  V3TextField(
    value, { v -> onValue(NewProductStock.dateDigits(v)) }, label, modifier.field(f, hooks),
    kind = V3FieldKind.DATE, placeholder = formatDate(today), helper = helper,
    imeAction = if (f == Field.EXPIRY) ImeAction.Done else ImeAction.Next,
    onImeAction = if (f == Field.MADE) ({ hooks.focus(Field.EXPIRY).requestFocus() }) else null,
    error = errors[f]?.let(::problemText), mask = DateMask,
  )
}

/** زیرِ «تاریخِ انقضا»: چند روز مانده، «نزدیکِ انقضا» (همان مرزِ هشدار) یا «گذشته» */
internal fun expiryNote(row: ProductRowDraft, today: String): String? {
  val days = NewProductStock.expiryDays(row, today) ?: return null
  return when {
    days < 0 -> StrNewProduct.alreadyExpired
    days == 0L -> StrNewProduct.expiresToday
    days <= ExpiryEngine.nearDays -> StrNewProduct.nearExpiry(days)
    else -> StrNewProduct.daysLeft(days)
  }
}
