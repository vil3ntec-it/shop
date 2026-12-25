package ir.vil3ntec.tohid.ui.v3.money

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import ir.vil3ntec.tohid.ui.theme.Shop
import ir.vil3ntec.tohid.ui.screens.ProductListModel
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.i18n.StrShoppingLists as S
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.todayIso
import ir.vil3ntec.tohid.ui.platform.rememberPurchaseOrderHost
import ir.vil3ntec.tohid.ui.screens.rememberOffMainFor
import ir.vil3ntec.tohid.ui.v3.V3Scaffold
import ir.vil3ntec.tohid.ui.v3.analytics.*
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import ir.vil3ntec.tohid.ui.v3.products.ProductsListModel.Filter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun sourceTitle(source: String) = when (source) {
  "CATALOG_OUT" -> S.out
  "CATALOG_LOW" -> S.runningLow
  "BUY" -> StrStockDecisions.buyTitle
  EXPIRY_REGISTER -> expiryTitle
  "EXPIRED" -> S.expired
  "NEAR" -> S.soon
  "ALERT" -> S.alert
  "FREE" -> S.free
  else -> StockGroup.values().find { it.name == source }?.title?.invoke() ?: StrStockDecisions.allProducts
}

internal fun shoppingPlan(
  d: ShopData, today: String, source: String, id: String, snapshot: PurchaseOrderBook.PlanningSnapshot,
): ShoppingPlan {
  val advice = PurchaseSuggest.rows(d, snapshot.orders, today, smart = true)
  val ids = when (source) {
    "ALERT" -> ShoppingReminder.of(stockDecisions(d, today, false)).ids
    "BUY" -> advice.filter { it.due }.map { it.product.id }
    "FREE", "CATALOG_ALL" -> advice.map { it.product.id }
    "CATALOG_LOW", "CATALOG_OUT" -> catalogItems(d, Filter.valueOf(source.removePrefix("CATALOG_"))).map { it.product.id }
    "EXPIRED", "NEAR" -> datedRows(d, today, source == "EXPIRED").map { it.product.id }
    EXPIRY_REGISTER -> currentLots(d, today).keys.toList()
    else -> StockGroup.values().find { it.name == source }?.let { group ->
      stockGroups(stockDecisions(d, today, group == StockGroup.EXPIRY))[group].orEmpty().map { it.product.id }
    }.orEmpty()
  }
  val plans = advice.associateBy { it.product.id }
  val inventory = ShopStore.index(d)
  val vendors = d.suppliers.filterNot(ShoppingPlan::isCash).mapTo(mutableSetOf()) { it.id }
  return ShoppingPlan(id, today, source, ids.distinct().mapNotNull { pid ->
    val row = plans[pid] ?: return@mapNotNull null
    val target = when {
      source == "CATALOG_ALL" || source == "FREE" -> 0L
      snapshot.complete -> row.forecast.qtyMilli
      else -> PurchaseOrderBook.milli((row.product.minStock - inventory.stock(pid)).coerceAtLeast(0.0))
    }
    ShoppingPlan.Need(pid, row.product.unit, target, row.supplierId?.takeIf { source != "FREE" && it in vendors }, walkIn = source == "FREE")
  })
}

