package ir.vil3ntec.tohid.ui.desk

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import ir.vil3ntec.tohid.ui.v3.PersonalGroup
import ir.vil3ntec.tohid.ui.v3.PersonalSectionList
import ir.vil3ntec.tohid.core.i18n.I18n
import ir.vil3ntec.tohid.core.i18n.StrDeskOff
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.ui.screens.DeliveryGate
import ir.vil3ntec.tohid.ui.screens.MoreLayout
import ir.vil3ntec.tohid.ui.screens.StorefrontGate
import ir.vil3ntec.tohid.ui.v3.nav.ModuleFlags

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

  PersonalSectionList("more", sections.map { PersonalGroup(it.id, it.title, it.cards) }, { it.id }, { it.title }, Modifier.background(c.app)) { card ->
    val tone = DeskHues.tone(card.id)
    Row(
      Modifier.fillMaxWidth().deskCard(c)
        .deskClickable(label = card.title, enabled = !card.off) { onOpen(card.route) }
        .heightIn(min = 54.dp).padding(DeskSpace.x3),
      verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DeskSpace.x3),
    ) {
      Box(Modifier.size(34.dp).clip(DeskRadius.pillShape).background(if (card.off) c.surfaceAlt else tone.tile),
        contentAlignment = Alignment.Center) {
        androidx.compose.material3.Icon(deskIcon(card.id), null, Modifier.size(DeskSize.glyph), tint = if (card.off) c.icon else tone.ink)
      }
      DeskBrief(card.title, Modifier.weight(1f), style = DeskType.bodyStrong, color = if (card.off) c.inkSecondary else c.ink)
      (if (card.off) StrDeskOff.badge else card.badge)?.let {
        DeskBrief(it, Modifier.background(tone.tile, DeskRadius.pillShape).padding(horizontal = 8.dp, vertical = 2.dp), style = DeskType.label, color = tone.ink)
      }
    }
  }
}

/** کارت‌ها و گروه‌های «همهٔ بخش‌ها» — خالص (آزمونِ «هیچ بخشی از «بیشتر» ِ گوشی گم نشد») */
internal object DeskMoreModel {
  data class Card(
    val id: String,
    val title: String,
    val route: String,
    val off: Boolean = false,
    val badge: String? = null,
    val icon: ImageVector? = null,
  )

  data class Section(val id: String, val title: String, val cards: List<Card>)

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
    return MoreLayout.withSettings(groups, canManage, availability).map { group ->
      Section(group.id, group.title, group.items.map { item ->
        Card(
          id = item.id, title = item.label,
          route = item.route, off = !item.available, badge = item.value, icon = item.icon,
        )
      })
    }

  }
}
