package ir.vil3ntec.tohid.ui.components.pos

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ir.vil3ntec.tohid.core.i18n.StrTillPay
import ir.vil3ntec.tohid.core.pay.Settlement
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.pay.*
import kotlinx.coroutines.launch

internal val chooseTerminal get() = StrTillPay.chooseTerminal
internal val reviewTerminal get() = StrTillPay.reviewTerminal

@Composable
internal fun rememberTillEcr(key: String?): TillEcr? {
  val context = LocalContext.current
  val shop = LedgerOwner.currentShop(context)
  return remember(context, shop, key) { key?.let { TillEcr(context.applicationContext, it) } }?.takeIf { it.available }
}

/** Separate from manual receipt entry. Selecting or configuring a reader never charges it. */
@Composable
internal fun EcrPicker(
  ecr: TillEcr, draft: PayFlow.Draft, cart: String, ledger: ShopData,
  validate: () -> String?, onPaid: (Settlement) -> Unit, close: () -> Unit, manual: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var terminals by remember(ecr) { mutableStateOf(ecr.terminals()) }
  var open by remember(ecr) { mutableStateOf(ecr.open()) }
  val pending = if (open) ecr.order() else null
  var selected by remember(ecr) { mutableStateOf(pending?.terminal ?: terminals.singleOrNull()) }
  var edit by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf(false) }
  var reconcile by remember { mutableStateOf(false) }
  var message by remember { mutableStateOf<String?>(null) }
  val latestDraft by rememberUpdatedState(draft)
  val latestCart by rememberUpdatedState(cart)
  val latestPaid by rememberUpdatedState(onPaid)
  val due = (HesabPaySettle.due(draft.total, draft) as? HesabPaySettle.Due.Amount)?.minor
  val back = StrTillPay.terminalBack
  Dialog(onDismissRequest = { if (!busy) close() }) {
    Surface(shape = MaterialTheme.shapes.large, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
      Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(chooseTerminal, style = MaterialTheme.typography.titleLarge)
        if (edit && ecr.owner) {
          var host by remember { mutableStateOf("") }
          var tid by remember { mutableStateOf("") }
          var mid by remember { mutableStateOf("") }
          Text(StrTillPay.terminalCompatibility)
          OutlinedTextField(host, { host = it.trim().take(255) }, label = { Text(StrTillPay.terminalHost) }, singleLine = true)
          OutlinedTextField(tid, { tid = it.trim().take(32) }, label = { Text(StrTillPay.terminalId) }, singleLine = true)
          OutlinedTextField(mid, { mid = it.trim().take(32) }, label = { Text(StrTillPay.terminalMerchant) }, singleLine = true)
          val device = GpTerminal(host, tid, mid)
          Button(enabled = !busy && device.valid() && terminals.none { it.tid == tid }, onClick = {
            busy = true
            scope.launch {
              if (ecr.configure(terminals + device)) {
                terminals = ecr.terminals()
                selected = device
                message = null
                edit = false
              } else message = StrTillPay.terminalSaveFailed
              busy = false
            }
          }) { Text(StrTillPay.terminalSave) }
        } else {
          if (due != null) Text(money(PayFlow.major(due)) + " ؋", style = MaterialTheme.typography.headlineMedium)
          terminals.forEach { device ->
            Row {
              FilterChip(selected == device, { selected = device }, label = { Text("GP PAY · " + device.tid) }, enabled = !busy && !open)
              if (ecr.owner && !open) TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                  if (ecr.configure(terminals - device)) {
                    terminals = ecr.terminals()
                    if (selected == device) selected = null
                  }
                  busy = false
                }
              }) { Text(StrTillPay.terminalRemove) }
            }
          }
          if (ecr.owner && !open && terminals.size < 12) TextButton({ edit = true }, enabled = !busy) {
            Text(StrTillPay.terminalAdd)
          }
          if (terminals.isEmpty()) Text(StrTillPay.terminalUnavailable)
          val device = selected
          if (busy) ir.vil3ntec.tohid.ui.v3.V3LiveSpinner(Modifier.size(24.dp))
          if (open && !busy && pending?.reference == null) {
            Text(reviewTerminal)
            if (pending != null && ecr.owner) {
              Text(pending.id)
              TextButton({
                if (!reconcile) reconcile = true else {
                  busy = true
                  scope.launch {
                    if (ecr.clearUnpaid(pending.id)) { open = false; message = null; reconcile = false }
                    busy = false
                  }
                }
              }) { Text(if (reconcile) StrTillPay.terminalNoDebit else StrTillPay.terminalResolve) }
            }
          } else if (device != null && due != null) {
            Button({
              if (busy) return@Button
              val error = validate()
              if (error != null) { message = error; return@Button }
              busy = true
              message = null
              scope.launch {
                val result = ecr.charge(device, draft, cart, ledger)
                open = ecr.open()
                busy = false
                when {
                  result is TillEcr.Result.Paid && ecr.available && draft == latestDraft && cart == latestCart -> {
                    close()
                    latestPaid(result.settlement)
                  }
                  result == TillEcr.Result.Offline -> message = StrTillPay.terminalOffline
                  result == TillEcr.Result.Declined -> message = StrTillPay.terminalDeclined
                  else -> message = reviewTerminal
                }
              }
            }, Modifier.fillMaxWidth(), enabled = !busy) {
              Text(if (open) StrTillPay.terminalReuse
                else StrTillPay.terminalStart)
            }
          }
          if (!open) TextButton(manual, enabled = !busy) { Text(StrTillPay.terminalManual) }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        OutlinedButton({ if (edit) edit = false else close() }, enabled = !busy) { Text(back) }
      }
    }
  }
}
