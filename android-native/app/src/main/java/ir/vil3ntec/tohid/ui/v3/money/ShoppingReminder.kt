package ir.vil3ntec.tohid.ui.v3.money

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrShoppingLists as S
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopRole
import ir.vil3ntec.tohid.todayIso
import ir.vil3ntec.tohid.ui.screens.rememberOffMain
import ir.vil3ntec.tohid.ui.v3.account.AccountPaths
import ir.vil3ntec.tohid.ui.v3.account.support.assistantAllowed
import ir.vil3ntec.tohid.ui.v3.analytics.*
import ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability

internal data class ShoppingReminder(val fast: List<String>, val others: List<String>) {
  val ids get() = fast + others
  val visible get() = fast.size >= 5 || others.size >= 15
  // Only new batches raise the badge. A single extra item updates the existing message silently.
  val batch get() = if (visible) "${fast.size / 5}:${others.size / 15}" else ""
  val text get() = "${S.fast}  ${fast.size}   ·   ${S.low}  ${ids.size}"

  companion object {
    fun of(rows: List<StockDecision>): ShoppingReminder {
      val groups = stockGroups(rows)
      val fast = groups.getValue(StockGroup.FAST).filter { it.stock <= 0 }.map { it.product.id }
      val first = fast.toSet()
      val others = groups.getValue(StockGroup.LOW).filter { it.product.id !in first }.map { it.product.id }
      return ShoppingReminder(fast, others)
    }
  }
}

@Composable
internal fun canShopLists(): Boolean {
  val context = LocalContext.current
  return ShopRole.canWrite(context, "purchases") && LocalSectionAvailability.current.enabled(MoneyPaths.PURCHASING)
}

@Composable
private fun reminder(data: ShopData): ShoppingReminder? {
  if (!canShopLists() || !assistantAllowed() || !LocalSectionAvailability.current.enabled(AccountPaths.SUPPORT)) return null
  val day = todayIso()
  return rememberOffMain(data, day) { ShoppingReminder.of(stockDecisions(data, day, false)) }
}

@Composable
internal fun ShoppingBadge(data: ShopData, desktopOpen: ((String) -> Unit)? = null) {
  if (!shoppingUnread(data)) return
  if (desktopOpen != null) {
    TextButton(onClick = { desktopOpen(AccountPaths.SUPPORT + "?mode=assistant") }) {
      Icon(Icons.Outlined.SmartToy, S.alert, Modifier.size(19.dp))
      Spacer(Modifier.width(6.dp))
      Text(S.alert)
      Spacer(Modifier.width(5.dp))
      Dot()
    }
  } else Dot()
}

@Composable
internal fun shoppingUnread(data: ShopData): Boolean {
  val msg = reminder(data) ?: return false
  val context = LocalContext.current
  val shelf = remember(context) { ShoppingShelf(context) }
  if (!msg.visible) {
    LaunchedEffect(msg.batch) { if (shelf.unread("")) shelf.read("") }
    return false
  }
  return shelf.unread(msg.batch)
}

@Composable
internal fun Dot() {
  Box(Modifier.size(10.dp).background(Color(0xFFDC263E), CircleShape))
}

@Composable
internal fun ShoppingMessage(data: ShopData, open: (String) -> Unit) {
  val msg = reminder(data)?.takeIf { it.visible } ?: return
  val context = LocalContext.current
  LaunchedEffect(msg.batch) { ShoppingShelf(context).read(msg.batch) }
  OutlinedCard(onClick = { open(MoneyPaths.lists("ALERT")) },
    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
    Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
      Text(S.alert, style = MaterialTheme.typography.titleSmall)
      Text(msg.text, style = MaterialTheme.typography.bodyMedium)
      Text(S.explain + " · " + S.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
  }
}
