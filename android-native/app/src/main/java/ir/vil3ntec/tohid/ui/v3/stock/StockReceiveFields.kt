package ir.vil3ntec.tohid.ui.v3.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.Jalali
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.V3Card
import ir.vil3ntec.tohid.ui.v3.V3Chip
import ir.vil3ntec.tohid.ui.v3.V3ChipRow
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3ListRow
import ir.vil3ntec.tohid.ui.v3.V3Segmented
import ir.vil3ntec.tohid.ui.v3.V3TextField
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.V3Collapse

@Composable
internal fun StockReceiveFields(
  data: ShopData,
  form: EntryForm,
  onForm: (EntryForm) -> Unit,
  errors: Map<EntryField, String>,
) {
  val unit = form.unit
  Spacer(Modifier.height(16.dp))
  V3Segmented(listOf(StrStock.modeCartons, StrStock.modeUnits), if (form.cartonMode) 0 else 1, { onForm(form.copy(cartonMode = it == 0)) })
  Spacer(Modifier.height(12.dp))
  val equals = form.amount.takeIf { it > 0 }?.let { StrStock.equalsUnits(listOf(qty(it), unit).filter { s -> s.isNotBlank() }.joinToString(" ")) }
  if (form.cartonMode) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      V3TextField(form.cartons, { onForm(form.copy(cartons = it)) }, StrStock.cartonCount, Modifier.weight(1f), kind = V3FieldKind.NUMBER, error = errors[EntryField.QUANTITY])
      V3TextField(form.perCarton, { onForm(form.copy(perCarton = it)) }, StrStock.perCarton, Modifier.weight(1f), kind = V3FieldKind.NUMBER, suffix = unit.ifBlank { null }, helper = equals)
    }
  } else {
    V3TextField(form.units, { onForm(form.copy(units = it)) }, StrStock.unitCount, Modifier.fillMaxWidth(), kind = V3FieldKind.NUMBER, suffix = unit.ifBlank { null }, error = errors[EntryField.QUANTITY], required = true)
  }
  Spacer(Modifier.height(12.dp))
  V3TextField(
    form.price, { onForm(form.copy(price = it)) }, StrStock.priceField, Modifier.fillMaxWidth(),
    kind = V3FieldKind.MONEY, required = true, error = errors[EntryField.PRICE],
    helper = form.total?.let { StrStock.total(money(it)) },
  )
  Spacer(Modifier.height(12.dp))
  var details by rememberSaveable { mutableStateOf(form.expiry.isNotBlank() || form.batch.isNotBlank() || errors.containsKey(EntryField.EXPIRY) || errors.containsKey(EntryField.MADE)) }
  if (errors.containsKey(EntryField.EXPIRY) || errors.containsKey(EntryField.MADE)) details = true
  V3Card(padding = PaddingValues(0.dp)) {
    V3ListRow(
      title = StrStock.details,
      icon = Icons.AutoMirrored.Outlined.ListAlt,
      chevron = false,
      trailing = { Icon(if (details) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null) },
      onClick = { details = !details },
    )
  }
  V3Collapse(details) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      DateText(form.expiry, { onForm(form.copy(expiry = it)) }, StrStock.expiry, errors[EntryField.EXPIRY])
      V3TextField(form.batch, { onForm(form.copy(batch = it)) }, StrStock.batch, Modifier.fillMaxWidth())
      DateText(form.made, { onForm(form.copy(made = it)) }, StrStock.made, errors[EntryField.MADE])
      V3TextField(form.notes, { onForm(form.copy(notes = it)) }, StrStock.notes, Modifier.fillMaxWidth(), singleLine = false)
      if (data.productUnits.isNotEmpty()) {
        Text(StrStock.unitField, style = V3Type.subhead, color = PhoneV3.colors.inkMuted)
        V3ChipRow(contentPadding = PaddingValues(0.dp)) {
          data.productUnits.forEach { u -> V3Chip(u, selected = form.unit == u, onClick = { onForm(form.copy(unit = u)) }) }
        }
      }
    }
  }
}

/** تاریخِ اختیاریِ محموله: خورشیدی یا میلادی؛ تاریخِ خوانده‌شده زیرِ کادر */
@Composable
private fun DateText(value: String, onValue: (String) -> Unit, label: String, error: String?) {
  val parsed = value.takeIf { it.isNotBlank() }?.let { Jalali.parseTyped(it) }
  V3TextField(
    value, onValue, label, Modifier.fillMaxWidth(),
    kind = V3FieldKind.DATE,
    placeholder = StrStock.datePlaceholder,
    helper = parsed?.let(::formatDate) ?: StrStock.dateHelper,
    error = error,
  )
}
