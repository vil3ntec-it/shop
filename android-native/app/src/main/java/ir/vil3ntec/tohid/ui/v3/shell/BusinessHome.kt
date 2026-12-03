package ir.vil3ntec.tohid.ui.v3.shell

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.data.BusinessDesks
import ir.vil3ntec.tohid.ui.v3.money.MoneyPaths
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import ir.vil3ntec.tohid.ui.v3.online.OnlinePaths
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths
import ir.vil3ntec.tohid.ui.v3.sales.SalesPaths
import ir.vil3ntec.tohid.ui.v3.stock.StockPaths

@Composable
internal fun RouteScope.BusinessHome(content: @Composable () -> Unit) {
  val type = BusinessDesks.type(LocalContext.current)
  if (type == "retail") { content(); return }
  val (label, paths) = when (type) {
    "wholesale" -> StrBusiness.wholesale to listOf(MoneyPaths.PURCHASE_ORDERS, StockPaths.PLACES, StockPaths.TRANSFERS, MoneyPaths.DEBTORS, OnlinePaths.ORDERS, OnlinePaths.DELIVERY)
    "mobile" -> StrBusiness.mobile to listOf(ProductsPaths.new(), ProductsPaths.LIST, MoneyPaths.DEBTORS, SalesPaths.SALE)
    "auto_parts" -> StrBusiness.autoParts to listOf(ProductsPaths.LIST, ProductsPaths.new(), StockPaths.PLACES)
    else -> { content(); return }
  }
  val profile = ir.vil3ntec.tohid.data.BusinessProfile.of(type)
  val options = paths.mapNotNull { path ->
    nav.resolve(path)?.takeIf { it.allowed(access) }?.let {
      path to when (path) {
        ProductsPaths.LIST -> profile.catalogTitle
        ProductsPaths.new() -> profile.newItem
        else -> it.route.title()
      }
    }
  }
  if (options.isEmpty()) { content(); return }
  var expanded by remember(type) { mutableStateOf(false) }
  Column(Modifier.statusBarsPadding()) {
    Box {
      TextButton(onClick = { expanded = true }) { Text(label + " ▾") }
      DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        options.forEach { (path, title) ->
          DropdownMenuItem(text = { Text(title) }, onClick = { expanded = false; nav.open(path) })
        }
      }
    }
    Box(Modifier.weight(1f)) { content() }
  }
}
