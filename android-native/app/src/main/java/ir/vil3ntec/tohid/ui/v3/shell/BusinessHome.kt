package ir.vil3ntec.tohid.ui.v3.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.ui.v3.account.AccountPaths
import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.data.BusinessDesks
import ir.vil3ntec.tohid.ui.v3.money.MoneyPaths
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import ir.vil3ntec.tohid.ui.v3.online.OnlinePaths
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths
import ir.vil3ntec.tohid.ui.v3.sales.SalesPaths
import ir.vil3ntec.tohid.ui.v3.stock.StockPaths

internal data class BusinessMenu(val title: String, val options: List<Pair<String, String>>)

internal val LocalBusinessMenu = staticCompositionLocalOf<BusinessMenu?> { null }

@Composable
internal fun BusinessDropdown(menu: BusinessMenu, expanded: Boolean, dismiss: () -> Unit, onOpen: (String) -> Unit) {
  DropdownMenu(expanded = expanded, onDismissRequest = dismiss) {
    menu.options.forEach { (path, title) ->
      DropdownMenuItem(text = { Text(title) }, onClick = { dismiss(); onOpen(path) })
    }
  }
}

@Composable
internal fun RouteScope.BusinessHome(content: @Composable () -> Unit) {
  val type = BusinessDesks.type(LocalContext.current)
  if (type == "retail") { content(); return }
  val (defaultLabel, paths) = when (type) {
    "wholesale" -> StrBusiness.wholesale to listOf(MoneyPaths.PURCHASE_ORDERS, StockPaths.PLACES, StockPaths.TRANSFERS, MoneyPaths.DEBTORS, OnlinePaths.ORDERS, OnlinePaths.DELIVERY)
    "mobile" -> StrBusiness.mobile to listOf(ProductsPaths.new(), ProductsPaths.LIST, MoneyPaths.DEBTORS, SalesPaths.SALE)
    "auto_parts" -> StrBusiness.autoParts to listOf(ProductsPaths.LIST, ProductsPaths.new(), StockPaths.PLACES)
    else -> { content(); return }
  }
  val context = LocalContext.current
  val key = BusinessDesks.catalogKey(context)
  val label = BusinessDesks.cached(context).typeTitles[key]?.takeIf { key != type && it.length in 1..80 } ?: defaultLabel
  val profile = ir.vil3ntec.tohid.data.BusinessProfile.of(type)
  val options = (listOf(AccountPaths.BUSINESSES, ShellTargets.PROFILE) + paths).mapNotNull { path ->
    nav.resolve(path)?.takeIf { it.allowed(access) }?.let {
      path to when (path) {
        ProductsPaths.LIST -> profile.catalogTitle
        ProductsPaths.new() -> profile.newItem
        else -> it.route.title()
      }
    }
  }
  val menu = BusinessMenu(label, options)
  if (desk) {
    // The desktop dashboard starts with KPI tiles and has no phone-style title row.
    var expanded by remember(type) { mutableStateOf(false) }
    Column {
      Box {
        TextButton(onClick = { expanded = true }) { Text(label + " ▾") }
        BusinessDropdown(menu, expanded, { expanded = false }) { nav.open(it) }
      }
      Box(Modifier.weight(1f)) { content() }
    }
  } else {
    CompositionLocalProvider(LocalBusinessMenu provides menu) { content() }
  }
}
