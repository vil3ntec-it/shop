package ir.vil3ntec.tohid.ui.components.pos

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ir.vil3ntec.tohid.core.gateway.HesabPayShop
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrPay
import ir.vil3ntec.tohid.core.i18n.StrPayPages
import ir.vil3ntec.tohid.core.pay.Settlement
import ir.vil3ntec.tohid.data.PayFlow
import ir.vil3ntec.tohid.core.nfc.Ndef
import ir.vil3ntec.tohid.core.nfc.PayTag
import ir.vil3ntec.tohid.pay.CustomerPay
import ir.vil3ntec.tohid.pay.HceSlot
import ir.vil3ntec.tohid.pay.platform.PayDevice
import ir.vil3ntec.tohid.ui.ProvideLang
import ir.vil3ntec.tohid.ui.theme.TohidTheme
import ir.vil3ntec.tohid.pay.HesabPaySettle
import ir.vil3ntec.tohid.pay.platform.HesabPayEnv

@Composable
internal fun LocalQrTender(
  env: HesabPayEnv, saleKey: String, total: Double, panel: PayPanelState, customer: String?,
  busy: Boolean, validate: () -> String?, onPaid: (Settlement) -> Unit,
) {
  val saved = env.localQr.saved() ?: return
  val image = saved.image
  val draft = panel.draft(total, customer)
  val due = (HesabPaySettle.due(total, draft) as? HesabPaySettle.Due.Amount)?.minor ?: return
  var showing by remember(saleKey, due, image) { mutableStateOf(false) }
  var error by remember(saleKey) { mutableStateOf<String?>(null) }
  TextButton(enabled = !busy, onClick = {
    error = validate()
    showing = error == null
  }) {
    ShopQrPicture(image, Modifier.size(56.dp))
    Text(saved.name.ifBlank { StrPayPages.deviceQr })
  }
  if (!showing) error?.let { Text(it) }
  if (!showing) return
  val ref = HesabPayShop.invoiceRef(saleKey)
  val customerScreen = remember(saved, due) { CustomerPay.View(due, saved.payload, CustomerPay.Stage.WAITING, image, saved.name) }
  val tag = remember(saved, due, ref) {
    saved.payload.takeIf(Ndef::linkOk)?.let { PayTag.file(it, PayTag.Info(due, ref, env.storeName(), "")) }
  }
  DisposableEffect(customerScreen, tag) {
    CustomerPay.view.value = customerScreen
    HceSlot.ndef = tag
    onDispose { CustomerPay.view.value = null; HceSlot.ndef = null }
  }
  PayDevice.HceForeground(active = tag != null)
  PayDevice.CustomerScreen(active = true) {
    TohidTheme { ProvideLang { CustomerPayScreen(env.storeName(), customerScreen) } }
  }
  Dialog(onDismissRequest = { showing = false }) {
    Surface(shape = MaterialTheme.shapes.large) {
      Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(saved.name.ifBlank { StrPayPages.deviceQr }, style = MaterialTheme.typography.titleMedium)
        Text("${amountText(due)} ؋", style = MaterialTheme.typography.headlineMedium)
        ShopQrPicture(image, Modifier.fillMaxWidth().weight(1f))
        error?.let { Text(it) }
        Button(enabled = !busy, onClick = {
          error = validate()
          if (error == null) {
            when (val result = HesabPaySettle.settleSimple(total, draft, HesabPayShop.invoiceRef(saleKey))) {
              is PayFlow.Outcome.Bad -> error = PayFlow.message(result.problem)
              is PayFlow.Outcome.Ok -> { showing = false; onPaid(result.value) }
            }
          }
        }, modifier = Modifier.fillMaxWidth()) { Text(StrPay.moneyArrived) }
        TextButton(onClick = { showing = false }) { Text(Str.close) }
      }
    }
  }
}
