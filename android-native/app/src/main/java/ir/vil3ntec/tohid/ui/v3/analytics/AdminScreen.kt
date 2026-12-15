package ir.vil3ntec.tohid.ui.v3.analytics

import androidx.compose.foundation.layout.*
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.nav.RoutePaths
import ir.vil3ntec.tohid.core.purchase.DemandForecast
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.todayIso
import ir.vil3ntec.tohid.ui.platform.rememberPurchaseOrderHost
import ir.vil3ntec.tohid.ui.screens.rememberOffMain
import ir.vil3ntec.tohid.ui.v3.*
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths

@Composable
fun AdminScreen(d: ShopData, onBack: (() -> Unit)?, onOpen: (String) -> Unit, groupName: String? = null, today: String = todayIso()) {
  val dated = ir.vil3ntec.tohid.data.BusinessProfile.of(BusinessDesks.type(androidx.compose.ui.platform.LocalContext.current)).datedStock
  val group = StockGroup.values().find { it.name == groupName && (it != StockGroup.EXPIRY || dated) }
  val mobile = !ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout.current
  if (dated && groupName == EXPIRY_REGISTER) {
    ExpiryRegister(d, today, onBack, onOpen)
    return
  }
  val groups = rememberOffMain(d, today, ExpiryEngine.nearDays, dated) { stockGroups(stockDecisions(d, today, dated)) }
  if (mobile && group == null) {
    ManagementOverview(d, today, dated, groups, onBack, onOpen)
    return
  }
  val shown = groups?.get(group)
  val caption = when (group) {
    StockGroup.BUY -> StrStockDecisions.buyHelp
    StockGroup.LOW -> StrStockDecisions.lowHelp
    StockGroup.EXPIRY -> StrStockDecisions.expiryHelp
    StockGroup.FAST -> StrStockDecisions.fastHelp
    StockGroup.SLOW -> StrStockDecisions.slowHelp
    StockGroup.SOLD -> StrStockDecisions.soldHelp
    StockGroup.UNSOLD -> StrStockDecisions.unsoldHelp
    StockGroup.IDLE -> StrStockDecisions.idleHelp
    StockGroup.STOCK -> StrStockDecisions.stockHelp
    null -> null
  }
  V3Scaffold(title = group?.let { it.title() } ?: Str.adminCenter, subtitle = caption, onBack = onBack) { pad ->
    if (group == StockGroup.BUY) {
      PurchaseAdvice(d, today, pad, onOpen)
    } else if (group == null && groups != null) {
      StockCards(groups, dated, Modifier.fillMaxSize().padding(pad)) { category ->
        onOpen(RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to category.name))
      }
    } else LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
      if (!mobile && group == StockGroup.EXPIRY && dated) item {
        V3NavRow(expiryTitle, Icons.Outlined.DateRange, hue = null, onClick = {
          onOpen(RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to EXPIRY_REGISTER))
        })
      }
      when {
        groups == null -> item { Text(StrReports.loading, Modifier.padding(16.dp)) }
        shown.isNullOrEmpty() -> item { Text(StrStockDecisions.noMatches, Modifier.padding(16.dp)) }
        else -> items(shown, key = { it.product.id }) { row ->
          val p = row.product
          val help = when (group) {
            StockGroup.IDLE -> StrStockDecisions.daysSinceMovement + " · " + row.daysSinceMovement
            StockGroup.LOW -> StrStockDecisions.minimumStock + " · " + qty(p.minStock) + " " + p.unit
            StockGroup.EXPIRY -> null
            else -> StrStockDecisions.netSales + " · " + qty(row.sold) + " " + p.unit
          }
          V3ListRow(p.name, subtitle = help, value = StrStockDecisions.stock + " " + qty(row.stock) + " " + p.unit,
            below = if (group != StockGroup.EXPIRY) null else ({
              Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                for (lot in row.lots.sortedBy { it.daysLeft }) {
                  val time = when {
                    lot.expired -> StrStockDecisions.expired
                    lot.daysLeft == 0L -> StrStockDecisions.expiresToday
                    else -> lot.daysLeft.toString() + " " + StrStockDecisions.daysToExpiry
                  }
                  Text("$time · ${lot.entry.expiryDate} · ${qty(lot.remaining)} ${p.unit}", style = V3Type.callout)
                }
              }
            }),
            onClick = { onOpen(ProductsPaths.item(p.id)) })
          V3Divider()
        }
      }
    }
  }
}

