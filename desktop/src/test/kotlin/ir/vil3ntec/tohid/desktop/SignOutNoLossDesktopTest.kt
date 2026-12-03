package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.core.sync.SignOutSafety
import ir.vil3ntec.tohid.data.AccountBind
import ir.vil3ntec.tohid.data.Debtor
import ir.vil3ntec.tohid.data.LedgerOwner
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.SafeSignOut
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.sync.SyncStore
import ir.vil3ntec.tohid.sync.v1.OpQueue
import ir.vil3ntec.tohid.sync.v1.SignOutVault
import ir.vil3ntec.tohid.sync.v1.SyncOp
import ir.vil3ntec.tohid.sync.v1.SyncStateV1
import ir.vil3ntec.tohid.sync.v1.SyncV1Engine
import ir.vil3ntec.tohid.sync.v1.SyncV1Keys
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 *  «خروج زدم، همه‌چیز پاک شد» و «با کدِ شاگرد به دکانِ کارفرما نمی‌رود» — روی دیسکِ واقعیِ کامپیوتر
 *  (همان `ShopStore`، `LedgerOwner`، `SyncV1Engine` و صفِ op ِ گوشی و آیفون). شرحِ ریشه سرِ
 *  `core/sync/AccountSafety.kt`؛ بخشِ سرور در `server/test/signout-restore.test.js`.
 */
class SignOutNoLossDesktopTest {

  private val ctx = DesktopContext
  private val n = System.nanoTime().toString(36)
  private val owner = "usr_own$n"
  private val staff = "usr_stf$n"
  private val shop = "shp_a$n"
  private val ledger get() = File(ctx.filesDir, "shop-data.json")
  private val sync get() = SyncStore(ctx)
  private val engine get() = SyncV1Engine.of(ctx)

  private fun clean() {
    //  بی توکن: هیچ درخواستی به سرورِ واقعی نمی‌رود (سرور ندارد که «همه را گرفتم» بگوید)
    sync.signOut()
    ledger.delete()
    File(ctx.filesDir, "shop-data.json.tmp").delete()
    LedgerOwner.remember(ctx, "", "")
    SyncStateV1.setCurrentAccount(ctx, "")
    sync.accountName = ""
    sync.accountId = ""
    ctx.filesDir.listFiles()?.filter { it.name.contains(n) }?.forEach { it.delete() }
    listOf(owner, staff).forEach { SignOutVault.drop(ctx, it) }
    engine.rebind()
  }

  @Before fun before() = clean()
  @After fun after() = clean()

  private fun open(): ShopStore = ShopStore(ctx).also { runBlocking { it.load() } }

  private val shopData = ShopData(
    products = listOf(
      Product(id = "p1-$n", name = "برنج", salePrice = 120.0),
      Product(id = "p2-$n", name = "شکر", salePrice = 90.0),
      Product(id = "p3-$n", name = "روغن", salePrice = 300.0),
    ),
    debtors = listOf(Debtor(id = "d1-$n", name = "احمد")),
  )

  /** صاحب وارد است (هر راهی)، دفترش را دارد و یک تغییرِ نرفته در صف */
  private fun ownerWithData(display: String = "صاحب"): ShopStore {
    val store = open()
    runBlocking { AccountBind.signedIn(ctx, store, owner, shop, display) }
    sync.accountName = display
    assertTrue(runBlocking { store.save(shopData) })
    //  تغییرِ دوم: سایه از پیش هست ⇒ op
    assertTrue(runBlocking { store.save(store.data.value.copy(products = store.data.value.products + Product(id = "p4-$n", name = "چای", salePrice = 50.0))) })
    assertTrue("تغییرِ نرفته در صف", engine.queuedOps().isNotEmpty())
    return store
  }

  private fun deletes(ops: List<SyncOp>) = ops.filter { it.type == SyncOp.DELETE }

