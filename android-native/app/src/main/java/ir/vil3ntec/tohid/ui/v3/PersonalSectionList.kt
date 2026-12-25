package ir.vil3ntec.tohid.ui.v3

import ir.vil3ntec.tohid.ui.desk.DeskDisclosure
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.LedgerOwner
import ir.vil3ntec.tohid.ui.theme.PhoneV3

internal data class PersonalGroup<T>(val id: String, val title: String, val items: List<T>)

@Composable
internal fun <T> PersonalSectionList(
  page: String,
  groups: List<PersonalGroup<T>>,
  id: (T) -> String,
  title: (T) -> String,
  modifier: Modifier = Modifier,
  scrollToEnd: Boolean = false,
  showOrderMenu: Boolean = true,
  content: @Composable (T) -> Unit,
) {
  val context = LocalContext.current
  val prefs = remember(context) { context.getSharedPreferences("section-order", 0) }
  val user = LedgerOwner.currentUser(context)
  val shop = LedgerOwner.currentShop(context)
  val prefKey = "$page/${user.length}/$user/$shop"
  fun read(key: String) = prefs.getString(key, null).orEmpty().lines().filter { it.isNotBlank() }
  var saved by remember(prefs, prefKey) { mutableStateOf(read(prefKey)) }
  val groupsKey = "groups/$prefKey"
  var savedGroups by remember(prefs, groupsKey) { mutableStateOf(read(groupsKey)) }
  var editing by remember(prefKey) { mutableStateOf(false) }
  val byGroup = groups.filter { it.items.isNotEmpty() }.associateBy { it.id }
  val groupIds = SectionOrder.visible(savedGroups, byGroup.keys.toList())
  val scroll = rememberScrollState()
  var bounds by remember { mutableStateOf(0f..0f) }
  val viewport = { bounds }
  val startEditing = { editing = true }
  fun moveGroup(key: String, to: Int) {
    savedGroups = SectionOrder.move(savedGroups, groupIds, key, to)
    prefs.edit().putString(groupsKey, savedGroups.joinToString("\n")).apply()
  }
  LaunchedEffect(scrollToEnd, scroll.maxValue) {
    if (scrollToEnd && scroll.maxValue < Int.MAX_VALUE) scroll.scrollTo(scroll.maxValue)
  }
  val groupedRows = page == "more" && !ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout.current && !editing
  val deskTiles = (page == "more" || page == "admin") && ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout.current && !editing
  var folded by androidx.compose.runtime.saveable.rememberSaveable(page) {
    mutableStateOf<List<String>>(if (deskTiles) groups.filter { it.title.isNotEmpty() && it.items.size >= 5 }.map { it.id } else emptyList())
  }
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = if (deskTiles) 1740.dp else if (groupedRows) 900.dp else 560.dp).fillMaxSize().padding(horizontal = 16.dp)) {
      if (editing || showOrderMenu) Box(Modifier.align(Alignment.End).height(if (deskTiles) 44.dp else 48.dp), contentAlignment = Alignment.Center) {
        var menu by remember { mutableStateOf(false) }
        if (editing) TextButton(onClick = { editing = false }) { Text(StrKit.done, color = PhoneV3.colors.accentDeep) }
        else {
          if (deskTiles) ir.vil3ntec.tohid.ui.desk.DeskButton(StrStockDecisions.editOrder, { editing = true }, icon = Icons.Outlined.SwapVert)
          else IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreHoriz, StrKit.more) }
          DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(StrStockDecisions.editOrder) }, onClick = { menu = false; editing = true })
          }
        }
      }
      Column(Modifier.fillMaxSize().onGloballyPositioned {
        val top = it.positionInRoot().y
        bounds = top..(top + it.size.height)
      }.verticalScroll(scroll).padding(bottom = 16.dp)) {
        SectionDragColumn(groupIds, { byGroup.getValue(it).title }, if (deskTiles) 12.dp else 20.dp, scroll, viewport, startEditing, ::moveGroup, holdOnRelease = groupedRows) { groupId, groupHandle ->
          val group = byGroup.getValue(groupId)
          val entries = group.items.associateBy(id)
          val ordered = SectionOrder.visible(saved, entries.keys.toList())
          fun moveCard(key: String, to: Int) {
            saved = SectionOrder.move(saved, ordered, key, to)
            prefs.edit().putString(prefKey, saved.joinToString("\n")).apply()
          }
          Column {
            val expanded = group.title.isEmpty() || groupId !in folded
            if (deskTiles && group.title.isNotEmpty()) {
              Row(groupHandle.fillMaxWidth().semantics { heading() }.padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ir.vil3ntec.tohid.ui.desk.DeskDivider(Modifier.weight(1f))
                DeskDisclosure(group.title, expanded) { show ->
                  folded = if (show) folded - groupId else folded + groupId
                }
                ir.vil3ntec.tohid.ui.desk.DeskDivider(Modifier.weight(1f))
              }
            } else if (group.title.isNotEmpty()) {
              MoveMenu(groupIds, groupId, editing, ::moveGroup) { open ->
                Box(groupHandle.then(if (editing) Modifier.clickable(onClick = open) else Modifier)
                  .fillMaxWidth().semantics { heading() }.padding(start = 4.dp, bottom = 6.dp)) {
                  Text(group.title, style = V3Type.callout, color = PhoneV3.colors.ink)
                }
              }
            }
            if (deskTiles) {
              if (expanded) DesktopSectionTiles(ordered, { title(entries.getValue(it)) }, startEditing, ::moveCard) { key -> content(entries.getValue(key)) }
            } else if (groupedRows) {
              V3Card(padding = PaddingValues(vertical = 2.dp)) {
                SectionDragColumn(ordered, { title(entries.getValue(it)) }, 0.dp, scroll, viewport, startEditing, ::moveCard,
                  holdOnRelease = true) { key, handle ->
                  Column(handle.fillMaxWidth()) {
                    if (key != ordered.first()) HorizontalDivider(Modifier.padding(start = 48.dp, end = 14.dp),
                      color = ir.vil3ntec.tohid.ui.theme.Shop.colors.border)
                    content(entries.getValue(key))
                  }
                }
              }
            } else SectionDragColumn(ordered, { title(entries.getValue(it)) }, 8.dp, scroll, viewport, startEditing, ::moveCard) { key, handle ->
              val entry = entries.getValue(key)
              V3Card(modifier = handle, padding = PaddingValues(0.dp)) {
                MoveMenu(ordered, key, editing, ::moveCard) { open ->
                  if (editing) V3NavRow(title(entry), Icons.Outlined.SwapVert, hue = null, chevron = false, onClick = open)
                  else content(entry)
                }
              }
            }
          }
        }
      }
    }
  }
}

