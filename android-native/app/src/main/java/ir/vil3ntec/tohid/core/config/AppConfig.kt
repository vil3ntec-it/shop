package ir.vil3ntec.tohid.core.config

import android.content.Context
import ir.vil3ntec.tohid.BuildConfig

/**
 *  پیکربندیِ برنامه — تنها جایی که نشانیِ سرور از آن خوانده می‌شود.
 *
 *  هیچ صفحه‌ای، هیچ مخزنی و هیچ کلاسِ شبکه‌ای نشانی را از جای دیگری
 *  برنمی‌دارد. علتش ساده است: تا دیروز هر صفحه خودش نشانی را می‌خواند و
 *  خودش `trim().trimEnd('/')` می‌کرد؛ یعنی همان قاعده هشت جا تکرار شده
 *  بود و اگر یک جا فراموش می‌شد، همان یک صفحه ۴۰۴ می‌گرفت.
 *
 *  **یک سرچشمه و بس:** `BuildConfig.API_BASE` — دامنه‌ای که هنگامِ ساختِ
 *  نسخه داخلش نشسته. کاربر نه آن را می‌بیند و نه می‌تواند برنامه را به
 *  سرورِ دیگری ببرد؛ کادرِ «آدرس سرور» از هر دو صفحه برداشته شده و راهِ
 *  نوشتنش هم بسته است.
 *
 *  پیکربندی از منطقِ کار جداست: این کلاس فقط «کجا» را می‌داند، نه اینکه
 *  با آن چه می‌کنند.
 */
object AppConfig {

  /** نشانیِ زمانِ ساخت. خالی یعنی این نسخه به سروری بسته نشده. */
  val buildTimeBaseUrl: String get() = ApiConfig.normalize(BuildConfig.API_BASE)

  /**
   *  شناسه‌ی این برنامه نزدِ سرورِ مرکزی.
   *
   *  ── چرا لازم است ──────────────────────────────────────────────────
   *  سرورِ مرکزی یکی است و چند برنامه از آن احراز هویت می‌گیرند. سرور
   *  از روزِ اول این را می‌فهمید (`appOf(req)` در `routes/auth.js`) و
   *  نشست را به همان بخش مهر می‌زد، ولی **این برنامه هیچ‌وقت نمی‌گفت
   *  کیست** و به پیش‌فرضِ سرور تکیه می‌کرد: «نگفتی، پس دکانی».
   *
   *  تکیه بر پیش‌فرض دو اشکال دارد. اول اینکه اگر روزی پیش‌فرضِ سرور
   *  عوض شود — یا برنامه‌ی سومی بیاید که پیش‌فرض باید مالِ آن باشد —
   *  این برنامه بی‌صدا به بخشِ اشتباه وصل می‌شود. دوم اینکه در چند جا
   *  (`SupportRepository`) رشته‌ی `"shop"` مستقیم داخلِ کد نوشته شده
   *  بود، یعنی یک قاعده در دو جا با دو شکل.
   *
   *  حالا یک سرچشمه: `tohid.appId` در `gradle.properties` →
   *  `BuildConfig.APP_ID` → همین‌جا. مثلِ نشانیِ سرور، در زمانِ ساخت
   *  می‌نشیند و روی گوشی قابلِ عوض کردن نیست.
   *  ──────────────────────────────────────────────────────────────────
   */
  val appId: String get() = BuildConfig.APP_ID.trim().ifBlank { "shop" }

  /**
   *  نسخه‌ی این برنامه — همان که در `versionName` نشسته.
   *
   *  ⚠️ امروز به هیچ درخواستی چسبانده نمی‌شود. سرور `min_app_version`
   *  را در `/config` **می‌دهد**، ولی هیچ مسیری نسخه‌ی برنامه را
   *  **نمی‌گیرد**، پس فرستادنش یعنی ساختنِ یک قرارِ تازه که آن طرفش
   *  وجود ندارد. اینجا هست تا وقتی سرور چنین مسیری داشت، یک سرچشمه
   *  آماده باشد و کسی `BuildConfig` را از دلِ لایه‌ی شبکه نخواند.
   */
  val appVersion: String get() = BuildConfig.VERSION_NAME

