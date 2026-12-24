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
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.v3ScanGuard

@Composable
internal fun ListActions(
  query: String, change: (String) -> Unit,
  all: Boolean, select: (Boolean) -> Unit, export: () -> Unit, invoices: Int, history: () -> Unit, pending: Boolean,
) {
  var more by remember { mutableStateOf(false) }
  Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    if (pending) {
      Row(Modifier.toggleable(all, role = Role.Checkbox, onValueChange = select).heightIn(min = 48.dp).padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(all, null, Modifier.padding(horizontal = 8.dp))
        Text(if (query.isBlank()) S.all else S.selectShown, style = MaterialTheme.typography.bodySmall)
      }
      val c = Shop.colors
      BasicTextField(query, change, Modifier.weight(1f).background(c.surface, RoundedCornerShape(12.dp)),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.text), singleLine = true,
        decorationBox = { input ->
          Row(Modifier.heightIn(min = 40.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, StrKit.search, Modifier.size(18.dp), tint = c.muted)
            Box(Modifier.weight(1f).padding(horizontal = 6.dp)) {
              if (query.isEmpty()) Text(S.search, style = MaterialTheme.typography.bodySmall, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
              input()
            }
            if (query.isNotEmpty()) IconButton({ change("") }, Modifier.size(30.dp)) { Icon(Icons.Outlined.Close, StrKit.close, Modifier.size(16.dp)) }
          }
        })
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
  product: Product, selected: Boolean, label: String, assigned: Boolean, walkIn: Boolean,
  expanded: Boolean, expand: () -> Unit, pack: ShoppingUnit?, amount: String, toggle: () -> Unit, supplier: () -> Unit,
  extra: List<String>, factorText: String?, units: (ShoppingUnit?) -> Unit, setFactor: (String) -> Unit, change: (String) -> Unit,
) {
  val c = Shop.colors
  val unit = pack?.name ?: product.unit
  val carton = isCarton(unit)
  val sizing = carton || pack?.manual == true
  val baseCarton = carton && isCarton(product.unit)
  val size = factorText ?: when {
    baseCarton -> pack?.inside?.toString().orEmpty()
    pack != null && pack.factor > 0L -> decimal(pack.factor, 1000)
    else -> ""
  }
  val quantity = ShoppingPlan.number(amount, if (carton) 0 else 3)
  val total = if (quantity == null || !sizing) null else runCatching {
    val factor = if (baseCarton) pack?.inside?.times(1000) ?: 0L else pack?.factor ?: 0L
    ir.vil3ntec.tohid.core.product.PurchaseUnits.baseQtyMilli(PurchaseOrderBook.milli(quantity), factor).takeIf { it > 0 }
  }.getOrNull()
  val summary = when {
    total != null -> decimal(total, 1000) + " " + (if (baseCarton) DEFAULT_UNITS.first() else product.unit)
    amount.isNotBlank() -> amount + " " + unit
    else -> unit
  }
  Surface(
    selected = selected, onClick = toggle, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
    color = if (selected) c.primaryTint else c.surface, contentColor = c.text,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.primary else c.border),
  ) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) {
      Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Checkbox(selected, null)
        Text(product.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
          maxLines = if (expanded) 3 else 1, overflow = TextOverflow.Ellipsis)
        Text(summary, Modifier.widthIn(max = 110.dp).fillMaxWidth(.70f), color = if (selected) c.primary else c.muted,
          style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Surface(onClick = supplier, shape = RoundedCornerShape(10.dp),
          modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(.40f),
          color = if (assigned) c.successTint else c.bg, contentColor = if (assigned) c.success else if (walkIn) c.muted else c.primary) {
          Row(Modifier.heightIn(min = 34.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (walkIn && label != S.without) Icon(Icons.Outlined.Place, S.without, Modifier.size(14.dp))
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, maxLines = 2,
              overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(15.dp))
          }
        }
        IconButton(expand, Modifier.size(32.dp)) {
          Icon(if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
            StrMoney.edit + " " + product.name, Modifier.size(18.dp), tint = c.primary)
        }
      }
      if (!expanded) return@Column
      Row(Modifier.widthIn(max = 530.dp).align(Alignment.CenterHorizontally).fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
          var unitMenu by remember { mutableStateOf(false) }
          Surface(onClick = { unitMenu = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(10.dp), color = c.surface, border = BorderStroke(1.dp, c.fieldBorder)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
              Text(S.unit, style = MaterialTheme.typography.labelSmall, color = c.muted)
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(unit, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false), color = c.primary)
                Icon(Icons.Outlined.KeyboardArrowDown, S.unit, Modifier.size(16.dp), tint = c.primary)
              }
            }
          }
          DropdownMenu(unitMenu, { unitMenu = false }, Modifier.heightIn(max = 334.dp)) {
            DropdownMenuItem(text = { Text(product.unit) }, onClick = { unitMenu = false; units(null) })
            for (option in shoppingOptions(product, extra)) {
              DropdownMenuItem(text = {
                Text(if (option.factor == 0L) option.name else option.name + " · " + decimal(option.factor, 1000) + " " + product.unit)
              }, onClick = { unitMenu = false; units(option) })
            }
          }
        }
        NumberCell(amount, if (carton) StrStock.cartonCount else S.amount, Modifier.weight(1f), change)
        if (sizing) NumberCell(size, if (carton) S.contents else S.conversion(product.unit, unit), Modifier.weight(1f), setFactor)
      }
    }
  }
}

