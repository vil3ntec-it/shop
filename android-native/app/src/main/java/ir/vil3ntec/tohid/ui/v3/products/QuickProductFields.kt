package ir.vil3ntec.tohid.ui.v3.products

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrA11y
import ir.vil3ntec.tohid.core.i18n.StrNewProduct
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.core.product.ProductSuggest
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.screens.MotionSpec
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.V3Collapse
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3TextField
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Field
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Problem
import ir.vil3ntec.tohid.ui.v3.v3Pressable

/** نشانِ آزمونِ فرمِ ساده (فقط `testTag`؛ صفحه‌خوان نمی‌خواند) */
object QuickProductSpec {
  const val MORE_TAG = "quick-product-more"
}

/** دو کادرِ لازم: نامِ کالا (با دستهٔ پیشنهادیِ AI-06 تا دسته خالی است) و قیمتِ فروش */
@Composable
internal fun QuickRequiredFields(
  row: ProductRowDraft,
  errors: Map<Field, Problem>,
  hooks: FieldHooks,
  suggest: ((String) -> List<ProductSuggest.Pick>)?,
) {
  val picks = remember(row.name, row.category, suggest) {
    if (suggest == null || row.category.isNotBlank()) emptyList() else suggest(row.name)
  }
  V3TextField(
    row.name, { v -> hooks.onChange { it.copy(name = v) } }, StrProducts.name,
    modifier = Modifier.fillMaxWidth().field(Field.NAME, hooks),
    placeholder = StrProducts.namePlaceholder, error = errors[Field.NAME]?.let(::problemText), required = true,
  )
  V3Collapse(picks.isNotEmpty()) {
    CategorySuggestions(picks) { cat -> hooks.onChange { it.copy(category = cat) } }
  }
  Spacer(Modifier.height(12.dp))
  V3TextField(
    row.sale, { v -> hooks.onChange { it.copy(sale = v) } }, StrProducts.salePrice,
    modifier = Modifier.fillMaxWidth().field(Field.SALE, hooks), kind = V3FieldKind.MONEY,
    error = errors[Field.SALE]?.let(::problemText), required = true,
  )
}

/**
 *  سرِ «بیشتر»: عنوان و یک خطِ کم‌رنگ — بسته و خالی ⇒ آنچه درونش است («قیمتِ خرید، دسته، …»)، پر ⇒ همان مقدارها («خرید ۱۰۰ ؋ ·
 *  خوراکی · ۲۴ عدد») تا بی باز کردن دیده شوند. دکمهٔ تمام‌پهنا با حالتِ «باز/بسته» برای صفحه‌خوان.
 */
@Composable
internal fun QuickMoreHeader(open: Boolean, summary: String, onToggle: () -> Unit) {
  val c = PhoneV3.colors
  val turn by animateFloatAsState(if (open) 180f else 0f, MotionSpec.indicator(), label = "quickMore")
  Row(
    Modifier
      .fillMaxWidth()
      .testTag(QuickProductSpec.MORE_TAG)
      .v3Pressable(label = StrProducts.groupMore, onClick = onToggle)
      .semantics { stateDescription = if (open) StrA11y.expanded else StrA11y.collapsed }
      .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(StrProducts.groupMore, style = V3Type.rowTitle, color = c.ink)
      Text(summary, style = V3Type.rowHelp, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = c.icon, modifier = Modifier.graphicsLayer { rotationZ = turn })
  }
}

/** خطِ کم‌رنگِ زیرِ «بیشتر»: مقدارهای پرشده (واحدِ پیش‌فرض گفته نمی‌شود)، وگرنه فهرستِ آنچه درونش است */
internal fun moreSummary(row: ProductRowDraft, defaultUnit: String, today: String): String {
  val unit = row.unit.ifBlank { defaultUnit }
  val filled = listOfNotNull(
    row.purchase.toDoubleOrNull()?.let { "${StrProducts.purchasePrice} ${money(it)} ؋" },
    row.category.takeIf { it.isNotBlank() },
    row.unit.takeIf { it.isNotBlank() && it != defaultUnit },
    row.barcode.trim().takeIf { it.isNotEmpty() },
    NewProductStock.qty(row)?.takeIf { it > 0 }?.let { "${StrNewProduct.stock} ${qty(it)} $unit" },
    NewProductStock.iso(row.expiry)?.takeIf { it.isNotEmpty() }?.let { "${StrStock.expiry} ${formatDate(it)}" },
  )
  return if (filled.isEmpty()) StrNewProduct.moreHint else filled.joinToString(" · ")
}