  val releaseChannel: String get() = when {
    ir.vil3ntec.tohid.ui.Platform.DESKTOP -> "desktop"
    BuildConfig.PREVIEW -> "preview"
    else -> BuildConfig.STORE
  }

  /**
   *  آیا `http://` ساده پذیرفته است.
   *
   *  فقط در نسخهٔ آزمایشی، وگرنه روی رایانهٔ خودی نمی‌شود چیزی را امتحان
   *  کرد. آنچه به دستِ کاربر می‌رسد فقط https است — هم اینجا و هم در
   *  `res/xml/network_security.xml`، که همان قاعده را در سطحِ خودِ
   *  اندروید هم می‌بندد.
   */
  val allowInsecure: Boolean get() = BuildConfig.DEBUG

  /**
   *  نشانیِ ریشه — بدونِ `/api/v1`، بدونِ `/` آخر.
   *
   *  ── تنها سرچشمه ───────────────────────────────────────────────────
   *  فقط از `BuildConfig` می‌آید. تا دیروز اگر نسخه بی‌نشانی ساخته شده
   *  بود، مقدارِ ذخیره‌شده روی گوشی هم خوانده می‌شد و کادرهای «آدرس
   *  سرور» همان را می‌نوشتند. آن کادرها برداشته شدند و این راه هم با
   *  آن‌ها بسته شد: هیچ چیزی روی گوشی نمی‌تواند برنامه را به سرورِ
   *  دیگری ببرد.
   *
   *  مقدارِ به‌جامانده از نسخه‌های قبل هم یک بار پاک می‌شود، وگرنه
   *  گوشی‌ای که دیروز دستی تنظیم شده بود همان‌جا می‌ماند.
   *  ──────────────────────────────────────────────────────────────────
   */
  fun baseUrl(context: Context): String {
    forgetStoredBase(context)
    //  ⚠️ تنها استثنا: پرچمِ خاموشِ `app.multi_server` و سرورِ دیگری که صاحبِ دکان در «سرورها» برگزیده
    //  (`docs/SERVERS-fa.md`). پرچمِ خاموش ⇒ همیشه `null` ⇒ همان نشانیِ زمانِ ساخت.
    return ir.vil3ntec.tohid.platform.ServerSwitchAndroid.activeUrl(context) ?: buildTimeBaseUrl
  }

  /**
   *  نشانیِ دستیِ نسخه‌های قبل — یک بار پاک می‌شود و دیگر خوانده نمی‌شود.
   *
   *  یک بار در هر اجرای برنامه، نه با هر درخواست: `baseUrl` از دلِ
   *  لایهٔ شبکه صدا زده می‌شود و آن مسیر جای خواندنِ حافظه نیست.
   */
  @Volatile private var cleaned = false

  private fun forgetStoredBase(context: Context) {
    if (cleaned) return
    cleaned = true
    runCatching {
      val prefs = prefs(context)
      if (prefs.contains(KEY_BASE)) prefs.edit().remove(KEY_BASE).apply()
    }
  }

  /** آیا برنامه می‌داند به کجا وصل شود */
  fun isConfigured(context: Context): Boolean =
    ir.vil3ntec.tohid.platform.ServerSwitchAndroid.reject(baseUrl(context), allowInsecure) == null

  /**
   *  پیکربندی جداست از داده‌های کار، پس پروندهٔ خودش را دارد.
   *  پاک شدنِ حساب نباید نشانیِ سرور را ببرد و برعکس.
   */
  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences("tohid-config", Context.MODE_PRIVATE)

  private const val KEY_BASE = "api_base_url"
}
