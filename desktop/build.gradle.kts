import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.Properties
import java.util.concurrent.TimeUnit
import org.gradle.api.tasks.testing.TestDescriptor
import org.gradle.api.tasks.testing.TestListener
import org.gradle.api.tasks.testing.TestResult
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent

/*
 *  برنامهٔ کامپیوترِ فروشگاه — همان برنامهٔ اندروید، بومی روی ویندوز و
 *  مک و لینوکس.
 *
 *  ── چرا این شکل ──────────────────────────────────────────────────────
 *  برنامهٔ اندروید سراسر Kotlin و Jetpack Compose است. Compose Desktop
 *  همان Compose است که به‌جای اندروید روی JVM و Skia می‌نشیند: نه
 *  WebView، نه مرورگر، نه HTML. پس **همان فایل‌های** `android-native`
 *  این‌جا کامپایل می‌شوند — هیچ کپی‌ای از منطق نیست و هر تغییری در
 *  برنامهٔ گوشی خودبه‌خود به کامپیوتر هم می‌رسد.
 *
 *  آن‌چه روی کامپیوتر معنا ندارد (دوربین، لرزش، WorkManager، رمزگذاریِ
 *  کیستورِ اندروید، ورود با گوگلِ Credential Manager…) دو راه دارد:
 *
 *    ۱) `src/shim/` — همان نام‌های `android.*` با پیاده‌سازیِ کامپیوتری
 *       (تنظیمات روی دیسک، کارهای دوره‌ای داخلِ همان فرآیند، اعلانِ
 *       سینیِ سیستم، انتخابِ فایل…). فایلِ اندروید دست‌نخورده کامپایل
 *       می‌شود.
 *    ۲) فهرستِ `replaced` پایین — فایل‌هایی که جایگزینِ کامپیوتری دارند،
 *       با **همان** API، در `src/main/kotlin`.
 *
 *  ⛔ نشانیِ سرور و شناسهٔ برنامه از `android-native/gradle.properties`
 *  خوانده می‌شوند — جای سومی برایشان ساخته نشد (قاعدهٔ «یک سرور، یک
 *  حساب»).
 *  ──────────────────────────────────────────────────────────────────
 */
plugins {
  kotlin("jvm") version "2.2.20"
  id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"
  id("org.jetbrains.kotlin.plugin.serialization") version "2.2.20"
  id("org.jetbrains.compose") version "1.9.3"
}

val android = rootDir.resolve("../android-native")
val androidSrc = android.resolve("app/src/main/java")
val androidRes = android.resolve("app/src/main/res")

val androidProps = Properties().apply {
  android.resolve("gradle.properties").inputStream().use { load(it) }
}

fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }
fun prop(name: String): String = (androidProps.getProperty(name) ?: "").trim()

val appVersion = providers.environmentVariable("SHOP_VERSION").orElse(
  providers.fileContents(rootProject.layout.projectDirectory.file("../core/shop-version.xcconfig"))
    .asText.map { it.substringAfter('=').trim() }
).get()
val buildNumber = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 0
version = appVersion

/*
 *  `-Pdev=true` — همان «debug»ِ اندروید: نشانیِ رایانهٔ خودتان
 *  (`TOHID_API_BASE_DEV` یا `tohid.apiBase.dev`) و http پذیرفته. نسخهٔ
 *  دستِ کاربر هرگز با آن ساخته نمی‌شود.
 */
val dev = (project.findProperty("dev") as String?) == "true"
val apiBase = if (dev) (env("TOHID_API_BASE_DEV") ?: prop("tohid.apiBase.dev"))
  else (env("TOHID_API_BASE") ?: prop("tohid.apiBase"))
val appId = env("TOHID_APP_ID") ?: prop("tohid.appId").ifBlank { "shop" }
val licenseKey = env("TOHID_LICENSE_PUBLIC_KEY") ?: prop("tohid.licenseKey")
/** کلیدِ عمومیِ امضای به‌روزرسانی — همان `updateKey()`ِ اندروید؛ شرح سرِ `ReleaseSignature` */
val updateKey = env("TOHID_UPDATE_PUBLIC_KEY") ?: prop("tohid.updateKey")

/*
 *  فایل‌هایی از اندروید که این‌جا جایگزین دارند. جایگزین‌ها در
 *  `src/main/kotlin` با پسوندِ `Desk` هستند تا الگوی حذف آن‌ها را نگیرد.
 */
