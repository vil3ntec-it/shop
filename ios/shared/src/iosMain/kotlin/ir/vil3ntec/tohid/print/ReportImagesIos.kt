@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ir.vil3ntec.tohid.print

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.ReportCsv
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.*
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Photos.PHAccessLevelAddOnly
import platform.Photos.PHAssetChangeRequest
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHPhotoLibrary

private suspend fun canAddPhotos() = suspendCancellableCoroutine<Boolean> { result ->
  PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelAddOnly) { status ->
    result.resume(status == PHAuthorizationStatusAuthorized)
  }
}

// Keep the temporary PNGs until Photos has finished importing them, even on navigation.
private suspend fun importPages(pages: List<NSURL>) = suspendCoroutine<Boolean> { result ->
  PHPhotoLibrary.sharedPhotoLibrary().performChanges({
    pages.forEach { PHAssetChangeRequest.creationRequestForAssetFromImageAtFileURL(it) }
  }) { success, _ -> result.resume(success) }
}

@Composable
internal fun rememberReportImageSaver(message: (String) -> Unit): (ReportCsv.Sheet, String) -> Unit {
  val scope = rememberCoroutineScope()
  var saving by remember { mutableStateOf(false) }
  val context = LocalContext.current
  return { sheet, title ->
    if (!saving) {
      saving = true
      scope.launch {
        try {
          if (!canAddPhotos()) {
            message(StrStockDecisions.galleryDenied)
            return@launch
          }
          val count = withContext(Dispatchers.Default) {
            val out = File(context.cacheDir, NSUUID().UUIDString)
            check(out.mkdirs())
            try {
              val pages = mutableListOf<NSURL>()
              ReportPrint.images(context, sheet, title) { page, png ->
                ensureActive()
                val file = File(out, "KARMOD3-${page.toString().padStart(3, '0')}.png")
                file.writeBytes(png)
                pages.add(NSURL.fileURLWithPath(file.path))
              }
              check(pages.isNotEmpty() && importPages(pages))
              pages.size
            } finally { out.deleteRecursively() }
          }
          message(StrStockDecisions.savedPages(count))
        } catch (cancel: CancellationException) {
          throw cancel
        } catch (_: Exception) {
          message(StrStockDecisions.saveFailed)
        } finally { saving = false }
      }
    }
  }
}
