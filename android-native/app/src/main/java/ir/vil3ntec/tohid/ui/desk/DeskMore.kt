package ir.vil3ntec.tohid.ui.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.I18n
import ir.vil3ntec.tohid.core.i18n.StrDesk
import ir.vil3ntec.tohid.core.i18n.StrDeskOff
import ir.vil3ntec.tohid.core.i18n.StrNav
import ir.vil3ntec.tohid.core.i18n.StrShell
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.ui.screens.DeliveryGate
import ir.vil3ntec.tohid.ui.screens.MoreLayout
import ir.vil3ntec.tohid.ui.screens.StorefrontGate
import ir.vil3ntec.tohid.ui.v3.nav.ModuleFlags

/**
 *  «همهٔ بخش‌ها» ِ کامپیوتر (`more` با `LocalDeskLayout`، e-desk-d1) — جای فهرستِ کشیدهٔ گوشی‌گونه: شبکهٔ کارت‌های بخش (۳ تا
 *  ۴ ستون) از همان گروه‌های منوی گوشی. تنظیمات برای مدیر در انتهای صفحه است.
 */
@Composable
fun DeskMoreScreen(d: ShopData, onOpen: (String) -> Unit) {
  val c = Desk.colors
  val role = rememberDeskRole()
  val canManage = role.canAdmin
  DeskMoreRefresh()
  val ordersLive = ir.vil3ntec.tohid.ui.OrdersLive.enabled
  val newOrders = ir.vil3ntec.tohid.ui.OrdersLive.newCount
  val chatLive = ir.vil3ntec.tohid.data.ShopChatSync.config.value?.enabled == true
  val flags = ModuleFlags.on.value
  val storefront = StorefrontGate.visible
  val delivery = DeliveryGate.visible
  val availability = ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability.current
  val sections = remember(canManage, ordersLive, newOrders, chatLive, flags, storefront, delivery, I18n.lang, availability) {
    DeskMoreModel.sections(canManage, ordersLive, newOrders, chatLive, storefront, delivery, flags, availability)
  }

  BoxWithConstraints(Modifier.fillMaxSize().background(c.app), contentAlignment = Alignment.TopCenter) {
    val usable = (maxWidth.coerceAtMost(DeskSize.contentMax) - DeskSpace.page * 2)
    val cols = (usable.value / 300f).toInt().coerceIn(2, 4)
    LazyVerticalGrid(
      columns = GridCells.Fixed(cols),
      modifier = Modifier.widthIn(max = DeskSize.contentMax).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = DeskSpace.page, vertical = DeskSpace.page),
      horizontalArrangement = Arrangement.spacedBy(DeskSpace.gap),
      verticalArrangement = Arrangement.spacedBy(DeskSpace.gap),
    ) {
      sections.forEach { group ->
        if (group.title.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "g:" + group.title) {
          Text(group.title, Modifier.semantics { heading() }, style = DeskType.sectionTitle, color = c.ink, maxLines = 1)
        }
        if (group.title.isEmpty()) {
          group.cards.forEach { card ->
            item(span = { GridItemSpan(maxLineSpan) }, key = "c:" + card.id) {
              SectionCard(card) { onOpen(card.route) }
            }
          }
        } else {
          items(group.cards, key = { "c:" + it.id }) { card ->
            SectionCard(card) { onOpen(card.route) }
          }
        }
      }
    }
  }
}

/** کارت‌ها و گروه‌های «همهٔ بخش‌ها» — خالص (آزمونِ «هیچ بخشی از «بیشتر» ِ گوشی گم نشد») */
internal object DeskMoreModel {
  data class Card(
    val id: String,
    val title: String,
    val line: String?,
    val route: String,
    val hueKey: String,
    val off: Boolean = false,
    val badge: String? = null,
    val icon: ImageVector? = null,
  )

  data class Section(val title: String, val cards: List<Card>)

