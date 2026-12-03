package ir.vil3ntec.tohid.ui.v3.products

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ir.vil3ntec.tohid.core.i18n.BusinessFieldLabels
import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3TextField

@Composable
internal fun BusinessProductField(key: String, label: String, value: String, modifier: Modifier, next: () -> Unit, change: (String) -> Unit) {
  if (key == "condition") {
    val options = listOf(StrBusiness.newHandset, StrBusiness.used)
    ChoiceDropdown(StrBusiness.condition, value, (options + listOf(value).filter { it.isNotBlank() }).distinct(), change, modifier)
    return
  }
  val kind = when (key) {
    "price" -> V3FieldKind.MONEY
    "perCarton", "imei", "year" -> V3FieldKind.NUMBER
    else -> V3FieldKind.TEXT
  }
  V3TextField(value, change, BusinessFieldLabels.of(label), modifier = modifier, kind = kind, onImeAction = next)
}
