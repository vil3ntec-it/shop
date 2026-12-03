package ir.vil3ntec.tohid.ui.v3.products

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ir.vil3ntec.tohid.core.i18n.StrNewProduct
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.core.product.ProductSuggest
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.v3.V3Collapse
import ir.vil3ntec.tohid.ui.v3.V3FieldGrid
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3TextField
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Field
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Problem

object QuickProductSpec {
  const val ROW_HEADER = "quick-product-row-header"
}

@Composable
internal fun QuickProductFields(
  row: ProductRowDraft,
  errors: Map<Field, Problem>,
  categories: List<String>,
  units: List<String>,
  hooks: FieldHooks,
  today: String,
  suggest: ((String) -> List<ProductSuggest.Pick>)?,
) {
  var adding by remember { mutableStateOf<Field?>(null) }
  val unit = row.unit.ifBlank { StrProducts.unitWord }
  val picks = remember(row.name, row.category, suggest) {
    if (suggest == null || row.category.isNotBlank()) emptyList() else suggest(row.name)
  }
  V3FieldGrid { cellWidth, textWidth ->
    Column(Modifier.width(cellWidth)) {
      V3TextField(
        row.name, { v -> hooks.onChange { it.copy(name = v) } }, StrProducts.name,
        modifier = Modifier.fillMaxWidth().field(Field.NAME, hooks),
        placeholder = StrProducts.namePlaceholder, error = errors[Field.NAME]?.let(::problemText), required = true,
      )
      V3Collapse(picks.isNotEmpty()) {
        CategorySuggestions(picks) { cat -> hooks.onChange { it.copy(category = cat) } }
      }
    }
    Column(Modifier.width(cellWidth)) {
      ChoiceDropdown(
        StrProducts.category, row.category, categories, { v -> hooks.onChange { it.copy(category = v) } },
        Modifier.fillMaxWidth().field(Field.CATEGORY, hooks), error = errors[Field.CATEGORY]?.let(::problemText),
        addLabel = StrProducts.newCategory, onAdd = { adding = Field.CATEGORY }, onClosed = { hooks.onBlur(Field.CATEGORY) },
      )
    }
    Column(Modifier.width(cellWidth)) {
      V3TextField(
        row.sale, { v -> hooks.onChange { it.copy(sale = v) } }, StrProducts.salePrice,
        modifier = Modifier.fillMaxWidth().field(Field.SALE, hooks), kind = V3FieldKind.MONEY,
        error = errors[Field.SALE]?.let(::problemText), required = true,
      )
    }
    Column(Modifier.width(cellWidth)) {
      V3TextField(
        row.purchase, { v -> hooks.onChange { it.copy(purchase = v) } }, StrProducts.purchasePrice,
        modifier = Modifier.fillMaxWidth().field(Field.PURCHASE, hooks), kind = V3FieldKind.MONEY, error = errors[Field.PURCHASE]?.let(::problemText),
      )
      ProfitLine(row)
    }
    Column(Modifier.width(cellWidth)) {
      ChoiceDropdown(
        StrProducts.unit, row.unit, units, { v -> hooks.onChange { it.copy(unit = v) } },
        Modifier.fillMaxWidth().field(Field.UNIT, hooks), error = errors[Field.UNIT]?.let(::problemText),
        addLabel = StrProducts.newUnit, onAdd = { adding = Field.UNIT }, onClosed = { hooks.onBlur(Field.UNIT) },
      )
    }
    Column(Modifier.width(cellWidth)) {
      V3TextField(
        row.stock, { v -> hooks.onChange { it.copy(stock = v) } }, StrNewProduct.stock,
        Modifier.fillMaxWidth().field(Field.STOCK, hooks), kind = V3FieldKind.NUMBER, suffix = row.unit.ifBlank { null },
        helper = NewProductStock.total(row)?.let { StrNewProduct.stockHelper(qty(NewProductStock.qty(row) ?: 0.0), unit, money(it)) },
        error = errors[Field.STOCK]?.let(::problemText),
      )
    }
    Column(Modifier.width(textWidth)) {
      V3TextField(
        row.barcode, { v -> hooks.onChange { it.copy(barcode = v) } }, StrNewProduct.code, Modifier.fillMaxWidth(),
        kind = V3FieldKind.BARCODE, placeholder = StrProducts.barcodePlaceholder, onScan = hooks.onScan,
      )
    }
    Column(Modifier.width(cellWidth)) {
      DateBox(row.made, { v -> hooks.onChange { it.copy(made = v) } }, StrStock.made, Field.MADE, errors, hooks, today, Modifier.fillMaxWidth())
    }
    Column(Modifier.width(cellWidth)) {
      DateBox(row.expiry, { v -> hooks.onChange { it.copy(expiry = v) } }, StrStock.expiry, Field.EXPIRY, errors, hooks, today, Modifier.fillMaxWidth(), expiryNote(row, today))
    }
  }
  when (adding) {
    Field.CATEGORY -> NewValueSheet(StrProducts.newCategory, StrProducts.category, onDismiss = { adding = null }) { v -> hooks.onChange { it.copy(category = v) } }
    Field.UNIT -> NewValueSheet(StrProducts.newUnit, StrProducts.unit, onDismiss = { adding = null }) { v -> hooks.onChange { it.copy(unit = v) } }
    else -> Unit
  }
}