  /** گروه‌های منوی کناری و کارتِ تنظیمات برای صاحب و مدیر */
  fun sections(
    canManage: Boolean,
    ordersLive: Boolean,
    newOrders: Int,
    chatLive: Boolean,
    storefront: Boolean,
    delivery: Boolean,
    flags: Set<String>,
    availability: ir.vil3ntec.tohid.ui.v3.nav.SectionAvailability = ir.vil3ntec.tohid.ui.v3.nav.SectionAvailability(),
  ): List<Section> {
    val groups = MoreLayout.groups(canManage, ordersLive, newOrders, chatLive, storefront, delivery, flags, availability = availability)
    val sections = groups.map { group ->
      Section(group.title, group.items.map { item ->
        Card(
          id = item.id, title = item.label,
          line = if (item.available) lineOf(if (item.id == "history") "sales" else item.id) else StrDesk.offNote,
          route = item.route, hueKey = item.id, off = !item.available, badge = item.value, icon = item.icon,
        )
      })
    }
    val settings = MoreLayout.settingsItem()
    return if (canManage) sections + Section("", listOf(Card(settings.id, settings.label, StrDesk.settingsSub, settings.route, settings.id, icon = settings.icon))) else sections
  }

  /** «این بخش چه می‌کند» — همان نوشته‌های «بیشتر» ِ پیشینِ کامپیوتر، و برای چند بخشِ تازه از `StrDesk` */
  fun lineOf(id: String): String? = when (id) {
    "sale" -> StrDesk.saleSub
    "sales" -> StrNav.salesHistorySub
    "debtors" -> StrDesk.debtorsSub
    "receipts" -> StrNav.receiptsSub
    "promos" -> StrShell.promosSub
    "orders" -> StrNav.ordersSub
    "fulfil" -> StrDesk.fulfilSub
    "storefront" -> StrNav.storefrontSub
    "delivery" -> StrNav.deliverySub
    "chat" -> StrNav.customerChatSub
    "products" -> StrDesk.productsSub
    "warehouse" -> StrNav.warehouseSub
    "purchasing" -> StrNav.purchasingSub
    "expenses" -> StrNav.expensesSub
    "reports" -> StrNav.reportsSub
    "admin" -> StrNav.adminSub
    "team" -> StrNav.staffSub
    "devices" -> StrNav.devicesSub
    "myplan" -> StrNav.mySubscriptionSub
    "support" -> StrNav.supportSub
    "whats-new" -> StrDesk.whatsNewSub
    "app" -> StrDesk.updatesSub
    "settings" -> StrDesk.settingsSub
    "dashboard" -> StrDesk.homeSub
    else -> null
  }
}

@Composable
private fun SectionCard(card: DeskMoreModel.Card, onClick: () -> Unit) {
  val c = Desk.colors
  val tone = DeskHues.tone(DeskHues.of(card.hueKey))
  val icon = card.icon ?: deskIcon(card.id)
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = 76.dp)
      .deskCard(c)
      .then(if (card.off) Modifier else Modifier.deskClickable(label = card.title, shape = DeskRadius.cardShape, onClick = onClick))
      .padding(horizontal = DeskSpace.x4, vertical = DeskSpace.x3 + 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (card.off) {
      Box(Modifier.width(DeskSize.tileLarge).height(DeskSize.tileLarge).background(c.surfaceAlt, DeskRadius.tileShape), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Icon(icon, contentDescription = null, tint = c.icon, modifier = Modifier.width(DeskSize.tileIcon).height(DeskSize.tileIcon))
      }
    } else DeskIconTile(icon, tone, size = DeskSize.tileLarge, iconSize = 22.dp)
    Spacer(Modifier.width(DeskSpace.x3 + 2.dp))
    Column(Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          card.title,
          Modifier.weight(1f, fill = false),
          style = DeskType.bodyStrong.copy(fontSize = DeskType.sectionTitle.fontSize, lineHeight = DeskType.sectionTitle.lineHeight),
          color = if (card.off) c.inkSecondary else c.ink,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (card.off) {
          Spacer(Modifier.width(DeskSpace.x2))
          Text(StrDeskOff.badge, Modifier.background(c.surfaceAlt, DeskRadius.pillShape).padding(horizontal = 6.dp, vertical = 1.dp), style = DeskType.badge, color = c.inkSecondary)
        }
        if (card.badge != null) {
          Spacer(Modifier.width(DeskSpace.x2))
          Text(card.badge, Modifier.background(tone.tile, DeskRadius.pillShape).padding(horizontal = 6.dp, vertical = 1.dp), style = DeskType.badge, color = tone.ink, maxLines = 1)
        }
      }
      if (card.line != null) {
        Spacer(Modifier.height(2.dp))
        Text(card.line, style = DeskType.secondary, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

/** «وضعیت» — نسخه و شمارِ دفتر (همان پنلِ پیشینِ «بیشتر» ِ کامپیوتر)، یک ردیفِ عدد */
