package ir.vil3ntec.tohid.ui.v3.money

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.i18n.StrShoppingLists as S
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.latinDigits
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.todayIso
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.v3ScanGuard
import ir.vil3ntec.tohid.ui.v3.analytics.ProductListTools

private fun decimal(n: Long, scale: Long) =
  (n / scale).toString() + if (n % scale == 0L) "" else "." + (n % scale).toString().padStart(scale.toString().length - 1, '0').trimEnd('0')

private const val GROUP = "*"
private const val WALK = "~"

internal fun ShoppingPlan.fullSheet(
  data: ShopData, amount: (ShoppingPlan.Need) -> String, vendor: (ShoppingPlan.Need) -> String?,
): ReportCsv.Sheet {
  val products = data.products.associateBy { it.id }
  val suppliers = data.suppliers.associateBy { it.id }
  val receipts = data.purchases.filter { it.id.startsWith(prefix) }.sortedBy { it.invoiceNo }.groupBy { it.productId }
  val table = buildList {
    add(listOf(StrProducts.sortName, S.target, StrMoney.details))
    lines.forEachIndexed { i, line ->
      val bought = receipts[line.item].orEmpty()
      val name = (i + 1).toString() + ". " + (products[line.item]?.name ?: line.item)
      val target = if (bought.isEmpty()) amount(line) else decimal(line.target, 1000)
      val detail = if (bought.isEmpty()) suppliers[vendor(line)]?.name.orEmpty() else {
        val left = line.target - bought.sumOf { PurchaseOrderBook.milli(it.quantity) }
        if (left <= 0) S.complete else S.rest + " " + decimal(left, 1000) + " " + line.unit
      }
      add(listOf(name, (target + " " + line.unit).trim(), detail))
      for (p in bought) add(listOf(name, "#" + p.invoiceNo + " · " + qty(p.quantity) + " " + p.unit,
        suppliers[p.supplierId]?.name ?: p.supplierId))
    }
  }
  return ReportCsv.Sheet("KARMOD3-" + date, table)
}

