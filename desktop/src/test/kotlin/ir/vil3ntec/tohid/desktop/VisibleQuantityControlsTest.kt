package ir.vil3ntec.tohid.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import ir.vil3ntec.tohid.ui.components.pos.PhoneSaleText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createComposeRule
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.ui.components.pos.CartSummary
import ir.vil3ntec.tohid.ui.components.pos.PhoneCatalogItem
import ir.vil3ntec.tohid.ui.components.pos.PhoneTile
import ir.vil3ntec.tohid.ui.components.pos.TillListRow
import ir.vil3ntec.tohid.ui.theme.ThemeChoice
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.ui.v3.sales.cart.TillCartRow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VisibleQuantityControlsTest {
  @get:Rule val rule = createComposeRule()
  private val product = PhoneCatalogItem("tea", "چای", 20.0, "عدد", 5.0, false, 0.0, false)

  private fun exerciseCatalog(photo: Boolean) {
    val quantity = mutableStateOf(0.0)
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext) {
        TohidTheme(ThemeChoice.LIGHT) {
          val item = product.copy(inCart = quantity.value)
          val add: (PhoneCatalogItem) -> Unit = { quantity.value++ }
          val subtract: (PhoneCatalogItem) -> Unit = { quantity.value-- }
          if (photo) TillListRow(item, add, {}, subtract, true)
          else PhoneTile(item, add, {}, subtract)
        }
      }
    }
    repeat(2) { rule.onNodeWithText(product.name).performClick() }
    val minus = rule.onNodeWithContentDescription(StrSale.oneLess(product.name))
    if (!photo) {
      minus.assertDoesNotExist()
      rule.onNodeWithContentDescription(StrSale.inCartQty("2")).performClick()
    }
    minus.performClick()
    rule.runOnIdle { assertEquals(1.0, quantity.value, 0.0) }
    if (!photo) {
      minus.assertDoesNotExist()
      rule.onNodeWithContentDescription(StrSale.inCartQty("1")).performClick()
    }
    minus.performClick()
    minus.assertDoesNotExist()
    rule.runOnIdle { assertEquals(0.0, quantity.value, 0.0) }
  }

  @Test fun compactTileSubtractsWithoutOpeningAnEditor() = exerciseCatalog(false)
  @Test fun photoRowSubtractsWithoutOpeningAnEditor() = exerciseCatalog(true)

  @Test fun narrowPhotoCardKeepsFullPriceAndMinusAccessible() {
    val item = product.copy(price = 4250000.0, inCart = 2.0)
    var subtracted = false
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext) {
        TohidTheme(ThemeChoice.LIGHT) {
          Box(Modifier.width(92.dp)) {
            PhoneTile(item, { error("Unexpected add") }, {}, { subtracted = true }, photoGrid = true)
          }
        }
      }
    }
    val layouts = mutableListOf<TextLayoutResult>()
    rule.onNodeWithText(PhoneSaleText.amount(item.price), useUnmergedTree = true)
      .assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
    val price = layouts.single()
    check(!price.hasVisualOverflow) { price.toString() }
    assertEquals(1, price.lineCount)
    val badge = rule.onNodeWithContentDescription(StrSale.inCartQty("2"))
    val minus = rule.onNodeWithContentDescription(StrSale.oneLess(item.name))
    minus.assertDoesNotExist()
    badge.assertIsDisplayed().performClick()
    minus.performClick()
    rule.runOnIdle { check(subtracted) }
  }

  @Test fun cartShowsBothControlsFromTheFirstUnit() {
    val quantity = mutableStateOf(1.0)
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext) {
        TohidTheme(ThemeChoice.LIGHT) {
          if (quantity.value > 0) {
            val row = CartSummary.Row(product.id, product.name, quantity.value, product.unit, 20.0,
              quantity.value * 20, 1.0, custom = false, free = false, hasProduct = true)
            TillCartRow(row, { quantity.value-- }, { quantity.value++ }, { error("Unexpected row editor") })
          }
        }
      }
    }
    rule.onNodeWithContentDescription(StrSale.oneMore(product.name)).performClick()
    rule.runOnIdle { assertEquals(2.0, quantity.value, 0.0) }
    rule.onNodeWithContentDescription(StrSale.oneLess(product.name)).performClick()
    rule.onNodeWithContentDescription(StrSale.removeNamed(product.name)).performClick()
    rule.runOnIdle { assertEquals(0.0, quantity.value, 0.0) }
  }
}
