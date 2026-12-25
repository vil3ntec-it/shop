package ir.vil3ntec.tohid.ui.v3.account.profile

import ir.vil3ntec.tohid.core.i18n.StrBusiness
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.ImageBitmap
import ir.vil3ntec.tohid.ui.Platform
import ir.vil3ntec.tohid.ui.v3.*
import ir.vil3ntec.tohid.ui.v3.nav.V3PageFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Store
import ir.vil3ntec.tohid.ui.v3.V3NavRow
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
internal fun BusinessSelectorRow(onOpen: () -> Unit) {
  Spacer(Modifier.height(8.dp))
  V3Card(padding = PaddingValues(vertical = 4.dp)) {
    V3NavRow(StrBusiness.mine, Icons.Outlined.Store, hue = null, onClick = onOpen)
  }
}

@Composable
internal fun BusinessPage(store: ShopStore, maintenance: Boolean = false, back: () -> Unit) {
  val context = LocalContext.current
  val user = LedgerOwner.currentUser(context)
  if (store.training) return
  val revision by BusinessDesks.catalogRevision.collectAsState()
  val book = remember(user, revision) { BusinessDesks.cached(context) }
  var refreshAttempt by remember(user) { mutableStateOf(0) }
  var reachable by remember(user) { mutableStateOf(false) }
  var checking by remember(user) { mutableStateOf(user.isNotBlank()) }
  LaunchedEffect(user, refreshAttempt) {
    if (user.isBlank()) return@LaunchedEffect
    checking = true
    reachable = false
    if (Backend.isOnline(context)) try {
      BusinessDesks.refresh(context)
      reachable = true
    } catch (e: CancellationException) { throw e }
    catch (_: Exception) { /* Keep using the cached list. */ }
    checking = false
  }
  var guide by rememberSaveable(user) { mutableStateOf(false) }
  var creating by rememberSaveable(user) { mutableStateOf(false) }
  var name by rememberSaveable { mutableStateOf("") }
  var type by rememberSaveable { mutableStateOf("retail") }
  val requestId = rememberSaveable(name, type) { UUID.randomUUID().toString() }
  val scope = rememberCoroutineScope()
  var busy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf("") }
  val selected = LedgerOwner.currentShop(context)
  val labels = book.labels()
  val choices = labels.filterKeys { key -> book.visibleTypes?.contains(key) ?: book.workspaces.any { it.businessType == key } }
  LaunchedEffect(choices.keys, creating) { if (!creating && type !in choices) type = choices.keys.firstOrNull().orEmpty() }
  val desks = book.workspaces.filter { it.role == "owner" && it.businessType in choices && it.id !in book.unavailableIds }
  val canCreate = reachable && book.enabled && book.canCreate != false &&
    (desks.any { it.id == selected } || (maintenance && book.canCreate == true))
  var expanded by rememberSaveable(user) { mutableStateOf<String?>(null) }
  suspend fun switchDesk(id: String) {
    BusinessDesks.open(context, store, id)
    back()
    AccountSession.changed()
  }
  fun open(id: String) {
    if (busy || id == selected) return
    error = ""
    busy = true
    scope.launch {
      try {
        switchDesk(id)
      } catch (e: CancellationException) { throw e }
      catch (_: Exception) { error = StrBusiness.switchFailed }
      finally { busy = false }
    }
  }
  fun navigateBack() {
    if (busy) return
    error = ""
    if (creating) creating = false else if (guide) { guide = false; expanded = null } else back()
  }
  androidx.activity.compose.BackHandler(enabled = creating || guide || busy, onBack = ::navigateBack)
  V3PageFrame(if (creating) StrBusiness.newDesk else if (guide) StrBusiness.selectType else StrBusiness.choose, if (maintenance && !guide && !creating) null else ::navigateBack) {
    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().align(Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (maintenance && !guide && !creating) {
          Text(StrBusiness.maintenance)
          TextButton(enabled = !busy && !checking, onClick = { refreshAttempt++ }) { Text(StrBusiness.refresh) }
        }
        if (guide && !creating) {
          val blocked = when {
            checking -> null
            !reachable -> StrBusiness.offlineNew
            !book.enabled -> StrBusiness.creationUnavailable
            !canCreate -> StrBusiness.ownerOnly
            else -> null
          }
          if (blocked != null && choices.keys.any { key -> desks.none { it.businessType == key } }) Text(blocked)
          choices.forEach { (key, label) ->
            val matches = desks.filter { it.businessType == key }
            val current = matches.any { it.id == selected }
            val hint = when {
              matches.size > 1 -> StrBusiness.choose
              current -> StrBusiness.currentDesk
              matches.size == 1 -> matches.single().name
              !checking && canCreate -> StrBusiness.newDesk
              else -> null
            }
            val selectable = matches.size > 1 || (!current && (matches.isNotEmpty() || canCreate))
            BusinessTypeCard(key, label, current, hint, if (busy || !selectable) null else ({
              error = ""
              when (matches.size) {
                0 -> { type = key; creating = true }
                1 -> open(matches.single().id)
                else -> expanded = if (expanded == key) null else key
              }
            }))
            if (matches.size > 1 && expanded == key) {
              matches.forEach { desk -> DeskRow(desk, labels[desk.businessType], selected, busy, ::open) }
            }
          }
          if (choices.isEmpty() && !checking) Text(StrBusiness.maintenance)
          if ((!reachable && !checking) || choices.isEmpty()) {
            TextButton(onClick = { refreshAttempt++ }, enabled = !busy && !checking) { Text(StrBusiness.refresh) }
          }
          if (error.isNotEmpty()) Text(error)
          return@Column
        }
        if (creating) {
          OutlinedTextField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text(StrBusiness.name) })
          choices.forEach { (key, label) ->
            BusinessTypeCard(key, label, key == type) { if (!busy) type = key }
          }
          Text(StrBusiness.subscription)
        } else {
          if (!maintenance && selected !in book.unavailableIds && book.workspaces.none { it.id == selected && it.role == "owner" }) {
            val name = context.getSharedPreferences("tohid", android.content.Context.MODE_PRIVATE)
              .getString("store_name", "").orEmpty().ifBlank { StrBusiness.currentDesk }
            Text("✓  " + name)
          }
          desks.forEach { desk -> DeskRow(desk, labels[desk.businessType], selected, busy, ::open) }
        }
        if (!creating && !reachable && !checking) {
          Text(StrBusiness.offlineDesks)
          TextButton(onClick = { refreshAttempt++ }, enabled = !busy) { Text(StrBusiness.refresh) }
        } else if (!creating && reachable && !book.enabled) {
          Text(StrBusiness.creationUnavailable)
        }
        if (!creating && choices.isNotEmpty()) TextButton(onClick = { error = ""; guide = true }, enabled = !busy) { Text(StrBusiness.selectType) }
        if (error.isNotEmpty()) Text(error)

      if (creating) TextButton(enabled = canCreate && !busy && name.isNotBlank() && type in choices, onClick = {
        busy = true
        scope.launch {
          try {
            val created = BusinessDesks.create(context, name.trim(), type, requestId)
            creating = false
            guide = false
            name = ""
            error = ""
            try {
              switchDesk(created.id)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = StrBusiness.createdNotOpened }
          } catch (e: CancellationException) { throw e }
          catch (_: Exception) { error = StrBusiness.createFailed }
          finally { busy = false }
        }
      }) { Text(StrBusiness.create) }
      else if (choices.isNotEmpty() && canCreate)
        TextButton(onClick = { error = ""; creating = true }, enabled = !busy) { Text(StrBusiness.newDesk) }
    }
  }
}

