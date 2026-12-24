package ir.vil3ntec.tohid.ui.v3.money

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
  "CATALOG_OUT" -> StrSheets.outOfStock
  "CATALOG_LOW" -> StrSheets.lowStock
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
    ShoppingPlan.Need(pid, row.product.unit, target, row.supplierId?.takeIf { it in vendors })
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
  val allowed = canShopLists() && (management || source == null || source in listOf("LOW", "BUY", "ALERT", "FREE", "CATALOG_ALL"))
  var revision by remember { mutableStateOf(0) }
  val saved = rememberOffMainFor(shelf, revision) { runCatching { shelf.load() } }
  val plans = saved?.getOrNull()
  val open: (String) -> Unit = { nav.open(it) }
  V3Scaffold(title = if (source == null) S.title else sourceTitle(source), onBack = { back() }, largeTitle = false) { pad ->
    Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
      val body = Modifier.widthIn(max = 960.dp).fillMaxSize().padding(horizontal = 12.dp)
      when {
        !allowed -> Text(StrProducts.saveFailed)
        saved == null -> Text(StrReports.loading)
        plans == null -> Text(StrProducts.saveFailed)
        existing == null && source == null -> ListsHome(plans, data, body, management, open)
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
                    val ok = withContext(Dispatchers.Default) { runCatching { shelf.save(frozen) }.getOrDefault(false) }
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
private fun ListsHome(plans: List<ShoppingPlan>, data: ShopData, modifier: Modifier, management: Boolean, open: (String) -> Unit) {
  val dated = BusinessProfile.of(BusinessDesks.type(LocalContext.current)).datedStock
  val sources = listOf("LOW", "CATALOG_OUT") + (if (dated) listOf("EXPIRED", "NEAR", EXPIRY_REGISTER) else emptyList()) +
    listOf("FAST", "SLOW", "SOLD", "UNSOLD", "IDLE", "STOCK", "CATALOG_ALL", "BUY")
  val receipts = remember(data.purchases) { data.purchases.filter { it.id.startsWith("sl") }.groupBy { it.id.substringBefore('-') } }
  val rows = remember(plans, receipts) { plans.map { it to it.progress(receipts["sl" + it.id].orEmpty()) }.sortedBy { it.second.pending.isEmpty() } }
  LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
    if (management) {
      item { Text(S.inventory, style = MaterialTheme.typography.titleMedium) }
      items(sources.chunked(2)) { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          pair.forEach { group ->
            OutlinedCard(
              onClick = { open(ir.vil3ntec.tohid.core.nav.RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to group)) },
              modifier = Modifier.weight(1f),
            ) {
              Text(sourceTitle(group), Modifier.padding(12.dp), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = if (group == "EXPIRED" || group == "CATALOG_OUT") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
          }
          if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
      }
    }
    item {
      Text(S.create, style = MaterialTheme.typography.titleMedium)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ open(MoneyPaths.lists("LOW")) }, Modifier.weight(1f)) { Text(S.low) }
        OutlinedButton({ open(MoneyPaths.lists("FREE")) }, Modifier.weight(1f)) { Text(S.free) }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ open(MoneyPaths.lists("BUY")) }, Modifier.weight(1f)) { Text(StrStockDecisions.buyTitle) }
        OutlinedButton({ open(MoneyPaths.lists("CATALOG_ALL")) }, Modifier.weight(1f)) { Text(StrStockDecisions.allProducts) }
      }
      Text(S.saved, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleMedium)
      if (rows.isEmpty()) Text(S.planHint)
    }
    items(rows, key = { it.first.id }) { (plan, state) ->
      OutlinedCard(onClick = { open(MoneyPaths.lists(plan = plan.id)) }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
          Text(sourceTitle(plan.source) + "  ·  " + MoneyText.date(plan.date), style = MaterialTheme.typography.titleMedium)
          val detail = if (state.pending.isEmpty()) S.complete else S.rest + " " + state.pending.size
          Text(StrReports.itemCount(plan.lines.size) + "   ·   " + detail + "   ·   " + S.history + " " + state.invoices.size)
        }
      }
    }
  }
}
