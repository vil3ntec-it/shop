package ir.vil3ntec.tohid.ui.v3.stock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrMoney
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.WarehouseEngine
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.screens.MotionTokens
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles
import ir.vil3ntec.tohid.ui.theme.V3ButtonKind
import ir.vil3ntec.tohid.ui.theme.V3Space
import ir.vil3ntec.tohid.ui.theme.V3Tone
import ir.vil3ntec.tohid.ui.v3.V3Action
import ir.vil3ntec.tohid.ui.v3.V3Button
import ir.vil3ntec.tohid.ui.v3.V3Card
import ir.vil3ntec.tohid.ui.v3.V3Collapse
import ir.vil3ntec.tohid.ui.v3.V3DateField
import ir.vil3ntec.tohid.ui.v3.V3Divider
import ir.vil3ntec.tohid.ui.v3.V3FieldGrid
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3Form
import ir.vil3ntec.tohid.ui.v3.V3IconButton
import ir.vil3ntec.tohid.ui.v3.V3ListRow
import ir.vil3ntec.tohid.ui.v3.V3Message
import ir.vil3ntec.tohid.ui.v3.V3PickerRow
import ir.vil3ntec.tohid.ui.v3.V3Sheet
import ir.vil3ntec.tohid.ui.v3.V3TextField
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.products.ChoiceDropdown
import ir.vil3ntec.tohid.ui.v3.products.NewValueSheet
import ir.vil3ntec.tohid.ui.v3.rememberV3Stagger
import ir.vil3ntec.tohid.ui.v3.v3Pressable
import ir.vil3ntec.tohid.ui.v3.v3Shake
import ir.vil3ntec.tohid.ui.v3.v3Stagger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Stock receipt form. Start with one row and add as many as the delivery needs. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StockReceiptScreen(
  data: ShopData,
  onScan: ((String) -> Unit) -> Unit,
  onSave: suspend (List<WarehouseEngine.BulkEntry>, String) -> String?,
  onBack: () -> Unit,
  start: BulkEntryState,
) {
  val initial = remember { start }
  var state by remember { mutableStateOf(initial) }
  var expanded by remember { mutableIntStateOf(initial.rows.first().key) }
  var saving by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val rowViews = remember { HashMap<Int, BringIntoViewRequester>() }
  BackHandler(enabled = saving) {}
  var showErrors by remember { mutableStateOf(false) }
  var failure by remember { mutableStateOf<String?>(null) }
  var pickFor by remember { mutableStateOf<Int?>(null) }
  var menuFor by remember { mutableStateOf<Int?>(null) }
  val unit = BulkEntryState.defaultUnit(data)
  //  «اسکن‌های در انتظار» ⇒ ورودِ کالا: هر کالا یک ردیف با شمارش؛ بارکدِ ناشناس ردیفِ «محصولِ تازه» (`ScanApply.receive`)
  androidx.compose.runtime.LaunchedEffect(Unit) {
    ir.vil3ntec.tohid.scan.ScanHandoff.take(ir.vil3ntec.tohid.core.hw.ScanTarget.RECEIVE)?.let { h ->
      var next = state
      ir.vil3ntec.tohid.scan.ScanApply.receive(data, h.scans).forEach { r ->
        next = next.scanned(data, r.barcode, unit)
        next = next.update(next.rows.last().key) { it.copy(qty = r.qty.toString()) }
      }
      state = next
      expanded = next.rows.last().key
    }
  }
  val stagger = rememberV3Stagger()
  var shake by remember { mutableIntStateOf(0) }
  val firstInput = remember(expanded) { FocusRequester() }
  val ready = remember(state.rows) { state.ready }

  fun change(next: BulkEntryState) { state = next; failure = null }

  fun showRow(key: Int) {
    expanded = key
    scope.launch {
      delay(MotionTokens.MEDIUM.toLong())
      rowViews[key]?.bringIntoView()
    }
  }

  V3Form(
    title = StrStock.entryTitle,
    primary = if (state.rows.size == 1) StrStock.submitEntry else StrStock.saveAll,
    onPrimary = {
      if (!saving) {
        showErrors = true
        val problem = state.problem()
        if (problem != null) {
          state.brokenRow()?.let { showRow(state.rows[it - 1].key) }
          failure = problem
          shake++
        } else {
          val entries = state.entries(data)
          val date = state.date
          saving = true
          scope.launch {
            failure = onSave(entries, date)
            if (failure != null) shake++
            saving = false
          }
        }
      }
    },
    onBack = onBack.takeUnless { saving },
    actions = listOf(V3Action(Icons.Outlined.QrCodeScanner, StrKit.scanBarcode) {
      if (!saving) onScan { code ->
        change(state.scanned(data, code, unit))
        showRow(state.rows.last().key)
      }
    }),
    loading = saving,
    summary = if (state.rows.size > 1) StrStock.bulkSummary(money(ready.size.toDouble()), qty(ready.sumOf { it.amount }), money(ready.sumOf { it.value })) else null,
    dirty = state != initial,
  ) {
    Spacer(Modifier.height(8.dp))
    V3DateField(state.date, { change(state.copy(date = it)) }, StrStock.bulkDate, Modifier.fillMaxWidth().focusProperties {
      if (state.rows.any { it.key == expanded }) next = firstInput
    })
    state.rows.forEachIndexed { i, row -> key(row.key) {
      Spacer(Modifier.height(12.dp))
      RowCard(
        number = i + 1,
        firstInput = if (expanded == row.key) firstInput else null,
        row = row,
        data = data,
        visibleErrors = showErrors && (!row.untouched || state.rows.size == 1),
        collapsed = expanded != row.key,
        multiple = state.rows.size > 1,
        onExpand = { expanded = if (expanded == row.key) -1 else row.key },
        onChange = { next -> change(state.update(row.key) { next }) },
        onPick = { if (!saving) pickFor = row.key },
        onMenu = { if (!saving) menuFor = row.key },
        onScanBarcode = { if (!saving) onScan { code -> change(state.update(row.key) { it.asNew(code) }) } },
        modifier = Modifier
          .bringIntoViewRequester(rowViews.getOrPut(row.key) { BringIntoViewRequester() })
          .v3Stagger(stagger, row.key, i),
      )
    } }
    Spacer(Modifier.height(12.dp))
    V3Button(StrStock.addRow, {
      change(state.add(unit))
      showRow(state.rows.last().key)
    }, Modifier.fillMaxWidth(), enabled = !saving, kind = V3ButtonKind.SECONDARY, icon = Icons.Outlined.Add)
    failure?.let { V3Message(V3Tone.ERROR, it, Modifier.padding(top = 12.dp).v3Shake(shake)) }
    Spacer(Modifier.height(16.dp))
  }

  pickFor?.let { key ->
    V3Sheet(onDismiss = { pickFor = null }, title = StrStock.pickProduct) { closer ->
      ProductPickerList(
        data = data,
        selectedId = state.rows.find { it.key == key }?.productId,
        onPick = { p -> closer.close { change(state.update(key) { it.pick(p) }) } },
        onNew = { closer.close { change(state.update(key) { it.asNew() }) } },
      )
    }
  }
  menuFor?.let { key ->
    V3Sheet(onDismiss = { menuFor = null }) { closer ->
      V3Card(padding = PaddingValues(vertical = 4.dp)) {
        V3ListRow(StrStock.duplicateRow, icon = Icons.Outlined.ContentCopy, chevron = false, onClick = {
          closer.close {
            change(state.duplicate(key))
            showRow(state.seq - 1)
          }
        })
        if (state.rows.size > 1) {
          V3Divider(start = 64.dp)
          V3ListRow(StrStock.removeRow, icon = Icons.Outlined.DeleteOutline, danger = true, chevron = false, onClick = {
            closer.close {
              change(state.remove(key))
              if (expanded == key) expanded = state.rows.last().key
            }
          })
        }
      }
    }
  }
}

