package ir.vil3ntec.tohid.ui.v3.money

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import ir.vil3ntec.tohid.ui.theme.Shop
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.i18n.StrShoppingLists as S
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.latinDigits
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.v3ScanGuard

@Composable
internal fun ListActions(
  query: String, searching: Boolean, change: (String) -> Unit, search: () -> Unit,
  all: Boolean, select: (Boolean) -> Unit, export: () -> Unit, invoices: Int, history: () -> Unit, pending: Boolean,
) {
  var more by remember { mutableStateOf(false) }
  if (searching) OutlinedTextField(query, change, Modifier.fillMaxWidth(), singleLine = true,
    placeholder = { Text(S.search) }, trailingIcon = { IconButton(search) { Icon(Icons.Outlined.Close, StrKit.close) } })
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    if (pending) {
      Row(Modifier.weight(1f).toggleable(all, role = Role.Checkbox, onValueChange = select).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(all, null, Modifier.padding(horizontal = 8.dp))
        Text(if (query.isBlank()) S.selectAll else S.selectShown, style = MaterialTheme.typography.bodyMedium)
      }
      if (!searching) IconButton(search) { Icon(Icons.Outlined.Search, S.search, Modifier.size(22.dp)) }
    } else Spacer(Modifier.weight(1f))
    Box {
      IconButton({ more = true }) { Icon(Icons.Outlined.MoreHoriz, S.tools, Modifier.size(22.dp)) }
      DropdownMenu(more, { more = false }) {
        DropdownMenuItem(text = { Text(StrStockDecisions.fullList) }, onClick = { more = false; export() })
        if (invoices > 0 && pending) DropdownMenuItem(text = { Text(S.history + " · " + invoices) },
          onClick = { more = false; history() })
      }
    }
  }
}

@Composable
internal fun ShoppingCard(
  product: Product, stock: Double, selected: Boolean, label: String, assigned: Boolean, walkIn: Boolean,
  pack: ShoppingUnit?, amount: String, price: String, toggle: () -> Unit, supplier: () -> Unit,
  units: () -> Unit, editPrice: () -> Unit, change: (String) -> Unit,
) {
  val c = Shop.colors
  val unit = pack?.name ?: product.unit
  val shape = RoundedCornerShape(16.dp)
  Surface(
    selected = selected, onClick = toggle, modifier = Modifier.fillMaxWidth(), shape = shape,
    color = if (selected) c.primaryTint else c.surface,
    contentColor = c.text, border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.primary else c.border),
  ) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Checkbox(selected, null)
        Column(Modifier.weight(1f)) {
          Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
          Text(StrStockDecisions.stock + " " + qty(stock) + " " + product.unit,
            style = MaterialTheme.typography.bodySmall, color = if (stock <= 0.0) c.danger else c.muted)
        }
        Surface(onClick = supplier, shape = RoundedCornerShape(12.dp),
          modifier = Modifier.widthIn(max = 270.dp).fillMaxWidth(.49f),
          color = if (assigned) c.successTint else c.bg, contentColor = if (assigned) c.success else if (walkIn) c.muted else c.primary) {
          Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (walkIn && label != S.without) Icon(Icons.Outlined.Place, S.without, Modifier.size(16.dp))
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(17.dp))
          }
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(units, Modifier.weight(.85f), contentPadding = PaddingValues(horizontal = 4.dp)) {
          Text(unit, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
          Icon(Icons.Outlined.KeyboardArrowDown, S.unit, Modifier.size(16.dp))
        }
        NumberCell(amount, S.amount, Modifier.weight(1f), change)
        Surface(onClick = editPrice, modifier = Modifier.weight(1.12f), color = androidx.compose.ui.graphics.Color.Transparent) {
          Column(Modifier.heightIn(min = 48.dp), verticalArrangement = Arrangement.Center) {
            Text(S.price + " " + unit, style = MaterialTheme.typography.bodySmall, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (price.isEmpty()) S.enterPrice else MoneyText.preciseAfn(ShoppingPlan.number(price, 2) ?: 0.0),
              style = MaterialTheme.typography.bodyMedium, color = c.primary, fontWeight = FontWeight.SemiBold)
          }
        }
      }
      if (pack != null) Text("1 " + unit + " = " + decimal(pack.factor, 1000) + " " + product.unit,
        style = MaterialTheme.typography.bodySmall, color = c.muted)
    }
  }
}