val replaced = listOf(
  "MainActivity.kt",
  "core/net/TokenStore.kt",
  //  S29: کلیدِ جفت‌شدن با هاب — اندروید Keystore، این‌جا `SecretBox` (‎platform/HubKeyStoreDesk.kt‎)
  "platform/HubKeyStore.kt",
  "data/Fingerprint.kt",
  //  SEC-01: کلیدِ اصلیِ رمزِ دفتر — اندروید Keystore، این‌جا فایلِ فقط-صاحب (‎data/AtRestKeysDesk.kt‎)
  "data/AtRestKeys.kt",
  //  SEC-01: عاملِ پشتیبانِ خودکارِ اندروید — کامپیوتر پشتیبانِ سیستمی ندارد (جایگزین ندارد)
  "data/TohidBackupAgent.kt",
  "data/GoogleSignIn.kt",
  "data/Migration.kt",
  "scan/BarcodeScanner.kt",
  //  HW-08: گوشی وب‌کم ندارد (فهرستِ تهی)؛ کامپیوتر: ‎scan/WebcamPlatformDesk.kt‎ (openpnp-capture و ZXing)
  "scan/WebcamPlatform.kt",
  "sync/Integrity.kt",
  "sync/LicenseTimerAndroid.kt",
  //  `update/Updater.kt` ِ اندروید دیگر در `src/main` نیست (فقط `src/direct`، نسخهٔ مستقیمِ گوشی)؛ جایش این‌جا `update/UpdaterDesk.kt`
  //  چاپِ گزارش: اندروید روی PDFِ چاپ رسم می‌کند، این‌جا `PrinterJob`ِ جاوا —
  //  نه مرورگر (برنامهٔ کامپیوتر سایت نیست)
  "print/ReportPrint.kt",
  "print/ReportImagesAndroid.kt",
  //  برگهٔ A4ِ برچسب (HW-04): اندروید PDFِ چاپ، این‌جا `PrinterJob`
  "print/LabelSheetPrint.kt",
  //  کلیکِ راست = منوی کارها (گوشی: لمسِ طولانی)
  "ui/PressMenu.kt",
  //  POS-31: صفحهٔ لمسیِ کامپیوتر از سیستم‌عامل (‎ui/components/pos/TouchScreenProbeDesk.kt‎)؛ گوشی همیشه لمسی است
  "ui/components/pos/TouchScreenProbe.kt",
  //  «این کامپیوتر است» — اندازه‌ها، پنجره‌ها و نوارهای کامپیوتری (‎ui/Platform.kt‎)
  "ui/Platform.kt",
  //  OPS-02: `FLAG_SECURE` ِ برگهٔ عبارتِ بازیابی — کامپیوتر پنجرهٔ امن ندارد (`Platform.SecureWindow` ِ بی‌اثر)
  "ui/SecureWindowAndroid.kt",
  //  نوارهای سیستمِ گوشی همرنگِ برنامه (`Platform.SystemBars` ِ بی‌اثر)
  "ui/SystemBarsAndroid.kt",
  //  بانکِ تصاویر: دوربینِ راهنما فقط گوشی است؛ نامِ فایل از دیسک، نه ContentResolver
  "scan/GuidedCapture.kt",
  "data/FileName.kt",
  //  HW-13: اجازهٔ «شبکهٔ محلی» ِ اندروید ۱۷ — کامپیوتر ندارد (‎hw/LocalNetworkDesk.kt‎)
  "hw/LocalNetworkAndroid.kt",
  //  HW-12: کارتِ شبکهٔ فعال و جست‌وجوی بلوتوثِ اندروید (ConnectivityManager، BroadcastReceiver) — کامپیوتر:
  //  ‎hw/PrinterFinderDesktop.kt‎ (NetworkInterface، بی جست‌وجوی بلوتوث)
  "hw/PrinterFinderAndroid.kt",
  //  «دستگاه‌ها»: نشانه‌های بلوتوثِ اندروید (رده، سرویس، جست‌وجو) و سرویسِ پیش‌روی اسکن در پس‌زمینه — کامپیوتر:
  //  ‎hw/DeviceSignalsDesk.kt‎ (درگاه‌های COM) و ‎scan/ScanServiceDesk.kt‎ (کارگرها در سینی)
  "hw/DeviceSignalsAndroid.kt",
  "scan/ScanServiceAndroid.kt",
  //  DLV-16: سرویسِ پیش‌روی موقعیتِ پیک (نوعِ location) فقط اندروید — کامپیوتر GPS ندارد: ‎ui/courier/CourierTrackDesk.kt‎ (هیچ)
  "ui/courier/CourierTrackAndroid.kt",
  //  PAY-21: NFC (HCE) و میان‌برِ تنظیماتش فقط اندروید؛ کامپیوتر: ‎pay/platform/PayDeviceDesk.kt‎.
  //  سرویسِ HCE جایگزین ندارد (فقط مانیفستِ اندروید صدایش می‌زند)
  "pay/platform/PayDevice.kt",
  "pay/platform/HesabPayHceService.kt",
  //  PAY-21: NFC (HCE) و میان‌برِ تنظیماتش فقط اندروید؛ کامپیوتر: ‎pay/platform/PayDeviceDesk.kt‎.
  //  سرویسِ HCE جایگزین ندارد (فقط مانیفستِ اندروید صدایش می‌زند)
  "pay/platform/PayDevice.kt",
  "pay/platform/HesabPayHceService.kt",
  //  «حساب‌پیِ دکان»: پیشنهاد از اعلانِ برنامهٔ حساب‌پی فقط اندروید؛ کامپیوتر: ‎pay/platform/HesabPayNoticeDesk.kt‎
  "pay/platform/HesabPayNoticeAndroid.kt",
  //  عکسِ QR ِ دکان (۱۴۰۵/۰۸/۲۶): گوشی ML Kit و گالریِ سیستم؛ کامپیوتر: ‎pay/platform/ShopQrPictureDesk.kt‎ (ZXing، ImageIO، پنجرهٔ فایل)
  "pay/platform/ShopQrPicture.kt",
  //  O-01: پوشِ گوشی با Firebase (FCM) فقط اندروید؛ کامپیوتر جایگزین ندارد (`DevicePush.platform` تهی ⇒ «پشتیبانی نمی‌شود»)
  "data/push/FcmPushAndroid.kt",
).map { "ir/vil3ntec/tohid/$it" }