  @Test fun `ورود با کدِ شاگرد پس از خروجِ صاحب — کلیدِ همگام‌سازی مالِ شاگرد، هیچ DELETE برای ردیف‌های صاحب`() {
    //  همان حالی که گزارش شد: صاحب پیش‌تر با «کدِ ایمیلی» وارد شده بود (کلیدِ v1 = شناسهٔ صاحب)
    val store = ownerWithData()
    val ownerOps = engine.queuedOps().map { it.opId }
    sync.signOut()

    //  شاگرد با کدِ شاگرد روی همین دستگاه، دکانِ همان صاحب
    val r = runBlocking { AccountBind.signedIn(ctx, store, staff, shop, "علی") }
    assertEquals(LedgerOwner.Result.SWITCHED, r)
    assertEquals(staff, SyncStateV1.currentAccount(ctx))
    assertEquals("صف/سایهٔ شاگرد مالِ خودش", SyncV1Keys.scoped(ctx, staff), engine.currentKey())
    assertEquals("هم‌ترازی نشده ⇒ نخستین دور Snapshot ِ دکانِ کارفرما را می‌گیرد", 0L, SyncStateV1(ctx, engine.currentKey()).reconciledAt)
    assertTrue(store.deskEmpty())
    assertEquals(shop, LedgerOwner.currentShop(ctx))

    //  شاگرد چیزی ثبت می‌کند ⇒ هیچ DELETE ای برای کالاهای صاحب ساخته نمی‌شود
    assertTrue(runBlocking { store.save(store.data.value.copy(products = listOf(Product(id = "ps-$n", name = "نان", salePrice = 10.0)))) })
    assertEquals(emptyList<SyncOp>(), deletes(engine.queuedOps()))
    val ownerQueue = OpQueue(ctx, SyncV1Keys.scoped(ctx, owner)).all()
    assertEquals("صفِ صاحب دست‌نخورده", ownerOps, ownerQueue.map { it.opId })
    assertEquals(emptyList<SyncOp>(), deletes(ownerQueue))

    //  صاحب برمی‌گردد (کدِ ایمیلی یا رمز — هر دو از `AccountBind`) ⇒ همهٔ دفترش سرِ جایش
    sync.signOut()
    assertEquals(LedgerOwner.Result.SWITCHED, runBlocking { AccountBind.signedIn(ctx, store, owner, shop, "صاحب") })
    assertEquals(4, store.data.value.products.size)
    assertEquals(1, store.data.value.debtors.size)
    assertEquals(ownerOps, engine.queuedOps().map { it.opId })
  }

  @Test fun `خروج و ورودِ دوبارهٔ همان حساب پس از بستن و باز کردن — همهٔ داده و صف سرِ جایش`() {
    val store = ownerWithData()
    val before = store.data.value
    val queued = engine.queuedOps().map { it.opId }
    sync.signOut()

    //  برنامه بسته و باز شد؛ ورودِ دکانِ نامعلوم (برگهٔ کدِ ایمیلی بی پاسخِ «دکانِ من») هم دفتر را جابه‌جا نمی‌کند
    val again = open()
    engine.rebind()
    assertEquals(LedgerOwner.Result.SAME, runBlocking { AccountBind.signedIn(ctx, again, owner, null, "صاحب") })
    assertEquals(before, again.data.value)
    assertEquals(queued, engine.queuedOps().map { it.opId })
    assertEquals(emptyList<SyncOp>(), deletes(engine.queuedOps()))
  }

