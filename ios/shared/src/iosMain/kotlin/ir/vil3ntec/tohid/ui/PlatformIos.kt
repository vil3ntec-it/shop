package ir.vil3ntec.tohid.ui

import androidx.compose.ui.graphics.toComposeImageBitmap
import java.net.toByteArray
import platform.Foundation.dataWithContentsOfFile

import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIDevice

/*
 *  جایگزینِ iOS ِ `ui/Platform.kt` (همان API؛ کامپیوتر: ‎desktop/…/ui/PlatformDesk.kt‎).
 *  انتخابِ پوشه در آیفون نیست (مثلِ اندروید)؛ پوشهٔ پشتیبانِ دیدنی `Documents/Backups` است؛ «ذخیره به‌عنوان» همان `CreateDocument` است (‎ios/IosPickers.kt‎: Files) و اشتراک برگهٔ iOS.
 */
object Platform {
  internal val tillCalculator: ir.vil3ntec.tohid.ui.screens.TillCalculator? = null
  internal fun characterImage(context: android.content.Context, asset: String): androidx.compose.ui.graphics.ImageBitmap {
    val path = requireNotNull(platform.Foundation.NSBundle.mainBundle.resourcePath) + "/characters/$asset.webp"
    val bytes = requireNotNull(platform.Foundation.NSData.dataWithContentsOfFile(path)).toByteArray()
    return org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
  }

  const val DESKTOP: Boolean = false

  /**
   *  ⛔ DATA-SAFETY: پوشهٔ «پشتیبانِ دیدنی» (`BackupMirror`) — همتای `getExternalFilesDir("Backups")` ِ اندروید:
   *  `Documents/Backups` ِ همین برنامه (در برنامهٔ Files زیرِ «On My iPhone» با `UIFileSharingEnabled` ِ ‎ios/iosApp/…/Info.plist‎،
   *  و در پشتیبانِ iCloud ِ دستگاه). پیش‌تر `null` بود ⇒ `BackupMirror.write` همیشه شکست می‌خورد و «خروجِ اجباری»
   *  (`SafeSignOut.keepForAccount`: پشتیبانِ دیدنی **و** گاوصندوقِ رمزدار) روی آیفون هرگز انجام نمی‌شد.
   */
  fun defaultBackupDir(context: android.content.Context): java.io.File? =
    NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull()?.toString()
      ?.let { java.io.File(it, "Backups") }

  fun pickFolder(start: String?): String? = null

  fun openFolder(path: String): Boolean = false

  /**
   *  اثرِ انگشتِ دستگاه برای «شناسهٔ دستگاه» ِ کدِ آفلاین — iOS: `identifierForVendor` (تا وقتی
   *  برنامه پاک نشود ثابت است؛ مثلِ ANDROID_ID با نصبِ دوباره عوض می‌شود).
   */
  fun machineFingerprint(context: android.content.Context): String =
    "ios-" + (UIDevice.currentDevice.identifierForVendor?.UUIDString ?: "unknown")

  suspend fun <T> writeBackupFile(context: android.content.Context, uri: android.net.Uri, write: suspend (() -> java.io.OutputStream) -> T): T {
    val file = java.io.File(requireNotNull(uri.path))
    val picker = ir.vil3ntec.tohid.ios.IosPickers
    return try {
      val result = ir.vil3ntec.tohid.data.TransferFile.checked(
        { java.io.FileOutputStream(file) }, { java.io.FileInputStream(file) }, write)
      check(picker.saveBackup(file)) { ir.vil3ntec.tohid.core.i18n.StrSettings.pathNotWritable }
      result
    } finally {
      picker.discardBackup(file)
    }
  }

  fun saveFile(suggestedName: String, bytes: ByteArray): String? = null

  /** OPS-02 — iOS پنجرهٔ «امن» در برابرِ عکسِ صفحه ندارد (برنامه نمی‌تواند آن را ببندد)؛ همان API بی‌اثر */
  @androidx.compose.runtime.Composable
  fun SecureWindow(on: Boolean) = Unit

  /** نوارهای سیستمِ اندروید — آیفون نوارِ وضعیت را از خودِ نما می‌گیرد */
  @androidx.compose.runtime.Composable
  fun SystemBars(dark: Boolean) = Unit

  @androidx.compose.runtime.Composable
  fun SaleNavigationBar(active: Boolean, themeDark: Boolean) = Unit
}