val generated = layout.buildDirectory.dir("generated/tohid")

/*
 *  `BuildConfig` و `R` — همان دو چیزی که گریدلِ اندروید می‌سازد.
 */
apply(from = android.resolve("../tools/security/license-pin.gradle.kts"))
val requireLicensePin: (String) -> Unit by extra

val generateConfig by tasks.registering {
  val out = generated
  inputs.property("apiBase", apiBase)
  inputs.property("appId", appId)
  inputs.property("version", appVersion)
  inputs.property("buildNumber", buildNumber)
  inputs.property("licenseKey", licenseKey)
  inputs.property("updateKey", updateKey)
  val workspaceBeta = providers.environmentVariable("SHOP_WORKSPACE_CHANNEL").orNull == "beta"
  inputs.property("workspaceBeta", workspaceBeta)
  inputs.property("dev", dev)
  outputs.dir(out)
  doLast {
    if (!dev) requireLicensePin(licenseKey)
    val dir = out.get().asFile.resolve("ir/vil3ntec/tohid").apply { mkdirs() }
    fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$") + "\""
    dir.resolve("BuildConfig.kt").writeText(
      """
      |// ساخته‌شده به دستِ build.gradle.kts — دستی ویرایش نکنید.
      |package ir.vil3ntec.tohid
      |
      |object BuildConfig {
      |  const val DEBUG: Boolean = $dev
      |  const val STORE: String = "direct"
      |  const val APPLICATION_ID: String = "ir.vil3ntec.tohid"
      |  const val VERSION_NAME: String = ${q(appVersion)}
      |  const val VERSION_CODE: Int = ${100 + buildNumber}
      |  const val API_BASE: String = ${q(apiBase)}
      |  const val APP_ID: String = ${q(appId)}
      |  const val LICENSE_PUBLIC_KEY: String = ${q(if (dev) "" else licenseKey)}
      |  const val UPDATE_PUBLIC_KEY: String = ${q(if (dev) "" else updateKey)}
      |  const val SIGNING_SHA256: String = ""
      |  /** نسخهٔ پیش‌نمایش فقط اندروید است (buildTypeِ `preview`) */
      |  const val WORKSPACE_BETA: Boolean = $workspaceBeta
      |  const val PREVIEW: Boolean = false
      |  /** این نسخه روی کامپیوتر است — برای جاهایی که باید بدانند. */
      |  const val DESKTOP: Boolean = true
      |}
      |""".trimMargin()
    )
  }
}

/*
 *  نوشته‌های «گوشی» و «دوربین» روی کامپیوتر.
 *
 *  کدِ اندروید دست نمی‌خورد؛ فایل‌هایش هنگامِ ساخت از این جدول می‌گذرند و
 *  به `build/generated/android-src` می‌روند. ترتیب مهم است: عبارتِ بلندتر
 *  اول، تا تکهٔ کوتاه‌ترش آن را نشکند.
 *
 *  ⚠️ عبارتی که دیگر در کدِ اندروید پیدا نشود **هشدار** می‌دهد — یعنی
 *  نوشتهٔ برنامهٔ گوشی عوض شده و این جدول باید با آن برود.
 */