/** Use measured centres for both RTL and LTR. Keep the grid mounted until release,
 * then open the existing order editor for fine adjustments and keyboard access. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DesktopSectionTiles(
  ids: List<String>,
  title: (String) -> String,
  edit: () -> Unit,
  move: (String, Int) -> Unit,
  tile: @Composable (String) -> Unit,
) {
  val centres = remember(ids) { mutableMapOf<String, Offset>() }
  var held by remember(ids) { mutableStateOf<String?>(null) }
  var delta by remember { mutableStateOf(Offset.Zero) }
  val reorder by rememberUpdatedState(move)
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val capacity = ((maxWidth + 12.dp) / 224.dp).toInt().coerceIn(1, 6)
    val rows = (ids.size + capacity - 1) / capacity
    val columns = if (rows == 0) 1 else (ids.size + rows - 1) / rows
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      ids.chunked(columns).forEach { line ->
        Row(Modifier.fillMaxWidth().zIndex(if (held in line) 1f else 0f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          line.forEach { id -> key(id) {
            val active = held == id
            val index = ids.indexOf(id)
            Box(Modifier.weight(1f).zIndex(if (active) 1f else 0f)
              .semantics {
                contentDescription = title(id) + "، " + StrStockDecisions.editOrder
                customActions = buildList {
                  if (index > 0) add(CustomAccessibilityAction(StrStockDecisions.moveUp) { reorder(id, index - 1); true })
                  if (index < ids.lastIndex) add(CustomAccessibilityAction(StrStockDecisions.moveDown) { reorder(id, index + 1); true })
                }
              }
              .onGloballyPositioned { centres[id] = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) }
              .pointerInput(ids, columns) {
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                  val start = centres[id] ?: return@awaitEachGesture
                  held = id
                  delta = Offset.Zero
                  try {
                    while (true) {
                      val event = awaitPointerEvent(PointerEventPass.Initial)
                      val change = event.changes.firstOrNull { it.id == press.id } ?: break
                      if (change.isConsumed || event.changes.any { it.id != press.id && it.pressed }) break
                      delta += change.position - change.previousPosition
                      change.consume()
                      if (!change.pressed) {
                        val target = ids.minByOrNull { centres[it]?.minus(start + delta)?.getDistanceSquared() ?: Float.MAX_VALUE }
                        if (target != null && target != id) reorder(id, ids.indexOf(target))
                        edit()
                        break
                      }
                    }
                  } finally { held = null }
                }
              }) {
              Box(Modifier.graphicsLayer {
                translationX = if (active) delta.x else 0f
                translationY = if (active) delta.y else 0f
                alpha = if (active) 0.88f else 1f
              }) { tile(id) }
            }
          } }
        }
      }
    }
  }
}

@Composable
private fun MoveMenu(ids: List<String>, id: String, editing: Boolean, move: (String, Int) -> Unit, row: @Composable (() -> Unit) -> Unit) {
  var expanded by remember(editing) { mutableStateOf(false) }
  Box {
    row { expanded = true }
    if (expanded && editing) DropdownMenu(expanded = true, onDismissRequest = { expanded = false }) {
      val index = ids.indexOf(id)
      val moves = listOf(StrStockDecisions.moveFirst to 0, StrStockDecisions.moveUp to index - 1,
        StrStockDecisions.moveDown to index + 1, StrStockDecisions.moveLast to ids.lastIndex)
      for ((label, target) in moves) {
        DropdownMenuItem(text = { Text(label) }, enabled = target in ids.indices && target != index, onClick = {
          expanded = false
          move(id, target)
        })
      }
    }
  }
}
