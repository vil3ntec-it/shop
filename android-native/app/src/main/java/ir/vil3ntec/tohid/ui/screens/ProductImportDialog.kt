package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.ui.components.common.ShopAlertDialog
import ir.vil3ntec.tohid.ui.components.common.ShopButton
import ir.vil3ntec.tohid.ui.components.common.ShopTextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import ir.vil3ntec.tohid.ui.v3.V3LiveSpinner
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrCatalogPages
import ir.vil3ntec.tohid.core.i18n.StrReach
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.core.product.ProductImportPlan.Status
import ir.vil3ntec.tohid.data.AuditEntry
import ir.vil3ntec.tohid.data.ProductImport
import ir.vil3ntec.tohid.data.ContactImport
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopRole
import ir.vil3ntec.tohid.data.WarehouseEngine
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.plain
import ir.vil3ntec.tohid.ui.components.common.PillTone
import ir.vil3ntec.tohid.ui.components.common.StatusPill
import ir.vil3ntec.tohid.ui.theme.Shop

/**
 *  ورودِ کالا از Excel/CSV با پیش‌نمایش — PRD-20، فقط با `ShopPolicy.productTools` (گوشی و کامپیوتر).
 *
 *  همهٔ سنجش در `ProductImportPlan` ِ core؛ این‌جا فقط شمارها، فهرست‌ها و دو تیک:
 *  • «کالاهای موجود را هم به‌روز کن» (پیش‌فرض خاموش؛ برای شاگرد نیست) — بی آن هیچ کالای موجودی دست نمی‌خورد.
 *  • «تغییرها را دیدم» — به‌روزرسانی بی آن ثبت نمی‌شود.
 *  ردیف‌های رد با دلیل، و «فایلِ ردیف‌های رد» (xlsx) برای اصلاح و تلاشِ دوباره. ثبت یک بار: دکمه پس از زدن
 *  خاموش می‌شود و موتور هم پیش‌نمایشِ کهنه را رد می‌کند (`WarehouseEngine.importProducts`).
 */