val phrases: List<Pair<String, String>> = listOf(
  "در حال آماده‌سازی دوربین…" to "در حال آماده‌سازی بارکدخوان…",
  "کالا را جلوی دوربین بگیرید تا خودکار به سبد اضافه شود" to "کالا را با بارکدخوان اسکن کنید تا خودکار به سبد اضافه شود",
  "بارکد را جلوی دوربین بگیرید — با اولین خواندن، کادر پر می‌شود" to "بارکد را با بارکدخوان اسکن کنید — با اولین خواندن، کادر پر می‌شود",
  "دوربین بعد از چند دقیقه بی‌کاری خاموش شد" to "بارکدخوان بعد از چند دقیقه بی‌کاری خاموش شد",
  "دوربین متوقف شد" to "بارکدخوان متوقف شد",
  "توقف دوربین" to "توقف بارکدخوان",
  "شروع دوربین" to "شروع بارکدخوان",
  "دوربین خاموش است" to "بارکدخوان خاموش است",
  "روشن کردن دوربین" to "روشن کردن بارکدخوان",
  "دوربین آماده است — بارکدخوان کار می‌کند" to "بارکدخوان آماده است",
  "دوربین بارکدخوان" to "بارکدخوان",
  "برنامه برای اسکن بارکد محصولات به دوربین نیاز دارد." to
    "بارکدخوانِ USB یا بلوتوث را به کامپیوتر وصل کنید؛ مثلِ صفحه‌کلید کار می‌کند و نصب لازم ندارد. بی بارکدخوان، کد را در کادرِ فروش بنویسید.",
  "آزمایش دوربین" to "آزمایش بارکدخوان",
  "گرفتنِ عکسِ تازه" to "عکسی که با گوشی یا وب‌کم گرفته‌اید",
  "انتخاب از عکس‌های گوشی" to "انتخاب از پوشه‌های کامپیوتر",
  "چاپگرِ سیمی پیدا نشد. کابل را وصل کنید و همین برگه را دوباره باز کنید." to
    "چاپگری در سیستم نصب نیست. چاپگر را در تنظیماتِ ویندوز یا مک اضافه کنید و همین برگه را دوباره باز کنید.",
  "اولین بار اندروید اجازه می‌خواهد؛ «همیشه» را بزنید تا هر بار نپرسد." to
    "چاپگرهای نصب‌شده در سیستم؛ چاپگرِ حرارتیِ USB و بلوتوثیِ جفت‌شده همین‌جا دیده می‌شوند.",
  "چاپگری پیدا نشد. اول چاپگر را در تنظیمات بلوتوث گوشی جفت کنید، بعد اینجا برگردید." to
    "روی کامپیوتر، چاپگرِ بلوتوثی را در تنظیماتِ سیستم جفت و نصب کنید؛ از برگهٔ «چاپگر سیستم» دیده می‌شود.",
  "اگر گوشی «کاهش حرکت» یا حالت ذخیرهٔ باتری روشن باشد" to "اگر سیستم «کاهش حرکت» را روشن کرده باشد",
  "مثل تنظیم گوشی" to "مثل تنظیم سیستم",
  "مثل گوشی" to "مثل سیستم",
  "برنامهٔ اندروید" to "برنامهٔ کامپیوتر",
  "نتِ گوشی" to "اینترنتِ کامپیوتر",
  "گوشی گم شد؟" to "دستگاهی گم شد؟",
  "هر کسی گوشی را برمی‌داشت" to "هر کسی پشتِ کامپیوتر می‌نشست",
  //  مقصد «روی گوشی» ندارد، وگرنه قاعدهٔ پسینِ «روی گوشی» دوباره بازنویسی‌اش می‌کرد («روی کامپیوتر، کامپیوتر و سایت») — DesktopPhrasesTest
  "روی گوشی و روی سایت" to "در گوشی، کامپیوتر و سایت",
  "روی هر گوشی" to "روی هر دستگاه",
  "گوشی دوم" to "دستگاهِ دوم",
  "گوشیِ دیگر" to "دستگاهِ دیگر",
  "تنظیمات گوشی" to "تنظیمات سیستم",
  "همین گوشی" to "همین کامپیوتر",
  "خودِ گوشی" to "خودِ کامپیوتر",
  "روی گوشی" to "روی کامپیوتر",
)