@Composable
internal fun ShoppingEditor(
  plan: ShoppingPlan, data: ShopData, modifier: Modifier, stored: Boolean, busy: Boolean,
  open: (String) -> Unit, onNew: ((String?) -> Unit) -> Unit,
  submit: (ShoppingPlan, ShoppingPlan.Progress, List<ShoppingPlan.Batch>) -> Unit,
) {
  val state = remember(plan, data.purchases) { plan.progress(data.purchases) }
  val vendors = remember(data.suppliers) { data.suppliers.filterNot(ShoppingPlan::isCash).associateBy { it.id } }
  val products = remember(data.products) { data.products.associateBy { it.id } }
  val stock = remember(data) { ShopStore.index(data) }
  val history = remember(data.purchases) { PurchaseOrderBook.buys(data).groupBy { it.productId } }
  val rows = state.pending
  val free = plan.source == "FREE"
  val suggested = remember(rows, vendors) { rows.groupingBy { it.vendor?.takeIf(vendors::containsKey) }.eachCount() }
  var seller by rememberSaveable(plan.id, state.invoices.size) { mutableStateOf(if (free) WALK else GROUP) }
  var credit by rememberSaveable(plan.id, state.invoices.size) { mutableStateOf(false) }
  var note by rememberSaveable(plan.id, state.invoices.size) { mutableStateOf("") }
  var query by rememberSaveable(plan.id) { mutableStateOf("") }
  var menu by remember { mutableStateOf(false) }
  var listing by remember { mutableStateOf(false) }
  var historyOpen by remember(state.invoices.size) { mutableStateOf(false) }
  var error by remember { mutableStateOf("") }
  val picked = remember(plan.id, state.invoices.size) { mutableStateMapOf<String, Boolean>() }
  val amounts = remember(plan.id, state.invoices.size) { mutableStateMapOf<String, String>() }
  val costs = remember(plan.id, state.invoices.size) { mutableStateMapOf<Pair<String, String?>, String>() }
  val shown = remember(rows, products, query) {
    val term = query.trim()
    if (term.isBlank()) rows else rows.filter {
      val p = products[it.item]
      p != null && (p.name.contains(term, true) || p.category.contains(term, true) || p.barcodes.any { code -> code.contains(latinDigits(term)) })
    }
  }
  fun vendor(n: ShoppingPlan.Need) = when (seller) { GROUP -> n.vendor; WALK -> null; else -> seller }
  fun amount(n: ShoppingPlan.Need) = amounts[n.item] ?: if (n.target > 0) decimal(n.target, 1000) else ""
  fun cost(n: ShoppingPlan.Need): String {
    val id = vendor(n)
    costs[n.item to id]?.let { return it }
    if (id == n.vendor && n.priceMinor != null) return decimal(n.priceMinor, 100)
    val product = products[n.item] ?: return ""
    val minor = PurchaseOrderBook.lastPriceMinor(data, id.orEmpty(), product, history[n.item].orEmpty())
    return if (minor > 0) decimal(minor, 100) else ""
  }
  fun choose(id: String) {
    seller = id
    menu = false
    error = ""
    if (id == WALK) credit = false
    if (picked.any { it.value } && id != GROUP) return
    picked.clear()
    val matching = shown.filter { it.vendor == id }
    val group = when {
      id == GROUP -> shown.filter { it.vendor in vendors }
      matching.isNotEmpty() -> matching
      else -> shown
    }
    for (n in group) if (amount(n).isNotBlank() || query.isNotBlank()) picked[n.item] = true
  }
  fun change(n: ShoppingPlan.Need, value: String) {
    amounts[n.item] = value
    picked[n.item] = value.isNotBlank() && value != "0"
  }
  val selected = rows.filter { picked[it.item] == true }
  var review by remember(plan.id, state.invoices.size) { mutableStateOf<Pair<ShoppingPlan, List<ShoppingPlan.Batch>>?>(null) }
  fun prepare(saveOnly: Boolean) {
    error = ""
    val wanted = if (saveOnly && selected.isEmpty()) rows else selected
    if (wanted.isEmpty()) { error = S.invalid; return }
    val lines = mutableListOf<PurchaseBook.Line>()
    val targets = mutableListOf<ShoppingPlan.Need>()
    for (n in wanted) {
      val p = products[n.item]
      if (p == null || !p.active || p.unit != n.unit) { error = S.missing; return }
      val q = ShoppingPlan.number(amount(n), if (SalesEngine.isFractionalUnit(p.unit) || p.saleUnit.isNotBlank()) 3 else 0)
      val price = ShoppingPlan.number(cost(n), 2)
      if ((q == null && (!saveOnly || amount(n).isNotBlank())) || (!saveOnly && price == null)) {
        error = p.name + " · " + S.invalid
        return
      }
      targets += n.copy(target = q?.let(PurchaseOrderBook::milli) ?: n.target, vendor = vendor(n), priceMinor = if ((n.item to vendor(n)) in costs) price?.let(PurchaseOrderBook::minor) else null)
      if (!saveOnly) lines += PurchaseBook.Line(p.id, q!!, price!!, unit = p.unit)
    }
    if (saveOnly) {
      submit(plan.copy(lines = targets), state, emptyList())
      return
    }
    val frozen = if (!stored && plan.source in listOf("CATALOG_ALL", "FREE")) plan.copy(lines = targets) else plan
    val targetsById = targets.associateBy { it.item }
    val batches = lines.groupBy { targetsById.getValue(it.productId).vendor }.map { (id, group) ->
      if (seller != WALK && id !in vendors) { error = S.pick; return }
      if (seller == WALK && credit) { error = S.freeHint; return }
      if (free && credit && vendors[id]?.let { it.phone.isBlank() && it.address.isBlank() } != false) { error = S.freeHint; return }
      ShoppingPlan.Batch(id, group, credit, free || seller == WALK, note)
    }
    review = frozen to batches
  }
  val sellerLabel = when (seller) { GROUP -> if (suggested.keys.any { it != null }) S.grouped else S.pick; WALK -> S.free; else -> vendors[seller]?.name ?: S.pick }
  val scroll = rememberLazyListState()
  LaunchedEffect(stored) {
    if (stored && seller == GROUP && picked.isEmpty() && state.invoices.isEmpty()) choose(GROUP)
  }
  LaunchedEffect(query, state.invoices.size) { scroll.scrollToItem(0) }
  val title = sourceTitle(plan.source) + " · " + MoneyText.date(plan.date)
  if (listing) {
    val sheet = remember(plan, data) { plan.fullSheet(data, ::amount, ::vendor) }
    Column(modifier) {
      ProductListTools(title, plan.lines.size, true, { listing = false }) { sheet }
      LazyColumn {
        items(sheet.rows) { row ->
          Text(row.filter(String::isNotBlank).joinToString(" · "), Modifier.padding(vertical = 8.dp))
          HorizontalDivider()
        }
      }
    }
    return
  }
  Column(modifier) {
    if (rows.isNotEmpty()) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton({ menu = true }, Modifier.weight(1f)) {
          Text(sellerLabel + "  ▾", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TextButton({ credit = !credit; if (credit && seller == WALK) menu = true }) { Text(if (credit) S.credit else S.cash) }
        if (!stored) TextButton({ prepare(true) }, enabled = !busy) { Text(S.save) }
      }
      OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(S.search) })
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(S.rest + " " + rows.size, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        TextButton({ shown.forEach { picked[it.item] = true } }) { Text(S.select) }
        TextButton({ picked.clear() }) { Text(S.clear) }
      }
    }
    LazyColumn(Modifier.weight(1f), state = scroll, verticalArrangement = Arrangement.spacedBy(5.dp)) {
      if (plan.lines.isNotEmpty()) item {
        ProductListTools(title, plan.lines.size, false, { listing = true }) { plan.fullSheet(data, ::amount, ::vendor) }
      }
      if (state.invoices.isNotEmpty()) item {
        TextButton({ historyOpen = !historyOpen }) { Text(S.history + " · " + state.invoices.size + "  ▾") }
      }
      if (historyOpen || rows.isEmpty()) {
        val invoices = PurchaseViews.all(data, todayIso()).filter { v -> v.lines.any { it.purchaseId?.startsWith(plan.prefix) == true } }
        items(invoices) { view ->
          OutlinedCard({ open(MoneyPaths.purchase(view.key)) }, Modifier.fillMaxWidth()) {
            Text("#" + view.no + " · " + view.supplierName + " · " + MoneyText.afn(view.total), Modifier.padding(12.dp))
          }
        }
      }
      if (rows.isEmpty()) item { Text(if (state.invoices.isEmpty()) StrStockDecisions.noMatches else S.complete) }
      else item {
        Text(if (stored) S.hint else S.planHint, style = MaterialTheme.typography.bodySmall)
        if (seller != GROUP) OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(S.note) })
      }
      items(shown, key = { it.item }) { n ->
        val p = products[n.item]
        val chosen = picked[n.item] == true
        val group = vendors[vendor(n)]?.name.orEmpty()
        if (p == null) Text(S.missing)
        else {
          OutlinedCard(Modifier.fillMaxWidth(), colors = CardDefaults.outlinedCardColors(
            containerColor = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)) {
            Row(Modifier.padding(end = 6.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Checkbox(chosen, { picked[n.item] = it }, Modifier.width(35.dp))
              Column(Modifier.weight(1f)) {
                Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(qty(stock.stock(n.item)) + " " + p.unit + (if (group.isBlank()) "" else " · " + group),
                  style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
              }
              NumberCell(amount(n), S.amount, Modifier.widthIn(max = 94.dp).weight(.65f)) { change(n, it) }
              NumberCell(cost(n), S.cost, Modifier.widthIn(max = 110.dp).weight(.75f)) { costs[n.item to vendor(n)] = it }
            }
          }
        }
      }
      item { Spacer(Modifier.height(8.dp)) }
    }
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    if (rows.isNotEmpty()) Button({ prepare(false) }, enabled = !busy && selected.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
      Text(S.review + "  ·  " + S.selected + " " + selected.size)
    }
  }
  if (menu) VendorPicker(vendors, suggested, credit, { menu = false }, { choose(it) }) {
    menu = false
    onNew { id -> if (id != null) choose(id) }
  }
  review?.let { (frozen, batches) ->
    AlertDialog(
      onDismissRequest = { review = null }, title = { Text(S.review + " · " + MoneyText.afn(batches.sumOf { it.total })) },
      text = {
        LazyColumn(Modifier.heightIn(max = 390.dp)) {
          for (b in batches) {
            item {
              Text((vendors[b.vendor]?.name ?: S.free) + " · " + (if (b.credit) S.credit else S.cash) + " · " + MoneyText.afn(b.total),
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            }
            items(b.lines) { l ->
              Text(products[l.productId]?.name.orEmpty() + " · " + qty(l.quantity) + " " + l.unit + " × " + MoneyText.preciseAfn(l.price))
            }
          }
        }
      },
      confirmButton = { Button({ review = null; submit(frozen, state, batches) }, enabled = !busy) { Text(S.post) } },
      dismissButton = { TextButton({ review = null }) { Text(StrMoney.edit) } },
    )
  }
}