@Composable
private fun NumberCell(value: String, title: String, modifier: Modifier, change: (String) -> Unit) {
  OutlinedTextField(value, change, modifier.v3ScanGuard(V3FieldKind.NUMBER, value, change, toCart = false), singleLine = true,
    label = { Text(title, maxLines = 1) }, shape = RoundedCornerShape(12.dp),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
internal fun NumberPrompt(title: String, initial: String, close: () -> Unit, apply: (String) -> Boolean) {
  var value by remember { mutableStateOf(initial) }
  var invalid by remember { mutableStateOf(false) }
  AlertDialog(close, title = { Text(title) }, text = {
    Column {
      NumberCell(value, title, Modifier.fillMaxWidth()) { value = it; invalid = false }
      if (invalid) Text(S.invalid, color = Shop.colors.danger)
    }
  }, confirmButton = { Button({ invalid = !apply(value) }) { Text(S.apply) } },
    dismissButton = { TextButton(close) { Text(StrKit.cancel) } })
}

@Composable
internal fun UnitPicker(p: Product, close: () -> Unit, apply: (ShoppingUnit?) -> Unit) {
  var custom by remember { mutableStateOf(false) }
  val carton = StrPurchaseWorkflow.carton
  if (custom) {
    NumberPrompt(S.contents + " (" + p.unit + ")", "", close) { raw ->
      val factor = PurchasePackaging(carton = true, pieces = latinDigits(raw)).factor()
      if (factor == null) false else { apply(ShoppingUnit(carton, factor)); true }
    }
    return
  }
  val units = shoppingUnits(p)
  AlertDialog(close, title = { Text(S.unit + " · " + p.name) }, text = {
    LazyColumn(Modifier.heightIn(max = 330.dp)) {
      item { TextButton({ apply(null) }, Modifier.fillMaxWidth()) { Text(p.unit) } }
      items(units) { unit ->
        TextButton({ apply(unit) }, Modifier.fillMaxWidth()) { Text(unit.name + " · " + decimal(unit.factor, 1000) + " " + p.unit) }
      }
      if (carton != p.unit && units.none { it.name == carton }) item {
        TextButton({ custom = true }, Modifier.fillMaxWidth()) { Text(carton) }
      }
    }
  }, confirmButton = { TextButton(close) { Text(StrKit.cancel) } })
}

@Composable
internal fun VendorPicker(
  vendors: Map<String, Supplier>, count: Int, name: String?, mark: String, dismiss: () -> Unit,
  choose: (String?, Boolean, String) -> Unit, add: () -> Unit,
) {
  var walkIn by remember { mutableStateOf(false) }
  var label by remember { mutableStateOf(mark) }
  var search by remember { mutableStateOf("") }
  if (walkIn) {
    AlertDialog(dismiss, title = { Text(S.without) }, text = {
      OutlinedTextField(label, { label = it.take(120) }, singleLine = true, label = { Text(S.label) })
    }, confirmButton = { Button({ choose(null, true, label) }) { Text(S.apply) } },
      dismissButton = { TextButton({ walkIn = false }) { Text(StrKit.cancel) } })
    return
  }
  AlertDialog(dismiss, title = { Text(S.pick + " · " + (name ?: StrReports.itemCount(count)), maxLines = 2, overflow = TextOverflow.Ellipsis) },
    text = {
      Column {
        if (vendors.size > 5) OutlinedTextField(search, { search = it }, singleLine = true, placeholder = { Text(S.sellerSearch) })
        LazyColumn(Modifier.heightIn(max = 340.dp)) {
          item {
            OutlinedButton({ walkIn = true }, Modifier.fillMaxWidth()) { Text(S.without) }
          }
          items(vendors.values.filter { it.name.contains(search, true) || it.phone.contains(search) }, key = { it.id }) { supplier ->
            Surface(onClick = { choose(supplier.id, false, "") }, modifier = Modifier.fillMaxWidth(), color = androidx.compose.ui.graphics.Color.Transparent) {
              Column(Modifier.padding(vertical = 12.dp)) {
                Text(supplier.name, fontWeight = FontWeight.Bold)
                if (supplier.phone.isNotBlank()) Text(supplier.phone, style = MaterialTheme.typography.bodySmall)
              }
            }
            HorizontalDivider()
          }
          item {
            TextButton({ choose(null, false, "") }, Modifier.fillMaxWidth()) { Text(S.unassign) }
          }
        }
      }
    }, confirmButton = { Button(add) { Text(StrMoney.newSupplier) } },
    dismissButton = { TextButton(dismiss) { Text(StrKit.cancel) } })
}

@Composable
internal fun ReviewPurchase(
  batches: List<ShoppingPlan.Batch>, vendors: Map<String, Supplier>, products: Map<String, Product>,
  free: Boolean, busy: Boolean, close: () -> Unit, post: (List<ShoppingPlan.Batch>) -> Unit,
) {
  var groups by remember(batches) { mutableStateOf(batches) }
  val missingContact = free && groups.any { b ->
    b.credit && vendors[b.vendor]?.let { it.phone.isBlank() && it.address.isBlank() } != false
  }
  AlertDialog(close, title = { Text(S.review + " · " + MoneyText.preciseAfn(groups.sumOf { it.total })) },
    text = {
      LazyColumn(Modifier.heightIn(max = 390.dp)) {
        groups.forEachIndexed { index, b ->
          item {
            Text((vendors[b.vendor]?.name ?: b.note.ifBlank { S.without }) + " · " + MoneyText.preciseAfn(b.total),
              fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            if (b.vendor == null) Text(S.cash, color = Shop.colors.success)
            else Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              for (later in listOf(false, true)) {
                FilterChip(b.credit == later, onClick = {
                  groups = groups.toMutableList().apply { set(index, b.copy(credit = later, walkIn = free && later)) }
                }, label = { Text(if (later) S.credit else S.cash) })
              }
            }
          }
          items(b.lines) { l ->
            Text(products[l.productId]?.name.orEmpty() + " · " + qty(l.quantity) + " " + (l.unitName ?: l.unit) + " × " + MoneyText.preciseAfn(l.price),
              modifier = Modifier.padding(vertical = 4.dp))
          }
          if (b.vendor != null) item {
            OutlinedTextField(b.note, { value -> groups = groups.toMutableList().apply { set(index, b.copy(note = value)) } },
              singleLine = true, placeholder = { Text(S.note) })
          }
        }
      }
    },
    confirmButton = {
      if (missingContact) Text(S.freeHint, color = Shop.colors.danger)
      Button({ post(groups) }, enabled = !busy && !missingContact) { Text(S.post) }
    },
    dismissButton = { TextButton(close) { Text(StrMoney.edit) } })
}
