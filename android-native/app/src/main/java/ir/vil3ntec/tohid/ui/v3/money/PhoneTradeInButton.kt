package ir.vil3ntec.tohid.ui.v3.money

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import ir.vil3ntec.tohid.core.i18n.StrBusiness
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3TextField
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
internal fun PhoneTradeInButton(store: ShopStore, customer: String, notify: (String) -> Unit) {
  val ctx = LocalContext.current
  val shop = LedgerOwner.currentShop(ctx)
  if (BusinessDesks.type(ctx) != "mobile" || ShopRole.current(ctx) != ShopRole.OWNER || !GiftCardPref.on(ctx)) return
  var open by rememberSaveable(shop, customer) { mutableStateOf(false) }
  TextButton(onClick = { open = true }) { Text(StrBusiness.tradeIn) }
  if (!open) return
  val key = rememberSaveable(shop, customer) { UUID.randomUUID().toString() }
  var model by rememberSaveable { mutableStateOf("") }
  var imei by rememberSaveable { mutableStateOf("") }
  var cost by rememberSaveable { mutableStateOf("") }
  var price by rememberSaveable { mutableStateOf("") }
  var error by remember { mutableStateOf("") }
  var saving by remember { mutableStateOf(false) }
  val focus = LocalFocusManager.current
  val scope = rememberCoroutineScope()
  fun minor(value: String): Long = BusinessProducts.digits(value).replace('٫', '.').takeIf {
    it.matches(Regex("[0-9]{1,9}(?:[.][0-9]{1,2})?"))
  }?.let { it.substringBefore('.').toLong() * 100 + it.substringAfter('.', "").padEnd(2, '0').toLong() } ?: 0L
  AlertDialog(onDismissRequest = { if (!saving) open = false }, title = { Text(StrBusiness.tradeIn) }, text = {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      Text(StrBusiness.tradeHint)
      V3TextField(model, { model = it.take(80) }, StrBusiness.phoneModel, onImeAction = { focus.moveFocus(FocusDirection.Next) })
      V3TextField(imei, { imei = it.take(15) }, "IMEI", kind = V3FieldKind.NUMBER, onImeAction = { focus.moveFocus(FocusDirection.Next) })
      V3TextField(cost, { cost = it }, StrBusiness.tradeValue, kind = V3FieldKind.MONEY, onImeAction = { focus.moveFocus(FocusDirection.Next) })
      V3TextField(price, { price = it }, StrBusiness.resale, kind = V3FieldKind.MONEY, onImeAction = { focus.clearFocus() })
      if (error.isNotEmpty()) Text(error)
    }
  }, dismissButton = { TextButton(enabled = !saving, onClick = { open = false }) { Text(StrBusiness.back) } },
    confirmButton = { TextButton(enabled = !saving && model.isNotBlank() && imei.isNotBlank() && cost.isNotBlank() && price.isNotBlank(), onClick = {
      val offer = PhoneTradeIn.Offer(customer, model, imei, minor(cost), minor(price))
      saving = true
      scope.launch {
        var problem: String? = null
        var duplicate = false
        try {
          val saved = store.update(checkRole = true) { current ->
            if (LedgerOwner.currentShop(ctx) != shop || ShopRole.current(ctx) != ShopRole.OWNER || !GiftCardPref.on(ctx)) return@update null
            when (val result = PhoneTradeIn.record(current, key, offer, ir.vil3ntec.tohid.todayIso(),
              System.currentTimeMillis(), LedgerOwner.currentUser(ctx))) {
              is WarehouseEngine.Result.Failed -> { problem = result.message; null }
              is WarehouseEngine.Result.Ok -> { duplicate = result.data === current; result.data.takeUnless { duplicate } }
            }
          }
          if (saved == true || duplicate) { open = false; notify(StrBusiness.received) }
          else error = problem ?: StrBusiness.saveFailed
        } finally { saving = false }
      }
    }) { Text(StrBusiness.record) } })
}