  @Test fun `کلیدِ کهنهٔ نامِ نمایشی یک بار به شناسهٔ همان حساب می‌رود — صفِ نرفته گم نمی‌شود`() {
    //  پیش از این اصلاح: ورودِ رمز کلید را «نامِ نمایشی» می‌گذاشت
    val store = open()
    LedgerOwner.remember(ctx, owner, shop)
    sync.accountName = "حسین$n"
    engine.rebind()
    assertEquals(SyncV1Keys.scoped(ctx, "حسین$n"), engine.currentKey())
    assertTrue(runBlocking { store.save(shopData) })
    assertTrue(runBlocking { store.save(store.data.value.copy(debtors = store.data.value.debtors + Debtor(id = "d2-$n", name = "محمود"))) })
    val legacy = engine.queuedOps().map { it.opId }
    assertTrue(legacy.isNotEmpty())
    sync.signOut()
    engine.rebind()

    assertEquals(LedgerOwner.Result.SAME, runBlocking { AccountBind.signedIn(ctx, store, owner, shop, "حسین$n") })
    assertEquals(SyncV1Keys.scoped(ctx, owner), engine.currentKey())
    assertEquals(legacy, engine.queuedOps().map { it.opId })
    assertTrue("سایه هم آمد", SyncStateV1(ctx, engine.currentKey()).shadow.isNotBlank())
    assertFalse("کلیدِ کهنه خالی شد", SyncV1Keys.hasState(ctx, SyncV1Keys.scoped(ctx, "حسین$n")))
  }

  @Test fun `خروج با تغییرِ نرفته و بی نشست یا اینترنت بسته است و هیچ چیزی پاک نمی‌شود`() {
    val store = ownerWithData()
    val before = store.data.value
    val queued = engine.queuedOps().map { it.opId }
    //  بی توکن (یا بی اینترنت): سرور تأیید نمی‌کند ⇒ نگه داشته
    val (verdict, flush) = runBlocking { SafeSignOut.check(ctx, store) }
    assertTrue(verdict is SignOutSafety.Hold)
    assertEquals(queued.size, (verdict as SignOutSafety.Hold).pending)
    assertTrue(flush.queued > 0)
    assertEquals(before, store.data.value)
    assertEquals(queued, engine.queuedOps().map { it.opId })
    assertEquals(before, open().data.value)
  }

  @Test fun `خروجِ اجباری — تغییرهای نرفته رمزدار برای همان حساب، حسابِ دیگر نمی‌بیند، همان حساب که برگشت دوباره در صف`() {
    val store = ownerWithData()
    val queued = engine.queuedOps().map { it.opId }
    val sealed = SafeSignOut.sealForAccount(ctx)
    if (sealed < 0) {
      //  رمز روی این دستگاه نیست ⇒ هیچ چیزی پاک نشد: صفِ ساده زیرِ کلیدِ همین حساب
      assertEquals(queued, engine.queuedOps().map { it.opId })
      return
    }
    assertEquals(queued.size, sealed)
    assertTrue("صفِ ساده خالی شد", engine.queuedOps().isEmpty())
    val vault = SignOutVault.file(ctx, owner)
    assertTrue(vault.exists())
    val raw = String(vault.readBytes(), Charsets.ISO_8859_1)
    assertFalse("گاوصندوق رمزدار است، نه JSON ِ ساده", queued.any { raw.contains(it) } || raw.contains("p4-$n"))
    sync.signOut()

    //  حسابِ دیگری وارد می‌شود: نه دفتر، نه صفِ صاحب
    runBlocking { AccountBind.signedIn(ctx, store, staff, "shp_b$n", "دیگری") }
    assertTrue(store.deskEmpty())
    assertTrue(engine.queuedOps().none { it.opId in queued })
    assertTrue(SignOutVault.has(ctx, owner))
    sync.signOut()

    //  همان حساب برمی‌گردد ⇒ دفتر و همان opها (همان op_id) جلوی صف، گاوصندوق پاک
    runBlocking { AccountBind.signedIn(ctx, store, owner, shop, "صاحب") }
    assertEquals(4, store.data.value.products.size)
    assertEquals(queued, engine.queuedOps().map { it.opId })
    assertFalse(SignOutVault.has(ctx, owner))
  }

