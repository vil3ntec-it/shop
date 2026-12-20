package ir.vil3ntec.tohid.print

import androidx.compose.runtime.*
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.ReportCsv
import kotlinx.coroutines.*
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.ios.IosUi
import java.io.File
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.UIKit.UIActivityViewController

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
          val urls = withContext(Dispatchers.Default) {
            val out = File(context.cacheDir, NSUUID().UUIDString)
            check(out.mkdirs())
            val pages = mutableListOf<NSURL>()
            ReportPrint.images(context, sheet, title) { page, png ->
              ensureActive()
              val file = File(out, "${sheet.name}-${page.toString().padStart(3, '0')}.png")
              file.writeBytes(png)
              pages.add(NSURL.fileURLWithPath(file.path))
            }
            pages
          }
          IosUi.present(UIActivityViewController(activityItems = urls, applicationActivities = null))
        } catch (cancel: CancellationException) {
          throw cancel
        } catch (_: Exception) {
          message(StrStockDecisions.saveFailed)
        } finally { saving = false }
      }
    }
  }
}
