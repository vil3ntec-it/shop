package ir.vil3ntec.tohid.ui.desk

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import ir.vil3ntec.tohid.ui.v3.PersonalSectionList
import ir.vil3ntec.tohid.ui.v3.V3NavRow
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

  PersonalSectionList("more", sections.flatMap { it.cards }, { it.id }, { it.title }, Modifier.background(c.app)) { card ->
    V3NavRow(card.title, card.icon ?: deskIcon(card.id), hue = null, value = card.badge,
      help = if (card.off) StrDeskOff.badge else null, chevron = !card.off,
      onClick = if (card.off) null else ({ onOpen(card.route) }))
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
          route = item.route, off = !item.available, badge = item.value, icon = item.icon,
        )
      })
    }
    val settings = MoreLayout.settingsItem()
    if (!canManage || !availability.visible(settings.route)) return sections
    return sections + Section("", listOf(Card(settings.id, settings.label, settings.route, off = !availability.enabled(settings.route), icon = settings.icon)))
  }
}
