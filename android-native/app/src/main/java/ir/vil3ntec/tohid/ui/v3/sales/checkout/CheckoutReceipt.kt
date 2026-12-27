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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import ir.vil3ntec.tohid.data.invoiceLabel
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
import ir.vil3ntec.tohid.ui.v3.V3Collapse
import ir.vil3ntec.tohid.ui.v3.V3SuccessCheck
import ir.vil3ntec.tohid.ui.v3.sales.history.ReceiptCard

@Composable
internal fun ReceiptDialog(close: () -> Unit, content: @Composable () -> Unit) {
  val sheets = ir.vil3ntec.tohid.ui.v3.V3Depth.sheets
  val layer = remember { sheets.intValue + 1 }
  androidx.compose.runtime.DisposableEffect(Unit) {
    sheets.intValue++
    onDispose { sheets.intValue-- }
  }
  androidx.compose.ui.window.Dialog(onDismissRequest = close,
    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
    Box(Modifier.padding(16.dp)) {
      androidx.compose.runtime.CompositionLocalProvider(
        ir.vil3ntec.tohid.ui.v3.LocalV3Layer provides layer,
        ir.vil3ntec.tohid.ui.v3.art.LocalArtLayer provides ir.vil3ntec.tohid.ui.v3.art.LocalArtLayer.current + 1,
        content = content,
      )
    }
  }
}

/** A completed sale stays compact until the cashier opens the actual invoice. */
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
  var details by remember(sale.id) { mutableStateOf(false) }
  SaleConfirmation(sale, onPrint, onSend, onNewSale, { details = !details }, autoAdvance) {
    V3Collapse(details) { ReceiptCard(d, sale, storeName) }
  }
}

@Composable
internal fun SaleConfirmation(
  sale: Sale, onPrint: () -> Unit, onSend: (() -> Unit)?, onNewSale: () -> Unit,
  onDetails: () -> Unit, autoAdvance: Boolean = true, change: String? = null,
  content: @Composable () -> Unit = {},
) {
  val c = ir.vil3ntec.tohid.ui.theme.Shop.colors
  var reviewing by remember(sale.id) { mutableStateOf(false) }
  val advance = if (autoAdvance && !reviewing) idleReceipt(sale.id, onNewSale) else Modifier
  Surface(Modifier.widthIn(max = 364.dp).fillMaxWidth().then(advance),
    color = c.surface, contentColor = c.text, shape = RoundedCornerShape(24.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, c.border)) {
    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp).verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally) {
      V3SuccessCheck(visible = true, size = 48.dp, haptic = false)
      Spacer(Modifier.height(6.dp))
      Text(StrSale.recorded, style = MaterialTheme.typography.titleMedium, color = c.text)
      val amount = ir.vil3ntec.tohid.unitMoney(sale.finalTotal)
      val announcement = StrSale.saleRecorded(amount)
      Text("$amount ؋", color = c.text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center, modifier = Modifier.semantics {
          liveRegion = LiveRegionMode.Polite
          contentDescription = announcement
        })
      val balance = if (sale.remaining > 0) StrSale.remaining + " " + ir.vil3ntec.tohid.unitMoney(sale.remaining) + " ؋" else change
      if (!balance.isNullOrBlank()) Text(balance, color = if (sale.remaining > 0) c.warning else c.success,
        style = MaterialTheme.typography.titleSmall)
      TextButton({ reviewing = true; onDetails() }, contentPadding = PaddingValues(horizontal = 8.dp)) {
        Text(sale.invoiceLabel()?.let { StrSale.saleInvoiceNo(it) } ?: StrSale.viewInvoice, color = c.muted,
          style = MaterialTheme.typography.bodyMedium)
        Icon(Icons.Outlined.KeyboardArrowDown, StrSale.viewInvoice, Modifier.size(18.dp), tint = c.muted)
      }
      content()
      HorizontalDivider(color = c.border)
      Spacer(Modifier.height(8.dp))
      FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically) {
        if (onSend != null) IconButton({ reviewing = true; onSend() }) {
          Icon(Icons.Outlined.Share, StrSale.send, tint = c.primary, modifier = Modifier.size(20.dp))
        }
        TextButton({ reviewing = true; onPrint() }) {
          Icon(Icons.Outlined.Print, null, Modifier.size(18.dp))
          Spacer(Modifier.width(5.dp))
          Text(StrSale.print)
        }
        Button(onNewSale, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) { Text(StrSale.newSale) }
      }
    }
  }
}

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
