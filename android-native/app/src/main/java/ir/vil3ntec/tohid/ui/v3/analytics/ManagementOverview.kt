package ir.vil3ntec.tohid.ui.v3.analytics

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.nav.RoutePaths
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.displayDate
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.screens.rememberOffMain
import ir.vil3ntec.tohid.ui.platform.rememberPurchaseOrderHost
import ir.vil3ntec.tohid.ui.theme.ManagementPalette
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.*
import ir.vil3ntec.tohid.ui.v3.products.ProductsListModel
import ir.vil3ntec.tohid.ui.v3.products.ProductsListModel.Filter
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths

internal const val EXPIRY_REGISTER = "ALL_EXPIRIES"
internal val expiryTitle get() = StrStockDecisions.expiryRegister
private val blue = ManagementPalette.blue
private val amber = ManagementPalette.amber
private val red = ManagementPalette.red
private data class Entry(val group: StockGroup, val icon: ImageVector, val color: Color)
private val inventory = listOf(Entry(StockGroup.STOCK, Icons.Outlined.Storefront, ManagementPalette.teal),
  Entry(StockGroup.LOW, Icons.Outlined.WarningAmber, red), Entry(StockGroup.UNSOLD, Icons.Outlined.Inventory2, amber),
  Entry(StockGroup.IDLE, Icons.Outlined.History, ManagementPalette.slate))
private val sales = listOf(Entry(StockGroup.FAST, Icons.Outlined.TrendingUp, ManagementPalette.green),
  Entry(StockGroup.SLOW, Icons.Outlined.TrendingDown, ManagementPalette.orange), Entry(StockGroup.SOLD, Icons.Outlined.Receipt, ManagementPalette.purple))
private val buying = listOf(Entry(StockGroup.BUY, Icons.Outlined.ShoppingCart, blue))
internal val managementPaper @Composable get() = if (PhoneV3.colors.bg.luminance() > 0.5f) Color.White else PhoneV3.colors.card
private val background @Composable get() = if (PhoneV3.colors.bg.luminance() > 0.5f) ManagementPalette.background else PhoneV3.colors.bg
private val ink @Composable get() = if (managementPaper == Color.White) ManagementPalette.ink else PhoneV3.colors.ink
private val muted @Composable get() = if (managementPaper == Color.White) ManagementPalette.slate else PhoneV3.colors.inkMuted

@Composable
internal fun ManagementOverview(d: ShopData, today: String, dated: Boolean, groups: Map<StockGroup, List<StockDecision>>?,
  onBack: (() -> Unit)?, open: (String) -> Unit) {
  val context = LocalContext.current
  val user = LedgerOwner.currentUser(context)
  val shop = LedgerOwner.currentShop(context)
  var editing by rememberSaveable(user, shop) { mutableStateOf(false) }
  val order = remember(context, user, shop, editing) {
    context.getSharedPreferences("section-order", 0).getString("admin/${user.length}/$user/$shop", null).orEmpty().lines()
  }
  fun openGroup(g: StockGroup) = open(RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to g.name))
  val menu = V3MenuItem(Icons.Outlined.SwapVert, if (editing) StrKit.done else StrStockDecisions.editOrder) { editing = !editing }
  V3Scaffold(title = Str.adminCenter, onBack = if (editing) ({ editing = false }) else onBack,
    overflow = listOf(menu), backdrop = Modifier.background(background)) { pad ->
    if (editing) {
      if (groups != null) StockCards(groups, dated, Modifier.fillMaxSize().padding(pad), ::openGroup)
      return@V3Scaffold
    }
    val counts = rememberOffMain(d) { ProductsListModel.counts(d.products, ShopStore.index(d)::stock) }
    val lots = if (dated) rememberOffMain(d, today) { currentLots(d, today) } else null
    val repo = rememberPurchaseOrderHost().repo
    val planning by produceState<PurchaseOrderBook.PlanningSnapshot?>(null, repo, shop) {
      value = repo.planningSnapshot()
    }
    val orders = planning?.takeIf { it.complete }?.orders
    val due = if (orders == null) null else rememberOffMain(d, today, orders) {
      PurchaseSuggest.rows(d, orders, today, smart = true).count { it.due }
    }
    val sections = listOf(StrStockDecisions.inventoryManagement to inventory,
      StrStockDecisions.salesAnalysis to sales, StrStockDecisions.purchasing to buying)
    Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
      LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
          BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 342.dp || LocalDensity.current.fontScale > 1.2f
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Summary(StrStockDecisions.allProducts, Icons.Outlined.Widgets, blue, ManagementPalette.blueSurface, counts?.get(Filter.ALL), compact, Modifier.weight(1f)) { open(ProductsPaths.list()) }
              Summary(StrSheets.lowStock, Icons.Outlined.WarningAmber, amber, ManagementPalette.amberSurface, counts?.get(Filter.LOW), compact, Modifier.weight(1f)) { open(ProductsPaths.list(Filter.LOW.id)) }
              Summary(StrSheets.outOfStock, Icons.Outlined.Inventory2, red, ManagementPalette.redSurface, counts?.get(Filter.OUT), compact, Modifier.weight(1f)) { open(ProductsPaths.list(Filter.OUT.id)) }
            }
          }
        }
        sections.forEach { (label, entries) -> item(key = entries.first().group.name) {
          Section(label) {
            val sorted = entries.sortedBy { order.indexOf(it.group.name).let { n -> if (n < 0) Int.MAX_VALUE else n } }
            sorted.forEachIndexed { i, entry ->
              if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = PhoneV3.colors.hairline)
              ManagementRow(entry.group.title(), entry.icon, entry.color, if (entry.group == StockGroup.BUY) due else groups?.get(entry.group)?.size,
                warning = entry.group == StockGroup.LOW) { openGroup(entry.group) }
            }
          }
        } }
        if (dated) item {
          Section(expiryTitle) {
            ManagementRow(StrStockDecisions.expiryTitle, Icons.Outlined.WarningAmber, red, groups?.get(StockGroup.EXPIRY)?.size, warning = true) { openGroup(StockGroup.EXPIRY) }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = PhoneV3.colors.hairline)
            ManagementRow(expiryTitle, Icons.Outlined.DateRange, blue, lots?.size) {
              open(RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to EXPIRY_REGISTER))
            }
          }
        }
        if (ShopRole.canSeeMoney(context)) item { ManagementWeek(d, today) }
      }
    }
  }
}

