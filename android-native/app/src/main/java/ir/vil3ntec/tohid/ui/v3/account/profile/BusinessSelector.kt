package ir.vil3ntec.tohid.ui.v3.account.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.data.BusinessDesks
import ir.vil3ntec.tohid.data.LedgerOwner
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.ui.v3.account.AccountSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
internal fun BusinessSelector(store: ShopStore) {
  val context = LocalContext.current
  val user = LedgerOwner.currentUser(context)
  if (user.isBlank() || store.training) return
  var book by remember(user) { mutableStateOf(BusinessDesks.cached(context)) }
  LaunchedEffect(user) {
    if (Backend.isOnline(context)) try { book = BusinessDesks.refresh(context) }
    catch (e: CancellationException) { throw e } catch (_: Exception) { /* Offline catalog */ }
  }
  if (!book.enabled && book.workspaces.none { ir.vil3ntec.tohid.core.server.DataPartition.isAdditionalBusiness(it.id) }) return
  var opened by remember { mutableStateOf(false) }
  var creating by remember { mutableStateOf(false) }
  var name by rememberSaveable { mutableStateOf("") }
  var type by rememberSaveable { mutableStateOf("retail") }
  val requestId = rememberSaveable(name, type) { UUID.randomUUID().toString() }
  val scope = rememberCoroutineScope()
  var busy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf("") }
  val selected = LedgerOwner.currentShop(context)
  val labels = linkedMapOf("retail" to "دکان معمولی", "wholesale" to "عمده‌فروشی", "mobile" to "موبایل‌فروشی", "auto_parts" to "قطعات موتر")
  fun open(id: String) {
    busy = true
    scope.launch {
      try {
        BusinessDesks.open(context, store, id)
        opened = false
        AccountSession.changed()
      } catch (e: CancellationException) { throw e }
      catch (_: Exception) { error = "تغییر محیط کامل نشد. دکان فعال را بررسی کنید." }
      finally { busy = false }
    }
  }
  TextButton(onClick = { error = ""; opened = true }) { Text("کسب‌وکارهای من") }
  if (!opened) return
  AlertDialog(
    onDismissRequest = { if (!busy) opened = false },
    title = { Text(if (creating) "کسب‌وکار تازه" else "انتخاب کسب‌وکار") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        if (creating) {
          OutlinedTextField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text("نام کسب‌وکار") })
          labels.forEach { (key,label) -> TextButton(onClick = { type = key }, enabled = !busy) { Text(if (type == key) "✓  "+label else label) } }
          Text("اشتراک این دکان جداگانه است.")
        } else {
          book.workspaces.filter { it.role != "courier" }.forEach { desk ->
            TextButton(onClick = { open(desk.id) }, enabled = !busy && desk.id != selected) {
              Text((if (desk.id == selected) "✓  " else "") + desk.name + " · " + (labels[desk.businessType] ?: desk.businessType))
            }
          }
        }
        if (error.isNotEmpty()) Text(error)
      }
    },
    confirmButton = {
      if (creating) TextButton(enabled = !busy && name.isNotBlank(), onClick = {
        busy = true
        scope.launch {
          try {
            BusinessDesks.create(context, name.trim(), type, requestId)
            book = BusinessDesks.cached(context)
            creating = false
            name = ""
            error = ""
          } catch (e: CancellationException) { throw e }
          catch (_: Exception) { error = "ساخت کسب‌وکار تأیید نشد. پس از اتصال دوباره تلاش کنید." }
          finally { busy = false }
        }
      }) { Text("ساخت") }
      else if (book.enabled && book.workspaces.any { it.id == selected && it.role == "owner" })
        TextButton(onClick = { error = ""; creating = true }, enabled = !busy) { Text("کسب‌وکار تازه") }
    },
    dismissButton = { TextButton(enabled = !busy, onClick = { if (creating) creating = false else opened = false }) { Text("بازگشت") } },
  )
}