  @Test fun `همان حساب به دکانِ دیگر می‌پیوندد — حالِ همگام‌سازیِ دکانِ پیشین کنارِ دفترش، دکانِ تازه از Snapshot`() {
    val store = ownerWithData()
    val queued = engine.queuedOps().map { it.opId }
    //  همان حساب با کدِ دکانِ دیگر (حسابِ واردشده) ⇒ `LedgerOwner.shopChanged`
    assertEquals(LedgerOwner.Result.SWITCHED, runBlocking { LedgerOwner.shopChanged(ctx, store, "shp_b$n") })
    assertTrue(store.deskEmpty())
    assertTrue("دکانِ تازه هم‌تراز نشده ⇒ Snapshot", engine.queuedOps().isEmpty())
    assertEquals(0L, SyncStateV1(ctx, engine.currentKey()).reconciledAt)
    assertTrue(SyncStateV1(ctx, engine.currentKey()).shadow.isBlank())
    assertTrue(runBlocking { store.save(store.data.value.copy(products = listOf(Product(id = "pb-$n", name = "نمک", salePrice = 5.0)))) })
    assertEquals(emptyList<SyncOp>(), deletes(engine.queuedOps()))
    //  برگشت به دکانِ نخست ⇒ دفتر و صفِ همان دکان سرِ جایش
    assertEquals(LedgerOwner.Result.SWITCHED, runBlocking { LedgerOwner.shopChanged(ctx, store, shop) })
    assertEquals(4, store.data.value.products.size)
    assertEquals(queued, engine.queuedOps().map { it.opId })
  }

  /** Snapshot ِ ساختگیِ سرور از یک دفتر (همان شکلِ `/sync/v1/snapshot`) */
  private fun snapshotOf(d: ShopData, cursor: Long): kotlinx.serialization.json.JsonObject {
    val tree = ir.vil3ntec.tohid.sync.v1.LedgerDiff.toJson(d)
    val tables = kotlinx.serialization.json.buildJsonObject {
      for (key in ir.vil3ntec.tohid.sync.v1.LedgerDiff.COLLECTIONS) {
        val rows = (tree[key] as? kotlinx.serialization.json.JsonArray).orEmpty().map { r ->
          val o = r as kotlinx.serialization.json.JsonObject
          kotlinx.serialization.json.buildJsonObject {
            put("id", o["id"]!!)
            put("data", kotlinx.serialization.json.JsonObject(o.filterKeys { it != "id" }))
          }
        }
        put(key, kotlinx.serialization.json.JsonArray(rows))
      }
      //  فهرست‌های نامی (دسته، واحد، دستهٔ مصرف): هر نام یک ردیف با `data.name`
      for (key in ir.vil3ntec.tohid.sync.v1.LedgerDiff.LIST_COLLECTIONS) {
        val names = (tree[key] as? kotlinx.serialization.json.JsonArray).orEmpty()
          .mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
        put(key, kotlinx.serialization.json.JsonArray(names.map { name ->
          kotlinx.serialization.json.buildJsonObject {
            put("id", kotlinx.serialization.json.JsonPrimitive(ir.vil3ntec.tohid.sync.v1.LedgerDiff.listRowId(name)))
            put("data", kotlinx.serialization.json.buildJsonObject { put("name", kotlinx.serialization.json.JsonPrimitive(name)) })
          }
        }))
      }
    }
    return kotlinx.serialization.json.buildJsonObject {
      put("tables", tables)
      put("cursor", kotlinx.serialization.json.JsonPrimitive(cursor))
    }
  }

