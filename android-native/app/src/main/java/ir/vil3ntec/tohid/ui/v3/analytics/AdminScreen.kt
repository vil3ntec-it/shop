package ir.vil3ntec.tohid.ui.v3.analytics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import ir.vil3ntec.tohid.ui.theme.PhoneV3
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
  val group = StockGroup.values().find { it.name == groupName }
  val groups = rememberOffMain(d, today, ExpiryEngine.nearDays) { stockGroups(stockDecisions(d, today)) }
  val shown = groups?.get(group)
  val caption = when (group) {
    StockGroup.FAST, StockGroup.SLOW -> StrStockDecisions.medianComparison
    StockGroup.IDLE -> StrStockDecisions.idlePeriod
    else -> null
  }
  V3Scaffold(title = group?.let { it.title() } ?: Str.adminCenter, subtitle = caption, onBack = onBack) { pad ->
    if (group == StockGroup.BUY) {
      PurchaseAdvice(d, today, pad, onOpen)
    } else if (group == null && groups != null) {
      StockCards(groups, Modifier.fillMaxSize().padding(pad)) { category ->
        onOpen(RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to category.name))
      }
    } else LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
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
private fun StockCards(groups: Map<StockGroup, List<StockDecision>>, modifier: Modifier, open: (StockGroup) -> Unit) {
  val c = PhoneV3.colors
  val sections = listOf(StockGroup.BUY, StockGroup.EXPIRY, StockGroup.LOW, StockGroup.FAST,
    StockGroup.SLOW, StockGroup.SOLD, StockGroup.UNSOLD, StockGroup.IDLE, StockGroup.STOCK)
  LazyVerticalGrid(GridCells.Adaptive(280.dp), modifier, contentPadding = PaddingValues(16.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    items(sections, key = { it.name }) { section ->
      val products = groups[section].orEmpty()
      val (icon, help) = when (section) {
        StockGroup.BUY -> Icons.Outlined.ShoppingCart to StrStockDecisions.buyHelp
        StockGroup.EXPIRY -> Icons.Outlined.Schedule to StrStockDecisions.expiryHelp
        StockGroup.LOW -> Icons.Outlined.WarningAmber to StrStockDecisions.lowHelp
        StockGroup.FAST -> Icons.Outlined.Star to StrStockDecisions.fastHelp
        StockGroup.SLOW -> Icons.Outlined.Timelapse to StrStockDecisions.slowHelp
        StockGroup.SOLD -> Icons.Outlined.Receipt to StrStockDecisions.soldHelp
        StockGroup.UNSOLD -> Icons.Outlined.Inventory2 to StrStockDecisions.unsoldHelp
        StockGroup.IDLE -> Icons.Outlined.History to StrStockDecisions.idleHelp
        StockGroup.STOCK -> Icons.Outlined.Storefront to StrStockDecisions.stockHelp
      }
      val action = if (section == StockGroup.BUY) StrStockDecisions.viewAdvice else StrStockDecisions.viewProducts
      V3Card(Modifier.clickable(role = Role.Button, onClickLabel = action) { open(section) }, padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          V3IconTile(icon, if (section == StockGroup.EXPIRY || section == StockGroup.LOW) V3Hue.ORANGE else V3Hue.TEAL)
          Text(section.title(), Modifier.weight(1f), style = V3Type.title, color = c.ink)
        }
        Spacer(Modifier.height(10.dp))
        Text(help, style = V3Type.callout, color = c.ink)
        if (products.isNotEmpty()) {
          Text(products.take(2).joinToString(StrStockDecisions.separator) { it.product.name }, style = V3Type.subhead, color = c.inkMuted)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(action, style = V3Type.rowTitle, color = c.ink)
          if (section != StockGroup.BUY) Text(StrReports.itemCount(products.size), style = V3Type.subhead, color = c.inkMuted)
        }
      }
    }
  }
}
