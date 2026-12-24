package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.core.i18n.StrDeskData
import ir.vil3ntec.tohid.ui.desk.DeskHues
import ir.vil3ntec.tohid.ui.desk.DeskKpi
import ir.vil3ntec.tohid.ui.desk.DeskKpiCard
import androidx.compose.foundation.layout.*
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.nav.RoutePaths
import ir.vil3ntec.tohid.ui.v3.products.ProductsListModel.Filter
import ir.vil3ntec.tohid.ui.screens.rememberOffMainFor
import ir.vil3ntec.tohid.data.*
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
  val filter = listOf(Filter.ALL, Filter.LOW, Filter.OUT).firstOrNull { groupName == "CATALOG_" + it.name }
  if (filter != null) {
    val title = when (filter) {
      Filter.LOW -> StrSheets.lowStock
      Filter.OUT -> StrSheets.outOfStock
      else -> StrStockDecisions.allProducts
    }
    val rows = rememberOffMainFor(filter, d) { catalogItems(d, filter) }
    V3Scaffold(title = title, onBack = onBack, overflow = listOf(
      V3MenuItem(Icons.Outlined.Inventory2, StrProducts.listTitle) { onOpen(ProductsPaths.list(filter.id)) },
    )) { pad -> ManagementProducts(title, today, rows, pad, onOpen, catalog = filter) }
    return
  }
  if (dated && (groupName == "EXPIRED" || groupName == "NEAR")) {
    val expired = groupName == "EXPIRED"
    val title = if (expired) StrShoppingLists.expired else StrShoppingLists.soon
    val rows = rememberOffMainFor(groupName, d, today, ExpiryEngine.nearDays) {
      datedRows(d, today, expired)
    }
    V3Scaffold(title = title, onBack = onBack) { pad ->
      ManagementProducts(title, today, rows, pad, onOpen, StockGroup.EXPIRY, source = groupName)
    }
    return
  }
  if (dated && groupName == EXPIRY_REGISTER) {
    val rows = rememberOffMain(d, today) { currentLots(d, today).values.map { expiryItem(it) } }
    V3Scaffold(title = expiryTitle, onBack = onBack) { pad ->
      ManagementProducts(expiryTitle, today, rows, pad, onOpen, StockGroup.EXPIRY, source = EXPIRY_REGISTER)
    }
    return
  }
  if (group == null) {
    val groups = rememberOffMain(d, today, ExpiryEngine.nearDays, dated) { stockGroups(stockDecisions(d, today, dated)) }
    if (mobile) ManagementOverview(d, today, dated, groups, onBack, onOpen)
    else V3Scaffold(title = Str.adminCenter, onBack = if (LocalDeskPageTitle.current == Str.adminCenter) null else onBack) { pad ->
      if (groups == null) Text(StrReports.loading, Modifier.padding(pad).padding(16.dp))
      else StockCards(groups, dated, Modifier.fillMaxSize().padding(pad)) { category ->
        onOpen(RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to category.name))
      }
    }
    return
  }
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
  }
  V3Scaffold(title = group.title(), subtitle = caption, onBack = onBack) { pad ->
    if (group == StockGroup.BUY) PurchaseAdvice(d, today, pad, onOpen)
    else {
      val rows = rememberOffMainFor(group, d, today, dated, ExpiryEngine.nearDays) { step ->
        stockGroups(stockDecisions(d, today, dated)).getValue(group).map { step(); decisionItem(it, group) }
      }
      Column(Modifier.fillMaxSize().padding(pad)) {
        if (!mobile && group == StockGroup.EXPIRY) {
          V3NavRow(expiryTitle, Icons.Outlined.DateRange, hue = null, onClick = {
            onOpen(RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to EXPIRY_REGISTER))
          })
        }
        ManagementProducts(group.title(), today, rows, PaddingValues(0.dp), onOpen, group)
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
  if (snapshot?.complete == false) {
    Column(Modifier.padding(pad).padding(16.dp)) {
      Text(StrPurchasePages.incompleteOrders)
      TextButton(onClick = { attempt++ }) { Text(StrTrust.retry) }
    }
    return
  }
  val advice = rememberOffMain(d, today, orders) {
    orders?.let { PurchaseSuggest.rows(d, it, today, smart = true).map(::purchaseItem) }
  }
  ManagementProducts(StrStockDecisions.buyTitle, today, advice, pad, onOpen, StockGroup.BUY)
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
  if (ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout.current) {
    val hue = when (section) {
      StockGroup.LOW, StockGroup.EXPIRY -> if ((count ?: 0) > 0) "debtors" else "warehouse"
      StockGroup.BUY -> "purchase"
      StockGroup.SOLD, StockGroup.FAST -> "receipts"
      StockGroup.SLOW, StockGroup.UNSOLD, StockGroup.IDLE -> "expenses"
      StockGroup.STOCK -> "products"
    }
    DeskKpiCard(
      DeskKpi(section.title(), count?.let { StrReports.itemCount(it) } ?: StrDeskData.show, icon, DeskHues.tone(hue)),
      Modifier.fillMaxWidth(), onClick = open,
    )
    return
  }
  V3NavRow(
    title = section.title(), icon = icon, hue = null,
    value = count?.let { StrReports.itemCount(it) },
    valueDot = if ((count ?: 0) > 0 && (section == StockGroup.LOW || section == StockGroup.EXPIRY)) PhoneV3.colors.waiting else null,
    onClick = open,
  )
}