@Composable
fun ProductImportDialog(
  d: ShopData,
  file: ProductImport.Picked,
  onDismiss: () -> Unit,
  onErrorReport: (ByteArray, String) -> Unit,
  onDone: suspend (WarehouseEngine.Result) -> Unit,
) {
  if (ContactImport.matches(file.rows)) {
    ContactImportDialog(d, file, onDismiss, onDone)
    return
  }
  val c = Shop.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val current = androidx.compose.runtime.rememberUpdatedState(d)
  val me = remember { runCatching { ir.vil3ntec.tohid.sync.SyncStore(context).accountName }.getOrDefault("").trim() }
  val staff = remember { ShopRole.current(context) == ShopRole.STAFF }
  var update by remember { mutableStateOf(false) }
  val plan = remember(d, file, update) { ProductImport.planOf(d, file.rows, update) }
  var ack by remember(plan) { mutableStateOf(false) }
  var busy by remember { mutableStateOf(false) }
  val previous = remember(d, plan.fingerprint) { ProductImport.previous(d, plan.fingerprint) }

  val fresh = plan.count(Status.NEW)
  val updates = plan.count(Status.UPDATE)
  val kept = plan.count(Status.KEPT)
  val errors = plan.rows.filter { it.status == Status.ERROR }
  val ready = !busy && plan.problem == null && plan.writes > 0 && (updates == 0 || ack)

  ShopAlertDialog(
    onDismissRequest = { if (!busy) onDismiss() },
    containerColor = c.surfaceSolid,
    title = { Text(StrStock.importTitle, color = c.text) },
    text = {
      Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
        Text(file.name, style = MaterialTheme.typography.labelSmall, color = c.muted)
        Spacer(Modifier.height(6.dp))
        plan.problem?.let { Line(it, c.danger); return@Column }

        previous?.let { p ->
          Line(StrCatalogPages.alreadyImported(formatDate(p.date)), c.warning)
          Spacer(Modifier.height(4.dp))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          StatusPill(StrCatalogPages.freshN(plain(fresh)), PillTone.SUCCESS)
          if (updates > 0) StatusPill(StrCatalogPages.updatedN(plain(updates)), PillTone.INFO)
          if (kept > 0) StatusPill(StrCatalogPages.keptN(plain(kept)), PillTone.WARNING)
          val same = plan.count(Status.SAME)
          if (same > 0) StatusPill(StrCatalogPages.sameN(plain(same)), PillTone.NEUTRAL)
          if (errors.isNotEmpty()) StatusPill(StrCatalogPages.rejectedN(plain(errors.size)), PillTone.DANGER)
        }
        if (plan.ignored.isNotEmpty()) {
          Spacer(Modifier.height(4.dp))
          Line(StrCatalogPages.ignoredCols(plan.ignored.joinToString("، ")), c.muted)
        }

        if (!staff && (kept > 0 || updates > 0)) {
          Spacer(Modifier.height(6.dp))
          Tick(update, StrCatalogPages.alsoUpdate) { if (!busy) update = it }
          Line(
            StrCatalogPages.updateNote1 +
              StrCatalogPages.updateNote2,
            c.muted,
          )
        }

        val changed = plan.rows.filter { it.status == Status.UPDATE || it.status == Status.KEPT }
        if (changed.isNotEmpty()) {
          Spacer(Modifier.height(6.dp))
          Line(
            if (updates > 0) StrCatalogPages.existingChanges else StrCatalogPages.conflictKept,
            if (updates > 0) c.text else c.muted,
          )
          changed.take(50).forEach { r ->
            Line(
              StrCatalogPages.rowChanges(plain(r.line), r.name, r.changes.joinToString("، ") { ProductImport.describe(it) }),
              if (updates > 0) c.info else c.muted,
            )
            r.notes.forEach { Line(it, c.warning) }
          }
          More(changed.size, 50)
          if (updates > 0) Tick(ack, StrCatalogPages.sawChanges) { ack = it }
        }
        //  واحدِ متفاوتِ کالایی که جز آن تغییری ندارد هم گفته شود
        plan.rows.filter { it.status == Status.SAME && it.notes.isNotEmpty() }.take(20).forEach { r ->
          Line(StrCatalogPages.rowChanges(plain(r.line), r.name, r.notes.joinToString("، ")), c.warning)
        }

        if (errors.isNotEmpty()) {
          Spacer(Modifier.height(6.dp))
          Line(StrCatalogPages.rowsNotSaved(plain(errors.size)), c.text)
          errors.take(50).forEach { r ->
            Line(StrCatalogPages.rowReason(plain(r.line), if (r.name.isNotBlank()) " «${r.name.take(60)}»" else "", r.reason), c.danger)
          }
          More(errors.size, 50)
          ShopTextButton(onClick = {
            val base = file.name.substringBeforeLast('.').ifBlank { "کالا" } // داده: نامِ پروندهٔ خروجیِ ردیف‌های رد
            onErrorReport(ProductImport.errorWorkbook(plan), "$base - ردیف‌های رد.xlsx") // داده: نامِ پروندهٔ خروجیِ ردیف‌های رد
          }) { Text(StrCatalogPages.rejectedFile) }
        }

        //  PRD-19: ثبت می‌شوند، ولی شاید همان کالای دیگرند
        if (plan.similar.isNotEmpty()) {
          Spacer(Modifier.height(6.dp))
          Line(StrCatalogPages.similarRows(plain(plan.similar.size)), c.warning)
          plan.similar.take(50).forEach { sm ->
            Line(StrCatalogPages.similarRow(plain(sm.line), sm.name, sm.other, if (sm.inFile) StrCatalogPages.inThisFile else ""), c.warning)
          }
        }
      }
    },
    confirmButton = {
      ShopButton(
        enabled = ready,
        onClick = {
          if (busy) return@ShopButton
          busy = true
          val day = ir.vil3ntec.tohid.todayIso()
          scope.launch {
            try {
              val saved = withContext(Dispatchers.IO) {
                ir.vil3ntec.tohid.data.AutoBackup.beforeImport(context, day, d == ShopData())
              }
              val result = if (!saved) WarehouseEngine.Result.Failed(StrCatalogPages.importBackupFailed)
              else withContext(Dispatchers.Default) {
                WarehouseEngine.importProducts(d, file.rows, plan, file.name, me, day, System.currentTimeMillis(), ::newId)
              }
              onDone(if (d !== current.value) WarehouseEngine.Result.Failed(ir.vil3ntec.tohid.core.i18n.StrGoods.goodsChanged) else result)
            } finally {
              busy = false
            }
          }
        },
      ) {
        Text(
          when {
            updates > 0 && fresh > 0 -> StrCatalogPages.saveAndUpdate(plain(fresh), plain(updates))
            updates > 0 -> StrCatalogPages.updateN(plain(updates))
            else -> StrStock.importSave(plain(fresh))
          }
        )
      }
    },
    dismissButton = { ShopTextButton(onClick = { if (!busy) onDismiss() }) { Text(Str.close) } },
  )
}