@Composable
private fun NumberCell(value: String, title: String, modifier: Modifier, change: (String) -> Unit) {
  val c = Shop.colors
  val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
  val focused by interaction.collectIsFocusedAsState()
  BasicTextField(value, change, modifier.v3ScanGuard(V3FieldKind.NUMBER, value, change, toCart = false)
    .semantics { contentDescription = title }, interactionSource = interaction, singleLine = true,
    textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.text, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    decorationBox = { field ->
      Surface(Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp),
        color = c.surface, border = BorderStroke(if (focused) 1.5.dp else 1.dp, if (focused) c.primary else c.fieldBorder)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
          Text(title, style = MaterialTheme.typography.labelSmall, color = if (focused) c.primary else c.muted, maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = TextOverflow.Ellipsis)
          Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            if (value.isEmpty() && !focused) Text("—", color = c.muted, style = MaterialTheme.typography.bodyMedium)
            field()
          }
        }
      }
    })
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
  deliveries: List<ShoppingDelivery>, vendors: Map<String, Supplier>, products: Map<String, Product>,
  free: Boolean, busy: Boolean, close: () -> Unit, post: (List<ShoppingPlan.Batch>) -> Unit,
) {
  val groups = remember(deliveries) { deliveries.groupBy { it.need.vendor to it.need.mark } }
  val prices = remember { mutableStateMapOf<String, String>() }
  val later = remember { mutableStateMapOf<String, Boolean>() }
  val notes = remember { mutableStateMapOf<String, String>() }
  val batches = groups.map { (key, entries) ->
    val id = key.first
    val credit = id != null && later[id] == true
    val lines = entries.mapNotNull { it.priced(prices[it.need.item].orEmpty()) }
    ShoppingPlan.Batch(id, lines, credit, id == null || (free && credit), if (id == null) key.second else notes[id].orEmpty())
  }
  val costs = batches.flatMap { it.lines }.associate { it.productId to it.stockCost() }
  val complete = batches.sumOf { it.lines.size } == deliveries.size
  val missingContact = free && batches.any { b ->
    b.credit && vendors[b.vendor]?.let { it.phone.isBlank() && it.address.isBlank() } != false
  }
  AlertDialog(close, title = { Text(if (complete) S.review + " · " + MoneyText.preciseAfn(batches.sumOf { it.total }) else S.review) },
    text = {
      LazyColumn(Modifier.heightIn(max = 410.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        groups.values.forEachIndexed { index, entries ->
          val b = batches[index]
          val id = b.vendor
          item {
            val seller = vendors[id]?.name ?: b.note.ifBlank { S.without }
            Text(if (b.lines.size == entries.size) seller + " · " + MoneyText.preciseAfn(b.total) else seller,
              fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            if (id == null) Text(S.cash, color = Shop.colors.success)
            else Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              for (credit in listOf(false, true)) {
                FilterChip(b.credit == credit, onClick = { later[id] = credit },
                  label = { Text(if (credit) S.credit else S.cash) })
              }
            }
          }
          items(entries, key = { it.need.item }) { entry ->
            val n = entry.need
            val count = qty(entry.quantity) + " " + (n.pack?.name ?: n.unit)
            val detail = n.pack?.describe(count, n.unit, entry.quantity) ?: count
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Column(Modifier.weight(1f)) {
                Text(products[n.item]?.name.orEmpty(), fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted)
              }
              NumberCell(prices[n.item].orEmpty(), S.lineTotal, Modifier.weight(1f)) { prices[n.item] = it }
            }
            costs[n.item]?.let { cost ->
              val previous = products[n.item]?.purchasePrice
              FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(S.perUnit(n.unit) + " " + MoneyText.preciseAfn(cost), color = Shop.colors.primary,
                  style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                if (previous != null && previous > 0 && previous != cost)
                  Text(S.previousCost + " " + MoneyText.preciseAfn(previous), color = Shop.colors.muted,
                    style = MaterialTheme.typography.bodySmall)
              }
            }
            HorizontalDivider(color = Shop.colors.border)
          }
          if (id != null) item {
            OutlinedTextField(b.note, { notes[id] = it }, singleLine = true, placeholder = { Text(S.note) })
          }
        }
      }
    },
    confirmButton = {
      if (missingContact) Text(S.freeHint, color = Shop.colors.danger)
      Button({ post(batches) }, enabled = !busy && !missingContact && complete) { Text(S.post) }
    },
    dismissButton = { TextButton(close) { Text(StrMoney.edit) } })
}