@Composable
private fun Summary(label: String, icon: ImageVector, tint: Color, light: Color, count: Int?, compact: Boolean, modifier: Modifier, open: () -> Unit) {
  val fill = if (managementPaper == Color.White) light else tint.copy(alpha = .15f).compositeOver(managementPaper)
  Surface(modifier.fillMaxHeight(), shape = RoundedCornerShape(16.dp), color = fill, shadowElevation = 1.dp) {
    Box(Modifier.clickable(onClick = open).heightIn(min = 72.dp).padding(8.dp), contentAlignment = Alignment.Center) {
      val number: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(label, style = V3Type.subhead, color = ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
          Count(count, true)
        }
      }
      if (compact) Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, null, Modifier.size(24.dp), tint = tint); number() }
      else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, Modifier.size(24.dp), tint = tint); Box(Modifier.weight(1f, fill = false)) { number() }
      }
    }
  }
}

@Composable
private fun Count(n: Int?, summary: Boolean, alert: Boolean = false) {
  Crossfade(n, animationSpec = tween(180), label = "inventory-count") { current ->
    val value = if (current == null) "—" else if (summary) qty(current.toDouble()) else StrReports.itemCount(current)
    Text(value, style = if (summary) V3Type.title else V3Type.subhead,
      color = if (alert) PhoneV3.colors.negative else if (summary && current != 0) ink else muted)
  }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, Modifier.padding(start = 4.dp).semantics { heading() }, style = V3Type.headline, color = muted)
    Surface(shape = RoundedCornerShape(18.dp), color = managementPaper, shadowElevation = 1.dp) { Column(content = content) }
  }
}

@Composable
private fun ManagementRow(label: String, icon: ImageVector, tint: Color, count: Int?, warning: Boolean = false, open: () -> Unit) {
  val alert = warning && count != null && count > 0
  Row(Modifier.fillMaxWidth().clickable(onClick = open).heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(Modifier.size(40.dp).background(tint.copy(alpha = .10f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
      Icon(icon, null, Modifier.size(24.dp), tint = tint)
    }
    Text(label, Modifier.weight(1f), style = V3Type.body, color = ink)
    Box(Modifier.widthIn(max = 88.dp)) {
      Box(if (alert) Modifier.background(red.copy(alpha = .10f), RoundedCornerShape(8.dp)).padding(horizontal = 5.dp, vertical = 2.dp) else Modifier) {
        Count(count, false, alert)
      }
    }
    Icon(if (LocalLayoutDirection.current == LayoutDirection.Rtl) Icons.Outlined.ChevronLeft else Icons.Outlined.ChevronRight,
      null, Modifier.size(18.dp), tint = muted)
  }
}

internal fun currentLots(d: ShopData, today: String) =
  ExpiryEngine.lots(d, today).filter { it.product.active }.groupBy { it.product.id }

@Composable
internal fun ExpiryRegister(d: ShopData, today: String, back: (() -> Unit)?, open: (String) -> Unit) {
  val products = rememberOffMain(d, today) { currentLots(d, today).values.toList() }
  V3Scaffold(title = expiryTitle, onBack = back) { pad ->
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
      when {
        products == null -> item { Text(StrReports.loading, Modifier.padding(16.dp)) }
        products.isEmpty() -> item { Text(StrStockDecisions.noMatches, Modifier.padding(16.dp)) }
        else -> items(products, key = { it.first().product.id }) { lots ->
          val product = lots.first().product
          V3ListRow(product.name, below = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
              for (lot in lots) {
                val state = when {
                  lot.expired -> StrStockDecisions.expired
                  lot.daysLeft == 0L -> StrStockDecisions.expiresToday
                  else -> "${lot.daysLeft} ${StrStockDecisions.daysToExpiry}"
                }
                Text(listOf(displayDate(lot.entry.expiryDate), lot.entry.batch, state,
                  qty(lot.remaining) + " " + product.unit).filter { it.isNotBlank() }.joinToString(" · "), style = V3Type.callout)
              }
            }
          }, onClick = { open(ProductsPaths.item(product.id)) })
          V3Divider()
        }
      }
    }
  }
}
