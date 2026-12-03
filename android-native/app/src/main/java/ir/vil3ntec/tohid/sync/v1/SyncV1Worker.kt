package ir.vil3ntec.tohid.sync.v1

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.vil3ntec.tohid.core.sync.SyncOutage
import ir.vil3ntec.tohid.core.sync.SyncReconnect
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.data.repo.Backend
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 *  همگام‌سازی در پس‌زمینه — بندِ ۲۱٫۳.
 *
 *      دوره‌ای ۱۵ دقیقه  +  یک‌بارهٔ فوری پس از هر تغییر (با مکثِ ۵۰۰ms)
 *
 *  ── چرا WorkManager و نه یک حلقهٔ خودمان ─────────────────────────
 *  اندروید برنامهٔ بسته را نمی‌گذارد حلقه بزند. `WorkManager` تنها راهی
 *  است که Doze و «ذخیرهٔ باتری» را می‌فهمد و کار را وقتی شبکه هست
 *  اجرا می‌کند، نه وقتی ما می‌خواهیم.
 *
 *  ⛔ **کارِ یک‌باره `setExpedited` ندارد** (e-syncdiag): androidx.work 2.9.1 کارِ فوریِ مکث‌دار را در `build()` با
 *  `IllegalArgumentException("Expedited jobs cannot be delayed")` رد می‌کند و مکثِ ۵۰۰ms همان Debounceِ بندِ ۲۰.۲ است.
 *  با هر دو، [now] روی گوشی **همیشه** پرتاب می‌کرد (همه‌جا در `runCatching`): نه «همگام‌سازی حالا» دوری راه می‌انداخت
 *  («همگام‌سازی ناموفق بود»)، نه ذخیره، نه سوکتِ زنده، نه ورود — فقط کارِ دوره‌ای. شیمِ کامپیوتر همان سنجش را دارد
 *  (`desktop/src/shim/kotlin/androidx/work/Work.kt`، `SyncNowRequestTest`).
 *
 *  ⚠️ `NetworkType.CONNECTED` یعنی بی نت اصلاً اجرا نمی‌شود — نه اینکه
 *  اجرا شود و خطا بدهد. خطای بی‌فایده باتری می‌خورد.
 */
