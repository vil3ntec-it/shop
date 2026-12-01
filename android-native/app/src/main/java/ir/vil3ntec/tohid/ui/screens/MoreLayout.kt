package ir.vil3ntec.tohid.ui.screens

import androidx.compose.material.icons.outlined.Settings
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.nav.Access
import ir.vil3ntec.tohid.core.nav.Need
import ir.vil3ntec.tohid.core.nav.MoreGroup
import ir.vil3ntec.tohid.ui.v3.nav.V3Modules
import ir.vil3ntec.tohid.ui.v3.settings.SettingsPaths

/** Operational sections that still need an entry in «More». */
object MoreLayout {
  private val PROFILE_ENTRIES = setOf("devices", "myplan", "support", "whats-new", "app")
  data class Item(
    val id: String,
    val label: String,
    val route: String,
    val value: String? = null,
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    val hue: ir.vil3ntec.tohid.ui.v3.V3Hue? = null,
    val available: Boolean = true,
  )

  data class Group(val id: String, val title: String, val items: List<Item>)

  /** «نسخه و به‌روزرسانی» — برای همه (کارمند هم)، مستقیم روی کنترل‌های به‌روزرسانی */
  const val APP = SettingsPaths.UPDATES

  fun access(
    canManage: Boolean,
    ordersOn: Boolean,
    chatOn: Boolean,
    storefrontOn: Boolean,
    deliveryOn: Boolean,
    flags: Set<String> = emptySet(),
  ): Access = Access(
    granted = buildSet {
      if (canManage) { add(Need.MANAGE); add(Need.AUDIT) }
      if (ordersOn) add(Need.ORDERS_LIVE)
      if (chatOn) add(Need.CHAT)
      if (storefrontOn) add(Need.STOREFRONT)
      if (deliveryOn) add(Need.DELIVERY)
    },
    flags = flags,
  )

  fun groups(
    canManage: Boolean,
    ordersOn: Boolean,
    newOrders: Int,
    chatOn: Boolean,
    /** ویترین: سرور روشنش کرده و کاربر حقِ مدیریتش را دارد (`StorefrontGate.visible`) */
    storefrontOn: Boolean = false,
    /** میزِ تحویل: سرور روشنش کرده (`DeliveryGate.visible`) */
    deliveryOn: Boolean = false,
    /** پرچم‌های ماژولِ روشن (`ModuleFlags`) */
    flags: Set<String> = emptySet(),
    pinnedRoutes: Set<String> = emptySet(),
    availability: ir.vil3ntec.tohid.ui.v3.nav.SectionAvailability = ir.vil3ntec.tohid.ui.v3.nav.SectionAvailability(),
  ): List<Group> {
    val access = access(canManage, ordersOn, chatOn, storefrontOn, deliveryOn, flags)
    val badges = buildMap { if (newOrders > 0) put("orders", ir.vil3ntec.tohid.core.i18n.StrCatalogPages.freshN(newOrders)) }
    val pinned = pinnedRoutes.mapTo(HashSet()) { V3Modules.table.canonical(it).substringBefore('?') }
    return V3Modules.moreGroups(access).mapNotNull { (group, entries) ->
      if (group == MoreGroup.ACCOUNT) return@mapNotNull null
      val rows = entries.mapNotNull entryRow@ { entry ->
        val base = V3Modules.table.canonical(entry.route).substringBefore('?')
        if (entry.id in PROFILE_ENTRIES || base in pinned || !availability.visible(entry.route)) return@entryRow null
        Item(
          entry.id, entry.label(), entry.route, badges[entry.id] ?: entry.badge?.invoke(),
          icon = entry.icon, hue = V3Modules.hueOf(entry), available = availability.enabled(entry.route),
        )
      }
      rows.takeIf { it.isNotEmpty() }?.let { Group(group.name, group.title.text, it) }
    }
  }

  internal fun withSettings(groups: List<Group>, canManage: Boolean, availability: ir.vil3ntec.tohid.ui.v3.nav.SectionAvailability): List<Group> {
    val settings = settingsItem()
    if (!canManage || !availability.visible(settings.route)) return groups
    val entry = settings.copy(available = availability.enabled(settings.route))
    val shop = MoreGroup.SHOP
    return if (groups.any { it.id == shop.name }) {
      groups.map { if (it.id == shop.name) it.copy(items = it.items + entry) else it }
    } else groups + Group(shop.name, shop.title.text, listOf(entry))
  }

  internal fun settingsItem() =
    Item("settings", Str.settings, SettingsPaths.ROOT, icon = androidx.compose.material.icons.Icons.Outlined.Settings)

  /** رنگِ کاشیِ «نسخه و به‌روزرسانی» — یک‌جا، تا منوی کامپیوتر (`DeskHues`) هم همین را بخواند */
  val APP_HUE: ir.vil3ntec.tohid.ui.v3.V3Hue = ir.vil3ntec.tohid.ui.v3.V3Hue.BLUE

}
