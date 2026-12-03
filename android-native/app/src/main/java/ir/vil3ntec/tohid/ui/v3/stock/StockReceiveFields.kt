package ir.vil3ntec.tohid.ui.v3.stock

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.Jalali
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.v3.V3FieldGrid
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3TextField
import ir.vil3ntec.tohid.ui.v3.products.ChoiceDropdown

@Composable
internal fun StockReceiveFields(
  data: ShopData,
  form: EntryForm,
  onForm: (EntryForm) -> Unit,
  errors: Map<EntryField, String>,
  salePriceField: (@Composable (Modifier) -> Unit)?,
  quantityFocus: FocusRequester,
) {
  val type = ir.vil3ntec.tohid.data.BusinessDesks.type(androidx.compose.ui.platform.LocalContext.current)
  val profile = ir.vil3ntec.tohid.data.BusinessProfile.of(type)
  val unit = form.unit
  val modes = listOf(StrStock.modeCartons, StrStock.modeUnits)
  val equals = form.amount.takeIf { it > 0 }?.let { StrStock.equalsUnits(listOf(qty(it), unit).filter { part -> part.isNotBlank() }.joinToString(" ")) }
  Spacer(Modifier.height(8.dp))
  V3FieldGrid { cellWidth, textWidth ->
    val cell = Modifier.width(cellWidth)
    val full = Modifier.width(textWidth)
    if (profile.cartons || form.cartonMode) ChoiceDropdown(StrStock.countMode, if (form.cartonMode) modes.first() else modes.last(), modes,
      { mode -> onForm(form.copy(cartonMode = mode == modes.first())) }, if (data.productUnits.isEmpty()) full else cell)
    if (profile.cartons && data.productUnits.isNotEmpty()) {
      ChoiceDropdown(StrStock.unitField, unit, data.productUnits, { onForm(form.copy(unit = it)) }, cell)
    }
    if (form.cartonMode) {
      V3TextField(form.cartons, { onForm(form.copy(cartons = it)) }, StrStock.cartonCount, cell.focusRequester(quantityFocus),
        kind = V3FieldKind.NUMBER, error = errors[EntryField.QUANTITY])
      V3TextField(form.perCarton, { onForm(form.copy(perCarton = it)) }, StrStock.perCarton, cell,
        kind = V3FieldKind.NUMBER, suffix = unit.ifBlank { null }, helper = equals)
    } else {
      V3TextField(form.units, { onForm(form.copy(units = it)) }, StrStock.unitCount, (if (salePriceField == null) cell else full).focusRequester(quantityFocus),
        kind = V3FieldKind.NUMBER, suffix = unit.ifBlank { null }, error = errors[EntryField.QUANTITY], required = true)
    }
    V3TextField(form.price, { onForm(form.copy(price = it)) }, StrStock.priceField, if (form.cartonMode && salePriceField == null) full else cell,
      kind = V3FieldKind.MONEY, required = true, error = errors[EntryField.PRICE], helper = form.total?.let { StrStock.total(money(it)) })
    salePriceField?.invoke(cell)
    if (profile.datedStock) {
      DateText(form.made, { onForm(form.copy(made = it)) }, StrStock.made, errors[EntryField.MADE], cell)
      DateText(form.expiry, { onForm(form.copy(expiry = it)) }, StrStock.expiry, errors[EntryField.EXPIRY], cell)
      V3TextField(form.batch, { onForm(form.copy(batch = it)) }, StrStock.batch, cell)
    }
    V3TextField(form.notes, { onForm(form.copy(notes = it)) }, StrStock.notes, cell, imeAction = ImeAction.Done, singleLine = false)
  }
}

/** تاریخِ اختیاریِ محموله: خورشیدی یا میلادی؛ تاریخِ خوانده‌شده زیرِ کادر */
@Composable
private fun DateText(value: String, onValue: (String) -> Unit, label: String, error: String?, modifier: Modifier) {
  val parsed = value.takeIf { it.isNotBlank() }?.let { Jalali.parseTyped(it) }
  V3TextField(
    value, onValue, label, modifier,
    kind = V3FieldKind.DATE,
    placeholder = StrStock.datePlaceholder,
    helper = parsed?.let(::formatDate) ?: StrStock.dateHelper,
    error = error,
  )
}
