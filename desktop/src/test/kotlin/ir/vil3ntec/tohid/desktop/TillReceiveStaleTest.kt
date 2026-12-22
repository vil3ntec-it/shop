package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.sync.v1.SyncStateV1
import ir.vil3ntec.tohid.data.AtRest
import ir.vil3ntec.tohid.data.DebtEntry
import ir.vil3ntec.tohid.data.DebtTransaction
import ir.vil3ntec.tohid.data.Debtor
import ir.vil3ntec.tohid.data.LedgerMergeFlag
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.data.TillReceiveFlow
import ir.vil3ntec.tohid.data.TillReceivePref
import ir.vil3ntec.tohid.sync.v1.HeartbeatCache
import ir.vil3ntec.tohid.sync.v1.LedgerDiff
import ir.vil3ntec.tohid.sync.v1.SoftLock
import ir.vil3ntec.tohid.sync.v1.SyncOp
import ir.vil3ntec.tohid.sync.v1.SyncV1Engine
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 *  POS-39: دریافت از مشتری در صندوقِ کامپیوتر (F7) — دو نمونهٔ `ShopStore` روی یک پوشه، همان که برنامه دارد: صفحهٔ
 *  فروش و کارگرِ همگام‌سازی (`SyncV1Worker` نمونهٔ تازهٔ خودش را دارد و Pull را روی دیسک می‌نشاند). همان سنجهٔ
 *  `DebtReceiptStaleTest` (#567) برای `TillReceivePref.record`.
 *
 *  پیش‌تر `TillReceivePref.record` با `store.update { cur -> … }` روی **حافظهٔ** نمونهٔ صفحه می‌نوشت: رسیدِ گوشیِ دیگر
 *  که کارگر آورده بود از دیسک پاک می‌شد و `record` برایش DELETE می‌ساخت، و پیش‌پرداخت با بدهیِ کهنه سنجیده می‌شد.
 *  حالا `DebtEntry.record` روی دفترِ همین لحظهٔ دیسک. ردیف‌ها با پیشوندِ هر آزمون، چون سایه و صفِ موتور می‌ماند.
 */
class TillReceiveStaleTest {

  private val ctx = DesktopContext
  private val dir get() = ctx.filesDir
  private val engine get() = SyncV1Engine.of(ctx)

  private fun clean() {
    LedgerMergeFlag.set(ctx, LedgerMergeFlag.DEFAULT_ON)
    HeartbeatCache(ctx).forget()
    SoftLock.refresh(ctx)
    AtRest.setWanted(ctx, false)
    dir.listFiles().orEmpty().filter { it.name.startsWith("shop-data.json") }.forEach { it.deleteRecursively() }
    File(dir, "atrest").deleteRecursively()
  }

  // The ledger is recreated for each test. Its queue and shadow must be fresh too.
  private var previousAccount = ""
  @Before fun before() {
    previousAccount = SyncStateV1.currentAccount(ctx)
    SyncStateV1.setCurrentAccount(ctx, "receipt-" + java.util.UUID.randomUUID())
    engine.rebind(force = true)
    clean()
  }

  @After fun after() {
    try { clean() } finally {
      SyncStateV1.setCurrentAccount(ctx, previousAccount)
      engine.rebind(force = true)
    }
  }

  private fun open(): ShopStore = ShopStore(ctx).also { runBlocking { it.load() } }

  /** بدهیِ ۱۰۰۰ افغانی */
  private fun seed(p: String) = ShopData(
    debtors = listOf(Debtor(id = "$p-c1", name = "احمد")),
    transactions = listOf(DebtTransaction(id = "$p-g1", debtorId = "$p-c1", type = "give", amount = 1000.0, date = "2026-10-01", createdAt = 1)),
  )

  /** رسیدِ ۳۰۰ افغانیِ همان مشتری که گوشیِ دیگر ثبت کرد */
  private fun phoneReceipt(p: String) =
    DebtTransaction(id = "$p-phone", debtorId = "$p-c1", type = "receive", amount = 300.0, date = "2026-10-30", createdAt = 2)

  private fun opsOf(before: ShopData, after: ShopData): List<SyncOp> =
    LedgerDiff.diff(LedgerDiff.shadowOf(before), LedgerDiff.toJson(after))

  /** همان دورِ کارگر (`SyncV1Worker.doWork`): نمونهٔ تازه، `load`، `absorbRemote` با `applyFromServerNow` */
  private fun workerPulls(ops: List<SyncOp>) {
    val w = open()
    engine.absorbRemote(ops, read = { w.data.value }, write = { w.applyFromServerNow(it) })
  }

  /**
   *  صفحه دفترِ [seed] را دارد و کارگر رسیدِ گوشی را آورده است. `shop.ledger_merge` ِ خاموش (صریح) ⇒ صفحه کهنه می‌ماند
   *  (همان شرایطی که این آزمون برایش نوشته شد)؛ روشن (پیش‌فرض از ۱۴۰۵/۰۸/۱۸) ⇒ صفحه نوشتنِ کارگر را می‌گیرد. نتیجه در هر دو یکی.
   */
  private fun staleUi(p: String, merge: Boolean): ShopStore {
    LedgerMergeFlag.set(ctx, merge)
    val ui = open()
    assertTrue(runBlocking { ui.save(seed(p)) })
    workerPulls(opsOf(seed(p), seed(p).let { it.copy(transactions = it.transactions + phoneReceipt(p)) }))
    if (merge) assertEquals("پرچمِ روشن: صفحه نوشتنِ کارگر را می‌بیند", listOf("$p-g1", "$p-phone"), ui.data.value.transactions.map { it.id })
    else assertEquals("صفحه نوشتنِ کارگر را نمی‌بیند (نمونهٔ جدا)", listOf("$p-g1"), ui.data.value.transactions.map { it.id })
    return ui
  }

  // The queue is shared by desktop tests. Its cached size is not an offset into a later
  // disk snapshot. Compare operation identities, including every new audit or delete.
  private fun beforeIds() = engine.queuedOps().mapTo(hashSetOf()) { it.opId }

  private fun ownOps(q0: Set<String>, p: String): List<SyncOp> = engine.queuedOps().filter { op ->
    op.opId !in q0 && (op.rowId.startsWith("$p-") ||
      (op.fields?.get("refId") as? JsonPrimitive)?.content?.startsWith("$p-") == true)
  }

  private fun receive(store: ShopStore, p: String, key: String, minor: Long, prepay: Boolean = false): DebtEntry.Result =
    runBlocking { TillReceivePref.record(store, "$p-c1", minor, "", key, prepay) }

  @Test fun `دریافتِ F7 پس از Pull ِ کارگر رسیدِ گوشی را نگه می‌دارد و DELETE نمی‌سازد`() = both("tr7a") { p, merge ->
    val ui = staleUi(p, merge)
    val q0 = beforeIds()

    assertEquals(DebtEntry.Result.Ok("$p-k1", again = false), receive(ui, p, "$p-k1", 20_000))

    val disk = open().data.value
    assertEquals(listOf("$p-g1", "$p-phone", "$p-k1"), disk.transactions.map { it.id })
    assertEquals("مانده = ۱۰۰۰ − ۳۰۰ − ۲۰۰", 500.0, ShopStore.debt(disk, "$p-c1"), 0.0)
    assertEquals("دریافت از صندوق", disk.transactions.single { it.id == "$p-k1" }.notes)
    assertTrue(disk.auditLog.any { it.type == "customer_payment" && it.refId == "$p-k1" })
    assertEquals("صفحه همان دفترِ دیسک را دارد", disk, ui.data.value)
    val ops = ownOps(q0, p)
    assertFalse("هیچ DELETE ای برای رسیدِ گوشی: $ops", ops.any { it.type == SyncOp.DELETE })
    assertEquals(listOf("$p-k1"), ops.filter { it.table == "transactions" }.map { it.rowId })
  }

  /** همان سنجه با `shop.ledger_merge` ِ خاموش و روشن (شناسه‌های جدا: سایه و صفِ موتور می‌مانند) */
  private fun both(p: String, body: (String, Boolean) -> Unit) {
    for (merge in listOf(false, true)) { clean(); body(if (merge) "${p}m" else p, merge) }
  }

  @Test fun `پیش‌پرداخت با بدهیِ همین لحظهٔ دیسک سنجیده می‌شود، نه بدهیِ صفحه`() = both("tr7b") { p, merge ->
    val ui = staleUi(p, merge)
    val q0 = beforeIds()

    //  صفحه هنوز ۱۰۰۰ بدهی می‌بیند و ۱۰۰۰ را «همهٔ بدهی» می‌داند؛ روی دیسک ۷۰۰ است ⇒ ۳۰۰ پیش‌پرداخت، بی تأیید رد
    assertEquals(DebtEntry.Result.Failed(TillReceiveFlow.prepayMessage(70_000)), receive(ui, p, "$p-k1", 100_000))
    assertEquals(listOf("$p-g1", "$p-phone"), open().data.value.transactions.map { it.id })
    assertEquals("ردِ قاعده هیچ op نمی‌سازد", emptyList<SyncOp>(), ownOps(q0, p))

    assertEquals(DebtEntry.Result.Ok("$p-k1", again = false), receive(ui, p, "$p-k1", 100_000, prepay = true))
    val disk = open().data.value
    assertEquals(listOf("$p-g1", "$p-phone", "$p-k1"), disk.transactions.map { it.id })
    assertEquals("پیش‌پرداختِ ۳۰۰", -300.0, ShopStore.debt(disk, "$p-c1"), 0.0)
  }

  @Test fun `دو ضربه با یک کلید یک ردیف و یک بار op`() {
    val p = "tr7c"
    val ui = open()
    assertTrue(runBlocking { ui.save(seed(p)) })
    val q0 = beforeIds()

    assertEquals(DebtEntry.Result.Ok("$p-k1", again = false), receive(ui, p, "$p-k1", 20_000))
    assertEquals(DebtEntry.Result.Ok("$p-k1", again = true), receive(ui, p, "$p-k1", 20_000))

    val disk = open().data.value
    assertEquals(1, disk.transactions.count { it.type == "receive" })
    assertEquals(1, disk.auditLog.count { it.type == "customer_payment" })
    val ops = ownOps(q0, p)
    assertEquals("یک INSERT برای رسید و یکی برای سابقه: $ops", listOf("auditLog/insert", "transactions/insert"), ops.map { "${it.table}/${it.type}" }.sorted())
    assertEquals("$p-k1", ops.single { it.table == "transactions" }.rowId)
  }
}