val androidSources by tasks.registering {
  val out = layout.buildDirectory.dir("generated/android-src")
  inputs.dir(androidSrc)
  inputs.property("phrases", phrases.toString())
  inputs.property("replaced", replaced)
  outputs.dir(out)
  doLast {
    val dest = out.get().asFile
    dest.deleteRecursively()
    val used = HashSet<String>()
    androidSrc.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
      val rel = f.relativeTo(androidSrc).invariantSeparatorsPath
      if (rel in replaced) return@forEach
      var text = f.readText(Charsets.UTF_8)
      for ((from, to) in phrases) if (text.contains(from)) { used += from; text = text.replace(from, to) }
      dest.resolve(rel).apply { parentFile.mkdirs() }.writeText(text, Charsets.UTF_8)
    }
    phrases.map { it.first }.filter { it !in used }.forEach {
      logger.warn("⚠️ عبارتِ جدولِ کامپیوتر دیگر در کدِ اندروید نیست: $it")
    }
  }
}

sourceSets {
  main {
    kotlin.srcDir(androidSources)
    kotlin.srcDir("src/shim/kotlin")
    kotlin.srcDir(generateConfig)
    resources.srcDir(layout.buildDirectory.dir("generated/res"))
  }
  test {
    kotlin.srcDir(android.resolve("app/src/test/java"))
  }
}

/*
 *  قلم‌ها، نشان و صدای بوق — از همان `res`ِ اندروید، بی کپی در مخزن.
 */
val copyRes by tasks.registering(Sync::class) {
  from(android.resolve("app/src/main/assets/characters")) { into("characters") }
  from(androidRes.resolve("font")) { into("font") }
  from(androidRes.resolve("raw")) { into("raw") }
  from(androidRes.resolve("drawable-xxxhdpi")) { into("drawable") }
  into(layout.buildDirectory.dir("generated/res/tohid"))
}
tasks.named("processResources") { dependsOn(copyRes) }

dependencies {
  //  منطقِ خالصِ مشترک با اندروید — buildِ `../core` (includeBuild در settings.gradle.kts).
  //  فایل‌هایی که به core رفته‌اند دیگر در `android-native` نیستند، پس از
  //  `androidSources` هم نمی‌آیند و دوبار کامپایل نمی‌شوند.
  implementation("ir.vil3ntec.tohid:core:1.0")
  implementation(compose.desktop.currentOs)
  //  نسخهٔ پایدار — نام‌مستعارِ `compose.material3` هنوز بتا می‌آورد
  implementation("org.jetbrains.compose.material3:material3:1.9.0")
  implementation(compose.materialIconsExtended)
  //  `LifecycleEventEffect` و `LocalLifecycleOwner` — همان API اندروید
  implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
  //  همان کلاینتِ سوکتِ زندهٔ اندروید (`LiveSocket`)
  implementation("com.squareup.okhttp3:okhttp:4.12.0")
  //  چاپگر و بارکدخوانِ بلوتوثی/سریال روی کامپیوتر — درگاهِ COM (‎android/bluetooth/Bluetooth.kt‎)
  implementation("com.fazecast:jSerialComm:2.11.0")
  //  HW-08: وب‌کمِ کامپیوتر به‌عنوانِ بارکدخوان — گرفتنِ فریم (openpnp-capture، MIT، کتابخانهٔ بومیِ ویندوز/مک/لینوکس
  //  درونِ همان jar، روی JNA) و خواندنِ بارکد از تصویر (ZXing، Apache-2.0، جاوای خالص، بی سرویسِ بیرونی)
  implementation("org.openpnp:openpnp-capture-java:0.0.28-0")
  //  SEC-01 فاز ۲ (`desk.keystore`): DPAPI ویندوز و Keychain مک با همان JNA که openpnp-capture از پیش می‌آورد —
  //  همان نسخه، فقط آشکار تا برداشتنِ وب‌کم کلیدِ رمزِ دفتر را بی‌صدا نشکند (‎desktop/keystore/‎)؛ وابستگیِ بومیِ تازه‌ای نیست
  implementation("net.java.dev.jna:jna:5.13.0")
  implementation("com.google.zxing:core:3.5.3")
  //  `org.json` روی اندروید درونِ سیستم است؛ این‌جا باید آورده شود
  implementation("org.json:json:20250517")

  testImplementation("junit:junit:4.13.2")
  //  تصمیمِ ۴-۲۵ (۳) الف (PRM-18): کتابخانهٔ رسمیِ آزمونِ صفحهٔ Compose — فقط آزمون، در برنامهٔ نصبی نیست (`PromoLinesUiTest`)
  testImplementation(compose.desktop.uiTestJUnit4)
}

