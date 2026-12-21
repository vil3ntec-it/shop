package ir.vil3ntec.tohid.ui

import androidx.compose.ui.graphics.asImageBitmap

/**
 *  کدام برنامه است؟ — گوشی/تبلتِ اندروید.
 *
 *  برنامهٔ کامپیوتر همین فایل را با `ui/PlatformDesk.kt` جایگزین می‌کند
 *  (فهرستِ `replaced` در ‎desktop/build.gradle.kts‎). یک ثابت است، نه
 *  سنجشِ اندازهٔ صفحه: تبلتِ افقی هم پهن است ولی برنامهٔ لمسی است و
 *  باید دکمه‌های درشت و برگهٔ پایین داشته باشد؛ کامپیوتر ماوس و
 *  صفحه‌کلید دارد و اندازه‌ها و پنجره‌های خودش را.
 */
object Platform {
  internal val tillCalculator: ir.vil3ntec.tohid.ui.screens.TillCalculator? = null
  internal fun characterImage(context: android.content.Context, asset: String): androidx.compose.ui.graphics.ImageBitmap =
    context.assets.open("characters/$asset.webp").use { input ->
      requireNotNull(android.graphics.BitmapFactory.decodeStream(input)).asImageBitmap()
    }

  const val DESKTOP: Boolean = false

  /** پوشهٔ پیش‌فرضِ پشتیبانِ کامل — اندروید: ‎Android/data/…/files/Backups‎ (با مدیرِ فایل دیده می‌شود) */
  fun defaultBackupDir(context: android.content.Context): java.io.File? = context.getExternalFilesDir("Backups")

  /** انتخابِ پوشه — فقط کامپیوتر */
  fun pickFolder(start: String?): String? = null

  /** باز کردنِ پوشه در مدیرِ فایلِ سیستم — فقط کامپیوتر */
  fun openFolder(path: String): Boolean = false

  /**
   *  اثرِ انگشتِ همین دستگاه برای «شناسهٔ کامپیوتر»ِ کدِ آفلاین — اندروید:
   *  ‎ANDROID_ID‎ (با نصبِ دوباره عوض نمی‌شود).
   */
  @android.annotation.SuppressLint("HardwareIds")
  fun machineFingerprint(context: android.content.Context): String =
    "android-" + (android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID)
      ?: ir.vil3ntec.tohid.sync.SyncStore(context).deviceUid)

  /** ذخیرهٔ فایل با پنجرهٔ «ذخیره به‌عنوان» — فقط کامپیوتر؛ مسیرِ ذخیره‌شده یا null */
  suspend fun <T> writeBackupFile(context: android.content.Context, uri: android.net.Uri, write: suspend (() -> java.io.OutputStream) -> T): T =
    ir.vil3ntec.tohid.data.TransferFile.checked(
      { context.contentResolver.openOutputStream(uri, "wt") ?: error(ir.vil3ntec.tohid.core.i18n.StrSettings.pathNotWritable) },
      { context.contentResolver.openInputStream(uri) ?: error(ir.vil3ntec.tohid.core.i18n.StrSettings.fileNotOpened) }, write)

  fun saveFile(suggestedName: String, bytes: ByteArray): String? = null

  /**
   *  OPS-02 — تا [on] است عکسِ صفحه، ضبطِ صفحه و پیش‌نمایشِ «برنامه‌های اخیر» این پنجره را سیاه می‌بینند: عبارتِ بازیابی
   *  (`RecoveryPhraseSheet`). پیاده‌سازی در ‎ui/SecureWindowAndroid.kt‎؛ کامپیوتر و آیفون: هیچ (‎ui/PlatformDesk.kt‎، ‎ui/PlatformIos.kt‎).
   */
  @androidx.compose.runtime.Composable
  fun SecureWindow(on: Boolean) = secureWindowAndroid(on)

  /**
   *  نوارِ وضعیت و نوارِ دکمه‌های پایینِ گوشی همرنگِ برنامه: شفاف روی پس‌زمینهٔ برنامه، نشانه‌ها به تمِ **برنامه** ([dark])، نه
   *  روز/شبِ گوشی (`TohidTheme`). پیاده‌سازی در ‎ui/SystemBarsAndroid.kt‎؛ کامپیوتر و آیفون: هیچ.
   */
  @androidx.compose.runtime.Composable
  fun SystemBars(dark: Boolean) = systemBarsAndroid(dark)

  @androidx.compose.runtime.Composable
  fun SaleNavigationBar(active: Boolean, themeDark: Boolean) = saleNavigationBarAndroid(active, themeDark)
}
