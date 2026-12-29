package ir.vil3ntec.tohid.print

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.ReportCsv
import java.io.File
import kotlinx.coroutines.*

/** One PNG at a time. A failed page must never leave a broken image in Gallery. */
@Suppress("DEPRECATION")
internal fun saveGalleryPage(context: Context, name: String, png: ByteArray) {
  val resolver = context.contentResolver
  val values = ContentValues().apply {
    put(MediaStore.Images.Media.DISPLAY_NAME, name)
    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
    if (Build.VERSION.SDK_INT >= 29) {
      put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/KARMOD3")
      put(MediaStore.Images.Media.IS_PENDING, 1)
    } else {
      val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "KARMOD3")
      check(dir.isDirectory || dir.mkdirs())
      val file = File(dir, name)
      check(!file.exists())
      put(MediaStore.Images.Media.DATA, file.absolutePath)
    }
  }
  val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
  try {
    checkNotNull(resolver.openOutputStream(uri)).use { it.write(png) }
    if (Build.VERSION.SDK_INT >= 29) {
      val publish = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
      check(resolver.update(uri, publish, null, null) == 1)
    }
  } catch (failure: Throwable) {
    runCatching { resolver.delete(uri, null, null) }
    throw failure
  }
}

@Suppress("DEPRECATION")
@Composable
internal fun rememberReportImageSaver(message: (String) -> Unit): (ReportCsv.Sheet, String) -> Unit {
  val scope = rememberCoroutineScope()
  val context = LocalContext.current.applicationContext
  var saving by remember { mutableStateOf(false) }
  var pending by remember { mutableStateOf<Pair<ReportCsv.Sheet, String>?>(null) }
  fun save(sheet: ReportCsv.Sheet, title: String) {
    saving = true
    scope.launch {
      try {
        val count = withContext(Dispatchers.IO) {
          var pages = 0
          val prefix = "KARMOD3-${System.currentTimeMillis()}"
          ReportPrint.images(context, sheet, title) { page, png ->
            ensureActive()
            saveGalleryPage(context, "$prefix-${page.toString().padStart(3, '0')}.png", png)
            pages++
          }
          pages
        }
        check(count > 0)
        message(StrStockDecisions.savedPages(count))
      } catch (cancel: CancellationException) {
        throw cancel
      } catch (_: Exception) {
        message(StrStockDecisions.saveFailed)
      } finally { saving = false }
    }
  }
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    val job = pending
    pending = null
    if (!granted) message(StrStockDecisions.galleryDenied)
    else if (job != null) save(job.first, job.second)
    else message(StrStockDecisions.saveFailed)
  }
  return { sheet, title ->
    if (!saving && pending == null) {
      if (Build.VERSION.SDK_INT >= 29 ||
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
        save(sheet, title)
      } else {
        pending = sheet to title
        try { permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) } catch (_: Exception) {
          pending = null
          message(StrStockDecisions.saveFailed)
        }
      }
    }
  }
}
