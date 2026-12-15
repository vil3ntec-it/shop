package ir.vil3ntec.tohid.ui.v3

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
  groupedRows: Boolean = false,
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
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    val colors = PhoneV3.colors
    val surface = if (groupedRows) Modifier.background(MoreListStyle.surface) else Modifier.padding(horizontal = 16.dp)
    Column(Modifier.widthIn(max = 560.dp).fillMaxSize().then(surface)) {
      if (editing || showOrderMenu) Box(Modifier.align(Alignment.End).height(48.dp), contentAlignment = Alignment.Center) {
        var menu by remember { mutableStateOf(false) }
        if (editing) TextButton(onClick = { editing = false }) { Text(StrKit.done, color = PhoneV3.colors.accentDeep) }
        else {
          IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreHoriz, StrKit.more) }
          DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(StrStockDecisions.editOrder) }, onClick = { menu = false; editing = true })
          }
        }
      }
      Column(Modifier.fillMaxSize().onGloballyPositioned {
        val top = it.positionInRoot().y
        bounds = top..(top + it.size.height)
      }.verticalScroll(scroll).padding(bottom = 16.dp)) {
        SectionDragColumn(groupIds, { byGroup.getValue(it).title }, if (groupedRows) 0.dp else 20.dp, scroll, viewport, startEditing, ::moveGroup) { groupId, groupHandle ->
          val group = byGroup.getValue(groupId)
          val entries = group.items.associateBy(id)
          val ordered = SectionOrder.visible(saved, entries.keys.toList())
          fun moveCard(key: String, to: Int) {
            saved = SectionOrder.move(saved, ordered, key, to)
            prefs.edit().putString(prefKey, saved.joinToString("\n")).apply()
          }
          Column {
            if (groupedRows && groupId != groupIds.first()) {
              Spacer(Modifier.fillMaxWidth().height(MoreListStyle.divider).background(colors.hairline))
            }
            if (group.title.isNotEmpty()) {
              MoveMenu(groupIds, groupId, editing, ::moveGroup) { open ->
                val inset = if (groupedRows) Modifier.padding(start = MoreListStyle.inset, end = MoreListStyle.inset, top = 14.dp, bottom = 8.dp)
                  else Modifier.padding(start = 4.dp, bottom = 6.dp)
                Box(groupHandle.then(if (editing) Modifier.clickable(onClick = open) else Modifier)
                  .fillMaxWidth().semantics { heading() }.then(inset)) {
                  Text(group.title, style = if (groupedRows) V3Type.subhead else V3Type.callout,
                    color = if (groupedRows) colors.inkMuted else colors.ink)
                }
              }
            }
            SectionDragColumn(ordered, { title(entries.getValue(it)) }, if (groupedRows) 0.dp else 8.dp, scroll, viewport, startEditing, ::moveCard) { key, handle ->
              val entry = entries.getValue(key)
              val row: @Composable () -> Unit = {
                MoveMenu(ordered, key, editing, ::moveCard) { open ->
                  if (editing) V3NavRow(title(entry), Icons.Outlined.SwapVert, hue = null, chevron = false, onClick = open)
                  else content(entry)
                }
              }
              if (groupedRows) Box(handle) { CompositionLocalProvider(LocalSectionNavRow provides true, content = row) }
              else V3Card(modifier = handle, padding = PaddingValues(0.dp)) { row() }
            }
          }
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