@Composable
private fun PurchaseAdvice(d: ShopData, today: String, pad: PaddingValues, onOpen: (String) -> Unit) {
  val repo = rememberPurchaseOrderHost().repo
  var attempt by remember { mutableStateOf(0) }
  var snapshot by remember(repo, attempt) { mutableStateOf<PurchaseOrderBook.PlanningSnapshot?>(null) }
  LaunchedEffect(repo, attempt) { snapshot = repo.planningSnapshot() }
  val orders = snapshot?.takeIf { it.complete }?.orders
  val advice = rememberOffMain(d, today, orders) { orders?.let { PurchaseSuggest.rows(d, it, today, smart = true) } }
  LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
    when {
      snapshot?.complete == false -> item {
        Column(Modifier.padding(16.dp)) {
          Text(StrPurchasePages.incompleteOrders)
          TextButton(onClick = { attempt++ }) { Text(StrTrust.retry) }
        }
      }
      advice == null -> item { Text(StrReports.loading, Modifier.padding(16.dp)) }
      advice.isEmpty() -> item { Text(StrPurchasePages.noActiveItems, Modifier.padding(16.dp)) }
      else -> items(advice, key = { it.product.id }) { row ->
        val f = row.forecast
        val decision = if (row.due) StrStockDecisions.suggestedPurchase + " " + qty(f.qtyMilli / 1000.0) + " " + row.product.unit
          else StrStockDecisions.hold
        val cover = if (f.daysLeft == null) StrStockDecisions.insufficientSales
          else StrStockDecisions.estimatedCover + " " + DemandForecast.coverText(f)
        V3ListRow(row.product.name, subtitle = decision, below = {
          Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            Text(cover + " · " + DemandForecast.confidenceText(f.confidence), style = V3Type.callout)
            Text(DemandForecast.why(f), style = V3Type.subhead)
          }
        },
          onClick = { onOpen(ProductsPaths.item(row.product.id)) })
        V3Divider()
      }
    }
  }
}

@Composable
internal fun StockCards(groups: Map<StockGroup, List<StockDecision>>, dated: Boolean, modifier: Modifier, open: (StockGroup) -> Unit) {
  val sections = listOf(
    StockGroup.BUY, StockGroup.LOW, StockGroup.EXPIRY, StockGroup.FAST, StockGroup.SLOW,
    StockGroup.SOLD, StockGroup.UNSOLD, StockGroup.IDLE, StockGroup.STOCK,
  ).filter { it != StockGroup.EXPIRY || dated }
  PersonalSectionList("admin", listOf(PersonalGroup("stock", "", sections)), { it.name }, { it.title() }, modifier) { category ->
    StockCategoryRow(category, groups[category]?.size) { open(category) }
  }
}

@Composable
private fun StockCategoryRow(section: StockGroup, count: Int?, open: () -> Unit) {
  val icon = when (section) {
    StockGroup.BUY -> Icons.Outlined.ShoppingCart
    StockGroup.EXPIRY -> Icons.Outlined.Schedule
    StockGroup.LOW -> Icons.Outlined.WarningAmber
    StockGroup.FAST -> Icons.Outlined.Star
    StockGroup.SLOW -> Icons.Outlined.Timelapse
    StockGroup.SOLD -> Icons.Outlined.Receipt
    StockGroup.UNSOLD -> Icons.Outlined.Inventory2
    StockGroup.IDLE -> Icons.Outlined.History
    StockGroup.STOCK -> Icons.Outlined.Storefront
  }
  V3NavRow(
    title = section.title(), icon = icon, hue = null,
    value = count?.let { StrReports.itemCount(it) },
    valueDot = if ((count ?: 0) > 0 && (section == StockGroup.LOW || section == StockGroup.EXPIRY)) PhoneV3.colors.waiting else null,
    onClick = open,
  )
}
