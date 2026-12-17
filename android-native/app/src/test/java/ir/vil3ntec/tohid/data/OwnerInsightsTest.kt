package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.backup.BackupStamp
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class OwnerInsightsTest {
  @Test fun reviewUnderstandsCartonsAndNeverGuessesTheCustomer() {
    val d = ShopData(debtors = listOf(Debtor("a", name = "احمد")), products = listOf(Product("p", name = "روغن", unit = "کارتن")))
    val raw = "احمد امروز سه کارتن روغن هر کارتن ۱۵۰۰ افغانی قرض برد."
    val draft = ir.vil3ntec.tohid.ui.screens.SpokenReview.parse(d, raw)!!
    assertNotNull(draft.destination)
    assertTrue(draft.summary.contains(ir.vil3ntec.tohid.unitMoney(4500.0)))
    val ambiguous = d.copy(debtors = d.debtors + Debtor("b", name = "احمد"))
    assertNull(ir.vil3ntec.tohid.ui.screens.SpokenReview.parse(ambiguous, raw)!!.destination)
    assertTrue(d.sales.isEmpty())
    assertNull(ir.vil3ntec.tohid.ui.screens.OwnerInsights.answer(d,"نقدینگی ۷ روز",today,0L,false))
    assertNotNull(ir.vil3ntec.tohid.ui.screens.OwnerInsights.answer(d,"نقدینگی ۷ روز",today,0L,true))
  }

  @Test fun rejectTruncatedQuantitiesAndSeparateTheForecastHorizonFromThePrice() {
    val d = ShopData(products = listOf(Product("p", name = "oil", unit = "kg")))
    val review = ir.vil3ntec.tohid.ui.screens.SpokenReview
    assertNull(review.parse(d, "sell 1.2345 kg oil at 30")!!.destination)
    assertNull(review.parse(d, "sell .5 kg oil at 30")!!.destination)
    assertNotNull(review.parse(d, "sell 0.125 kg oil at 30")!!.destination)
    fun forecast(q: String) = ir.vil3ntec.tohid.ui.screens.OwnerInsights.answer(d,q,today,0L,true)!!
    assertTrue(forecast("can i afford 300 AFN").contains("2026-12-08"))
    assertTrue(forecast("cash flow 30 days").contains("2026-12-31"))
    assertTrue(forecast("نغدي بهیر ۳۰ ورځې").contains("2026-12-31"))
    assertTrue(forecast("can i afford 300 AFN in 7 days").contains("2026-12-08"))
  }

  private val today = "2026-12-01"
  @Test fun expectedIsNotAvailableAndPaymentBeforeCollectionNeedsReserve() {
    val d = ShopData(
      debtors = listOf(Debtor("c")),
      transactions = listOf(
        DebtTransaction("a","c","give",5000.0,"2026-11-21",dueDate="2026-12-03"),
        DebtTransaction("b","c","receive",1000.0,today)),
      expenses = listOf(Expense("e", amount = 300.0, date = "2026-11-30"),
        Expense("s", amount = 200.0, date = "2026-12-02")))
    val w = CashProjection.project(d, today, today, "2026-12-03", 5000L)
    assertEquals(400000L, w.customer)
    assertEquals(1000L, w.estimate)
    assertEquals(20000L, w.scheduled)
    assertEquals(5000L, w.cash)
    assertEquals(listOf(-16000L,184000L,384000L), w.scenarios.map { it.ending })
    assertTrue(w.scenarios.all { it.shortage == 16000L })
    val later = CashProjection.project(d, today, "2026-12-03", "2026-12-03", null)
    assertEquals(0L, later.scheduled)
    assertNull(later.scenarios.first().ending)
    assertEquals(21000L, later.scenarios.first().reserve)
  }
  @Test fun archiveDoesNotPassWithoutFullLedgerAndCentralDirectory() {
    val ledger = "دکان".repeat(2200)
    val bytes = ByteArrayOutputStream().also { out ->
      ZipOutputStream(out).use { zip ->
        for ((name, value) in listOf(BackupStamp.ENTRY to "{}", BackupBundle.LEDGER_ENTRY to ledger)) {
          zip.putNextEntry(ZipEntry(name))
          zip.write(value.toByteArray())
          zip.closeEntry()
        }
      }
    }.toByteArray()
    BackupBundle.verifyExport(bytes, ledger, 0)
    assertTrue(runCatching { BackupBundle.verifyExport(bytes, ledger, 1) }.isFailure)
    assertTrue(runCatching { BackupBundle.verifyExport(bytes, ledger.dropLast(1), 0) }.isFailure)
    assertTrue(runCatching { BackupBundle.verifyExport(bytes.copyOf(bytes.size - 7), ledger, 0) }.isFailure)
  }
}