  @Test fun `گوشیِ مانده در حالِ خرابِ ساختِ پیشین — دفترِ واقعیِ صاحب برمی‌گردد، بی گم شدن، بی دوتایی، دادهٔ تازه‌ترِ سرور برنده`() {
    val store = ownerWithData()
    val key = engine.currentKey()
    //  تغییرهای صاحب پیش‌تر رسیده بودند
    OpQueue(ctx, key).ack(engine.queuedOps().map { it.opId })
    engine.rebind(force = true)
    val owned = store.data.value
    sync.signOut()

    //  —— همان حالِ خرابِ ساختِ پیشین ——
    //  ۱) ورودِ کدِ شاگرد فقط دفتر را جابه‌جا کرد، کلید همان صاحب ماند؛ بایگانی بی نشانِ «یک درِ ورود»
    assertEquals(LedgerOwner.Result.SWITCHED, runBlocking { LedgerOwner.signedIn(ctx, store, staff, shop) })
    ctx.filesDir.walkTopDown().filter { it.name.endsWith(".bound") && it.name.contains(n) }.forEach { it.delete() }
    assertEquals("کلید هنوز مالِ صاحب (اشکالِ پیشین)", key, engine.currentKey())
    //  ۲) شاگرد روی دفترِ خالی یک کالا ثبت کرد ⇒ تفاضل با سایهٔ صاحب ⇒ DELETE برای ردیف‌های صاحب
    assertTrue(runBlocking { store.save(store.data.value.copy(products = listOf(Product(id = "ps-$n", name = "نان", salePrice = 10.0)))) })
    val foreign = deletes(engine.queuedOps())
    assertTrue("حالِ خراب ساخته شد: ${foreign.size}", foreign.size >= 4)
    //  ۳) صاحب با برگهٔ کدِ ایمیلیِ پیشین برگشت: فقط کلید، دفترِ شاگرد روی میز
    SyncStateV1.setCurrentAccount(ctx, owner)
    engine.rebind()
    assertEquals(staff, LedgerOwner.currentUser(ctx))
    assertEquals(1, store.data.value.products.size)

    //  —— ساختِ تازه: همان کارِ `AccountBind.healOnStart` پس از آن‌که `/me` گفت «صاحب» ——
    assertEquals(LedgerOwner.Result.SWITCHED, runBlocking { AccountBind.signedIn(ctx, store, owner, shop, "صاحب") })
    assertEquals(owned.products.map { it.id }.toSet(), store.data.value.products.map { it.id }.toSet())
    assertTrue("بازیابی لازم است", engine.recoveryPending())
    //  تا بازیابی هیچ تفاضلی (DELETE ِ تازه‌ای) ساخته نمی‌شود
    val before = engine.queuedOps().map { it.opId }
    assertTrue(runBlocking { store.save(store.data.value) })
    assertEquals(before, engine.queuedOps().map { it.opId })

    //  سرور: DELETE ِ اشکال p1 و p2 را پاک کرده بود؛ دستگاهِ دیگر قیمتِ p3 را تازه کرده؛ کالای شاگرد هست
    val p = owned.products.associateBy { it.id }
    val server = ShopData(
      products = listOf(p.getValue("p3-$n").copy(salePrice = 350.0), p.getValue("p4-$n"), Product(id = "ps-$n", name = "نان", salePrice = 10.0)),
      debtors = owned.debtors,
    )
    val pushed = ArrayList<List<SyncOp>>()
    val io = object : SyncV1Engine.RecoverIo {
      override suspend fun push() {
        val q = engine.queuedOps()
        pushed += q
        OpQueue(ctx, engine.currentKey()).ack(q.map { it.opId })
      }
      override suspend fun snapshot() = snapshotOf(server, cursor = 900)
    }
    val made = runBlocking { engine.recoverWith(io, read = { store.ledgerNow() }, write = { store.applyFromServerNow(it) }) }

    val ids = store.data.value.products.map { it.id }
    assertEquals("بی دوتایی", ids.toSet().size, ids.size)
    assertEquals("هیچ کالایی گم نشد، کالای شاگرد هم آمد", setOf("p1-$n", "p2-$n", "p3-$n", "p4-$n", "ps-$n"), ids.toSet())
    assertEquals("دادهٔ تازه‌ترِ سرور برنده", 350.0, store.data.value.products.first { it.id == "p3-$n" }.salePrice, 0.0)
    assertEquals(1, store.data.value.debtors.size)
    assertFalse(engine.recoveryPending())
    assertEquals(900L, SyncStateV1(ctx, engine.currentKey()).cursor)
    assertTrue("DELETE ِ دفترِ دیگر هرگز نرفت", pushed.flatten().none { it.type == SyncOp.DELETE })
    assertEquals(2, made)
    assertEquals("فقط آنچه سرور ندارد «درج» رفت", setOf("p1-$n", "p2-$n"), pushed.last().map { it.rowId }.toSet())
    assertTrue(pushed.last().all { it.type == SyncOp.INSERT })
    assertTrue("کنار گذاشته با دلیل", OpQueue(ctx, engine.currentKey()).dropped().count { (it["reason"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "foreign_desk" } >= foreign.size)
    //  پس از بازیابی، ذخیرهٔ عادی دوباره op می‌سازد و هیچ DELETE ای برای ردیف‌های صاحب نیست
    assertTrue(runBlocking { store.save(store.data.value.copy(debtors = store.data.value.debtors + Debtor(id = "d9-$n", name = "تازه"))) })
    assertEquals(emptyList<SyncOp>(), deletes(engine.queuedOps()))
    assertTrue(engine.queuedOps().any { it.rowId == "d9-$n" })
  }

  @Test fun `بایگانیِ دفتر ننشست ⇒ هیچ جابه‌جایی، دفترِ روی میز دست‌نخورده و ورودِ حسابِ دیگر برمی‌گردد`() {
    val store = ownerWithData()
    val before = store.data.value
    //  جای پروندهٔ بایگانیِ «صاحب@دکان» را پوشه‌ای گرفته ⇒ رونوشت (DiskWrite.copy) نمی‌نشیند
    val safe = "$owner@$shop".map { if (it.isLetterOrDigit()) it else '_' }.joinToString("").take(48)
    val blocker = File(ctx.filesDir, "ledger-$safe.json")
    blocker.delete()
    blocker.mkdirs()
    File(blocker, "x").writeText("x")
    try {
      val r = runCatching { runBlocking { AccountBind.signedIn(ctx, store, staff, shop, "علی") } }
      assertTrue(r.exceptionOrNull() is LedgerOwner.NotArchived)
      assertEquals(owner, LedgerOwner.currentUser(ctx))
      assertEquals(before, store.data.value)
      assertEquals(before, open().data.value)
      assertEquals("کلیدِ همگام‌سازی هم جابه‌جا نشد", SyncV1Keys.scoped(ctx, owner), engine.currentKey())
    } finally {
      blocker.deleteRecursively()
    }
  }

  @Test fun `دفترِ کاملاً خالی روی سایهٔ پر هیچ DELETE نمی‌فرستد و هم‌ترازیِ دوباره را می‌خواهد`() {
    val store = ownerWithData()
    val queued = engine.queuedOps().map { it.opId }
    assertTrue(runBlocking { store.save(ShopData()) })
    assertEquals(queued, engine.queuedOps().map { it.opId })
    assertEquals(emptyList<SyncOp>(), deletes(engine.queuedOps()))
    assertEquals(0L, SyncStateV1(ctx, engine.currentKey()).reconciledAt)
  }

  @Test fun sameOwnerCanRoundTripThroughTwoAdditionalShopsOffline() = runBlocking {
    val store = ownerWithData()
    val originalProducts = store.data.value.products
    val originalOps = engine.queuedOps().map { it.opId }
    val a = "shp_w_aaaa" + n
    val b = "shp_w_bbbb" + n
    val record = "same-id-" + n
    val policy = ctx.getSharedPreferences("tohid-policy", android.content.Context.MODE_PRIVATE)
    policy.edit().putLong("cash_rounding", 200L).commit()
    val quantities = mapOf(a to 3.0, b to 5.0)
    val queues = mutableMapOf<String, String>()
    for (id in listOf(a, b)) {
      assertEquals(LedgerOwner.Result.SWITCHED, LedgerOwner.shopChanged(ctx, store, id))
      assertTrue(store.deskEmpty())
      assertTrue(engine.queuedOps().isEmpty())
      assertFalse(policy.contains("cash_rounding"))
      policy.edit().putLong("cash_rounding", quantities.getValue(id).toLong()).commit()
      val cart = ir.vil3ntec.tohid.data.CartStore(ctx)
      assertTrue(cart.set(listOf(ir.vil3ntec.tohid.data.SalesEngine.CartLine(record, quantities.getValue(id)))))
      queues[id] = engine.currentKey()
      val local = store.data.value
      assertTrue(store.save(local, local.copy(products = listOf(Product(id = record, name = id, salePrice = 20.0)))))
      assertEquals(id, open().data.value.products.single().name)
    }
    assertFalse(queues.getValue(a) == queues.getValue(b))
    for (id in listOf(a, b, shop)) {
      LedgerOwner.shopChanged(ctx, store, id)
      if (id == shop) {
        assertEquals(200L, policy.getLong("cash_rounding", -1L))
        assertEquals(originalProducts, store.data.value.products)
        assertEquals(originalOps, engine.queuedOps().map { it.opId })
      } else {
        assertEquals(id, store.data.value.products.single().name)
        assertEquals(quantities.getValue(id).toLong(), policy.getLong("cash_rounding", -1L))
        assertEquals(quantities.getValue(id), ir.vil3ntec.tohid.data.CartStore(ctx).lines.value.single().quantity, 0.0)
        assertEquals(queues[id], engine.currentKey())
      }
    }
    policy.edit().remove("cash_rounding").commit()
    Unit
  }

  @Test fun restartAfterCopyingTargetFinishesThePendingSwitchBeforeReadingOrSyncing() = runBlocking {
    val store = ownerWithData()
    val other = "shp_w_interrupted" + n
    val entitlement = ir.vil3ntec.tohid.sync.SyncStore(ctx)
    entitlement.license = "primary-signed-fixture"
    entitlement.offlineCode = "primary-offline-fixture"
    entitlement.serverDenied = null
    val originalProducts = store.data.value.products
    val from = ir.vil3ntec.tohid.core.server.DataPartition.keyIn("", owner, shop)
    val to = ir.vil3ntec.tohid.core.server.DataPartition.keyIn("", owner, other)
    val settings = ctx.getSharedPreferences("tohid-policy", android.content.Context.MODE_PRIVATE)
    settings.edit().putLong("cash_rounding", 321L).commit()
    ir.vil3ntec.tohid.data.DeskHandoff.prepare(ctx, store, owner, from, to, shop, other)
    store.installBusiness(to)
    assertEquals("switch-in-progress", ir.vil3ntec.tohid.data.BusinessDesks.headers(ctx)["X-Workspace-Id"])
    val restarted = open()
    assertEquals(other, LedgerOwner.currentShop(ctx))
    assertEquals(null, entitlement.license)
    assertEquals(null, entitlement.offlineCode)
    entitlement.serverDenied = "no_subscription"
    assertTrue(restarted.deskEmpty())
    assertFalse(settings.contains("cash_rounding"))
    assertEquals(other, ir.vil3ntec.tohid.data.BusinessDesks.headers(ctx)["X-Workspace-Id"])
    LedgerOwner.shopChanged(ctx, restarted, shop)
    assertEquals(originalProducts, restarted.data.value.products)
    assertEquals("primary-signed-fixture", entitlement.license)
    assertEquals("primary-offline-fixture", entitlement.offlineCode)
    assertEquals(null, entitlement.serverDenied)
    entitlement.license = null
    entitlement.offlineCode = null
    assertEquals(321L, settings.getLong("cash_rounding", 0L))
    settings.edit().remove("cash_rounding").commit()
    Unit
  }

  @Test fun additionalShopAndDifferentOwnerKeepTheirOwnDraftsAndLedgers() = runBlocking {
    val store = ownerWithData()
    val other = "shp_w_extra" + n
    val different = "shp_other" + n
    val cartLine = ir.vil3ntec.tohid.data.SalesEngine.CartLine("p-" + n, 2.0)
    fun cart() = ir.vil3ntec.tohid.data.CartStore(ctx)
    assertTrue(cart().set(listOf(cartLine)))
    LedgerOwner.shopChanged(ctx, store, other)
    assertTrue(cart().lines.value.isEmpty())
    assertTrue(cart().set(listOf(cartLine.copy(quantity = 3.0))))
    AccountBind.signedIn(ctx, store, staff, different, "Different owner")
    assertTrue(store.deskEmpty())
    assertTrue(cart().lines.value.isEmpty())
    assertTrue(cart().set(listOf(cartLine.copy(quantity = 4.0))))
    AccountBind.signedIn(ctx, store, owner, other, "Owner")
    assertEquals(3.0, cart().lines.value.single().quantity, 0.0)
    LedgerOwner.shopChanged(ctx, store, shop)
    assertEquals(2.0, cart().lines.value.single().quantity, 0.0)
    assertEquals(4, store.data.value.products.size)
    Unit
  }
  @Test fun profileSelectionUsesTheOfflineCatalogAndStaysPendingForSync() = runBlocking {
    val store = ownerWithData()
    val alternate = "shp_w_profile" + n
    val forbidden = "shp_w_staff" + n
    val prefs = ctx.getSharedPreferences("daily-shop-business-desks", android.content.Context.MODE_PRIVATE)
    val book = ir.vil3ntec.tohid.data.BusinessBook(true, listOf(
      ir.vil3ntec.tohid.data.BusinessDesk(shop, "Original", "owner", "retail"),
      ir.vil3ntec.tohid.data.BusinessDesk(alternate, "Second", "owner", "wholesale"),
      ir.vil3ntec.tohid.data.BusinessDesk(forbidden, "Third", "staff", "mobile")))
    prefs.edit().putString("book:" + owner, kotlinx.serialization.json.Json.encodeToString(ir.vil3ntec.tohid.data.BusinessBook.serializer(), book)).commit()
    val desks = ir.vil3ntec.tohid.data.BusinessDesks
    desks.open(ctx, store, alternate)
    assertEquals("wholesale", desks.type(ctx))
    assertEquals(alternate, desks.headers(ctx)["X-Workspace-Id"])
    assertTrue(prefs.getBoolean("pending:" + owner, false))
    assertTrue(runCatching { desks.open(ctx, store, forbidden) }.isFailure)
    assertEquals(alternate, LedgerOwner.currentShop(ctx))
    desks.open(ctx, store, shop)
    assertEquals("retail", desks.type(ctx))
    assertEquals(4, store.data.value.products.size)
    Unit
  }

  @Test fun fiveOfflineShopsCanReuseTheSameProductId() = runBlocking {
    val store = ownerWithData()
    val desks = ir.vil3ntec.tohid.data.BusinessDesks
    val types = listOf("mobile", "wholesale", "auto_parts", "mobile")
    val others = types.mapIndexed { index, type ->
      ir.vil3ntec.tohid.data.BusinessDesk("shp_w_case" + index + n, "Shop " + index, "owner", type)
    }
    val main = ir.vil3ntec.tohid.data.BusinessDesk(shop, "Retail", "owner", "retail")
    val book = ir.vil3ntec.tohid.data.BusinessBook(true, others + main)
    ctx.getSharedPreferences("daily-shop-business-desks", android.content.Context.MODE_PRIVATE).edit()
      .putString("book:" + owner, kotlinx.serialization.json.Json.encodeToString(ir.vil3ntec.tohid.data.BusinessBook.serializer(), book)).commit()
    for (desk in others) {
      desks.open(ctx, store, desk.id)
      assertTrue(store.data.value.products.isEmpty())
      assertTrue(store.save(store.data.value.copy(products = listOf(Product(id = "shared-id", name = desk.name)))))
    }
    for (desk in others.reversed()) {
      val start = System.nanoTime()
      desks.open(ctx, store, desk.id)
      assertEquals(desk.name, store.data.value.products.single().name)
      assertEquals(desk.businessType, desks.type(ctx))
      assertEquals(desk.id, desks.headers(ctx)["X-Workspace-Id"])
      println("workspace_offline_switch_ms=" + (System.nanoTime() - start) / 1_000_000)
    }
    desks.open(ctx, store, shop)
    assertEquals(4, store.data.value.products.size)
    Unit
  }

}