class SyncV1Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

  override suspend fun doWork(): Result {
    val app = applicationContext
    //  OPS-07: حالتِ آموزشی ⇒ هیچ دورِ همگام‌سازی، هیچ دفتری خوانده یا نوشته نمی‌شود (دورِ بعدی پس از خروج)
    if (!ir.vil3ntec.tohid.data.TrainingMode.networkAllowed()) return Result.success()
    //  درِ ورودِ فرآیند: «سرورِ بعدی» پیش از هر دفتر و درخواستی (`ServerSwitchAndroid`)
    ir.vil3ntec.tohid.platform.ServerSwitchAndroid.applyPending(app)
    if (!Backend.isReady(app)) return Result.success()
    try { ir.vil3ntec.tohid.data.BusinessDesks.reconcile(app) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { return Result.retry() }
    //  حسابِ پیک دفترِ دکان ندارد (DLV-01): سرور ۴۰۳ می‌دهد، پس اصلاً نمی‌پرسیم
    if (ir.vil3ntec.tohid.data.ShopRole.isCourier(app)) return Result.success()
    //  SYN-12: هجومِ پس از وصلِ دوباره — نخستین دورِ خودکار پس از برگشتنِ شبکهٔ خودِ دستگاه با درنگِ کران‌دار (`ReconnectGate`)
    //  ۳-۱۳: `Retry-After` ِ سرور (تا ۵ دقیقه) ⇒ درنگِ بلندتر از پخش در کارگر خوابیده نمی‌ماند؛ دورِ بعدی دوباره می‌پرسد
    if (!Backend.isOnline(app)) reconnect.offline() else reconnect.beforeRound().let {
      if (it > SyncReconnect.SPREAD_MS) return Result.retry()
      if (it > 0) delay(it)
    }
    //  تنظیماتِ دکان (`shop.settings_sync`، پیش‌فرض خاموش): تغییرِ صاحب/مدیر روی همین دستگاه با همین دور می‌رود
    //  (حداکثر هر دقیقه یک بار؛ جدا از دفتر و بی اثر بر نتیجهٔ این دور)
    ir.vil3ntec.tohid.data.ShopSettingsSync.kick(app)

    val store = ShopStore(app)
    store.load()
    /*
     *  SEC-01: دفترِ رمزدارِ خوانده‌نشده ⇒ نه Pull، نه تفاضل: دفترِ حافظه خالی است و نشاندنِ
     *  opهای سرور روی آن یعنی رونویسیِ دفترِ واقعی. ولی صفِ opها رمزدار نیست — **فرستاده
     *  می‌شود** (بازبینیِ #331)، تا تغییرهای نرفته گم نشوند و «بازسازی از سرور» و خروج از حساب
     *  راه داشته باشند. با دفترِ ساده (پیش‌فرض) هرگز پیش نمی‌آید.
     */
    if (store.unreadable.value != null) {
      if (ir.vil3ntec.tohid.sync.v3.SyncChoice.isV3(app)) return Result.success()
      val engine = SyncV1Engine.of(app)
      engine.rebind()
      return engine.pushPending().also { noteServer(it) }.let { if (it.isSuccess) Result.success() else Result.retry() }
    }
    //  Sync v3 پشتِ تنظیمِ هر دستگاه (پیش‌فرض v1): همین کارگر، موتورِ دیگر
    if (ir.vil3ntec.tohid.sync.v3.SyncChoice.isV3(app)) {
      val done = ir.vil3ntec.tohid.sync.v3.SyncV3Runner.of(app).work(store)
      //  SEC-02: زنجیرهٔ اسنادِ همین سری روی Sync v3 هم — همان دورِ v1 (پرچمِ خاموشِ shop.doc_chain ⇒ فقط پرسشِ روزانهٔ پرچم؛ شکستش
      //  بی‌صدا). ⛔ «سریِ سند» این‌جا گرفته نمی‌شود (شماره‌گذاریِ فاکتورِ v3 همان می‌ماند): دستگاهِ بی سری هیچ درخواستی نمی‌فرستد
      runCatching { ir.vil3ntec.tohid.sync.platform.DocChainSync.cycle(app, store.data.value) }
      sweepAfterPull(store)
      noteOffline()
      return if (done) Result.success() else Result.retry()
    }
    val engine = SyncV1Engine.of(app)
    engine.rebind()

    /*
     *  تپشِ هر پانزده دقیقه (بندِ ۲۰.۷) — همین‌جا، نه یک کارِ دومِ جدا.
     *  اشتراک، روزهای مانده و قابلیت‌ها کش می‌شوند و «اشتراکِ من» و
     *  قفلِ نرم از همان می‌خوانند.
     */
    runCatching {
      Backend.codeLogin(app).heartbeat().onSuccess { body ->
        HeartbeatCache(app).write(body)
        SoftLock.refresh(app)
      }
    }

    //  F0-03: «سری سند»ِ این دستگاه — یک بار، هنگامِ پیوستن؛ شکستش بی‌صداست
    runCatching { ir.vil3ntec.tohid.sync.DocSeries.ensure(app) }
    //  SEC-02: زنجیرهٔ هشِ اسنادِ همین سری (پرچمِ خاموشِ shop.doc_chain ⇒ فقط پرسشِ پرچم؛ شکستش بی‌صدا)
    runCatching { ir.vil3ntec.tohid.sync.platform.DocChainSync.cycle(app, store.data.value) }

    //  بایگانیِ کهنهٔ همین حساب (پیش از «یک درِ ورود») باز شده ⇒ اول بازیابی (سرور برنده، ردیف‌های تنها درج)؛
    //  نشد ⇒ هیچ دورِ دیگری: صفِ این کلید شاید DELETE ِ دفترِ دیگری دارد (`SyncV1Engine.recoverArchived`)
    if (engine.recoveryPending()) {
      val ok = runCatching {
        engine.recoverArchived(read = { store.ledgerNow() }, write = { next -> store.applyFromServerNow(next) })
      }.isSuccess
      if (!ok) return Result.retry()
    }

    //  DATA-06: حالِ این حساب از پشتیبانِ گوشیِ دیگر آمد ⇒ پیش از هر هم‌ترازی و Pull یک بار «بازسازی از سرور» (صف اول)؛
    //  نشد ⇒ هیچ چیزی عوض نشده، دورِ بعد دوباره (`V1Replica.rebuildRestored`)
    if (V1Replica.restoredPending(app) && !runCatching { V1Replica.rebuildRestored(app, store) }.getOrDefault(false)) {
      return Result.retry()
    }

    //  یک بار در عمرِ هر حساب روی این دستگاه؛ شکستش (نت) دورِ عادی را نمی‌گیرد
    //  ⛔ `read` دفترِ همین لحظهٔ دیسک است (`ledgerNow`)، نه دفتری که این نمونه هنگامِ `load` خواند:
    //  نشاندنِ opها روی آن فروشی را که صفحه در این فاصله ثبت کرد از دیسک پاک می‌کرد
    runCatching {
      engine.prepare(read = { store.ledgerNow() }, write = { next -> store.applyFromServerNow(next) })
    }

    val outcome = engine.runOnce(
      read = { store.ledgerNow() },
      write = { next -> store.applyFromServerNow(next) },
    )
    //  S29/SYN-09: سرور نرسید ⇒ هابِ جفت‌شدهٔ شبکهٔ دکان (پرچم یا `hub.peer` خاموش ⇒ هیچ؛ شکستش دور را نمی‌گیرد) — `SyncV1HubAndroid.kt`
    runCatching { engine.hubExchange(app, outcome.exceptionOrNull(), read = { store.ledgerNow() }, write = { next -> store.applyFromServerNow(next) }) }
    sweepAfterPull(store)
    //  STF-09: سرِ زنجیرهٔ سابقهٔ همین دستگاه پس از هر دور، فقط وقتی عوض شده — ردیف‌های هنوز نرفته هم (بریدنشان روی
    //  سرور دیده می‌شود). پرچمِ خاموشِ shop.doc_chain ⇒ هیچ؛ شکستش بی‌صدا و دورِ بعد دوباره (`AuditAnchorSync`)
    runCatching { ir.vil3ntec.tohid.sync.platform.AuditAnchorSync.cycle(app) }
    noteOffline()
    noteServer(outcome)
    return if (outcome.isSuccess) Result.success() else Result.retry()
  }

  /** ۳-۱۳: شکستِ دور با `Retry-After` ِ سرور ⇒ دورهای خودکارِ بعدی زودتر از آن نه (`ReconnectGate.serverAsked`) */
  private fun noteServer(outcome: kotlin.Result<*>) {
    reconnect.serverAsked((outcome.exceptionOrNull() as? ir.vil3ntec.tohid.core.net.ApiFailure)?.retryAfterMs)
  }

  /** SYN-12: دور شبکهٔ خودِ دستگاه را نیافت (حکمِ موتور «آفلاین») ⇒ دورِ خودکارِ پس از برگشتنش پخش می‌شود */
  private fun noteOffline() {
    if (SyncV1Engine.of(applicationContext).status.value.outage == SyncOutage.Kind.OFFLINE) reconnect.offline()
  }

  /**
   *  CRM-10: پس از Pull، ردیف‌هایی که هنوز به مشتریِ ادغام‌شده اشاره می‌کنند به ماندگار
   *  (`ShopStore.sweepMerged`: پشتِ تنظیمِ خاموشِ «گزارش‌های مشتری»، زیرِ قفلِ دفتر). اگر
   *  چیزی نوشت، op ِ آن با همان `SyncV1Worker.now` ِ هر ذخیره در دورِ بعد می‌رود؛ دورِ بعد
   *  دیگر کاری ندارد. شکستش دورِ همگام‌سازی را نمی‌گیرد.
   */
  private suspend fun sweepAfterPull(store: ShopStore) {
    store.sweepMergedQuietly()
    //  سندِ ردشدهٔ همین دستگاه که صاحب «کنار گذاشت»/«اصلاح کرد» ⇒ بیرون از دفترِ شمرده (`data/SetAside`)؛ شکستش دور را نمی‌گیرد
    runCatching { ir.vil3ntec.tohid.data.SetAsideSync.afterSync(applicationContext, store) }
    //  PAY-07 (د۱۸): آینهٔ وضعیتِ حساب‌پیِ خودکار (پرچمِ خاموشِ سرور ⇒ ۴۰۴ ⇒ هیچ)؛ شکستش دور را نمی‌گیرد
    runCatching { ir.vil3ntec.tohid.data.PayMirrorAndroid.refresh(applicationContext) }
    //  CRM-15 (د۱۸): دیدن‌های صفِ حسابدارِ بی‌اینترنت (پرچمِ خاموشِ سرور ⇒ ۴۰۴ ⇒ صف پاک)
    runCatching { ir.vil3ntec.tohid.data.CustomerAccessOutboxAndroid.flush(applicationContext) }
    //  CRM-15/SEC-10 (د۱۸): فرمانِ ناشناس کردنِ پرونده پس از حذفِ دادهٔ مشتری (پرچمِ خاموشِ سرور ⇒ ۴۰۴ ⇒ هیچ)
    runCatching { ir.vil3ntec.tohid.data.CustomerErasureLedgerAndroid.afterSync(applicationContext, store) }
    //  SYN-07/S28: تصمیم‌های صفِ صندوقِ تعارضِ v3 (فقط Sync v3 ِ دستگاه و صاحب/مدیر؛ صفِ خالی ⇒ هیچ درخواستی)
    runCatching { ir.vil3ntec.tohid.data.V3InboxOutboxAndroid.flush(applicationContext) }
  }

  companion object {
    private const val PERIODIC = "tohid-sync-v1-periodic"
    private const val NOW = "tohid-sync-v1-now"

    /** SYN-12: درِ هجومِ پس از وصلِ دوباره، در حافظهٔ همین فرآیند (`ReconnectGate`)؛ «همگام‌سازی حالا» پیش از [now] `userAsked` می‌زند */
    internal val reconnect = ReconnectGate()

    private val net = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

    /** کارِ دوره‌ایِ پانزده‌دقیقه‌ای — کمینهٔ خودِ اندروید. */
    fun schedule(context: Context) {
      val work = PeriodicWorkRequestBuilder<SyncV1Worker>(15, TimeUnit.MINUTES)
        .setConstraints(net)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 2, TimeUnit.MINUTES)
        .build()
      WorkManager.getInstance(context.applicationContext)
        .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, work)
    }

    /**
     *  «همین حالا» — پس از یک تغییر.
     *
     *  ⚠️ مکثِ نیم‌ثانیه‌ای همان Debounceِ بندِ ۲۰.۲ است: کسی که ده
     *  ردیفِ پشتِ سرِ هم می‌زند، یک درخواست می‌فرستد نه ده تا.
     *  `REPLACE` یعنی هر تغییرِ تازه مکث را از نو می‌شمارد.
     */
    fun now(context: Context) {
      if (!ir.vil3ntec.tohid.data.TrainingMode.networkAllowed()) return
      if (!Backend.isOnline(context)) reconnect.offline()   // SYN-12: تغییرِ بی‌نت ⇒ دورش پس از برگشتنِ شبکه پخش می‌شود
      val work = OneTimeWorkRequestBuilder<SyncV1Worker>()
        .setConstraints(net)
        .setInitialDelay(500, TimeUnit.MILLISECONDS)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
        .build()
      WorkManager.getInstance(context.applicationContext)
        .enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, work)
    }

    fun cancel(context: Context) {
      val wm = WorkManager.getInstance(context.applicationContext)
      wm.cancelUniqueWork(PERIODIC)
      wm.cancelUniqueWork(NOW)
    }
  }
}
