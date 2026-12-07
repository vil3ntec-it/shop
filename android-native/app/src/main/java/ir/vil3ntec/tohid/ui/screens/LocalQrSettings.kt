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
import ir.vil3ntec.tohid.core.i18n.StrGoods
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrPayPages
import ir.vil3ntec.tohid.core.i18n.StrReports
import ir.vil3ntec.tohid.core.i18n.StrTillPay
import ir.vil3ntec.tohid.pay.platform.ShopQrPicture
import ir.vil3ntec.tohid.pay.platform.TillQrStore
import ir.vil3ntec.tohid.ui.components.pos.ShopQrPicture as DisplayQr
import kotlinx.coroutines.launch

@Composable
internal fun LocalQrSettings(store: TillQrStore) {
  val shop = store.shopKey()
  val scope = rememberCoroutineScope()
  var draft by remember(shop) { mutableStateOf<ShopQrPicture.Prep.Ok?>(null) }
  var message by remember(shop) { mutableStateOf<String?>(null) }
  var busy by remember(shop) { mutableStateOf(false) }
  val current = store.saved()?.image
  val preview = remember(draft) { draft?.let { ShopQrPicture.bitmap(it.jpeg) } } ?: current
  val pick = ShopQrPicture.picker { bytes ->
    if (bytes == null) message = StrGoods.notImage else scope.launch {
      busy = true
      try {
        draft = null
        when (val image = ShopQrPicture.prepare(bytes)) {
          is ShopQrPicture.Prep.Ok -> { draft = image; message = null }
          ShopQrPicture.Prep.TooBig -> message = StrGoods.imageTooBig
          ShopQrPicture.Prep.NotImage -> message = StrGoods.notImage
          ShopQrPicture.Prep.NoQr -> message = StrTillPay.qrImageNoQr
        }
      } finally { busy = false }
    }
  }
  fun save(image: ShopQrPicture.Prep.Ok?) {
    if (busy) return
    busy = true
    scope.launch {
      try {
        if (store.save(shop, image)) {
          draft = null
          message = if (image != null) StrPayPages.localQrSaved else null
        } else message = StrPayPages.notDoneRetry
      } finally { busy = false }
    }
  }
  Text(StrPayPages.deviceQr, fontWeight = FontWeight.SemiBold)
  HpNote(StrPayPages.deviceQrNote)
  if (preview != null) DisplayQr(preview, Modifier.fillMaxWidth().height(156.dp))
  Button(onClick = pick, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(StrTillPay.pickQrImage) }
  draft?.let { image -> Button(onClick = { save(image) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(StrKit.save) } }
  if (current != null) TextButton(onClick = { save(null) }, enabled = !busy) { Text(StrPayPages.removeQr) }
  if (busy) HpNote(StrReports.loading)
  message?.let { HpNote(it) }
}
