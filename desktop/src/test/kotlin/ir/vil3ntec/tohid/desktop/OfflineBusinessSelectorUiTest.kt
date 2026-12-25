package ir.vil3ntec.tohid.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.performClick
import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.data.LedgerOwner
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.ui.theme.ThemeChoice
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.ui.v3.account.profile.BusinessSelectorRow
import ir.vil3ntec.tohid.ui.v3.account.profile.BusinessPage
import org.junit.Rule
import org.junit.Test

class OfflineBusinessSelectorUiTest {
  @get:Rule val rule = createComposeRule()

  @Test fun firstOfflineVisitCanOpenTheBusinessSelectorWithoutACatalog() {
    val ctx = DesktopContext
    val previousUser = LedgerOwner.currentUser(ctx)
    val previousShop = LedgerOwner.currentShop(ctx)
    val store = ShopStore(ctx)
    TestBackend().use { backend ->
      backend.online = false
      try {
        LedgerOwner.remember(ctx, "offline-selector-owner", "offline-selector-shop")
        rule.setContent {
          CompositionLocalProvider(LocalContext provides ctx) {
            TohidTheme(ThemeChoice.LIGHT) {
              val opened = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
              if (opened.value) BusinessPage(store) { opened.value = false }
              else BusinessSelectorRow { opened.value = true }
            }
          }
        }
        rule.onNodeWithText(StrBusiness.mine).performClick()
        rule.onNodeWithText(StrBusiness.choose).assertExists()
        rule.waitUntil(5000) { rule.onAllNodesWithText(StrBusiness.offlineDesks).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(StrBusiness.newDesk).assertDoesNotExist()
        rule.onNodeWithText(StrBusiness.selectType).assertDoesNotExist()
        rule.onNodeWithText(StrBusiness.refresh).performClick()
        rule.onNodeWithContentDescription(ir.vil3ntec.tohid.core.i18n.StrKit.back).performClick()
        rule.onNodeWithText(StrBusiness.mine).assertExists()
      } finally {
        LedgerOwner.remember(ctx, previousUser, previousShop)
      }
    }
  }

  private fun withCatalog(enabled: Boolean = true, verify: (TestBackend) -> Unit) {
    val ctx = DesktopContext
    val previousUser = LedgerOwner.currentUser(ctx)
    val previousShop = LedgerOwner.currentShop(ctx)
    val user = "usr_selector" + System.nanoTime()
    val store = ShopStore(ctx)
    TestBackend().use { backend ->
      try {
        LedgerOwner.remember(ctx, user, "shp_base")
        kotlinx.coroutines.runBlocking { store.load() }
        val created = """{"id":"shp_w_created","name":"New phone shop","role":"owner","businessType":"mobile"}"""
        val extra = java.util.concurrent.atomic.AtomicReference("")
        backend.server.on("/api/v1/shop/active") { request ->
          val id = kotlinx.serialization.json.Json.parseToJsonElement(request.body)
            .let { it as kotlinx.serialization.json.JsonObject }.getValue("shopId")
          200 to """{"activeShopId":$id}"""
        }
        backend.server.on("/api/v1/shop/workspaces") { request ->
          if (request.method == "POST") {
            check(request.body.contains("mobile") && request.body.contains("New phone shop"))
            extra.set("," + created)
            201 to """{"workspace":$created}"""
          } else 200 to """{"enabled":$enabled,"canCreate":true,"visibleTypes":["retail","mobile","wholesale","retail__bakery","future__custom"],"typeTitles":{"retail__bakery":"Bakery","future__custom":"Future","mobile__private":"Hidden"},"workspaces":[
            {"id":"shp_base","name":"Original","role":"owner","businessType":"retail"},
            {"id":"shp_w_first","name":"Warehouse A","role":"owner","businessType":"wholesale"},
            {"id":"shp_w_second","name":"Warehouse B","role":"owner","businessType":"wholesale"},
            {"id":"shp_w_other","name":"Staff only","role":"staff","businessType":"mobile"}${extra.get()}]}"""
        }
        rule.setContent {
          CompositionLocalProvider(LocalContext provides ctx) {
            TohidTheme(ThemeChoice.LIGHT) {
              val opened = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
              if (opened.value) BusinessPage(store) { opened.value = false }
              else BusinessSelectorRow { opened.value = true }
            }
          }
        }
        waitFor(StrBusiness.selectType)
        click(StrBusiness.selectType)
        rule.onNodeWithText(StrBusiness.autoParts).assertDoesNotExist()
        rule.onNodeWithText("Staff only").assertDoesNotExist()
        verify(backend)
      } finally {
        LedgerOwner.remember(ctx, previousUser, previousShop)
      }
    }
  }

  private fun waitFor(text: String) = rule.waitUntil(10000) {
    rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
  }

  private fun click(text: String) {
    rule.onNodeWithText(text).performScrollTo().performClick()
  }

  @Test fun catalogAddsOnlyVisibleSupportedProfilesAndCachesTheirLabels() = withCatalog { backend ->
    rule.onNodeWithText("Bakery").assertExists()
    rule.onNodeWithText("Hidden").assertDoesNotExist()
    rule.onNodeWithText("Future").assertDoesNotExist()
    backend.online = false
    val book = ir.vil3ntec.tohid.data.BusinessDesks.cached(DesktopContext)
    assertEquals("Bakery", book.labels()["retail__bakery"])
    assertEquals("wholesale", ir.vil3ntec.tohid.data.BusinessProfile.of("wholesale__grain").key)
  }

  @Test fun aTypeWithSeveralShopsRequiresAnExplicitChoiceEvenWhenCreationIsDisabled() = withCatalog(false) {
    rule.onNodeWithText(StrBusiness.creationUnavailable).assertExists()
    click(StrBusiness.wholesale)
    assertEquals("shp_base", LedgerOwner.currentShop(DesktopContext))
    click("Warehouse B")
    waitFor(StrBusiness.mine)
    assertEquals("shp_w_second", LedgerOwner.currentShop(DesktopContext))
  }

  @Test fun newTypeRequiresConfirmationThenOpensTheCreatedShop() = withCatalog { backend ->
    click(StrBusiness.mobile)
    rule.onNodeWithText(StrBusiness.subscription).assertExists()
    assertEquals(1, backend.server.hits("/api/v1/shop/workspaces"))
    rule.onNodeWithText(StrBusiness.name).performTextInput("New phone shop")
    click(StrBusiness.create)
    waitFor(StrBusiness.mine)
    assertEquals("shp_w_created", LedgerOwner.currentShop(DesktopContext))
    rule.onNodeWithText(StrBusiness.mine).performClick()
    waitFor(StrBusiness.selectType)
    click(StrBusiness.selectType)
    click(StrBusiness.retail)
    waitFor(StrBusiness.mine)
    assertEquals("shp_base", LedgerOwner.currentShop(DesktopContext))
  }
}