java {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    freeCompilerArgs.add("-Xadd-modules=java.smartcardio")
    //  همان هشدارهای اندروید؛ این‌جا خطا نمی‌شوند
    suppressWarnings.set(true)
    optIn.addAll(
      "androidx.compose.material3.ExperimentalMaterial3Api",
      "androidx.compose.foundation.ExperimentalFoundationApi",
      "androidx.compose.foundation.layout.ExperimentalLayoutApi",
    )
  }
}

compose.desktop {
  application {
    mainClass = "ir.vil3ntec.tohid.desktop.MainKt"
    jvmArgs += listOf("-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8")
    //  PERF-DESK: رشته‌های تکراریِ دفتر (تاریخ، نامِ کالا در هر قلم، وضعیت، واحد…) یک نسخه در حافظه — دفترِ ۵۰ هزار فاکتوری
    //  ۱۸۲ ⇒ ۱۲۶ مگ heap (سنجیده، `docs/PERFORMANCE-fa.md`)؛ کارِ G1 (GC ِ پیش‌فرض) در رشتهٔ پس‌زمینهٔ خودش، نه در مکثِ GC.
    //  heap و GC همان پیش‌فرضِ JVM (G1، یک‌چهارمِ حافظهٔ کامپیوتر).
    jvmArgs += listOf("-XX:+UseStringDeduplication")
    nativeDistributions {
      //  نصابِ ویندوز Inno Setup است (‎installer/Tohid.iss‎ روی `createDistributable`)؛
      //  Msi فقط برای نسخه‌های قدیمی که خودشان را از MSI به‌روز می‌کنند
      targetFormats(TargetFormat.Msi, TargetFormat.Dmg, TargetFormat.Deb)
      packageName = "Tohid"
      packageVersion = appVersion
      //  ⚠️ لاتین: WiX (نصابِ MSI) متنِ بیرون از صفحه‌کدِ ۱۲۵۲ را نمی‌پذیرد
      //  و ساختِ نصابِ ویندوز با توضیحِ فارسی می‌شکند
      description = "KARMOD3"
      vendor = "VIL3NTEC"
      copyright = "© VIL3NTEC"
      //  ماژول‌های JDK که برنامه لازم دارد: شبکه، چاپ (javax.print در java.desktop)،
      //  رمزنگاری (TLS با EC)، و `jdk.charsets`/`jdk.localedata` برای متنِ فارسی
      //  `jdk.httpserver`: هابِ محلیِ SYN-09 (‎desktop/hub/HubServer.kt‎) — فقط با پرچم و تنظیمِ روشن گوش می‌دهد
      modules(
        "java.net.http", "java.desktop", "java.smartcardio", "java.prefs", "java.naming", "java.instrument", "java.management",
        "jdk.crypto.ec", "jdk.unsupported", "jdk.charsets", "jdk.localedata", "jdk.accessibility", "jdk.httpserver",
      )
      windows {
        menu = true
        menuGroup = "KARMOD3" //  فقط نامِ پوشهٔ منوی Start ِ MSI ِ قدیمی؛ شناسه‌ها (packageName، upgradeUuid) همان
        shortcut = true
        dirChooser = true
        perUserInstall = true
        //  ⛔ هرگز عوض نشود: ویندوز با همین شناسه می‌فهمد نسخهٔ تازه
        //  روی همان برنامه نصب می‌شود، نه کنارش.
        upgradeUuid = "6f1e0c52-7a3b-4d8e-9c1f-3b2a5d7e9f10"
        iconFile.set(project.file("icons/tohid.ico"))
      }
      macOS {
        //  نامی که کاربر در نوارِ منو و Dock می‌بیند (‎--mac-package-name‎ = CFBundleName) — «KARMOD3»، نه نامِ درونیِ «Tohid»؛
        //  نامِ بستهٔ ‎Tohid.app‎ (‎packageName‎ ِ بالا) و ‎bundleID‎ عوض نمی‌شوند
        packageName = "KARMOD3"
        dockName = "KARMOD3"
        bundleID = "ir.vil3ntec.tohid.desktop"
        iconFile.set(project.file("icons/tohid.icns"))
      }
      linux {
        iconFile.set(project.file("icons/tohid.png"))
        shortcut = true
      }
    }
  }
}

tasks.register("printVersionName") {
  doLast { println(appVersion) }
}

