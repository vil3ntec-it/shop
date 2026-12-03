package ir.vil3ntec.tohid.ui.v3.products

import ir.vil3ntec.tohid.core.i18n.BusinessFieldLabels
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import ir.vil3ntec.tohid.data.BusinessProducts
import ir.vil3ntec.tohid.ui.v3.V3FieldGrid
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3TextField

@Composable
internal fun BusinessProductFields(type: String, values: Map<String, String>, onChange: (String, String) -> Unit) {
  val fields = BusinessProducts.fields(type)
  if (fields.isEmpty()) return
  val focus = LocalFocusManager.current
  V3FieldGrid { width, _ ->
    fields.forEach { (key, label) ->
      val kind = when (key) {
        "price" -> V3FieldKind.MONEY
        "perCarton", "imei", "year" -> V3FieldKind.NUMBER
        else -> V3FieldKind.TEXT
      }
      V3TextField(values[key].orEmpty(), { onChange(key, it.take(100)) }, BusinessFieldLabels.of(label),
        modifier = Modifier.width(width), kind = kind, onImeAction = { focus.moveFocus(FocusDirection.Next) })
    }
  }
}
