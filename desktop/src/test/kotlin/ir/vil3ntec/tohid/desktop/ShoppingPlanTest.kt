package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.core.i18n.StrShoppingLists as S
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.todayIso
import ir.vil3ntec.tohid.ui.v3.analytics.*
import ir.vil3ntec.tohid.ui.v3.money.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ShoppingPlanTest {
  private val day = todayIso()
  private val base = ShopData(
    products = (1..100).map { Product(id = "p$it", name = "Rice $it", unit = "kg", purchasePrice = 20.0,
      salePrice = 30.0, supplierId = if (it <= 50) "a" else "b") },
    suppliers = listOf(Supplier("a", "A", "01234"), Supplier("b", "B", address = "B shop")),
  )
  private val plan = ShoppingPlan("test", day, "LOW", base.products.map { ShoppingPlan.Need(it.id, it.unit, 3000, it.supplierId) })
  private var n = 0
  private fun line(i: Int, q: Double = 3.0) = PurchaseBook.Line("p$i", q, 20.0, "kg")
  private fun post(d: ShopData, vararg groups: ShoppingPlan.Batch) =
    plan.receive(d, plan.progress(d.purchases), groups.toList(), day, 100L) { "generated${n++}" }

  @Test fun actualLineAmountIsPreservedWhenItDoesNotDivideEvenly() {
    val delivery = ShoppingDelivery(plan.lines.first(), 3.0)
    assertNull(delivery.priced(""))
    val priced = delivery.priced("100.01")!!
    val result = post(base, ShoppingPlan.Batch("a", listOf(priced), true, false, "")) as PurchaseBook.Result.Ok
    assertEquals(100.01, result.data.purchases.single().totalAmount, 0.0)
    assertEquals(100.01, SupplierDebts.summary(result.data).payable, 0.0)
    assertEquals(3.0, ShopStore.stock(result.data, "p1"), 0.0)
  }

  @Test fun confirmedCartonsUpdateOnlyTheBasePurchaseCostAndRecordTheChangeOnce() {
    val need = plan.lines.first().copy(pack = ShoppingUnit("کارتن", 10000), target = 40000)
    val draft = plan.copy(lines = listOf(need))
    val line = ShoppingDelivery(need, 4.0).priced("3050")!!
    assertEquals(76.25, line.stockCost()!!, 0.0)
    assertEquals(20.0, base.products.first().purchasePrice, 0.0)
    val batch = ShoppingPlan.Batch("a", listOf(line), false, false, "")
    val after = (draft.receive(base, draft.progress(emptyList()), listOf(batch), day, 100L) { "id${n++}" } as PurchaseBook.Result.Ok).data
    assertEquals(40.0, ShopStore.stock(after, "p1"), 0.0)
    assertEquals(3050.0, after.purchases.single().totalAmount, 0.0)
    assertEquals(76.25, after.products.first().purchasePrice, 0.0)
    assertEquals(30.0, after.products.first().salePrice, 0.0)
    assertEquals(20.0, after.priceHistory.single().oldPrice, 0.0)
    assertEquals(76.25, after.priceHistory.single().newPrice, 0.0)
    assertEquals(base.products[1], after.products[1])
  }

  @Test fun mixedListPostsUnpaidInvoicesPerSupplierAndSettlesOnlyUnlinkedLines() {
    val needs = listOf(plan.lines[0].assigned("b"), plan.lines[1].assigned("a"),
      plan.lines[2].assigned("b"), plan.lines[3].assigned(null, true, "market"))
    val draft = plan.copy(lines = needs)
    val entries = needs.map { ShoppingDelivery(it, 3.0) }
    val prices = entries.zip(listOf("150", "63.30", "120", "45")).associate { (e, price) -> e.need.item to e.priced(price)!! }
    val batches = shoppingBatches(entries, prices)
    val result = draft.receive(base, draft.progress(emptyList()), batches, day, 100L) { "txn${n++}" } as PurchaseBook.Result.Ok
    val after = result.data
    val debts = SupplierDebts.summary(after)
    assertEquals(270.0, debts.outstanding["b"]!!, 0.0)
    assertEquals(63.30, debts.outstanding["a"]!!, 0.0)
    assertEquals(333.30, debts.payable, 0.00001)
    assertEquals(3, after.purchases.map { it.invoiceNo }.distinct().size)
    val receipts = after.purchases.associateBy { it.productId }
    assertEquals("b", receipts.getValue("p1").supplierId)
    assertEquals("a", receipts.getValue("p2").supplierId)
    assertEquals("b", receipts.getValue("p3").supplierId)
    assertEquals(45.0, receipts.getValue("p4").paidAmount, 0.0)
    assertEquals(0.0, receipts.getValue("p4").debt, 0.0)
    assertEquals(0.0, receipts.getValue("p1").paidAmount, 0.0)
    assertEquals(21.10, after.products[1].purchasePrice, 0.0)
    val settled = LedgerEngine.paySupplier(after, "b", 270.0, day, "", day, 200L, { "payment${n++}" }) as LedgerEngine.Result.Ok
    val remaining = SupplierDebts.summary(settled.data)
    assertEquals(0.0, remaining.outstanding["b"] ?: 0.0, 0.0)
    assertEquals(63.30, remaining.payable, 0.00001)
    assertTrue(draft.receive(after, draft.progress(emptyList()), batches, day, 101L) { "dup" } is PurchaseBook.Result.Failed)
  }

  @Test fun hundredItemsTwoInvoicesOneCommitAndRetrySafe() {
    val first = ShoppingPlan.Batch("a", (1..50).map { line(it) }, false, false, "")
    val second = ShoppingPlan.Batch("b", (51..100).map { line(it) }, true, false, "")
    val result = post(base, first, second) as PurchaseBook.Result.Ok
    val d = Json.decodeFromString<ShopData>(Json.encodeToString(result.data))
    assertEquals(2, d.purchases.map { it.invoiceNo }.distinct().size)
    assertEquals(100, d.purchases.size)
    assertEquals(100, d.warehouseEntries.size)
    assertTrue(d.products.all { ShopStore.stock(d, it.id) == 3.0 })
    assertEquals(3000.0, SupplierDebts.summary(d).payable, 0.0)
    assertTrue(plan.progress(d.purchases).pending.isEmpty())
    assertTrue(plan.receive(d, plan.progress(emptyList()), listOf(first, second), day, 101L) { "new" } is PurchaseBook.Result.Failed)
    assertTrue(post(base, first, second.copy(vendor = "unknown")) is PurchaseBook.Result.Failed)
    assertTrue(base.purchases.isEmpty())
    assertTrue(post(base, first, first) is PurchaseBook.Result.Failed)
  }

  @Test fun partialDeliveriesSurviveRestartAndCanChangeSeller() {
    val one = ShoppingPlan.Batch("a", listOf(line(1, 1.125)), false, false, "")
    val d = (post(base, one) as PurchaseBook.Result.Ok).data
    val restored = Json.decodeFromString<ShoppingPlan>(Json.encodeToString(plan))
    assertEquals(1875L, restored.progress(d.purchases).pending.first().target)
    val after = (post(d, one.copy(vendor = "b", lines = listOf(line(1, 1.875)))) as PurchaseBook.Result.Ok).data
    assertEquals(99, restored.progress(after.purchases).pending.size)
    val full = restored.fullSheet(after, { "3" }, { it.vendor })
    assertEquals(103, full.rows.size)
    assertEquals(S.complete, full.rows[1].last())
    assertEquals(listOf("A", "B"), full.rows.slice(2..3).map { it.last() })
    assertEquals("100. Rice 100", full.rows.last().first())
    assertEquals(3.0, ShopStore.stock(after, "p1"), 0.0)
    assertEquals(2, PurchaseViews.all(after, day).size)
    assertTrue(post(after, one) is PurchaseBook.Result.Failed)
    assertTrue(post(base.copy(products = emptyList()), one) is PurchaseBook.Result.Failed)
  }

  @Test fun cashIsSettledCreditIdentifiesSeller() {
    val batch = ShoppingPlan.Batch(null, listOf(line(1)), false, true, "market")
    val cash = (post(base, batch) as PurchaseBook.Result.Ok).data
    assertEquals(0.0, SupplierDebts.summary(cash).payable, 0.0)
    assertTrue(cash.purchases.single().notes.contains("market"))
    assertTrue(post(base, batch.copy(credit = true)) is PurchaseBook.Result.Failed)
    val credit = (post(base, batch.copy(credit = true, vendor = "b")) as PurchaseBook.Result.Ok).data
    assertEquals(60.0, SupplierDebts.summary(credit).outstanding["b"]!!, 0.0)
    assertEquals(1.125, ShoppingPlan.number("۱٫۱۲۵", 3)!!, 0.0)
    for (bad in listOf("-4", "1e8", "0", "NaN", "3.4444")) assertNull(ShoppingPlan.number(bad, 3))
  }

  @Test fun packChoiceAndSellerAssignmentsSurviveSavingAndPartialReceipt() {
    val oil = base.products.first().copy(unit = "بوتل", packs = listOf(ProductPack("کارتن", 12000)))
    val d = base.copy(products = listOf(oil) + base.products.drop(1))
    val carton = shoppingUnits(oil).single()
    val n = plan.lines.first().copy(unit = oil.unit, pack = carton, target = 36000).assigned("b")
    val marked = plan.lines[1].assigned(null, true, "بازار")
    val edited = plan.revised(plan.progress(emptyList()), listOf(n, marked), emptySet(), false)
    val reopened = Json.decodeFromString<ShoppingPlan>(Json.encodeToString(edited))
    assertEquals(100, reopened.lines.size)
    assertEquals("b", reopened.lines[0].vendor)
    assertEquals("بازار", reopened.lines[1].mark)
    assertNull(reopened.lines[1].vendor)
    assertEquals(3000L, reopened.lines[0].displayCount())
    val sheet = reopened.fullSheet(d, { decimal(it.displayCount(), 1000) }, { it.vendor })
    assertTrue(sheet.rows[1][1].contains("3 کارتن × 12 = 36 بوتل"))
    assertEquals("بازار", sheet.rows[2].last())
    assertEquals(36000L, n.baseAmount(oil, 3.0))
    assertEquals(30000L, n.withContents("۱۰").baseAmount(oil, 3.0))
    assertNull(n.withContents("0").baseAmount(oil, 3.0))
    assertNull(n.withContents("2.5").baseAmount(oil, 3.0))
    assertTrue(shoppingOptions(oil, emptyList()).map { it.name }.containsAll(listOf("کارتن", "لیتر", "کیلوگرم", "عدد")))
    val boxed = n.copy(pack = null, unit = "کارتن").withContents("12")
    assertEquals(3000L, boxed.baseAmount(oil.copy(unit = "کارتن"), 3.0))
    assertEquals(12L, boxed.pack?.inside)
    val actual = ShoppingDelivery(n, 3.0)
    assertNull(actual.priced(""))
    assertEquals(716.35, PurchaseBook.lineTotal(actual.priced("716.35")!!), 0.0)
    assertEquals(710.0, PurchaseBook.lineTotal(actual.priced("710")!!), 0.0)
    val batch = ShoppingPlan.Batch("b", listOf(n.line(2.0, 240.0)), true, false, "")
    val result = reopened.receive(d, reopened.progress(emptyList()), listOf(batch), day, 1L) { "pk-" + this.n++ }
    assertTrue(result is PurchaseBook.Result.Ok)
    val after = (result as PurchaseBook.Result.Ok).data
    assertEquals(24.0, ShopStore.stock(after, oil.id), 0.0)
    assertTrue(reopened.fullSheet(after, { "" }, { it.vendor }).rows[2][1].contains("2 کارتن × 12 = 24 بوتل"))
    assertEquals(480.0, SupplierDebts.summary(after).payable, 0.0)
    assertEquals(1000L, reopened.progress(after.purchases).pending.first().displayCount())
    assertEquals(5000L, plan.lines[1].baseAmount(base.products[1], 5.0))
    assertNull(n.remaining(5000).pack)
  }

  @Test fun oneDeliveryRetainsTheOtherSellersMarkAndQuantity() {
    val second = plan.lines[1].assigned(null, true, "بازار").copy(target = 5000)
    val next = plan.revised(plan.progress(emptyList()), listOf(plan.lines.first().copy(target = 1500), second), setOf("p1"), false)
    assertEquals(3000L, next.lines.first().target)
    assertEquals(second, next.lines[1])
    val old = Json.decodeFromString<ShoppingPlan.Need>("""{"item":"p","unit":"لیتر","target":5000,"vendor":null}""")
    assertEquals(5000L, old.baseAmount(base.products.first().copy(unit = "لیتر"), 5.0))
    assertEquals(1250L, old.copy(unit = "کیلو").baseAmount(base.products.first().copy(unit = "کیلو"), 1.25))
    assertNull(old.pack)
    assertFalse(old.walkIn)
  }

  @Test fun batchesAndExportsIncludeEveryProduct() {
    fun notices(n: Int, fast: Int) = ShoppingReminder.of(base.products.take(n).mapIndexed { i, p ->
      StockDecision(p, 0.0, if (i < fast) 20.0 else 1.0, 1, true, emptyList())
    })
    assertFalse(notices(14, 4).visible)
    assertTrue(notices(12, 5).visible)
    assertTrue(notices(15, 0).visible)
    assertEquals(notices(15, 0).batch, notices(16, 0).batch)
    assertEquals(100, notices(100, 5).ids.distinct().size)
    val sheet = managementSheet(base.products.map { ManagementItem(it, "3", it.unit, "A") }, day)
    val copy = listText(S.title, sheet)
    assertTrue(copy.contains("Rice 100"))
    assertEquals(102, copy.lines().size)
    val built = shoppingPlan(base, day, "CATALOG_ALL", "sample", PurchaseOrderBook.PlanningSnapshot(emptyList(), true))
    assertEquals(100, built.lines.size)
    assertEquals(50, built.lines.count { it.vendor == "a" })
  }
}
