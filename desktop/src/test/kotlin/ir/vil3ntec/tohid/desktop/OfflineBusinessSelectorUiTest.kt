package ir.vil3ntec.tohid.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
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
        rule.onNodeWithText(StrBusiness.types).performClick()
        listOf(StrBusiness.retail, StrBusiness.wholesale, StrBusiness.mobile, StrBusiness.autoParts).forEach {
          rule.onNodeWithText(it).assertExists()
        }
        System.getenv("TOHID_RENDER_OUT")?.let { dir ->
          java.io.File(dir).mkdirs()
          javax.imageio.ImageIO.write(rule.onRoot().captureToImage().toAwtImage(), "png", java.io.File(dir, "business-guide.png"))
        }
        rule.onNodeWithContentDescription(ir.vil3ntec.tohid.core.i18n.StrKit.back).performClick()
        rule.onNodeWithText(StrBusiness.refresh).performClick()
        rule.onNodeWithContentDescription(ir.vil3ntec.tohid.core.i18n.StrKit.back).performClick()
        rule.onNodeWithText(StrBusiness.mine).assertExists()
      } finally {
        LedgerOwner.remember(ctx, previousUser, previousShop)
      }
    }
  }
}
