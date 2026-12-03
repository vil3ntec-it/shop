package ir.vil3ntec.tohid.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import ir.vil3ntec.tohid.core.i18n.I18n
import ir.vil3ntec.tohid.core.i18n.Lang
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrOnline
import ir.vil3ntec.tohid.core.i18n.StrSupportAsk
import ir.vil3ntec.tohid.data.SafeBookPref
import ir.vil3ntec.tohid.data.repo.StorefrontConfigDto
import ir.vil3ntec.tohid.data.repo.StorefrontPermsDto
import ir.vil3ntec.tohid.ui.AppNav
import ir.vil3ntec.tohid.ui.OrderWorkspace
import ir.vil3ntec.tohid.ui.OrdersLive
import ir.vil3ntec.tohid.ui.theme.ThemeChoice
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.ui.v3.account.subscription.LockedFeature
import ir.vil3ntec.tohid.ui.v3.art.LocalCharacterRoute
import ir.vil3ntec.tohid.ui.v3.art.LocalCharacterDecoder
import ir.vil3ntec.tohid.ui.v3.online.storefront.StorefrontModel
import ir.vil3ntec.tohid.ui.v3.online.storefront.StorefrontScreen
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

@OptIn(ExperimentalTestApi::class)
class MarketPolishUiTest {
  private fun checkPage(width: Int, height: Int, density: Int, fontScale: Float, storefront: Boolean = false) =
    runDesktopComposeUiTest(width * density, height * density) {
      I18n.source = { Lang.FA }
      setContent {
        CompositionLocalProvider(
          LocalDensity provides Density(density.toFloat(), fontScale),
          LocalContext provides DesktopContext,
          LocalView provides remember { android.view.View(DesktopContext) },
          LocalConfiguration provides Configuration(width, height),
          LocalLayoutDirection provides LayoutDirection.Rtl,
          LocalCharacterRoute provides if (storefront) "storefront" else "sale",
          LocalCharacterDecoder provides Dispatchers.Unconfined,
        ) {
          TohidTheme(ThemeChoice.LIGHT) {
            Box(Modifier.fillMaxSize()) {
              if (storefront) {
                StorefrontScreen(
                  config = StorefrontConfigDto(flag = true, permissions = StorefrontPermsDto(manage = true)),
                  loading = false, error = null, tab = StorefrontModel.STATUS, onTab = {}, onRetry = {},
                  onBack = { AppNav.go("dashboard") },
                ) { _, _ -> }
              } else LockedFeature("فروش (صندوق)", signedIn = true, feature = "pos")
            }
          }
        }
      }
      onNodeWithContentDescription(StrKit.back).assertIsDisplayed()
      if (storefront) onNodeWithText(StrOnline.sfCreateFirst).assertIsDisplayed()
      else {
        onNodeWithText(Str.plans).performScrollTo().assertIsDisplayed()
        onNodeWithText(StrSupportAsk.button).performScrollTo().assertIsDisplayed()
      }
      System.getenv("SHOP_MARKET_SHOTS")?.let { dir ->
        val image = captureToImage().toAwtImage()
        val screen = if (storefront) "storefront" else "subscription"
        ImageIO.write(image, "png", File(File(dir).apply { mkdirs() }, "$screen-${width}x${height}.png"))
      }
      onNodeWithContentDescription(StrKit.back).performClick()
      assertEquals("dashboard", AppNav.request.value)
      AppNav.request.value = null
    }

  @Test fun phone() = checkPage(360, 780, 2, 1f)
  @Test fun smallPhoneWithLargerText() = checkPage(320, 568, 2, 1.3f)
  @Test fun tablet() = checkPage(800, 1280, 1, 1f)
  @Test fun tabletLandscape() = checkPage(1024, 768, 1, 1f)
  @Test fun desktop() = checkPage(1440, 900, 1, 1f)
  @Test fun tabletStorefront() = checkPage(800, 1280, 1, 1f, storefront = true)
  @Test fun shortLandscapeWithLargeText() = checkPage(720, 360, 1, 1.6f)

  @Test fun newVaultDefaultsOnAndHonorsTheSavedSwitch() {
    val prefs = DesktopContext.getSharedPreferences("tohid-policy", 0)
    val prior = if (prefs.contains("safe_book")) SafeBookPref.on(DesktopContext) else null
    try {
      prefs.edit().remove("safe_book").apply()
      assertTrue(SafeBookPref.on(DesktopContext))
      SafeBookPref.set(DesktopContext, false)
      assertEquals(false, SafeBookPref.on(DesktopContext))
    } finally {
      if (prior == null) prefs.edit().remove("safe_book").apply() else SafeBookPref.set(DesktopContext, prior)
    }
  }

  @Test fun switchWaitsForOldOrdersToStopBeforeOpeningTheNewLedger() = runBlocking {
    val workspace = OrderWorkspace()
    val closing = CompletableDeferred<Unit>()
    val finish = CompletableDeferred<Unit>()
    val events = mutableListOf<String>()
    val old = launch(start = CoroutineStart.UNDISPATCHED) {
      workspace.run {
        try {
          awaitCancellation()
        } finally {
          closing.complete(Unit)
          withContext(NonCancellable) { finish.await() }
          events += "old order closed"
        }
      }
    }
    val change = async(start = CoroutineStart.UNDISPATCHED) {
      workspace.change { events += "new ledger opened" }
    }
    closing.await()
    assertTrue(change.isActive)
    assertTrue(events.isEmpty())
    finish.complete(Unit)
    change.await()
    old.join()
    workspace.run { events += "new order" }
    assertEquals(listOf("old order closed", "new ledger opened", "new order"), events)
  }

  @Test fun changingWorkspaceClearsTheOldBadgeAndNotificationDestination() = runBlocking {
    OrdersLive.counts.value = mapOf("new" to 3)
    OrdersLive.pendingOrderId.value = "previous-shop-order"
    OrdersLive.changeWorkspace {
      assertEquals(0, OrdersLive.newCount)
      assertEquals(null, OrdersLive.pendingOrderId.value)
    }
  }
}
