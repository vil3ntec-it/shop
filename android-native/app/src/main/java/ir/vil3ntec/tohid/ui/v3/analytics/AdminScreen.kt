package ir.vil3ntec.tohid.ui.v3.analytics

import androidx.compose.foundation.layout.*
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
  val rows = rememberOffMain(d, today, ExpiryEngine.nearDays) { stockDecisions(d, today) }
  val counts = remember(rows) {
    val all = rows.orEmpty()
    val traded = all.count { it.sold > 0 }
    mapOf(StockGroup.FAST to traded, StockGroup.SLOW to traded,
      StockGroup.IDLE to all.count { it.idle }, StockGroup.UNSOLD to all.count { it.stock > 0 && it.sold == 0.0 },
      StockGroup.EXPIRY to all.count { it.lots.isNotEmpty() }, StockGroup.STOCK to all.count { it.stock > 0 },
      StockGroup.LOW to all.count { it.low })
  }
  val shown = remember(group, rows) { group?.select(rows.orEmpty()) }
  val caption = when (group) {
    StockGroup.FAST -> t("فروش خالص ۳۰ روز اخیر، از بیشترین تعداد", "Net units sold in 30 days, highest first")
    StockGroup.SLOW -> t("فروش خالص ۳۰ روز اخیر، از کمترین تعداد مثبت", "Net units sold in 30 days, lowest positive first")
    StockGroup.IDLE -> t("حداقل ۹۰ روز از آخرین فروش یا ورود کالا گذشته", "No sale or receipt for at least 90 days")
    else -> null
  }
  V3Scaffold(title = group?.let { t(it.fa, it.en) } ?: Str.adminCenter, subtitle = caption, onBack = onBack) { pad ->
    if (group == StockGroup.BUY) {
      PurchaseAdvice(d, today, pad, onOpen)
    } else LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
      when {
        rows == null -> item { Text(StrReports.loading, Modifier.padding(16.dp)) }
        group == null -> items(StockGroup.values().toList()) { category ->
          V3NavRow(t(category.fa, category.en), null, V3Hue.TEAL,
            value = counts[category]?.let { StrReports.itemCount(it) },
            onClick = { onOpen(RoutePaths.withQuery(AnalyticsPaths.ADMIN, "group" to category.name)) })
          V3Divider()
        }
        shown.isNullOrEmpty() -> item { Text(t("کالایی در این فهرست نیست", "No matching products"), Modifier.padding(16.dp)) }
        else -> items(shown, key = { it.product.id }) { row ->
          val p = row.product
          val help = if (group == StockGroup.EXPIRY) row.lots.sortedBy { it.daysLeft }.joinToString(" · ") {
            "${it.entry.expiryDate} (${qty(it.remaining)} ${p.unit})"
          } else t("فروش ۳۰ روز", "30-day sales") + " " + qty(row.sold)
          V3ListRow(p.name, subtitle = help, value = t("موجودی", "Stock") + " " + qty(row.stock) + " " + p.unit,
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
        val decision = if (row.due) t("خرید پیشنهادی", "Suggested purchase") + " " + qty(f.qtyMilli / 1000.0) + " " + row.product.unit
          else t("فعلاً نخرید", "Hold off buying")
        val cover = if (f.daysLeft == null) t("فروش کافی برای تخمین نیست", "Insufficient sales to estimate")
          else t("کفایت تقریبی موجودی", "Estimated stock cover") + " " + DemandForecast.coverText(f)
        V3ListRow(row.product.name, subtitle = cover + " · " + DemandForecast.confidenceText(f.confidence), value = decision,
          onClick = { onOpen(ProductsPaths.item(row.product.id)) })
        V3Divider()
      }
    }
  }
}
