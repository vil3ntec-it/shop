package ir.vil3ntec.tohid.desktop.perf

import ir.vil3ntec.tohid.core.report.ReportClock
import ir.vil3ntec.tohid.core.report.ReportLedger
import ir.vil3ntec.tohid.ui.v3.sales.history.HistoryBook
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.sync.v1.LedgerDiff
import ir.vil3ntec.tohid.sync.v1.LedgerChanges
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
  @Test fun syncPreferencesReloadExactLargeShadowOrRecoverBackup() {
    val dir = java.nio.file.Files.createTempDirectory("km-shadow").toFile()
    val file = java.io.File(dir, "tohid-sync-v1.json")
    val key = "ab".repeat(16) + ".shadow"
    val shadow = ("شرکت📦\n\t\"\\" + "\u0001" + "b".repeat(49)).repeat(24000)
    val prefs = ir.vil3ntec.tohid.desktop.DesktopPrefs(file)
    assertEquals(true, prefs.edit().putInt("other", 3).putString(key, shadow).putLong("cursor", 5L).commit())
    val fresh = ir.vil3ntec.tohid.desktop.DesktopPrefs(file)
    assertEquals(shadow, fresh.getString(key, null))
    assertEquals(5L, fresh.getLong("cursor", 0))
    assertEquals(3, fresh.getInt("other", 0))
    assertEquals(true, fresh.edit().putLong("cursor", 9L).commit())
    java.io.RandomAccessFile(file, "rw").use { it.setLength(file.length() - 1000) }
    val recovered = ir.vil3ntec.tohid.desktop.DesktopPrefs(file)
    assertEquals(5L, recovered.getLong("cursor", 0))
    assertEquals(shadow, recovered.getString(key, null))
    dir.deleteRecursively()
  }

  @Test fun journalHashesStayCompatibleAcrossChunkBoundaries() {
    val edge = "ک".repeat(65535)
    for (s in listOf("", "قرض", edge + "📦" + edge + "📦", edge + "\uD800x", edge + "0")) {
      val expected = java.security.MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
        .joinToString("") { "%02x".format(it) }
      assertEquals(expected, ir.vil3ntec.tohid.sync.v1.SyncCommit.sha(s))
    }
  }

  @Test fun largePreferencesKeepExactTextAndBackup() {
    val dir = java.nio.file.Files.createTempDirectory("km-prefs").toFile()
    val path = java.io.File(dir, "prefs.json")
    val prefs = ir.vil3ntec.tohid.desktop.DesktopPrefs(path)
    val value = "a".repeat(32767) + "📦" + "برنج\n\t\"\\".repeat(120000)
    assertEquals(true, prefs.edit().putString("test", value).putInt("number", 7).commit())
    val expected = "{\"test\":{\"t\":\"s\",\"v\":" + kotlinx.serialization.json.JsonPrimitive(value) + "},\"number\":{\"t\":\"i\",\"v\":7}}"
    assertEquals(expected, path.readText())
    val fresh = ir.vil3ntec.tohid.desktop.DesktopPrefs(path)
    assertEquals(value, fresh.getString("test", null))
    assertEquals(true, fresh.edit().putInt("number", 8).commit())
    val backup = java.io.File(dir, "prefs.json.bak")
    assertEquals(expected, backup.readText())
    backup.delete()
    path.delete()
    dir.delete()
  }

  @Test fun queryNormalizationKeepsPhoneAndDecimalVariants() {
    val texts = listOf("", "0", "07", "۷", "١٢٣", "12", "0-7", "۷۰", "چای ۱", "كالا", "ي", "ی", "123٫4", "۱٬۰۰۰", "A۹Z")
    for (q in texts) {
      assertEquals(ir.vil3ntec.tohid.latinDigits(q).replace('ي', 'ی').replace('ك', 'ک').lowercase(), SearchIndex.norm(q))
      val digits = ir.vil3ntec.tohid.core.text.LocaleFormat.asciiDigits(q).filter { it in '0'..'9' }
      val query = ir.vil3ntec.tohid.LocaleText.PhoneQuery(q)
      for (phone in texts + listOf("+93", "+93701234567", "+93 70 123 4567", "0701234567", "+۹۳۷۰۱۲۳۴۵۶۷")) {
        val p = ir.vil3ntec.tohid.core.text.LocaleFormat.asciiDigits(phone).filter { it in '0'..'9' }
        val expected = phone.contains(q) || (digits.isNotEmpty() && (p.contains(digits) ||
          (phone.startsWith("+93") && ("0" + p.removePrefix("93")).contains(digits))))
        assertEquals(expected, query.matches(phone))
      }
    }
  }

  @Test fun localDeltaMatchesFullJournalAndShadow() {
    val original = BigLedger.make(BigLedger.SMOKE)
    val trees = LedgerTrees()
    val before = LedgerDiff.shadowOf(trees.initialTree(original))
    val originalText = ShadowText.of(before).text
    val previous = checkNotNull(ShadowText.verify(originalText, before))
    assertEquals(null, ShadowText.verify(originalText.dropLast(1), before))
    assertEquals(null, ShadowText.verify(originalText + " ", before))
    assertEquals(null, ShadowText.verify(originalText.replaceFirst("products", "productx"), before))
    val sold = BigLedger.sell(original, 42, credit = true)
    val reordered = original.copy(products = original.products.drop(1).reversed(),
      transactions = original.transactions.reversed(), productCategories = listOf("new"))
    for (d in listOf(original, sold, reordered, original.copy(sales = emptyList()))) {
      val next = trees.initialTree(d)
      val delta = checkNotNull(LedgerChanges.between(original, d, before, next))
      val expected = LedgerDiff.diff(before, LedgerDiff.toJson(d), 1234).map { it.copy(opId = "") }
      assertEquals(expected, LedgerDiff.diff(delta.previous, delta.current, 1234).map { it.copy(opId = "") })
      val actual = ShadowText.of(LedgerDiff.shadowOf(next), previous, before, delta.positions)
      assertEquals(LedgerDiff.shadowOf(d).toString(), actual.text)
    }
    val duplicate = original.copy(products = original.products + original.products.first())
    assertEquals(null, LedgerChanges.between(original, duplicate, before, trees.initialTree(duplicate)))
  }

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