@Composable
private fun NumberCell(value: String, title: String, modifier: Modifier, change: (String) -> Unit) {
  OutlinedTextField(value, change, modifier.v3ScanGuard(V3FieldKind.NUMBER, value, change, toCart = false), singleLine = true, label = { Text(title, maxLines = 1) },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
private fun VendorPicker(
  vendors: Map<String, Supplier>, suggested: Map<String?, Int>, credit: Boolean,
  dismiss: () -> Unit, choose: (String) -> Unit, add: () -> Unit,
) {
  var search by remember { mutableStateOf("") }
  AlertDialog(dismiss, title = { Text(S.pick) }, text = {
    Column {
      OutlinedTextField(search, { search = it }, singleLine = true, placeholder = { Text(StrMoney.name) })
      if (credit) Text(S.freeHint, style = MaterialTheme.typography.bodySmall)
      LazyColumn(Modifier.heightIn(max = 310.dp)) {
        item { TextButton({ choose(GROUP) }) { Text(S.grouped) } }
        if (!credit) item { TextButton({ choose(WALK) }) { Text(S.free) } }
        items(vendors.values.filter { it.name.contains(search, true) || it.phone.contains(search) }
          .sortedByDescending { suggested[it.id] ?: 0 }) { supplier ->
          TextButton({ choose(supplier.id) }, Modifier.fillMaxWidth()) {
            Text(supplier.name + " · " + supplier.phone, Modifier.weight(1f))
            suggested[supplier.id]?.let { Text(StrReports.itemCount(it)) }
          }
        }
      }
    }
  }, confirmButton = { TextButton(add) { Text(StrMoney.newSupplier) } })
}
