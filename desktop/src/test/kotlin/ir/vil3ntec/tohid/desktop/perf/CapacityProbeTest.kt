package ir.vil3ntec.tohid.desktop.perf

import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.desktop.DesktopContext
import ir.vil3ntec.tohid.todayIso
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Opt in only. Each run must use its own fresh test directory and JVM. */
class CapacityProbeTest {
  private fun <T> timed(stage: String, f: () -> T): T {
    println("BEGIN $stage")
    val start = System.nanoTime()
    val result = f()
    val rt = Runtime.getRuntime()
    println("DONE $stage ${(System.nanoTime()-start)/1_000_000} ms, live+garbage ${(rt.totalMemory()-rt.freeMemory())/1048576} MiB")
    return result
  }

  @Test fun syntheticShop() {
    val mode = System.getenv("KARMOD_CAPACITY")
    assumeTrue(mode in setOf("small", "mixed", "debts", "sales", "trade"))
    val root = File(checkNotNull(System.getenv("TOHID_DATA_DIR"))).canonicalFile
    check(root.name.startsWith("data-capacity-") && DesktopContext.filesDir.canonicalFile.toPath().startsWith(root.toPath()))
    val phase = System.getenv("KARMOD_PHASE") ?: "all"
    val reopen = phase == "reopen"
    check(File(DesktopContext.filesDir, "shop-data.json").exists() == reopen)
    val size = when (mode) {
      "debts" -> BigLedger.Size(products=100, sales=100, customers=200_000, txPerCustomer=5, stockMoves=1000, warehouseEntries=500)
      "sales" -> BigLedger.Size(products=2000, sales=1_000_000, itemsPerSale=1, customers=500, stockMoves=10000)
      "trade" -> BigLedger.Size(products=100_000, sales=5000, customers=1000, stockMoves=200_000, warehouseEntries=100_000, expenses=100_000, prices=100_000)
      "mixed" -> BigLedger.Size(products=20_000, sales=100_000, itemsPerSale=2, customers=100_000, txPerCustomer=2, expenses=50_000)
      else -> BigLedger.SMOKE
    }
    val d = timed("generate $mode") {
      val raw = BigLedger.make(size)
      val purchases = if (mode == "trade") 200_000 else 2000
      val trade = ScreenSpeed.shop(ScreenSpeed.Size(minOf(size.products, 300), 100, purchases / 2, purchases, today = 0))
      raw.copy(transactions = raw.transactions.map { if (it.type == "take") it.copy(type="receive") else it },
        suppliers=trade.suppliers, purchases=trade.purchases, supplierPayments=trade.supplierPayments)
    }
    if (reopen) {
      val store = ShopStore(DesktopContext)
      timed("independent reopen") { runBlocking { store.load() } }
      val actual = store.data.value
      val expected = if (actual.sales.size == d.sales.size + 1) BigLedger.sell(d, 42, credit=true) else d
      check(actual.auditLog.map { it.id } == expected.auditLog.map { it.id })
      check(actual.copy(auditLog = expected.auditLog) == expected)
      println("MATCH after restart sales=${actual.sales.size} tx=${actual.transactions.size} debtors=${actual.debtors.size} purchases=${actual.purchases.size} append=${expected !== d}")
      return
    }
    if (phase != "disk") {
      val ctx = ScreenLogic.Ctx(d, todayIso(), System.currentTimeMillis())
      for ((name, action) in ScreenLogic.SECTIONS) {
        timed(name) { action(ctx) }
      }
      check(ShopStore.productsById(d.products).size == d.products.size)
      check(ShopStore.barcodeIndex(d)[d.products.last().barcodes.first()] == d.products.last().id)
    }
    if (phase != "logic") runBlocking {
      val store = ShopStore(DesktopContext)
      store.load()
      check(store.data.value == ShopData())
      check(timed("save") { runBlocking { store.save(store.data.value, d) } })
      val next = BigLedger.sell(store.data.value, 42, credit=true)
      check(timed("append") { runBlocking { store.save(store.data.value, next) } })
      val other = ShopStore(DesktopContext)
      timed("reload") { runBlocking { other.load() } }
      val actual = other.data.value
      val written = store.data.value
      // Store attaches audit seals. Verify all original row IDs and the exact sealed data on disk.
      check(written.auditLog.map { it.id } == next.auditLog.map { it.id })
      check(written.copy(auditLog = next.auditLog) == next)
      check(actual == written) { "Full ledger mismatch after reopen" }
      println("EXACT same full ledger, ${actual.sales.size} sales, ${actual.transactions.size} transactions, ${actual.debtors.size} debtors, ${actual.products.size} products, ${actual.suppliers.size} suppliers, ${actual.purchases.size} purchases, ${actual.expenses.size} expenses")
    }
  }
}