@Composable
internal fun RouteScope.ShoppingListsRoute() {
  val context = LocalContext.current
  val today = todayIso()
  val shelf = remember(store) { ShoppingShelf(context) }
  val scope = rememberCoroutineScope()
  val source = args.query("source")
  val existing = args.query("plan")
  val management = access.allows(setOf(ir.vil3ntec.tohid.core.nav.Need.MANAGE)) &&
    ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability.current.enabled(AnalyticsPaths.ADMIN)
  val allowed = canShopLists() && (management || source == null || source in listOf("LOW", "BUY", "ALERT", "FREE", "CATALOG_ALL", "CATALOG_OUT", "CATALOG_LOW"))
  var revision by remember { mutableStateOf(0) }
  val saved = rememberOffMainFor(shelf, revision) { runCatching { shelf.load() } }
  val plans = saved?.getOrNull()
  val open: (String) -> Unit = { nav.open(it) }
  V3Scaffold(title = (source ?: plans?.find { it.id == existing }?.source)?.let(::sourceTitle) ?: S.title, onBack = { back() }, largeTitle = false) { pad ->
    Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
      val body = Modifier.widthIn(max = 760.dp).fillMaxSize().padding(horizontal = 12.dp)
      when {
        !allowed -> Text(StrProducts.saveFailed)
        saved == null -> Text(StrReports.loading)
        plans == null -> Text(StrProducts.saveFailed)
        existing == null && source == null -> ListsHome(plans, data, body, open)
        else -> {
          val freshId = rememberSaveable(source) { moneyId() }
          val planId = existing ?: freshId
          val stored = plans.find { it.id == planId }
          var prepared by remember(planId) { mutableStateOf<ShoppingPlan?>(null) }
          var incomplete by remember(planId) { mutableStateOf(false) }
          if (stored == null && existing == null && source != null && prepared == null) {
            val repo = rememberPurchaseOrderHost().repo
            val initial = remember(planId) { data }
            LaunchedEffect(planId, revision) {
              val snapshot = when (source) {
                "BUY" -> repo.planningSnapshot()
                "FREE", "CATALOG_ALL" -> null
                else -> kotlinx.coroutines.withTimeoutOrNull(2200L) { repo.planningSnapshot() }
              } ?: PurchaseOrderBook.PlanningSnapshot(emptyList(), false)
              incomplete = !snapshot.complete
              if (!incomplete || source != "BUY") prepared = withContext(Dispatchers.Default) {
                shoppingPlan(initial, today, source, planId, snapshot)
              }
            }
          }
          val plan = stored ?: prepared
          var busy by remember { mutableStateOf(false) }
          if (plan == null) {
            when {
              existing != null -> Text(S.stale)
              incomplete -> TextButton(onClick = { incomplete = false; revision++ }) { Text(StrPurchasePages.incompleteOrders + " · " + StrTrust.retry) }
              else -> Text(StrReports.loading)
            }
          } else {
            ShoppingEditor(plan, data, body, stored != null, busy, open, onNew = { done ->
              nav.openForResult(MoneyPaths.NEW_SUPPLIER) { done(it) }
            }, submit = { frozen, progress, batches ->
              if (!busy) {
                busy = true
                scope.launch {
                  try {
                    val ok = withContext(Dispatchers.Default) { runCatching { shelf.save(frozen, stored) }.getOrDefault(false) }
                    if (!ok) toasts.show(StrProducts.saveFailed)
                    else {
                      prepared = frozen
                      revision++
                      if (batches.isEmpty()) toasts.show(StrMoney.saved)
                      else {
                        val now = System.currentTimeMillis()
                        val date = todayIso()
                        MoneyWriter.recordPurchase(store, toasts, context) { latest ->
                          if (!shelf.current()) PurchaseBook.Result.Failed(S.stale)
                          else frozen.receive(latest, progress, batches, date, now, ::moneyId)
                        }
                      }
                    }
                  } finally { busy = false }
                }
              }
            })
          }
        }
      }
    }
  }
}

@Composable
private fun ListsHome(plans: List<ShoppingPlan>, data: ShopData, modifier: Modifier, open: (String) -> Unit) {
  val counts = rememberOffMainFor(data) {
    val inventory = ShopStore.index(data)
    data.products.groupingBy { ProductListModel.status(it, inventory.stock(it.id)) }.eachCount()
  }
  val c = Shop.colors
  var manual by remember { mutableStateOf(false) }
  val rows = remember(plans, data.purchases) {
    val receipts = data.purchases.filter { it.id.startsWith("sl") }.groupBy { it.id.substringBefore('-') }
    plans.map { it to it.progress(receipts["sl" + it.id].orEmpty()) }.sortedBy { it.second.pending.isEmpty() }
  }
  LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(S.create, Modifier.weight(1f), color = c.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Box {
          IconButton({ manual = true }) { Icon(Icons.Outlined.Add, S.tools, tint = c.primary) }
          DropdownMenu(manual, { manual = false }) {
            for (source in listOf("FREE", "CATALOG_ALL")) {
              DropdownMenuItem(text = { Text(sourceTitle(source)) }, onClick = { manual = false; open(MoneyPaths.lists(source)) })
            }
          }
        }
      }
    }
    items(listOf("CATALOG_LOW", "CATALOG_OUT", "BUY")) { source ->
      val low = source == "CATALOG_LOW"
      val out = source == "CATALOG_OUT"
      val accent = if (low) c.warning else if (out) c.danger else c.primary
      val count = counts?.get(if (low) ProductListModel.Status.LOW else ProductListModel.Status.OUT) ?: 0
      OutlinedCard(onClick = { open(MoneyPaths.lists(source)) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Box(Modifier.size(34.dp).background(accent.copy(alpha = .11f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(if (low) Icons.Outlined.Inventory2 else if (out) Icons.Outlined.Warning else Icons.Outlined.ShoppingCart,
              null, Modifier.size(22.dp), tint = accent)
          }
          Column(Modifier.weight(1f)) {
            Text(sourceTitle(source), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            if (!low && !out) Text(S.autoHint, style = MaterialTheme.typography.bodySmall, color = c.muted)
          }
          if ((low || out) && counts != null) Text(StrReports.itemCount(count), fontWeight = FontWeight.SemiBold, color = accent)
        }
      }
    }
    if (rows.isNotEmpty()) item { Text(S.saved, Modifier.padding(top = 12.dp), color = c.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
    items(rows, key = { it.first.id }) { (plan, state) ->
      OutlinedCard(onClick = { open(MoneyPaths.lists(plan = plan.id)) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(sourceTitle(plan.source), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(MoneyText.date(plan.date) + "  ·  " + StrReports.itemCount(plan.lines.size), style = MaterialTheme.typography.bodySmall, color = c.muted)
          }
          Text(if (state.pending.isEmpty()) S.complete else S.rest + " " + state.pending.size,
            color = if (state.pending.isEmpty()) c.success else c.primary, fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}