/**
 *  PERF-DESK: نقشهٔ CDS ِ کلاس‌های JDK برای JVM ِ همراهِ برنامه — بی آن هر بار که برنامه باز می‌شود هزاران کلاسِ JDK
 *  (AWT، Swing، شبکه…) از نو خوانده، بررسی و ساخته می‌شوند.
 *
 *  JDK ِ کامل این نقشه را دارد (`lib/server/classes.jsa`) ولی runtime ای که jlink ِ پلاگینِ Compose می‌سازد ندارد
 *  (`--generate-cds-archive` را نمی‌دهد)، پس برنامهٔ نصب‌شده تا امروز بی CDS بالا می‌آمد. این‌جا در پایانِ
 *  `createDistributable` همان لانچرِ برنامه یک بار با `-Xshare:dump` اجرا می‌شود: JVM ِ **همان runtime** نقشه را از
 *  فهرستِ کلاس‌های خودش (`lib/classlist`) می‌سازد و پیش از `main` بیرون می‌رود (برنامه اجرا نمی‌شود). نصابِ Inno
 *  (`installer/Tohid.iss`) همین پوشه را برمی‌دارد.
 *
 *  ایمن در هر شکست: نقشه ساخته نشد ⇒ هشدار و همان پوشهٔ دیروز (برنامه مثلِ پیش بی CDS باز می‌شود)؛ نقشهٔ ناجور با JVM
 *  (نسخهٔ دیگر) را JVM خودش کنار می‌گذارد (`-Xshare:auto` ِ پیش‌فرض). فقط ویندوز و لینوکس: بستهٔ مک امضا/notarize
 *  می‌شود و فایلِ افزوده پس از ساختنِ بسته امضا را می‌شکند. سنجه: `docs/PERFORMANCE-fa.md` (PERF-DESK).
 */
//  گامِ آخرِ خودِ `createDistributable` (نه کارِ جدا): هر کاری که پوشهٔ برنامه را برمی‌دارد (نصابِ Inno، dmg، deb) نقشه را هم می‌بیند
tasks.matching { it.name == "createDistributable" }.configureEach {
  val os = System.getProperty("os.name").orEmpty().lowercase()
  val windows = os.startsWith("windows")
  val wanted = windows || os.startsWith("linux")
  val appDir = layout.buildDirectory.dir("compose/binaries/main/app/Tohid")
  val logFile = layout.buildDirectory.file("cds-dump.log")
  doLast {
    if (!wanted) return@doLast
    val root = appDir.get().asFile
    val launcher = if (windows) root.resolve("Tohid.exe") else root.resolve("bin/Tohid")
    //  جای نقشه کنارِ کتابخانهٔ JVM است (ویندوز `runtime/bin/server`، لینوکس `lib/runtime/lib/server`) — پیدا می‌شود، فرض نمی‌شود
    fun archives() = root.walkTopDown().filter { it.isFile && it.name == "classes.jsa" }.toList()
    if (!launcher.isFile) { logger.warn("cdsArchive: لانچر نیست ($launcher) — بی CDS"); return@doLast }
    archives().forEach { it.setWritable(true); it.delete() }
    val pb = ProcessBuilder(launcher.absolutePath).redirectErrorStream(true).redirectOutput(logFile.get().asFile)
    //  فقط همین گزینه (JVM ِ برنامه آن را مثلِ هر JAVA_TOOL_OPTIONS می‌خواند)؛ گزینه‌های پروکسیِ ماشینِ ساخت نه
    pb.environment()["JAVA_TOOL_OPTIONS"] = "-Xshare:dump"
    val p = pb.start()
    val done = p.waitFor(180, TimeUnit.SECONDS)
    if (!done) p.destroyForcibly()
    val made = archives()
    if (made.isNotEmpty()) {
      //  JVM نقشه را فقط‌خواندنی می‌نویسد؛ نصاب و به‌روزرسانیِ بعدی باید بتوانند رویش بنویسند
      made.forEach { it.setWritable(true); logger.lifecycle("cdsArchive: ${it.length() / 1_048_576} MB ⇒ $it") }
    } else {
      logger.warn("cdsArchive: نقشه ساخته نشد (${if (done) "exit ${p.exitValue()}" else "۱۸۰ ثانیه گذشت"}؛ ${logFile.get().asFile}) — برنامه مثلِ پیش بی CDS باز می‌شود")
    }
  }
}

/**
 *  همهٔ وابستگی‌ها را پایین می‌آورد — CI پیش از ساخت صدایش می‌زند تا
 *  بستهٔ «ساختِ آفلاین» (`androidx.*` از مخزنِ گوگل) کامل باشد، حتی اگر
 *  کامپایل جایی بشکند.
 */
tasks.register("resolveDeps") {
  doLast {
    listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")
      .forEach { configurations.getByName(it).resolve() }
  }
}

/** برای اجرای مستقیم با `java -cp` (سنجشِ چشمی در CI) */
tasks.register("printRuntimeClasspath") {
  dependsOn("classes")
  doLast { println((sourceSets.main.get().runtimeClasspath).asPath) }
}

