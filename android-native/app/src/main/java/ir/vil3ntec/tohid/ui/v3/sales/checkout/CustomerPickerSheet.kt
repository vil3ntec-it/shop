package ir.vil3ntec.tohid.ui.v3.sales.checkout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import ir.vil3ntec.tohid.core.i18n.StrReceipt
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.PickerGrid
import ir.vil3ntec.tohid.ui.v3.PickerTile
import ir.vil3ntec.tohid.ui.v3.V3Chip
import ir.vil3ntec.tohid.ui.v3.V3SearchField
import ir.vil3ntec.tohid.ui.v3.V3Sheet
import ir.vil3ntec.tohid.ui.v3.V3Type

/**
 *  برگهٔ «انتخابِ مشتری» (`sale/checkout/customer`): جست‌وجو در نام، ردیفِ نخستِ «بدون
 *  قرض‌دار» (فقط فروشِ نقدی)، هر قرض‌دار با شماره و حالِ حساب (رنگ + برچسب) و ردیفِ آخرِ
 *  «قرض‌دارِ تازه». انتخاب ⇒ برگه با حرکت پایین می‌رود و بعد `onPick`.
 *
 *  @param selected مشتریِ فعلی (تیکِ برند)
 */
@Composable
fun CustomerPickerSheet(
  d: ShopData,
  selected: String?,
  onPick: (String) -> Unit,
  onNew: () -> Unit,
  onClose: () -> Unit,
  initialQuery: String = "",
) {
  val chosen = remember { booleanArrayOf(false) }
  V3Sheet(onDismiss = { if (!chosen[0]) onClose() }, title = StrSale.pickCustomer, scroll = false, detents = false) { closer ->
    fun choose(action: () -> Unit) { chosen[0] = true; closer.close(action) }
    CustomerPickerContent(d, selected, { id -> choose { onPick(id) } }, { choose(onNew) }, initialQuery, allowNone = true)
  }
}

@Composable
internal fun CustomerPickerContent(
  d: ShopData, selected: String?, onPick: (String) -> Unit, onNew: (() -> Unit)?,
  initialQuery: String = "", allowNone: Boolean = false,
) {
  val c = PhoneV3.colors
  val contacts = ir.vil3ntec.tohid.ui.components.rememberCanSeeContacts() // CRM-15: شمارهٔ مشتری بی مجوز پوشیده
  var query by remember { mutableStateOf(initialQuery) }
  val rows = remember(d.debtors, d.transactions, query) { CustomerPickerModel.rows(d, query) }
  var filter by remember { mutableStateOf<BalanceTone?>(null) }
  val shown = remember(rows, filter) { rows.filter { filter == null || it.tone == filter } }
  val nameCounts = remember(rows) { rows.groupingBy { it.name.trim() }.eachCount() }
  V3SearchField(query, { query = it }, StrSale.debtorNameHint)
  Spacer(Modifier.height(8.dp))
  LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    item { V3Chip(Str.all, filter == null, { filter = null }) }
    item { V3Chip(StrReceipt.owes, filter == BalanceTone.OWES, { filter = BalanceTone.OWES }) }
    item { V3Chip(StrSale.creditBalanceFilter, filter == BalanceTone.CREDIT, { filter = BalanceTone.CREDIT }) }
    item { V3Chip(StrReceipt.settled, filter == BalanceTone.SETTLED, { filter = BalanceTone.SETTLED }) }
  }
  Spacer(Modifier.height(8.dp))
  PickerGrid(shown.size + 2) {
    if (allowNone) item(key = "action:none") {
      PickerTile(StrSale.noDebtor, selected.isNullOrEmpty()) { onPick(CustomerPickerModel.NONE) }
    }
    if (onNew != null) item(key = "action:new") { PickerTile(StrSale.newDebtor, false) { onNew() } }
    items(shown, key = { "debtor:" + it.id }) { r ->
      val detail = if ((nameCounts[r.name.trim()] ?: 0) > 1) {
        r.phone.takeIf { it.isNotBlank() }?.let { ir.vil3ntec.tohid.ui.components.customerPhone(it, contacts) }
          ?: CustomerPickerModel.label(r.balance)
      } else null
      PickerTile(r.name, selected == r.id, detail) { onPick(r.id) }
    }
    if (shown.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
      Text(if (rows.isEmpty()) CustomerPickerModel.emptyText(d) else StrKit.nothingFound,
        style = V3Type.callout, color = c.inkMuted, modifier = Modifier.padding(12.dp))
    }
  }
}