/** سابقهٔ واردسازی (PRD-20): هر ورود با تاریخ، کاربر، نامِ فایل و شمارها — از دفتر، پس همهٔ دستگاه‌های دکان */
@Composable
fun ProductImportHistoryDialog(entries: List<AuditEntry>, onDismiss: () -> Unit) {
  val c = Shop.colors
  ShopAlertDialog(
    onDismissRequest = onDismiss,
    containerColor = c.surfaceSolid,
    title = { Text(StrReach.importHistory, color = c.text) },
    text = {
      Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
        if (entries.isEmpty()) Line(StrCatalogPages.noImportYet, c.muted)
        entries.take(200).forEach { e ->
          Text(
            formatDate(e.date) + (e.by?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = c.muted,
          )
          Line(e.notes, c.text)
          Spacer(Modifier.height(6.dp))
        }
      }
    },
    confirmButton = { ShopTextButton(onClick = onDismiss) { Text(Str.close) } },
  )
}

@Composable
private fun Line(text: String, color: Color) {
  Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun More(total: Int, shown: Int) {
  if (total > shown) Line(StrStock.moreSkipped(plain(total - shown)), Shop.colors.muted)
}

@Composable
private fun Tick(checked: Boolean, label: String, onChange: (Boolean) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onChange(!checked) }) {
    Checkbox(checked = checked, onCheckedChange = onChange)
    Text(label, style = MaterialTheme.typography.bodySmall, color = Shop.colors.text)
  }
}

@Composable
private fun ContactImportDialog(
  d: ShopData,
  file: ProductImport.Picked,
  onDismiss: () -> Unit,
  onDone: suspend (WarehouseEngine.Result) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val current = androidx.compose.runtime.rememberUpdatedState(d)
  val owner = ShopRole.current(context) == ShopRole.OWNER
  val day = ir.vil3ntec.tohid.todayIso()
  var plan by remember(d, file, day, owner) { mutableStateOf<ContactImport.Plan?>(null) }
  var busy by remember { mutableStateOf(false) }
  var checked by remember(plan) { mutableStateOf(false) }
  androidx.compose.runtime.LaunchedEffect(d, file, day, owner) {
    if (owner) plan = withContext(Dispatchers.Default) { ContactImport.plan(d, file.rows, day) }
  }
  val seen = plan
  val c = Shop.colors
  ShopAlertDialog(
    onDismissRequest = { if (!busy) onDismiss() },
    containerColor = c.surfaceSolid,
    title = { Text(StrCatalogPages.contactTitle, color = c.text) },
    text = {
      Column(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
        if (!owner) Line(StrCatalogPages.ownerImport, c.danger)
        else if (seen == null) V3LiveSpinner(Modifier.size(24.dp), strokeWidth = 2.dp)
        else {
          Line(seen.problem ?: StrCatalogPages.contactCount(seen.rows.size), if (seen.valid) c.text else c.danger)
          androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f, fill = false)) {
            items(seen.rows.size) { i ->
              val row = seen.rows[i]
              val kind = if (row.supplier) StrCatalogPages.sourceSupplier else StrCatalogPages.sourceCustomer
              Line(listOf(row.number.toString(),kind,row.name,row.phone).filter { it.isNotBlank() }.joinToString(" · "),c.text)
              if (row.minor > 0L) Line(listOf(StrCatalogPages.openingDebt,ir.vil3ntec.tohid.unitMoney(row.minor / 100.0),
                row.date,row.due).filter { it.isNotBlank() }.joinToString(" · "),c.muted)
              row.problem?.let { Line(it,c.danger) }
              Spacer(Modifier.height(8.dp))
            }
          }
          if (seen.valid) Tick(checked, StrCatalogPages.contactConsent) { if (!busy) checked = it }
        }
      }
    },
    confirmButton = {
      ShopButton(enabled = owner && !busy && checked && seen?.valid == true, onClick = {
        if (busy || !owner || !checked || seen?.valid != true) return@ShopButton
        busy = true
        scope.launch {
          try {
            val result = withContext(Dispatchers.IO) {
              if (!ir.vil3ntec.tohid.data.AutoBackup.beforeImport(context,day,d == ShopData()))
                WarehouseEngine.Result.Failed(StrCatalogPages.importBackupFailed)
              else ContactImport.apply(d,file.rows,seen,day,System.currentTimeMillis(),::newId)
            }
            if (d !== current.value || ShopRole.current(context) != ShopRole.OWNER)
              onDone(WarehouseEngine.Result.Failed(StrCatalogPages.badContact))
            else onDone(result)
          } finally { busy = false }
        }
      }) { Text(StrCatalogPages.saveContacts) }
    },
    dismissButton = { ShopTextButton(onClick = { if (!busy) onDismiss() }) { Text(Str.close) } },
  )
}
