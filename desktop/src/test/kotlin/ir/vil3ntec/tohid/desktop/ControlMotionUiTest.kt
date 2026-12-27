package ir.vil3ntec.tohid.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.ui.components.pos.rememberAddPop
import ir.vil3ntec.tohid.ui.desk.DeskSegmented
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.theme.ThemeChoice
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.ui.v3.V3Button
import ir.vil3ntec.tohid.ui.v3.V3Search
import ir.vil3ntec.tohid.ui.v3.V3SearchBar
import ir.vil3ntec.tohid.ui.v3.V3Toggle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ControlMotionUiTest {
  @get:Rule val rule = createComposeRule()

  private val previous = Motion.choice

  @After fun restore() {
    Motion.reducedForTest = null
    Motion.set(DesktopContext, previous)
  }

  private fun render(reduced: Boolean = false, body: @Composable () -> Unit) {
    Motion.reducedForTest = reduced
    Motion.set(DesktopContext, "auto")
    rule.mainClock.autoAdvance = false
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext) {
        TohidTheme(ThemeChoice.LIGHT) {
          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { body() }
        }
      }
    }
    rule.mainClock.advanceTimeBy(32)
  }

  @Test fun loadingKeepsTheLabelAndFootprintAndBlocksASecondTap() {
    val busy = mutableStateOf(false)
    var hits = 0
    render {
      Column {
        V3Button("Save", { hits++ }, Modifier.testTag("save"), loading = busy.value)
        V3Button("Find", { hits++ }, Modifier.testTag("find"), icon = Icons.Outlined.Search, loading = busy.value)
      }
    }
    val buttons = listOf("save", "find").map { rule.onNodeWithTag(it) }
    fun bounds() = buttons.map { it.fetchSemanticsNode().boundsInRoot }
    val initial = bounds()
    rule.runOnIdle { busy.value = true }
    for (ms in listOf(64L, 300L)) {
      rule.mainClock.advanceTimeBy(ms)
      assertEquals(initial, bounds())
      buttons.forEach {
        it.assertIsNotEnabled().assert(SemanticsMatcher.expectValue(
          androidx.compose.ui.semantics.SemanticsProperties.StateDescription, StrKit.working))
        it.performTouchInput { click() }
      }
    }
    rule.runOnIdle { assertEquals(0, hits); busy.value = false }
    rule.mainClock.advanceTimeBy(240)
    assertEquals(initial, bounds())
    buttons.forEach { it.assertIsEnabled().performClick() }
    rule.runOnIdle { assertEquals(2, hits) }
  }

  @Test fun rapidRtlTabAndSwitchChangesLeaveOneActiveChoice() {
    val index = mutableStateOf(0)
    val enabled = mutableStateOf(false)
    render {
      Column {
        DeskSegmented(listOf(0 to "A", 1 to "Other view"), index.value, { index.value = it })
        V3Toggle(enabled.value, "Images") { enabled.value = it }
      }
    }
    val first = rule.onNodeWithText("A")
    val other = rule.onNode(hasText("Other view") and hasClickAction(), useUnmergedTree = true)
    val toggle = rule.onNodeWithContentDescription("Images")
    assertTrue(first.fetchSemanticsNode().boundsInRoot.left > other.fetchSemanticsNode().boundsInRoot.left)
    other.performClick()
    toggle.performClick()
    rule.mainClock.advanceTimeBy(80)
    other.assertIsSelected()
    toggle.assertIsOn()
    first.performClick()
    toggle.performClick()
    rule.mainClock.advanceTimeBy(500)
    first.assertIsSelected()
    other.assertIsNotSelected()
    toggle.assertIsOff()
  }

  @Test fun searchAcceptsInputWhileRevealing() {
    val query = mutableStateOf("")
    render { V3SearchBar(V3Search(query.value, { query.value = it }, "Search"), {}) }
    val input = rule.onNode(hasSetTextAction())
    input.performTextInput("123")
    rule.mainClock.advanceTimeBy(48)
    rule.runOnIdle { assertEquals("123", query.value) }
    rule.mainClock.advanceTimeBy(240)
    input.assertIsFocused().assertTextContains("123")
  }

  @Test fun decrementDuringPulseRestoresTheCard() = pulse(false)
  @Test fun reducedMotionNeverScalesTheCard() = pulse(true)

  private fun pulse(reduced: Boolean) {
    val units = mutableStateOf(0.0)
    lateinit var scale: () -> Float
    render(reduced) {
      val pop = rememberAddPop(units.value)
      scale = { pop.value }
    }
    rule.runOnIdle { units.value = 1.0 }
    rule.mainClock.advanceTimeBy(80)
    rule.runOnIdle {
      if (reduced) assertEquals(1f, scale(), 0f) else assertTrue(scale() > 1f && scale() <= 1.03f)
      units.value = 0.0
    }
    rule.mainClock.advanceTimeBy(48)
    rule.runOnIdle { assertEquals(1f, scale(), 0f) }
  }
}
