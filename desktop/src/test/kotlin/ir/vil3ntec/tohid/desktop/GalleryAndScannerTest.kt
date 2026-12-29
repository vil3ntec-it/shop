package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.core.hw.WeightBarcode
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.ProductInfoMap
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ReportCsv
import ir.vil3ntec.tohid.data.ScaleLabels
import ir.vil3ntec.tohid.print.saveReportPictures
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class GalleryAndScannerTest {
  @Test fun stocklessIndexFollowsEditsAndKeepsDuplicateSemantics() {
    val rice = Product("rice", "برنج", "غذا", "کیلو", salePrice = 20.0)
    val regular = ShopData(products = listOf(rice))
    val service = regular.copy(products = listOf(rice, rice.copy(stockless = true)))
    assertEquals(0.0, ProductInfoMap.sellable(regular, rice.id), 0.0)
    assertEquals(ProductInfoMap.STOCKLESS, ProductInfoMap.sellable(service, rice.id), 0.0)
    assertEquals(0.0, ProductInfoMap.sellable(regular, rice.id), 0.0)
  }

  @Test fun mixedDigitPrefixesAgreeWithNormalizedSearch() {
    val samples = listOf("", "۱۲٫٣", "12,3", "١۲٬۳", "12.3", "A-۷", "A-7X", "۱۲۳۴۵", "abcd")
    for (code in samples) for (term in samples) {
      val normalized = ir.vil3ntec.tohid.normalizeDigits(code)
      assertEquals(normalized.startsWith(ir.vil3ntec.tohid.normalizeDigits(term)),
        ir.vil3ntec.tohid.data.CartQuery.barcodeStarts(listOf(code), term))
    }
    assertEquals("12.3", ir.vil3ntec.tohid.normalizeDigits("١۲٬۳"))
  }

  @Test fun plainBarcodesSkipProductTraversal() {
    val catalogue = object : AbstractList<Product>() {
      override val size = 100_000
      override fun get(index: Int): Product = error("unexpected full lookup")
    }
    val id = mapOf("2112345002001" to "rice")
    val rule = WeightBarcode.Rule(prefix = "21")
    assertNull(ScaleLabels.match(emptyList(), "42", id, catalogue))
    assertNull(ScaleLabels.match(listOf(rule), id.keys.single(), id, catalogue))
    assertNull(ScaleLabels.match(listOf(rule), "42", id, catalogue))
  }

  @Test fun offlineGalleryWritesCompleteReadablePagesAndDoesNotOverwrite() {
    val root = Files.createTempDirectory("km-gallery").toFile()
    try {
      val rows = listOf(listOf("کالا", "مقدار")) + List(100) { listOf("کالای $it", "$it") }
      val sheet = ReportCsv.Sheet("stock", rows)
      fun save() = runBlocking { saveReportPictures(root, sheet, "گدام") }
      val first = save()
      assertEquals(File(root, "KARMOD3"), first.parentFile)
      val pages = first.listFiles().orEmpty().sortedBy { it.name }
      assertTrue(pages.size > 1)
      pages.forEachIndexed { index, file ->
        assertEquals("KARMOD3-${(index + 1).toString().padStart(3, '0')}.png", file.name)
        val image = ImageIO.read(file)
        assertEquals(1190, image.width)
        assertEquals(1684, image.height)
        assertTrue((0 until image.height step 4).any { y ->
          (0 until image.width step 4).any { x -> image.getRGB(x, y) != -1 }
        })
      }
      assertNotEquals(first, save())
      assertTrue(pages.all { it.exists() })
      val blocked = File(root, "blocked").apply { writeText("original") }
      assertTrue(runCatching { runBlocking { saveReportPictures(blocked, sheet, "گدام") } }.isFailure)
      assertEquals("original", blocked.readText())
    } finally { root.deleteRecursively() }
  }
}
