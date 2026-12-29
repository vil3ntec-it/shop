package ir.vil3ntec.tohid.print

import androidx.compose.runtime.*
import ir.vil3ntec.tohid.core.i18n.StrPrint
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.ReportCsv
import java.io.File
import kotlinx.coroutines.*

internal suspend fun saveReportPictures(pictures: File, sheet: ReportCsv.Sheet, title: String): File {
  val current = currentCoroutineContext()
  val folder = File(pictures, "KARMOD3")
  check(folder.isDirectory || folder.mkdirs())
  val out = File(folder, "KARMOD3-${System.currentTimeMillis()}")
  check(out.mkdir())
  var count = 0
  try {
    ReportPrint.images(sheet, title) { page, png ->
      current.ensureActive()
      val target = File(out, "KARMOD3-${page.toString().padStart(3, '0')}.png")
      try {
        target.writeBytes(png)
        count++
      } catch (e: Exception) {
        target.delete()
        throw e
      }
    }
    check(count > 0)
    return out
  } finally { if (count == 0) out.delete() }
}

@Composable
internal fun rememberReportImageSaver(message: (String) -> Unit): (ReportCsv.Sheet, String) -> Unit {
  val scope = rememberCoroutineScope()
  var saving by remember { mutableStateOf(false) }
  return { sheet, title ->
    if (!saving) {
      saving = true
      scope.launch {
        try {
          val folder = withContext(Dispatchers.IO) {
            saveReportPictures(File(System.getProperty("user.home"), "Pictures"), sheet, title)
          }
          message(StrPrint.savedAt(folder.absolutePath))
        } catch (cancel: CancellationException) {
          throw cancel
        } catch (_: Exception) {
          message(StrStockDecisions.saveFailed)
        } finally { saving = false }
      }
    }
  }
}
