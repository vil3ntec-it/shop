package ir.vil3ntec.tohid.desktop.perf

import ir.vil3ntec.tohid.core.report.ReportClock
import ir.vil3ntec.tohid.core.report.ReportLedger
import ir.vil3ntec.tohid.ui.v3.sales.history.HistoryBook
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.sync.v1.LedgerDiff
import ir.vil3ntec.tohid.sync.v1.LedgerTrees
import ir.vil3ntec.tohid.sync.v1.ShadowText
import ir.vil3ntec.tohid.sync.v1.V1Replica
import ir.vil3ntec.tohid.ui.screens.DebtorListModel
import ir.vil3ntec.tohid.ui.v3.sales.cart.CatalogModel
import ir.vil3ntec.tohid.ui.v3.shell.SearchIndex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class FastListsParityTest {
  @Test fun directReportAndReplicaMatchSerializedLedger() {
    val d = BigLedger.make(BigLedger.SMOKE)
    val tree = Json { encodeDefaults = true }.encodeToJsonElement(ShopData.serializer(), d).jsonObject
    val baseline = LedgerDiff.shadowOf(LedgerTrees().initialTree(d))
    val previous = LedgerDiff.shadowOf(d).toString()
    assertEquals(previous, ShadowText.of(baseline).text)
    assertEquals(previous, LedgerDiff.text(baseline))
    val old = ReportLedger.parse(tree)
    val current = ReportBridge.ledgerOf(d)
    fun checkRows(before: List<*>, after: List<*>) {
      assertEquals(before.size, after.size)
      if (before.isEmpty()) return
      val fields = before.first()!!.javaClass.declaredFields.filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
      fields.forEach { it.isAccessible = true }
      for (i in before.indices) for (f in fields) assertEquals(f.name, f.get(before[i]), f.get(after[i]))
    }
    checkRows(old.products.values.sortedBy { it.id }, current.products.values.sortedBy { it.id })
    checkRows(old.sales, current.sales)
    checkRows(old.items, current.items)
    checkRows(old.returns, current.returns)
    checkRows(old.transactions, current.transactions)
    checkRows(old.entries, current.entries)
    checkRows(old.audit, current.audit)
    checkRows(old.purchases, current.purchases)
    checkRows(old.supplierPayments, current.supplierPayments)
    assertEquals(old.debtors, current.debtors)
    assertEquals(old.suppliers, current.suppliers)
    assertEquals(LedgerDiff.COLLECTIONS.sumOf { (tree[it] as? JsonArray)?.size ?: 0 }, V1Replica.rowsOf(d))
  }

  @Test fun historyRespectsCalendarClockAndLedgerChanges() {
    val d = BigLedger.make(BigLedger.SMOKE)
    val now = 1800000000000L
    val clock = ReportClock.fixed(0, 0)
    val original = HistoryBook.build(d, clock, now, false)
    val again = HistoryBook.build(d, clock, now + 1, false)
    assertEquals(original.days, again.days)
    assertEquals(true, HistoryBook.build(d, clock, now, true).gregorian)
    val tomorrow = now + 86400000L
    assertEquals(clock.date(tomorrow), HistoryBook.build(d, clock, tomorrow, true).today)
    val other = ReportClock.fixed(-720, 900)
    assertEquals(other.date(tomorrow), HistoryBook.build(d, other, tomorrow, true).today)
    val changed = d.copy(sales = emptyList())
    assertEquals(0, HistoryBook.build(changed, other, tomorrow, true).days.sumOf { it.sales.size })
  }

  @Test fun debtorOrderTimeAndSnapshots() {
    val original = BigLedger.make(BigLedger.SMOKE)
    val now = 1800000000000L
    for (d in listOf(original, original.copy(transactions = emptyList()), original)) {
      val active = CustomerCrm.active(d)
      for (sort in DebtorListModel.Sort.entries) {
        val expected = active.map { DebtorListModel.row(d, it, now) }.sortedWith(DebtorListModel.comparator(sort))
        assertEquals(expected, DebtorListModel.rows(d, "", sort, now))
        assertEquals(expected.map { DebtorListModel.row(d, it.debtor, now + 86400000) },
          DebtorListModel.rows(d, "", sort, now + 86400000))
      }
      assertEquals(active.sumOf { ShopStore.debt(d, it.id).coerceAtLeast(0.0) }, DebtorListModel.summary(d).owed, 0.0)
    }
  }

  @Test fun tilesKeepTheirOwnBasketAndPrices() {
    val a = Product(id = "a", name = "A", salePrice = 42.0)
    val d = ShopData(products = listOf(a, a.copy(id = "b", name = "B")))
    val basket = mutableMapOf("a" to 0.25)
    val index = CatalogModel.index(d)
    val first = CatalogModel.items(d, index, "", null, basket)
    basket["a"] = 2.0
    val second = CatalogModel.items(d, index, "", null, basket, pins = listOf("b"))
    assertEquals(listOf("b", "a"), second.map { it.id })
    assertEquals(0.25, first.first().inCart, 0.0)
    assertEquals(2.0, second.last().inCart, 0.0)
    val changed = d.copy(products = listOf(a.copy(salePrice = 60.0)))
    assertEquals(60.0, CatalogModel.items(changed, CatalogModel.index(changed), "", null, basket).single().price, 0.0)
    assertEquals(42.0, first.first().price, 0.0)
  }

  @Test fun searchKeepsExactCountsAndStableTies() {
    val d = ShopData(sales = List(250) { Sale(id = "s$it", invoiceNumber = 1000 + it, createdAt = (it % 5).toLong()) })
    val result = SearchIndex.search(d, "1", emptyList()).of(SearchIndex.Kind.INVOICE)!!
    assertEquals(250, result.total)
    assertEquals(d.sales.sortedByDescending { it.createdAt }.take(SearchIndex.CAP).map { it.id }, result.hits.map { it.id })
  }
}
