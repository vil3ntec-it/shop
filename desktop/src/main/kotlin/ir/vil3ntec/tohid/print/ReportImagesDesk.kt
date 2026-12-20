package ir.vil3ntec.tohid.print

import androidx.compose.runtime.*
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.ReportCsv
import kotlinx.coroutines.*
import ir.vil3ntec.tohid.core.i18n.StrPrint
import ir.vil3ntec.tohid.ui.Platform
import java.io.File

@Composable
internal fun rememberReportImageSaver(message: (String) -> Unit): (ReportCsv.Sheet, String) -> Unit {
  val scope = rememberCoroutineScope()
  var saving by remember { mutableStateOf(false) }
  return { sheet, title ->
    if (!saving) {
      saving = true
      scope.launch {
        try {
          val parent = Platform.pickFolder(null) ?: return@launch
          val folder = withContext(Dispatchers.IO) {
            val out = File(parent, sheet.name + "-" + System.currentTimeMillis())
            check(out.mkdir())
            ReportPrint.images(sheet, title) { page, png ->
              ensureActive()
              File(out, "KARMOD3-${page.toString().padStart(3, '0')}.png").writeBytes(png)
            }
            out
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
