package ir.vil3ntec.tohid.data

import org.junit.Assert.*
import org.junit.Test

class ContactImportTest {
  private val today = "2026-12-17"
  private val header = listOf("name","opening_debt_afn","account_type","date","phone","due_date")
  private val person = listOf("Ahmad","۳۲٫۵۰","customer","2026-11-30","0700012345","2026-12-01")
  private val supplier = listOf("Vendor","","supplier","","0700012346","")
  private val rows = listOf(header,person,supplier)
  private val base = ShopData()
  private var seq = 0
  private fun apply(d: ShopData, plan: ContactImport.Plan) = ContactImport.apply(d,rows,plan,today,1) { "n" + (++seq) }

  @Test fun importIsReviewedAtomicAndCreatesNoSaleOrCashMovement() {
    val plan = ContactImport.plan(base,rows,today)
    assertTrue(plan.valid)
    assertEquals(3250L,plan.rows.first().minor)
    assertTrue(base.debtors.isEmpty())
    val after = (apply(base,plan) as WarehouseEngine.Result.Ok).data
    assertEquals(1,after.debtors.size)
    assertEquals(1,after.suppliers.size)
    assertEquals(32.5,DebtBook.aging(after,today).values.single().overdue,0.0)
    assertTrue(after.sales.isEmpty() && after.supplierPayments.isEmpty() && after.purchases.isEmpty())
    assertFalse(ContactImport.plan(after,rows,today).valid)
    assertTrue(apply(after,plan) is WarehouseEngine.Result.Failed)
  }

  @Test fun duplicateOrInvalidRowsBlockEntireFile() {
    fun reject(row: List<String>) = assertFalse(ContactImport.plan(base,rows + listOf(row),today).valid)
    reject(person)
    reject(listOf("B","20","customer","2026-01-01","0700012345"))
    reject(listOf("B","20","customer","2026-02-30"))
    reject(listOf("B","1,234","customer","2026-02-01"))
    reject(listOf("B","300","supplier","2026-02-01"))
    reject(listOf("B","10","customer","2026-11-01","","2026-10-31"))
    assertFalse(ContactImport.matches(listOf(listOf("name","price"))))
  }
}
