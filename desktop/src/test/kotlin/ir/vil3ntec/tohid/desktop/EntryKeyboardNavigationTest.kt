package ir.vil3ntec.tohid.desktop

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.input.ImeAction
import ir.vil3ntec.tohid.core.i18n.StrNewProduct
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.ui.theme.ThemeChoice
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.ui.v3.products.*
import ir.vil3ntec.tohid.ui.v3.stock.*
import ir.vil3ntec.tohid.ui.v3.rememberV3Toasts
import org.junit.Rule
import org.junit.Test

class EntryKeyboardNavigationTest {
  @get:Rule val rule = createComposeRule()
  private val data = ShopData(products = listOf(Product("tea", "Tea", unit = "unit")), productUnits = listOf("unit"))

  private fun followFields(vararg labels: String) {
    fun field(label: String) = hasSetTextAction() and hasContentDescription(label)
    rule.onNode(field(labels.first())).performSemanticsAction(SemanticsActions.RequestFocus)
    labels.dropLast(1).forEachIndexed { index, label ->
      rule.onNode(field(label) and hasImeAction(ImeAction.Next)).performImeAction()
      rule.onNode(field(labels[index + 1])).assertIsFocused()
    }
    rule.onNode(field(labels.last()) and hasImeAction(ImeAction.Done)).performImeAction()
  }

  private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext,
        LocalView provides remember { android.view.View(DesktopContext) },
        LocalConfiguration provides Configuration(390, 800)) {
        TohidTheme(ThemeChoice.LIGHT) { content() }
      }
    }
  }

  @Test fun nextSkipsCategoryUnitAndScanButtonsInNewProduct() {
    show {
      val toast = rememberV3Toasts(remember { SnackbarHostState() })
      NewProductsScreen(remember { ShopStore(DesktopContext) }, data, toast, null,
        ProductFormNav(back = {}, scan = {}), seed = listOf(ProductRowDraft(name = "Tea"))) { error("Unexpected save") }
    }
    followFields(StrProducts.name, StrProducts.salePrice, StrProducts.purchasePrice, StrNewProduct.stock,
      StrNewProduct.code, StrStock.made, StrStock.expiry)
  }

  @Test fun receiptDateAdvancesIntoTheExpandedProductRow() {
    show {
      StockReceiptScreen(data, {}, { _, _ -> error("Unexpected save") }, {},
        BulkEntryState(listOf(BulkRow(key = 1, productId = "tea", unit = "unit")), "2026-12-03", 2))
    }
    followFields(StrStock.bulkDate, StrStock.unitCount, StrStock.priceField, StrStock.made,
      StrStock.expiry, StrStock.batch, StrStock.notes)
  }
}
