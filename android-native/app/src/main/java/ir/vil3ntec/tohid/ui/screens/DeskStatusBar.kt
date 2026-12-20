package ir.vil3ntec.tohid.ui.screens

import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ir.vil3ntec.tohid.ui.desk.deskClickable
import ir.vil3ntec.tohid.core.sync.SyncBadge
import ir.vil3ntec.tohid.data.CashShift
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.plain
import ir.vil3ntec.tohid.sync.v1.SyncDot
import ir.vil3ntec.tohid.ui.AppNav
import ir.vil3ntec.tohid.ui.theme.Shop
import ir.vil3ntec.tohid.ui.v3.settings.sections.SyncModel
import ir.vil3ntec.tohid.core.i18n.StrNav
import ir.vil3ntec.tohid.core.i18n.Str

/** Compact sync indicator in the desktop header. Load the full summary on demand. */
@Composable
fun DeskStatusBar(d: ShopData, compact: Boolean = false) {
  val context = LocalContext.current
  val signedIn = remember { ir.vil3ntec.tohid.data.repo.Backend.isReady(context) }
  //  PERF-LEDGER: موتور بیرون از رشتهٔ صفحه ساخته می‌شود (`rememberSyncV1Status`)
  val sync = ir.vil3ntec.tohid.sync.v1.rememberSyncV1Status(context) ?: ir.vil3ntec.tohid.sync.v1.SYNC_STARTING
  val now = ir.vil3ntec.tohid.ui.v3.rememberV3LiveClock(30_000) { System.currentTimeMillis() } // PERF-SCREEN
  val colors = Shop.colors
  val c = ir.vil3ntec.tohid.ui.desk.Desk.colors
  var expanded by remember { mutableStateOf(false) }
  Box {
    val (dot, head) = when {
      !signedIn -> c.inkMuted to StrNav.statusNoAccount
      sync.dot == SyncDot.GREEN -> c.positive to (if (sync.live) StrNav.syncLive else StrNav.syncedWithServer)
      //  SYN-12: قطعیِ بی هشدار (حکمِ موتور) برچسبِ خودش را دارد، نه «در صف» — همان `dotHead` ِ وب
      sync.dot == SyncDot.YELLOW -> colors.message.warning.icon to (SyncModel.quietHead(sync.outage) ?: StrNav.syncQueued)
      sync.dot == SyncDot.RED -> c.negative to StrNav.syncError
      else -> c.inkMuted to StrNav.offlineHeld
    }
    //  SYN-08: شمارِ منتظر، آخرین همگام‌سازیِ موفق و خطای آخر همیشه پیداست — خطا فقط به شکلِ ساده (`SyncModel.reason`)
    val label = ir.vil3ntec.tohid.core.i18n.StrDesk.statusBar
    ir.vil3ntec.tohid.ui.desk.DeskTooltip(head) {
      Row(
        Modifier.height(36.dp).clip(ir.vil3ntec.tohid.ui.desk.DeskRadius.controlShape)
          .background(c.surfaceAlt).deskClickable(label = label) { expanded = true }
          .padding(horizontal = 10.dp).semantics { contentDescription = head },
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
        if (!compact) {
          Spacer(Modifier.width(8.dp))
          Text(if (signedIn) head else StrNav.noAccount, Modifier.widthIn(max = 156.dp), style = ir.vil3ntec.tohid.ui.desk.DeskType.label,
            color = c.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.ArrowDropDown, label, tint = c.icon)
      }
    }
    androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.width(320.dp)) {
      val today = ir.vil3ntec.tohid.todayIso()
      val todaySales = remember(d, today) { d.sales.filter { it.status != "cancelled" && it.date == today } }
      val shift = remember(d) { CashShift.current(d) }
      fun open(route: String) { expanded = false; AppNav.go(route) }
      @Composable fun entry(text: String, route: String, color: Color = c.ink) {
        androidx.compose.material3.DropdownMenuItem(
          text = { Text(text, style = ir.vil3ntec.tohid.ui.desk.DeskType.body, color = color) },
          onClick = { open(route) },
        )
      }
      entry(if (!signedIn) head else SyncBadge.line(head, sync.queued, sync.lastOkAt, SyncModel.reason(sync.lastError), now),
        "devices", if (signedIn && sync.dot == SyncDot.RED) c.negative else c.ink)
      ir.vil3ntec.tohid.ui.desk.DeskDivider()
      entry(if (shift != null) StrNav.registerOpen else StrNav.registerClosed, "sales")
      entry(StrNav.todaySummary(plain(todaySales.size), money(todaySales.sumOf { it.finalTotal })), "sales")
      entry(Str.itemsCount(plain(d.products.size)), "products")
      entry(Str.debtorsCount(plain(d.debtors.size)), "debtors")
      ir.vil3ntec.tohid.ui.desk.DeskDivider()
      Text(ir.vil3ntec.tohid.formatDate(today) + " — " + clock(now) + " · " + Str.version(ir.vil3ntec.tohid.BuildConfig.VERSION_NAME),
        Modifier.padding(16.dp), color = c.inkSecondary, style = ir.vil3ntec.tohid.ui.desk.DeskType.secondary)
    }
  }
}

private fun clock(at: Long): String {
  val c = java.util.Calendar.getInstance().apply { timeInMillis = at }
  return "%02d:%02d".format(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
}