/** درونِ «بیشتر»: قیمتِ خرید و سود، دسته | واحد (کشویی)، کد/بارکد با اسکن، موجودی در انبار و تاریخِ تولید | انقضا */
@Composable
internal fun QuickMoreFields(
  row: ProductRowDraft,
  errors: Map<Field, Problem>,
  categories: List<String>,
  units: List<String>,
  hooks: FieldHooks,
  today: String,
) {
  var adding by remember { mutableStateOf<Field?>(null) }
  val unit = row.unit.ifBlank { StrProducts.unitWord }
  V3TextField(
    row.purchase, { v -> hooks.onChange { it.copy(purchase = v) } }, StrProducts.purchasePrice,
    modifier = Modifier.fillMaxWidth().field(Field.PURCHASE, hooks), kind = V3FieldKind.MONEY, error = errors[Field.PURCHASE]?.let(::problemText),
  )
  ProfitLine(row)
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    ChoiceDropdown(
      StrProducts.category, row.category, categories, { v -> hooks.onChange { it.copy(category = v) } },
      Modifier.weight(1f).field(Field.CATEGORY, hooks), error = errors[Field.CATEGORY]?.let(::problemText),
      addLabel = StrProducts.newCategory, onAdd = { adding = Field.CATEGORY }, onClosed = { hooks.onBlur(Field.CATEGORY) },
    )
    ChoiceDropdown(
      StrProducts.unit, row.unit, units, { v -> hooks.onChange { it.copy(unit = v) } },
      Modifier.weight(1f).field(Field.UNIT, hooks), error = errors[Field.UNIT]?.let(::problemText),
      addLabel = StrProducts.newUnit, onAdd = { adding = Field.UNIT }, onClosed = { hooks.onBlur(Field.UNIT) },
    )
  }
  Spacer(Modifier.height(12.dp))
  V3TextField(
    row.barcode, { v -> hooks.onChange { it.copy(barcode = v) } }, StrNewProduct.code, Modifier.fillMaxWidth(),
    kind = V3FieldKind.BARCODE, placeholder = StrProducts.barcodePlaceholder, onScan = hooks.onScan,
  )
  Spacer(Modifier.height(12.dp))
  V3TextField(
    row.stock, { v -> hooks.onChange { it.copy(stock = v) } }, StrNewProduct.stock,
    Modifier.fillMaxWidth().field(Field.STOCK, hooks), kind = V3FieldKind.NUMBER, suffix = row.unit.ifBlank { null },
    helper = NewProductStock.total(row)?.let { StrNewProduct.stockHelper(qty(NewProductStock.qty(row) ?: 0.0), unit, money(it)) },
    error = errors[Field.STOCK]?.let(::problemText),
  )
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    DateBox(row.made, { v -> hooks.onChange { it.copy(made = v) } }, StrStock.made, Field.MADE, errors, hooks, today, Modifier.weight(1f))
    DateBox(row.expiry, { v -> hooks.onChange { it.copy(expiry = v) } }, StrStock.expiry, Field.EXPIRY, errors, hooks, today, Modifier.weight(1f), expiryNote(row, today))
  }
  when (adding) {
    Field.CATEGORY -> NewValueSheet(StrProducts.newCategory, StrProducts.category, onDismiss = { adding = null }) { v -> hooks.onChange { it.copy(category = v) } }
    Field.UNIT -> NewValueSheet(StrProducts.newUnit, StrProducts.unit, onDismiss = { adding = null }) { v -> hooks.onChange { it.copy(unit = v) } }
    else -> Unit
  }
}
