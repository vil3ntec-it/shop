package ir.vil3ntec.tohid.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.OutlinedTextField
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrPayPages
import ir.vil3ntec.tohid.core.i18n.StrReports
import ir.vil3ntec.tohid.core.i18n.StrTillPay
import ir.vil3ntec.tohid.pay.platform.ShopQrPicture
import ir.vil3ntec.tohid.pay.platform.TillQrStore
import ir.vil3ntec.tohid.ui.components.pos.ShopQrPicture as DisplayQr
import kotlinx.coroutines.launch

@Composable
internal fun LocalQrSettings(qrStore: TillQrStore) {
  val shop = qrStore.shopKey()
  key(shop) { LocalQrEditor(qrStore, shop) }
}

@Composable
private fun LocalQrEditor(qrStore: TillQrStore, shop: String) {
  val scope = rememberCoroutineScope()
  var draft by remember(shop) { mutableStateOf<ShopQrPicture.Prep.Ok?>(null) }
  var message by remember(shop) { mutableStateOf<String?>(null) }
  var busy by remember(shop) { mutableStateOf(false) }
  val saved = qrStore.saved()
  val current = saved?.image
  var editedName by remember { mutableStateOf<String?>(null) }
  val name = editedName ?: saved?.name.orEmpty()
  val preview = remember(draft) { draft?.let { ShopQrPicture.bitmap(it.jpeg) } } ?: current
  val pick = rememberShopQrCropPicker(onSelected = { draft = it; message = null; true }, onError = { message = it })
  fun save(remove: Boolean = false) {
    if (busy) return
    busy = true
    scope.launch {
      try {
        val ok = when {
          remove -> qrStore.save(shop, null)
          draft != null -> qrStore.save(shop, draft, name)
          else -> qrStore.rename(shop, name)
        }
        if (ok) {
          draft = null
          editedName = null
          message = if (remove) null else StrPayPages.localQrSaved
        } else message = StrPayPages.notDoneRetry
      } finally { busy = false }
    }
  }
  Text(StrPayPages.deviceQr, fontWeight = FontWeight.SemiBold)
  HpNote(StrPayPages.deviceQrNote)
  OutlinedTextField(value = name, onValueChange = { editedName = it.take(60) }, label = { Text(StrTillPay.qrAccountName) },
    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy)
  if (preview != null) DisplayQr(preview, Modifier.fillMaxWidth().height(156.dp))
  Button(onClick = pick, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(StrTillPay.pickQrImage) }
  if (draft != null || (saved != null && name.trim() != saved.name)) {
    Button(onClick = { save() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(StrKit.save) }
  }
  if (current != null) TextButton(onClick = { save(remove = true) }, enabled = !busy) { Text(StrPayPages.removeQr) }
  if (busy) HpNote(StrReports.loading)
  message?.let { HpNote(it) }
}
