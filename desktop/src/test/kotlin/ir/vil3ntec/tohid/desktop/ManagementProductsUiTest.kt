package ir.vil3ntec.tohid.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.print.ReportPrint
import ir.vil3ntec.tohid.ui.theme.ThemeChoice
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.ui.v3.analytics.*
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import javax.imageio.ImageIO

class ManagementProductsUiTest {
  @get:Rule val rule = createComposeRule()
  private val today = "2026-12-20"
  private val rows = List(100) { n ->
    val p = Product("p$n", "کالای $n", unit = "عدد", minStock = 8.0)
    decisionItem(StockDecision(p, 2.0, 10.0, 1, true, emptyList()), StockGroup.LOW)
  }

  @Test fun cardsOpenProductAndListIncludesLastProduct() {
    val opened = mutableListOf<String>()
    rule.setContent {
      CompositionLocalProvider(LocalContext provides DesktopContext, LocalLayoutDirection provides LayoutDirection.Rtl) {
        TohidTheme(ThemeChoice.LIGHT) {
          Box(Modifier.size(360.dp, 740.dp)) {
            ManagementProducts(StrStockDecisions.lowTitle, today, rows, PaddingValues(0.dp), { opened.add(it) }, StockGroup.LOW)
          }
        }
      }
    }
    val a = rule.onNodeWithText("کالای 0").fetchSemanticsNode().boundsInRoot
    val b = rule.onNodeWithText("کالای 1").fetchSemanticsNode().boundsInRoot
    assertEquals(a.top, b.top, 1f)
    assertTrue(a.left >= b.right)
    rule.onNodeWithText("کالای 0").performClick()
    rule.runOnIdle { assertEquals(listOf(ProductsPaths.item("p0")), opened) }
    rule.onNodeWithText(StrStockDecisions.fullList).performClick()
    rule.onNodeWithText(Str.copy).assertExists()
    rule.onNodeWithText(StrSale.print).assertExists()
    rule.onNodeWithText(StrSale.saveImage).assertExists()
    rule.onNode(hasScrollToIndexAction()).performScrollToIndex(99)
    rule.onNodeWithText("کالای 99").assertIsDisplayed()
  }

  @Test fun imagesAndPaperUseEveryMatchingProductInOrder() {
    val sheet = managementSheet(rows, today)
    assertEquals(rows.mapIndexed { i, row -> "${i + 1}. ${row.product.name}" }, sheet.rows.drop(1).map { it.first() })
    assertTrue(sheet.rows[1].last().contains(StrStockDecisions.minimumStock))
    val pages = mutableListOf<Int>()
    ReportPrint.images(sheet, StrStockDecisions.lowTitle) { index, bytes ->
      val bitmap = ImageIO.read(bytes.inputStream())
      assertEquals(1190, bitmap.width)
      assertEquals(1684, bitmap.height)
      assertTrue((0 until bitmap.height step 2).any { y -> bitmap.getRGB(60, y) != java.awt.Color.WHITE.rgb })
      pages.add(index)
    }
    assertTrue(pages.size > 1)
    assertEquals((1..pages.size).toList(), pages)
  }

  @Test fun expiryReportPreservesEveryBatchAndOrdersNearestFirst() {
    val p = rows.first().product
    val lots = listOf(5, 1, 3).map { days ->
      val entry = WarehouseEntry("lot$days", p.id, batch = "B-$days", expiryDate = "2026-12-${20 + days}")
      ExpiryEngine.Lot(entry, p, 2.5, days.toLong())
    }
    val item = expiryItem(lots)
    val sheet = managementSheet(listOf(item), today)
    assertEquals(4, sheet.rows.size)
    listOf(1, 3, 5).forEachIndexed { i, day -> assertTrue(sheet.rows[i + 1].last().contains("B-$day")) }
  }
}
