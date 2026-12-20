package ir.vil3ntec.tohid.print

import androidx.compose.runtime.*
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.ReportCsv
import kotlinx.coroutines.*
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext

/** One system folder selection for the entire report. No storage permission or retained URI. */
@Composable
internal fun rememberReportImageSaver(message: (String) -> Unit): (ReportCsv.Sheet, String) -> Unit {
  val scope = rememberCoroutineScope()
  var saving by remember { mutableStateOf(false) }
  val context = LocalContext.current
  var pending by remember { mutableStateOf<Pair<ReportCsv.Sheet, String>?>(null) }
  val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    val job = pending
    pending = null
    if (uri == null) return@rememberLauncherForActivityResult
    if (job == null) {
      message(StrStockDecisions.saveFailed)
      return@rememberLauncherForActivityResult
    }
    saving = true
    scope.launch {
      try {
        val count = withContext(Dispatchers.IO) {
          val parent = DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
          val resolver = context.contentResolver
          var pages = 0
          val prefix = job.first.name + "-" + System.currentTimeMillis()
          ReportPrint.images(context, job.first, job.second) { page, png ->
            ensureActive()
            val name = "$prefix-${page.toString().padStart(3, '0')}.png"
            val target = checkNotNull(DocumentsContract.createDocument(resolver, parent, "image/png", name))
            try {
              checkNotNull(resolver.openOutputStream(target)).use { it.write(png) }
              pages++
            } catch (error: Exception) {
              runCatching { DocumentsContract.deleteDocument(resolver, target) }
              throw error
            }
          }
          pages
        }
        message(StrStockDecisions.savedPages(count))
      } catch (cancel: CancellationException) {
        throw cancel
      } catch (_: Exception) {
        message(StrStockDecisions.saveFailed)
      } finally { saving = false }
    }
  }
  return { sheet, title ->
    if (!saving && pending == null) {
      pending = sheet to title
      try { folder.launch(null) } catch (_: Exception) {
        pending = null
        message(StrStockDecisions.saveFailed)
      }
    }
  }
}