@Composable
private fun DeskRow(desk: ir.vil3ntec.tohid.data.BusinessDesk, label: String?, selected: String, busy: Boolean, open: (String) -> Unit) {
  V3Card(padding = PaddingValues(vertical = 4.dp)) {
    V3NavRow(desk.name, Icons.Outlined.Store, hue = null, help = label,
      selected = desk.id == selected, chevron = desk.id != selected,
      onClick = if (busy || desk.id == selected) null else ({ open(desk.id) }))
  }
}

@Composable
private fun BusinessTypeCard(type: String, label: String, selected: Boolean, hint: String? = null, choose: (() -> Unit)?) {
  val context = LocalContext.current
  val profile = ir.vil3ntec.tohid.data.BusinessProfile.of(type)
  val asset = profile.scene
  val picture by produceState<ImageBitmap?>(null, asset) {
    value = withContext(Dispatchers.Default) { Platform.characterImage(context, asset + "-still") }
  }
  V3Card(modifier = Modifier.fillMaxWidth().then(if (choose == null) Modifier else Modifier.clickable(onClick = choose)), padding = PaddingValues(12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.size(72.dp, 54.dp)) { picture?.let { Image(it, null, Modifier.fillMaxSize()) } }
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Text(if (selected) "✓  " + label else label, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        Text(profile.description, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
        if (hint != null) Text(hint, style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
          color = if (choose != null) androidx.compose.material3.MaterialTheme.colorScheme.primary else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}
