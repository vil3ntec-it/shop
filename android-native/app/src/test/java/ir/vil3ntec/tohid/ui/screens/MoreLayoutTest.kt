package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.ui.v3.nav.SectionAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoreLayoutTest {
  private fun items(
    pinned: Set<String> = emptySet(),
    availability: SectionAvailability = SectionAvailability(),
    online: Boolean = true,
    canManage: Boolean = true,
  ) = MoreLayout.groups(canManage, online, 3, online, storefrontOn = online, deliveryOn = online, pinnedRoutes = pinned, availability = availability)
    .flatMap { it.items }

  @Test fun moreKeepsOperationsAndUsesProfileForAccountEntries() {
    val routes = items().map { it.route }
    assertTrue(routes.containsAll(listOf("sale", "products", "debtors", "stock", "purchasing", "sales", "reports", "admin", "team")))
    assertFalse(routes.any { it in setOf("support", "devices", "subscription", "whats-new", "settings") })
    assertEquals("settings", MoreLayout.settingsItem().route)
    assertEquals(routes.distinct(), routes)
    assertFalse(items(canManage = false).any { it.route in setOf("admin", "team") })
  }

  @Test fun bottomBarDestinationsAreRemovedUsingCanonicalPaths() {
    val pinned = setOf("debtors", "warehouse", "sale?scan=1")
    val unpinned = items(pinned).map { it.route }
    assertFalse(unpinned.any { it in setOf("debtors", "stock", "sale") })
    assertTrue("products" in unpinned)
    assertTrue(items().any { it.route == "debtors" })
  }

  @Test fun hiddenSectionsAreAbsentAndDisabledSectionsAreVisibleButUnavailable() {
    val availability = SectionAvailability(mapOf("stock" to "hidden", "debtors" to "disabled"))
    val visible = items(availability = availability)
    assertFalse(visible.any { it.route == "stock" })
    assertFalse(visible.single { it.route == "debtors" }.available)
    assertFalse(availability.enabled("debtors/42"))
    assertFalse(availability.visible("warehouse?filter=low"))
    assertTrue(availability.enabled("home"))
  }

  @Test fun onlineEntriesAppearOnlyWhenAvailableForTheShop() {
    val online = setOf("orders", "storefront", "delivery", "chat")
    assertFalse(items(online = false).any { it.id in online })
    assertTrue(items().map { it.id }.containsAll(online))
    assertEquals("3 تازه", items().single { it.id == "orders" }.value)
  }
}