@Composable
private fun RowCard(
  number: Int,
  firstInput: FocusRequester?,
  row: BulkRow,
  data: ShopData,
  visibleErrors: Boolean,
  collapsed: Boolean,
  multiple: Boolean,
  onExpand: () -> Unit,
  onChange: (BulkRow) -> Unit,
  onPick: () -> Unit,
  onMenu: () -> Unit,
  onScanBarcode: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = PhoneV3.colors
  val errors = if (visibleErrors) row.entryForm.errors(row.newProduct || data.products.any { it.id == row.productId }) else emptyMap()
  val broken = visibleErrors && !row.ready
  val ring = if (broken) Modifier.border(2.dp, PhoneV3Roles.errorText(c), RoundedCornerShape(V3Space.cardRadius)) else Modifier
  val product = data.products.find { it.id == row.productId }
  val barcodeFocus = remember { FocusRequester() }
  val quantityFocus = remember { FocusRequester() }
  var addCategory by remember { mutableStateOf(false) }
  V3Card(modifier.then(ring), radius = V3Space.cardRadius, padding = PaddingValues(14.dp)) {
    val heading = listOf(StrStock.rowN(money(number.toDouble())), product?.name ?: row.newName)
        .filter { it.isNotBlank() }.joinToString(" · ")
    Row(
      Modifier.fillMaxWidth().heightIn(min = 48.dp).v3Pressable(label = heading, onClick = onExpand),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(Icons.Outlined.ExpandMore, null, Modifier.rotate(if (collapsed) 0f else 180f), tint = c.icon)
      Text(heading, style = V3Type.headline, color = c.ink, modifier = Modifier.weight(1f))
      if (multiple) V3IconButton(Icons.Outlined.MoreHoriz, StrKit.more, size = 44.dp, iconSize = 20.dp, onClick = onMenu)
    }
    V3Collapse(!collapsed) {
      Column {
        V3Card(padding = PaddingValues(0.dp)) {
          V3PickerRow(
            label = StrStock.productField,
            value = if (row.newProduct) StrStock.newProduct else product?.name,
            placeholder = StrStock.pickProduct,
            icon = Icons.Outlined.Inventory2,
            error = errors[EntryField.PRODUCT],
            onClick = onPick,
          )
        }
        V3Collapse(row.newProduct) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
            if (row.scanMiss) Text(StrStock.scanMiss, style = V3Type.footnote, color = c.inkMuted)
            V3FieldGrid { cellWidth, textWidth ->
              V3TextField(
                row.newName, { onChange(row.copy(newName = it)) }, StrProducts.name, Modifier.width(cellWidth).then(firstInput?.let { Modifier.focusRequester(it) } ?: Modifier),
                onImeAction = { barcodeFocus.requestFocus() },
                placeholder = StrProducts.namePlaceholder, required = true,
                error = StrKit.required.takeIf { visibleErrors && row.newName.isBlank() },
              )
              ChoiceDropdown(
                StrProducts.category, row.newCategory, data.productCategories, { onChange(row.copy(newCategory = it)) }, Modifier.width(cellWidth),
                addLabel = StrProducts.newCategory, onAdd = { addCategory = true },
              )
              V3TextField(
                row.newBarcode, { onChange(row.copy(newBarcode = it)) }, StrStock.barcode, Modifier.width(textWidth).focusRequester(barcodeFocus),
                onImeAction = { quantityFocus.requestFocus() },
                kind = V3FieldKind.BARCODE, onScan = onScanBarcode,
              )
            }
          }
        }
        val salePriceField: (@Composable (Modifier) -> Unit)? = if (row.newProduct) { field ->
          V3TextField(
            row.salePrice, { onChange(row.copy(salePrice = it)) }, StrProducts.salePrice, field,
            kind = V3FieldKind.MONEY, error = StrMoney.invalidNumber.takeIf { visibleErrors && !row.saleValid },
          )
        } else null
        StockReceiveFields(data, row.entryForm, { onChange(row.withEntry(it)) }, errors, salePriceField,
          quantityFocus = if (row.newProduct) quantityFocus else firstInput ?: quantityFocus)
      }
    }
    V3Collapse(broken) {
      Text(StrStock.errRow(money(number.toDouble())), style = V3Type.footnote, color = PhoneV3Roles.errorText(c), modifier = Modifier.padding(top = 6.dp))
    }
  }
  if (addCategory) {
    NewValueSheet(StrProducts.newCategory, StrProducts.category, onDismiss = { addCategory = false }) { category ->
      onChange(row.copy(newCategory = category))
    }
  }
}