tasks.test {
  //  پوشهٔ دادهٔ جدا — آزمون هرگز به دادهٔ واقعیِ کامپیوتر دست نمی‌زند
  environment("TOHID_DATA_DIR", layout.buildDirectory.dir("test-data").get().asFile.absolutePath)
  jvmArgs("-Djava.awt.headless=true", "-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8")
  //  heap ِ آزمون: پیش‌فرضِ Gradle ۵۱۲ مگ است و جدول‌های یک‌خانه‌ایِ سرعت (DebtRows، ProductIndexes، SearchIndex،
  //  DeskAlerts، …) هر کدام آخرین دفترِ بزرگِ آزمونی را نگه می‌دارند؛ در اجرای کاملِ CI، `ScreenSpeedBenchTest` در جمع‌آوریِ
  //  زباله گیر کرد («خانه» ۷۲–۸۱ ms، تنها ۳۸ ms) — #1056. ۱٫۵ گیگ؛ سنجه‌های دستیِ دفترِ بزرگ همان متغیرِ خودشان.
  maxHeapSize = "1536m"
  //  PERF-LEDGER: سنجهٔ دستیِ دفترِ بزرگ (`BigLedgerBenchTest`، `docs/PERF-LEDGER-fa.md`) — فقط وقتی خواسته شود
  System.getenv("TOHID_BIG_LEDGER_HEAP")?.takeIf { it.isNotBlank() }?.let { maxHeapSize = it }
  System.getenv("TOHID_BIG_LEDGER")?.takeIf { it.isNotBlank() }?.let { environment("TOHID_BIG_LEDGER", it); outputs.upToDateWhen { false } }
  System.getenv("TOHID_BIG_LEDGER_CPU_ONLY")?.let { environment("TOHID_BIG_LEDGER_CPU_ONLY", it) }
  //  POS-42: سنجهٔ دستیِ اسکن و جست‌وجو با ۲۰ هزار کالا (`perf/PosSpeedBenchTest`) — `TOHID_POS_SPEED=1` یا `-Ptohid.posSpeed=1`
  (System.getenv("TOHID_POS_SPEED") ?: findProperty("tohid.posSpeed")?.toString())?.takeIf { it.isNotBlank() }?.let {
    systemProperty("tohid.posSpeed", it); outputs.upToDateWhen { false }
    if (System.getenv("TOHID_BIG_LEDGER_HEAP").isNullOrBlank()) maxHeapSize = "3g"
  }
  //  گزارشِ کشیدنِ صفحه‌ها (`shots/NewScreensRenderTest`، فقط کارِ «(گزارش)» ِ desktop-shots.yml): پوشهٔ PNG و render-report.json؛
  //  بی آن، آزمون کنار می‌رود و آزمونِ سدِ کامپیوتر هیچ صفحه‌ای نمی‌کشد
  System.getenv("TOHID_RENDER_OUT")?.takeIf { it.isNotBlank() }?.let { environment("TOHID_RENDER_OUT", it); outputs.upToDateWhen { false } }
}

//  شکستِ آزمون در CI با پیام، علت و stack (پیش‌فرضِ SHORT ِ Gradle فقط «AssertionError at X.kt:113» می‌نوشت؛
//  run 41645079134 ِ `ResumableDownloadServerTest`). فقط گزارشِ آزمون؛ در ساخت و انتشار اثری ندارد.
//  شاهدِ CI برای STATUS (RULES «CI و آزمون»): هر آزمون یک خطِ «KTEST PASS|FAIL|SKIP <کلاسِ کامل> > <نامِ آزمون>».
//  رخدادِ PASSED ِ خودِ Gradle نه: دو خط برای هر آزمون، و «ساخت نسخهٔ بومی» تا ~۶۶۰۰ آزمون دارد.
tasks.withType<Test>().configureEach {
  testLogging {
    events(TestLogEvent.FAILED, TestLogEvent.SKIPPED)
    exceptionFormat = TestExceptionFormat.FULL
    showExceptions = true
    showCauses = true
    showStackTraces = true
  }
  addTestListener(object : TestListener {
    override fun beforeSuite(suite: TestDescriptor) {}
    override fun afterSuite(suite: TestDescriptor, result: TestResult) {}
    override fun beforeTest(testDescriptor: TestDescriptor) {}
    override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {
      val r = when (result.resultType) {
        TestResult.ResultType.SUCCESS -> "PASS"
        TestResult.ResultType.FAILURE -> "FAIL"
        else -> "SKIP"
      }
      println("KTEST $r ${testDescriptor.className} > ${testDescriptor.name}")
    }
  })
}
