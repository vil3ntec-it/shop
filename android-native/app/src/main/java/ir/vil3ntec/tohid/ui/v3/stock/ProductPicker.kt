package ir.vil3ntec.tohid.ui.v3.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.PickerGrid
import ir.vil3ntec.tohid.ui.v3.PickerTile
import ir.vil3ntec.tohid.ui.v3.V3Chip
import ir.vil3ntec.tohid.ui.v3.V3SearchField
import ir.vil3ntec.tohid.ui.v3.V3Type

/** کالاهای پیدا در جست‌وجوی انتخاب‌گر: نام یا بارکد، فقط کالاهای فعال */
internal fun pickable(d: ShopData, query: String): List<Product> {
  val term = query.trim()
  return d.products.filter { it.active }
    .filter { term.isEmpty() || it.name.contains(term, ignoreCase = true) || it.barcodes.any { b -> b.contains(term) } }
}

/**
 *  انتخابِ کالا (برگهٔ ورود و ردیف‌های ورودِ چندقلم): جست‌وجو، ردیفِ «+ محصولِ تازه» در
 *  بالا، و فهرستِ کالاها با عکس و موجودیِ همین حالا؛ تیکِ برند کنارِ انتخابِ فعلی.
 */
@Composable
internal fun ProductPickerList(
  data: ShopData,
  selectedId: String?,
  onPick: (Product) -> Unit,
  onNew: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val c = PhoneV3.colors
  var query by remember { mutableStateOf("") }
  var category by remember { mutableStateOf<String?>(null) }
  val categories = remember(data.products) {
    data.products.filter { it.active }.map { it.category.trim() }.distinct().sorted()
  }
  val activeCategory = category?.takeIf { it in categories }
  val shown = remember(data.products, query, activeCategory) {
    pickable(data, query).filter { activeCategory == null || it.category.trim() == activeCategory }
  }
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    V3SearchField(query, { query = it }, StrStock.searchHint)
    if (categories.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      item { V3Chip(Str.all, activeCategory == null, { category = null }) }
      items(categories.size) { index ->
        val name = categories[index]
        V3Chip(name.ifBlank { StrSale.uncategorized }, activeCategory == name, { category = name })
      }
    }
    PickerGrid(shown.size + (if (onNew != null) 1 else 0)) {
      if (onNew != null) item(key = "action:new") { PickerTile(StrStock.newProduct, false, onPick = onNew) }
      items(shown, key = { "product:" + it.id }) { product ->
        PickerTile(product.name, selectedId == product.id) { onPick(product) }
      }
      if (shown.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
        Text(StrKit.nothingFound, style = V3Type.callout, color = c.inkMuted, modifier = Modifier.padding(12.dp))
      }
    }
  }
}
