package ir.vil3ntec.tohid.sync

import android.content.Context
import ir.vil3ntec.tohid.core.net.TokenStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 *  چیزهایی که برای همگام‌سازی باید بین اجراها بماند.
 *
 *  توکن، سایه، شمارهٔ آخرین تغییرِ گرفته‌شده و شناسهٔ همین دستگاه.
 *  شناسهٔ دستگاه یک بار ساخته می‌شود و دیگر عوض نمی‌شود: مجوزِ اشتراک به
 *  همان بسته است، و عوض شدنش یعنی مجوز دیگر مالِ این گوشی نیست.
 */
class SyncStore(context: Context) {

  private val app = context.applicationContext
  private val prefs = app.getSharedPreferences("tohid-sync", Context.MODE_PRIVATE)
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }

  val deviceUid: String
    get() = prefs.getString(DEVICE, null) ?: newDeviceUid().also {
      //  DATA-06: شناسهٔ تازه روی ردِ کارِ پیشین (دفترِ صاحب‌دار، صف) = پشتیبانِ دستگاهِ دیگر — با همان `commit` (`RestoredDevice`)
      prefs.edit().putString(DEVICE, it).putLong(RESTORED_AT, ir.vil3ntec.tohid.sync.v1.V1Replica.mintedOver(app)).commit()
    }

  /** DATA-06: زمانی که [deviceUid] روی ردِ کارِ پیشین ساخته شد (بازیابی روی دستگاهِ دیگر)؛ ۰ ⇒ نه */
  val restoredAt: Long
    get() = prefs.getLong(RESTORED_AT, 0L)

  /**
   *  توکن‌ها — رمزشده در `TokenStore`، نه اینجا.
   *
   *  تا دیروز همین‌جا در حافظهٔ ساده می‌نشستند. این دو ویژگی سرِ جایشان
   *  مانده‌اند تا کدی که از آن‌ها استفاده می‌کند نشکند، ولی مقدارِ واقعی
   *  از حافظهٔ رمزشده می‌آید. `TokenStore` هنگامِ اولین ساخت، توکنِ
   *  به‌جامانده از نسخهٔ قبل را خودش می‌آورد و جای قدیمی را پاک می‌کند —
   *  پس کسی که برنامه را به‌روز می‌کند بیرون نمی‌افتد.
   */
  private val tokens: TokenStore by lazy { TokenStore(app) }

  var accessToken: String?
    get() = tokens.accessToken
    set(v) { tokens.accessToken = v }

  var refreshToken: String?
    get() = tokens.refreshToken
    set(v) { tokens.refreshToken = v }

  /**
   *  یک بار پرسیدنِ رمزِ برنامه.
   *
   *  اگر کاربر «فعلاً نه» زد، دیگر سرِ راهش نمی‌ایستیم. هر وقت خواست،
   *  از تنظیمات می‌گذارد.
   */
  var lockDeclined: Boolean
    get() = prefs.getBoolean(LOCK_ASKED, false)
    set(v) = prefs.edit().putBoolean(LOCK_ASKED, v).apply()

  var accountName: String
    get() = prefs.getString(NAME, "") ?: ""
    set(v) = prefs.edit().putString(NAME, v).apply()

  /*
   *  ایمیل، شماره و روزِ ساختنِ حساب.
   *
   *  ── چرا روی گوشی نوشته می‌شوند ────────────────────────────────────
   *  صفحهٔ پروفایل بدونِ اینترنت هم باید همان چیزی را نشان بدهد که با
   *  اینترنت: برنامه در دکانی کار می‌کند که ممکن است روزها آنتن نداشته
   *  باشد. اینها با هر ورود و هر بار باز شدنِ پروفایل از سرور تازه
   *  می‌شوند و همین‌جا می‌مانند.
   *  ──────────────────────────────────────────────────────────────────
   *
   *  با خروج پاک می‌شوند، مثل نام: ایمیلِ نفرِ قبلی نباید در پروفایلِ
   *  نفرِ بعدی دیده شود.
   */
  var accountEmail: String
    get() = prefs.getString(EMAIL, "") ?: ""
    set(v) = prefs.edit().putString(EMAIL, v).apply()

  var accountPhone: String
    get() = prefs.getString(PHONE, "") ?: ""
    set(v) = prefs.edit().putString(PHONE, v).apply()

  /** ساعتِ ساختنِ حساب — «مدت عضویت» از همین حساب می‌شود */
  var accountCreatedAt: Long
    get() = prefs.getLong(CREATED, 0)
    set(v) = prefs.edit().putLong(CREATED, v).apply()

  /**
   *  هرچه از حسابِ تازه‌وارد باید روی گوشی بماند — یک جا.
   *
   *  سه مسیرِ ورود (رمز، کد، کدِ شاگرد) هر کدام تا دیروز فقط نام را
   *  می‌نوشتند و بس. با اضافه شدنِ صفحهٔ پروفایل، ایمیل و شماره و روزِ
   *  ساختنِ حساب هم لازم شد؛ اگر هر مسیر خودش می‌نوشت، یکی‌شان
   *  فراموش می‌شد و کاربرِ آن راه، پروفایلِ نصفه می‌دید.
   *
   *  @param name نامی که نشان داده می‌شود — معمولاً همان نامِ سرور، ولی
   *    در ورودِ تازه با شماره، نامی است که همان لحظه تایپ شده.
   */
  fun rememberAccount(
    user: ir.vil3ntec.tohid.core.model.UserDto,
    name: String = user.name,
  ) {
    prefs.edit()
      .putString(NAME, name)
      .putString(EMAIL, user.email.orEmpty())
      .putString(PHONE, user.phone.orEmpty())
      .putLong(CREATED, user.createdAt)
      .apply()
  }

  /**
   *  شناسهٔ حسابی که الان وارد است.
   *
   *  مجوزِ اشتراک با همین سنجیده می‌شود: مجوز `sub` را از اول داشت ولی
   *  فقط دستگاه بررسی می‌شد، یعنی روی یک گوشیِ مشترک، اشتراکِ یک نفر
   *  برای نفرِ بعدی هم باز بود.
   */
  var accountId: String
    get() = prefs.getString(ACCOUNT_ID, "") ?: ""
    set(v) = prefs.edit().putString(ACCOUNT_ID, v).apply()

  /**
   *  حسابی که شناسهٔ خامِ همین دستگاه ([deviceUid]) را در همگام‌سازی گرفته است (`core/sync/SyncReplica.kt`).
   *  مالِ دستگاه است، نه حساب: خروج پاکش نمی‌کند و با پشتیبانِ اندروید جابه‌جا نمی‌شود (`tohid-sync.xml`).
   */
  var replicaOwner: String
    get() = prefs.getString(REPLICA_OWNER, "") ?: ""
    set(v) = prefs.edit().putString(REPLICA_OWNER, v).apply()

  /**
   *  کدِ اشتراکِ آفلاینِ زده‌شده (‎OfflineCode‎) — بی اینترنت اشتراک را باز
   *  می‌کند؛ با اینترنت یک بار به سرور می‌رود (`offlineRedeemed`).
   */
  var offlineCode: String?
    get() = prefs.getString(OFFLINE_CODE, null)
    set(v) = prefs.edit().putString(OFFLINE_CODE, v).putBoolean(OFFLINE_REDEEMED, false).apply()

  var offlineRedeemed: Boolean
    get() = prefs.getBoolean(OFFLINE_REDEEMED, false)
    set(v) = prefs.edit().putBoolean(OFFLINE_REDEEMED, v).apply()

  /** سریالِ کدهایی که یک بار در همین برنامه نشسته‌اند — «یک بار بیشتر استفاده نشه» */
  val offlineUsed: Set<String>
    get() = prefs.getStringSet(OFFLINE_USED, emptySet()).orEmpty()

  fun markOfflineUsed(serial: String) {
    prefs.edit().putStringSet(OFFLINE_USED, offlineUsed + serial).apply()
  }

  var license: String?
    get() = prefs.getString(LICENSE, null)
    set(v) = prefs.edit().putString(LICENSE, v).apply()

  /**
   *  پاسخِ صریحِ سرور که «اشتراکی نیست» (`no_subscription`/`no_shop`).
   *
   *  بی این نشان، «مجوزی ندارم» دو معنا داشت و هر دو باز می‌شد: سرور
   *  هنوز مجوز نداده، و سرور گفته اشتراک تمام شده. یعنی آزمایشیِ تمام‌شده
   *  که هرگز پول نداده بود، فروش را برای همیشه باز داشت. حالا `NONE`
   *  فقط وقتی باز است که سرور چنین چیزی نگفته باشد؛ مجوزِ تازه پاکش می‌کند.
   */
  var serverDenied: String?
    get() = prefs.getString(DENIED, null)
    set(v) = prefs.edit().putString(DENIED, v).apply()

  /**
   *  O-09: دکان بیرون از سقفِ دستگاه است ولی این دستگاهِ صاحب مجوز گرفت — «دستگاه/سقف»
   *  (`DeviceCap.encode`)؛ نوارِ هشدارِ پوسته (`DeviceCapNotice`) از همین می‌خواند. هر پاسخِ مجوز بازنویسی‌اش می‌کند.
   */
  var deviceCapOver: String?
    get() = prefs.getString(DEVICE_CAP, null)
    set(v) = prefs.edit().putString(DEVICE_CAP, v).apply()

  /**
   *  کلیدِ عمومیِ مجوز.
   *
   *  ── چرا خواندنش از این‌جا شروع نمی‌شود ────────────────────────────
   *  اگر نسخه کلیدِ سنجاق‌شده داشته باشد (`BuildConfig.LICENSE_PUBLIC_KEY`)
   *  همان ملاک است و آنچه روی گوشی نوشته شده اصلاً خوانده نمی‌شود.
   *  وگرنه هر کسی که به فایل‌های برنامه دست داشت می‌توانست کلیدِ خودش
   *  را بگذارد و مجوزی که خودش امضا کرده جای مجوزِ سرور بنشیند.
   *
   *  حافظه‌ی گوشی فقط برای نسخه‌ی خودی می‌ماند، جایی که سرورِ محلی هر
   *  بار کلیدِ تازه می‌سازد و سنجاق‌کردن ممکن نیست.
   *  ──────────────────────────────────────────────────────────────────
   */
  var publicKey: String?
    get() = PINNED_PUBLIC_KEY ?: prefs.getString(PUBLIC_KEY, null)
    set(v) {
      //  کلیدِ سنجاق‌شده عوض نمی‌شود؛ نوشتنش بی‌اثر است
      if (PINNED_PUBLIC_KEY != null) return
      prefs.edit().putString(PUBLIC_KEY, v).apply()
    }

  /** آیا کلید از خودِ نسخه می‌آید، نه از گوشی */
  val publicKeyPinned: Boolean get() = PINNED_PUBLIC_KEY != null

  var revision: Long
    get() = prefs.getLong(REV, 0)
    set(v) = prefs.edit().putLong(REV, v).apply()

  internal fun licenseNow(signedIssue: Long? = null): Long = synchronized(clockLock) {
    val oldBoot = prefs.getLong(CLOCK_BOOT, -2L)
    val tick = LicenseTimer.sample(app, oldBoot)
    val prior = prefs.getLong(CLOCK_TICK, -1L)
    val seen = prefs.getLong(CLOCK, 0L)
    val next = if (prior < 0L || (signedIssue != null && !prefs.getBoolean(CLOCK_AUTH, false))) {
      val epoch = signedIssue ?: tick.network ?: maxOf(seen, System.currentTimeMillis())
      LicenseTime(epoch, tick.elapsed, tick.boot)
    } else LicenseTime(seen, prior, oldBoot).advance(tick, signedIssue)
    if (prior < 0L || oldBoot != tick.boot || tick.elapsed < prior ||
        tick.elapsed - prior >= 30_000 || signedIssue != null) {
      prefs.edit().putLong(CLOCK, next.epoch).putLong(CLOCK_TICK, tick.elapsed)
        .putLong(CLOCK_BOOT, tick.boot).apply { if (signedIssue != null) putBoolean(CLOCK_AUTH, true) }.apply()
    }
    next.epoch
  }

  var lastSyncAt: Long
    get() = prefs.getLong(LAST_SYNC, 0)
    set(v) = prefs.edit().putLong(LAST_SYNC, v).apply()

  /** آخرین وضعیتی که با سرور یکی بوده */
  var shadow: SyncEngine.Shadow
    get() {
      val raw = prefs.getString(SHADOW, null) ?: return SyncEngine.Shadow()
      return runCatching {
        val tree = json.parseToJsonElement(raw) as JsonObject
        SyncEngine.Shadow(
          tree.mapValues { (_, value) ->
            (value as JsonObject).mapValues { (_, fp) -> (fp as JsonPrimitive).content }
          }
        )
      }.getOrDefault(SyncEngine.Shadow())
    }
    set(value) {
      val tree = buildJsonObject {
        value.entries.forEach { (collection, rows) ->
          put(collection, buildJsonObject { rows.forEach { (id, fp) -> put(id, JsonPrimitive(fp)) } })
        }
      }
      prefs.edit().putString(SHADOW, tree.toString()).apply()
    }

  /**
   *  خروج از حساب.
   *
   *  دفترِ دکان روی گوشی می‌ماند — کسی که خارج می‌شود باید بتواند آفلاین
   *  کارش را ببیند. جدا نگه داشتنِ حساب‌ها کارِ `LedgerOwner` است: دفتر
   *  به نامِ همین حساب سند خورده و اگر حسابِ دیگری وارد شود، همان‌جا
   *  بایگانی و جایگزین می‌شود.
   */
  fun signOut() {
    /*
     *  ── چیزی که اینجا بود و برداشته شد ────────────────────────────
     *  تا دیروز پیش از پاک کردن، توکنِ تازه‌سازی کنارِ نامِ حساب در
     *  `SavedLogins` گذاشته می‌شد تا «ورودِ سریع» بدونِ رمز کار کند.
     *  یعنی «خروج از حساب» یک کلیدِ زندهٔ نودروزه — و رمزنشده — روی
     *  گوشی جا می‌گذاشت. شرحِ کامل سرِ `SavedLogins`.
     *
     *  حالا هرچه از حساب مانده می‌رود: توکن از حافظهٔ رمزشده پاک
     *  می‌شود و هر توکنی که نسخه‌های قبلی در فهرستِ حساب‌ها نوشته‌اند
     *  همین‌جا شسته می‌شود.
     *
     *  ⚠️ باطل کردنِ نشست **روی سرور** کارِ این تابع نیست — اینجا
     *  شبکه‌ای در کار نیست. صدازننده باید پیش از این،
     *  `AuthRepository.signOut()` را بزند؛ `Profile` همین را می‌کند.
     *  ترتیبش هم مهم است: اول سرور، بعد اینجا، وگرنه توکنی که باید
     *  باطل شود پاک شده و دیگر چیزی برای فرستادن نیست.
     */
    runCatching { SavedLogins.purgeTokens(app, force = true) }
    tokens.clear()
    prefs.edit()
      .remove(NAME).remove(EMAIL).remove(PHONE).remove(CREATED)
      .remove(ACCOUNT_ID)
      .remove(LICENSE).remove(DENIED).remove(SHADOW).remove(REV).remove(LAST_SYNC)
      .apply()
  }

  /**
   *  پاک کردنِ حافظهٔ همگام‌سازی، بدونِ دست زدن به توکن.
   *
   *  وقتی دفترِ روی میز عوض می‌شود، سایه و شمارهٔ آخرین تغییر دیگر به
   *  هیچ دردی نمی‌خورند: سایه عکسِ دفترِ حسابِ قبلی است و شمارهٔ تغییر
   *  مالِ دکانِ دیگری. نگه داشتنشان یعنی همان قاطی‌شدنی که قرار بود
   *  بسته شود.
   */
  fun forgetSyncState() {
    prefs.edit().remove(SHADOW).remove(REV).remove(LAST_SYNC).apply()
  }

  /**
   *  همه‌ی آنچه به حسابِ قبلی بسته بود.
   *
   *  کنارِ سایه و شماره‌ی تغییر، **مجوز** هم می‌رود: به دستگاه بسته است،
   *  نه به شخص، پس اگر بماند اشتراکِ نفرِ قبلی برای نفرِ تازه باز
   *  می‌ماند. دفعه‌ی بعدِ همگام‌سازی، مجوزِ خودِ این حساب می‌آید.
   */
  internal fun businessLicense(key: String, restoring: Boolean) {
    val edit = prefs.edit()
    for (name in listOf(LICENSE, OFFLINE_CODE, DENIED, DEVICE_CAP)) {
      val archived = "workspace/" + key + "/" + name
      val value = prefs.getString(if (restoring) archived else name, null)
      edit.putString(if (restoring) name else archived, value)
    }
    val archived = "workspace/" + key + "/" + OFFLINE_REDEEMED
    edit.putBoolean(if (restoring) OFFLINE_REDEEMED else archived,
      prefs.getBoolean(if (restoring) archived else OFFLINE_REDEEMED, false))
    check(edit.commit())
  }

  fun forgetAccountState() {
    prefs.edit()
      .remove(SHADOW).remove(REV).remove(LAST_SYNC)
      .remove(LICENSE).remove(NAME).remove(EMAIL).remove(PHONE).remove(CREATED)
      .apply()
  }

  private fun newDeviceUid(): String {
    val bytes = ByteArray(16)
    java.security.SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
  }

  private companion object {
    val clockLock = Any()
    /**
     *  کلیدِ عمومیِ سنجاق‌شده در خودِ نسخه — `null` یعنی سنجاق نشده.
     *
     *  کلیدِ عمومی راز نیست؛ فقط نباید عوض شود. همین که داخلِ APK باشد،
     *  ساختنِ مجوزِ جعلی را ناممکن می‌کند: کلیدِ **خصوصی** فقط روی سرور
     *  است و بی آن، امضایی که این کلید بپذیرد ساخته نمی‌شود.
     */
    val PINNED_PUBLIC_KEY: String? =
      ir.vil3ntec.tohid.BuildConfig.LICENSE_PUBLIC_KEY.takeIf { it.isNotBlank() }

    const val DEVICE = "device_uid"
    //  `server_url`، `access_token` و `refresh_token` دیگر اینجا نیستند:
    //  نشانیِ سرور در زمانِ ساخت داخلِ برنامه می‌نشیند و دو تای بعدی در
    //  `TokenStore`ِ رمزشده‌اند. مقدارِ به‌جامانده‌شان یک بار پاک می‌شود.
    const val NAME = "account_name"
    const val EMAIL = "account_email"
    const val PHONE = "account_phone"
    const val CREATED = "account_created"
    const val ACCOUNT_ID = "account_id"
    const val REPLICA_OWNER = "replica_owner"
    const val RESTORED_AT = "restored_at"
    const val LOCK_ASKED = "lock_asked"
    const val LICENSE = "license"
    const val OFFLINE_CODE = "offline_code"
    const val OFFLINE_REDEEMED = "offline_redeemed"
    const val OFFLINE_USED = "offline_used"
    const val DENIED = "license_denied"
    const val DEVICE_CAP = "device_cap_over"
    const val PUBLIC_KEY = "public_key"
    const val SHADOW = "shadow"
    const val REV = "rev"
    const val LAST_SYNC = "last_sync"
    const val CLOCK = "clock_seen"
    const val CLOCK_TICK = "clock_tick"
    const val CLOCK_AUTH = "clock_auth"
    const val CLOCK_BOOT = "clock_boot"
  }
}
