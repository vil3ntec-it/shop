package ir.vil3ntec.tohid.ui.v3.money

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.i18n.StrShoppingLists as S
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.latinDigits
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.todayIso
import ir.vil3ntec.tohid.ui.v3.analytics.ProductListTools

internal fun decimal(n: Long, scale: Long) =
  (n / scale).toString() + if (n % scale == 0L) "" else "." + (n % scale).toString().padStart(scale.toString().length - 1, '0').trimEnd('0')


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
      val seller = suppliers[vendor(line)]?.name ?: if (line.walkIn) line.mark.ifBlank { S.without } else ""
      val detail = if (bought.isEmpty()) seller else {
        val left = line.target - bought.sumOf { PurchaseOrderBook.milli(it.quantity) }
        if (left <= 0) S.complete else listOf(S.rest + " " + decimal(left, 1000) + " " + line.unit, seller)
          .filter(String::isNotBlank).joinToString(" · ")
      }
      val pack = line.pack?.takeIf { bought.isEmpty() && it.factor > 0 }
      val needed = (target + " " + (pack?.name ?: line.unit)).trim()
      val quantity = pack?.let { it.describe(needed, line.unit, ShoppingPlan.number(target, 3)) } ?: needed
      add(listOf(name, quantity, detail))
      for (p in bought) {
        val input = p.unitQtyMilli?.let { decimal(it, 1000) + " " + p.unitName.orEmpty() }
        val size = p.unitFactorMilli?.let { decimal(it, 1000) }
        val actual = qty(p.quantity) + " " + p.unit
        val received = if (input != null && size != null && p.unitName != p.unit) input + " × " + size + " = " + actual else actual
        add(listOf(name, "#" + p.invoiceNo + " · " + received,
          if (suppliers[p.supplierId]?.let(ShoppingPlan::isCash) == true) p.notes else suppliers[p.supplierId]?.name ?: p.supplierId))
      }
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
  var query by rememberSaveable(plan.id) { mutableStateOf("") }
  var editing by remember(plan, state) { mutableStateOf<String?>(null) }
  var listing by remember { mutableStateOf(false) }
  var historyOpen by remember(state.invoices.size) { mutableStateOf(false) }
  var error by remember { mutableStateOf("") }
  val picked = remember(plan, state) { mutableStateMapOf<String, Boolean>() }
  val edits = remember(plan, state) { mutableStateMapOf<String, ShoppingPlan.Need>() }
  val amounts = remember(plan, state) { mutableStateMapOf<String, String>() }
  val costs = remember(plan, state) { mutableStateMapOf<String, String>() }
  var assigning by remember(plan, state) { mutableStateOf<List<ShoppingPlan.Need>>(emptyList()) }
  var priceFor by remember { mutableStateOf<ShoppingPlan.Need?>(null) }
  val factors = remember(plan, state) { mutableStateMapOf<String, String>() }
  val shown = remember(rows, products, query) {
    val term = query.trim()
    if (term.isBlank()) rows else rows.filter {
      val p = products[it.item]
      p != null && (p.name.contains(term, true) || p.category.contains(term, true) || p.barcodes.any { code -> code.contains(latinDigits(term)) })
    }
  }
  fun current(n: ShoppingPlan.Need): ShoppingPlan.Need = edits[n.item] ?: when {
    n.vendor != null && n.vendor !in vendors -> n.assigned(null)
    else -> n
  }
  fun amount(n: ShoppingPlan.Need) = amounts[n.item] ?: if (n.target > 0) decimal(n.displayCount(), 1000) else ""
  fun cost(n: ShoppingPlan.Need): String {
    costs[n.item]?.let { return it }
    n.priceMinor?.let { return decimal(it, 100) }
    if (n.pack?.factor == 0L) return ""
    val p = products[n.item] ?: return ""
    val base = PurchaseOrderBook.lastPriceMinor(data, n.vendor.orEmpty(), p, history[n.item].orEmpty())
    val minor = runCatching { n.pack?.price(base) ?: base }.getOrDefault(0L)
    return if (minor > 0) decimal(minor, 100) else ""
  }
  fun assign(targets: List<ShoppingPlan.Need>, id: String?, walk: Boolean, mark: String) {
    for (original in targets) {
      val n = current(original)
      if (n.vendor != id) costs.remove(n.item)
      edits[n.item] = n.assigned(id, walk, mark)
      picked[n.item] = true
    }
    error = ""
    assigning = emptyList()
  }
  val selected = rows.filter { picked[it.item] == true }
  var review by remember(plan, state) { mutableStateOf<Pair<ShoppingPlan, List<ShoppingPlan.Batch>>?>(null) }
  fun prepare(saveOnly: Boolean) {
    error = ""
    // Clearing a selection between groups must not erase a previous seller assignment.
    val wanted = rows.filter { picked[it.item] == true || it.item in edits || it.item in costs || !amounts[it.item].isNullOrBlank() }
      .ifEmpty { if (saveOnly) rows else emptyList() }
    if (wanted.isEmpty()) { error = S.invalid; return }
    if (!saveOnly) {
      val missing = selected.filter { current(it).let { n -> n.vendor == null && !n.walkIn } }
      if (missing.isNotEmpty()) { assigning = missing; return }
    }
    val targets = mutableListOf<ShoppingPlan.Need>()
    val groups = linkedMapOf<Pair<String?, String>, MutableList<PurchaseBook.Line>>()
    for (original in wanted) {
      val n = current(original)
      val p = products[n.item]
      if (p == null || !p.active || p.unit != n.unit) { error = S.missing; return }
      val receiving = !saveOnly && picked[n.item] == true
      if ((n.pack != null && n.pack.factor <= 0L) ||
        (n.item in factors && isCarton(p.unit) && isCarton(n.pack?.name.orEmpty()) && n.pack?.inside == null)) {
        error = p.name + " · " + (if (isCarton(n.pack?.name.orEmpty())) StrPurchaseWorkflow.cartonInvalid else S.badUnit)
        return
      }
      val digits = if (SalesEngine.isFractionalUnit(n.pack?.name ?: p.unit) || (n.pack == null && p.saleUnit.isNotBlank())) 3 else 0
      val q = ShoppingPlan.number(amount(n), digits)
      val base = q?.let { n.baseAmount(p, it) }
      if (base == null && (receiving || amount(n).isNotBlank())) {
        editing = n.item
        error = p.name + " · " + S.badUnit
        return
      }
      val price = ShoppingPlan.number(cost(n), 2)
      if (receiving && price == null) { priceFor = n; return }
      targets += n.copy(target = base ?: n.target, priceMinor = if (n.item in costs) price?.let(PurchaseOrderBook::minor) else n.priceMinor)
      if (receiving) groups.getOrPut(n.vendor to n.mark) { mutableListOf() }.add(n.line(q!!, price!!))
    }
    val frozen = plan.revised(state, targets, if (saveOnly) emptySet() else selected.mapTo(mutableSetOf()) { it.item }, !stored)
    if (saveOnly) submit(frozen, state, emptyList())
    else review = frozen to groups.map { (key, lines) -> ShoppingPlan.Batch(key.first, lines, false, key.first == null, key.second) }
  }
  val scroll = rememberLazyListState()
  LaunchedEffect(query, state.invoices.size) { scroll.scrollToItem(0) }
  val title = sourceTitle(plan.source) + " · " + MoneyText.date(plan.date)
  if (listing) {
    val sheet = remember(plan, data) {
      val export = plan.copy(lines = plan.lines.map { current(it) })
      export.fullSheet(data, ::amount) { it.vendor }
    }
    Column(modifier) {
      TextButton({ listing = false }) { Text(StrKit.close) }
      ProductListTools(title, plan.lines.size, true, { listing = false }) { sheet }
      LazyColumn {
        items(sheet.rows) { row ->
          Text(row.filter(String::isNotBlank).joinToString(" · "), Modifier.padding(vertical = 8.dp))
          HorizontalDivider()
        }
      }
    }
    androidx.activity.compose.BackHandler { listing = false }
    return
  }
  Column(modifier) {
    if (plan.lines.isNotEmpty()) {
      ListActions(query, { query = it; editing = null },
        shown.isNotEmpty() && shown.all { picked[it.item] == true },
        { value -> shown.forEach { picked[it.item] = value }; editing = null; error = "" },
        { listing = true }, state.invoices.size, { historyOpen = !historyOpen }, rows.isNotEmpty())
    }
    LazyColumn(Modifier.weight(1f), state = scroll, verticalArrangement = Arrangement.spacedBy(5.dp),
      contentPadding = PaddingValues(vertical = 6.dp)) {
      if (historyOpen || rows.isEmpty()) {
        val invoices = PurchaseViews.all(data, todayIso()).filter { v -> v.lines.any { it.purchaseId?.startsWith(plan.prefix) == true } }
        items(invoices) { view ->
          OutlinedCard({ open(MoneyPaths.purchase(view.key)) }, Modifier.fillMaxWidth()) {
            Text("#" + view.no + " · " + view.supplierName + " · " + MoneyText.afn(view.total), Modifier.padding(12.dp))
          }
        }
      }
      if (shown.isEmpty()) item { Text(if (rows.isEmpty() && state.invoices.isNotEmpty()) S.complete else StrStockDecisions.noMatches) }
      items(shown, key = { it.item }) { original ->
        val n = current(original)
        val p = products[n.item]
        val chosen = picked[n.item] == true
        if (p == null) Text(S.missing)
        else {
          val label = vendors[n.vendor]?.name ?: if (n.walkIn) n.mark.ifBlank { S.without } else S.pick
          ShoppingCard(p, stock.stock(p.id), chosen, label, n.vendor != null, n.walkIn,
            editing == p.id, { editing = if (editing == p.id) null else p.id },
            n.pack, amount(n), if (editing == p.id) cost(n) else "", {
              picked[p.id] = !chosen
              editing = if (chosen) null else p.id
              error = ""
            },
            { assigning = listOf(n) }, { priceFor = n }, data.productUnits, factors[p.id],
            { pack ->
              if (pack != n.pack) {
                val base = ShoppingPlan.number(amount(n), 3)?.let { n.baseAmount(p, it) }
                val count = if (base == null || pack == null) base else pack.exactCount(base)?.takeIf { it % 1000 == 0L }
                edits[n.item] = n.copy(pack = pack, priceMinor = null)
                amounts[n.item] = count?.let { decimal(it, 1000) }.orEmpty()
                factors.remove(n.item)
                costs.remove(n.item)
              }
              error = ""
            }, { text ->
              factors[p.id] = text
              edits[p.id] = n.withContents(text)
              costs.remove(p.id)
              error = ""
            }) {
            amounts[p.id] = it
            picked[p.id] = it.isNotBlank()
            error = ""
          }
        }
      }
    }
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    if (rows.isNotEmpty()) {
      if (selected.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
        Text(StrReports.itemCount(selected.size), Modifier.weight(1f), fontWeight = FontWeight.Bold)
        TextButton({ assigning = selected }) {
          Icon(Icons.Outlined.LocalShipping, null, Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(S.assign)
        }
        IconButton({ picked.clear(); editing = null; error = "" }) { Icon(Icons.Outlined.Close, S.clear, Modifier.size(20.dp)) }
      }
      Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ prepare(true) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(S.save) }
        if (selected.isNotEmpty()) Button({ prepare(false) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(S.review) }
      }
    }
  }
  if (assigning.isNotEmpty()) {
    val targets = assigning
    VendorPicker(vendors, targets.size, targets.singleOrNull()?.let { products[it.item]?.name },
      targets.singleOrNull()?.let { current(it).mark }.orEmpty(),
      { assigning = emptyList() }, { id, walk, mark -> assign(targets, id, walk, mark) }) {
      assigning = emptyList()
      onNew { id -> if (id != null) assign(targets, id, false, "") }
    }
  }
  priceFor?.let { n ->
    NumberPrompt(S.price + " " + (n.pack?.name ?: n.unit), cost(n), { priceFor = null }) {
      if (ShoppingPlan.number(it, 2) == null) false else {
        costs[n.item] = it
        picked[n.item] = true
        priceFor = null
        error = ""
        true
      }
    }
  }
  review?.let { (frozen, batches) ->
    ReviewPurchase(batches, vendors, products, frozen, free, busy, { review = null }) { final ->
      review = null
      submit(frozen, frozen.progress(data.purchases), final)
    }
  }
}
