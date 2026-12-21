package ir.vil3ntec.tohid.ui.v3.sales.checkout

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import ir.vil3ntec.tohid.ui.v3.LocalV3Foreground
import ir.vil3ntec.tohid.ui.v3.LocalV3Covered
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.data.Sale
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.V3ButtonKind
import ir.vil3ntec.tohid.ui.v3.V3Button
import ir.vil3ntec.tohid.ui.v3.V3SuccessCheck
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.sales.history.ReceiptCard

/**
 *  برگهٔ تسویه پس از ثبت: تیکِ موفقیت (لرزش را `CheckoutRoute` زده)، «فروش ثبت شد» با مبلغ،
 *  رسیدِ همان دفترِ لحظهٔ ثبت، و «چاپ» ⇐ `sales/{id}/print`، «فرستادن» (گوشی) و «فروشِ تازه».
 */
@Composable
fun CheckoutReceipt(
  d: ShopData,
  sale: Sale,
  storeName: String,
  onPrint: () -> Unit,
  onSend: (() -> Unit)?,
  onNewSale: () -> Unit,
  autoAdvance: Boolean = false,
) {
  val c = PhoneV3.colors
  var reviewing by remember(sale.id) { mutableStateOf(false) }
  val advance = if (autoAdvance && !reviewing) idleReceipt(sale.id, onNewSale) else Modifier
  Column(Modifier.fillMaxWidth().then(advance)) {
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
      V3SuccessCheck(visible = true, haptic = false)
      Spacer(Modifier.height(10.dp))
      Text(
        StrSale.saleRecorded(ir.vil3ntec.tohid.money(sale.finalTotal)),
        style = V3Type.title,
        color = c.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
      )
      Spacer(Modifier.height(16.dp))
      ReceiptCard(d, sale, storeName)
      Spacer(Modifier.height(16.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      V3Button(StrSale.print, { reviewing = true; onPrint() }, Modifier.weight(1f), icon = Icons.Outlined.Print)
      if (onSend != null) V3Button(StrSale.send, { reviewing = true; onSend() }, Modifier.weight(1f), kind = V3ButtonKind.SECONDARY, icon = Icons.Outlined.Share)
    }
    Spacer(Modifier.height(10.dp))
    V3Button(StrSale.newSale, onNewSale, Modifier.fillMaxWidth(), kind = V3ButtonKind.NEUTRAL)
  }
}

/** Only a freshly posted sale opts in. Reading or using the receipt keeps it open. */
@Composable
internal fun idleReceipt(saleId: String, advance: () -> Unit): Modifier {
  val latest by rememberUpdatedState(advance)
  var held by remember(saleId) { mutableStateOf(false) }
  val timeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
    4_000L, containsText = true, containsControls = true,
  ) ?: 4_000L
  val visible = LocalV3Foreground.current && !LocalV3Covered.current
  LaunchedEffect(saleId, held, timeout, visible) {
    if (!held && visible) {
      delay(timeout)
      if (!held) latest()
    }
  }
  return Modifier.onPreviewKeyEvent { held = true; false }.pointerInput(saleId) {
    awaitPointerEventScope {
      while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        if (event.type == PointerEventType.Press || event.type == PointerEventType.Scroll) {
          held = true
          break
        }
      }
    }
  }
}
