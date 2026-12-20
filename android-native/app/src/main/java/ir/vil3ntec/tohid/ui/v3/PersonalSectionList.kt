package ir.vil3ntec.tohid.ui.v3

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
  val deskTiles = page == "more" && ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout.current && !editing
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = if (deskTiles) 1500.dp else 560.dp).fillMaxSize().padding(horizontal = 16.dp)) {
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
        SectionDragColumn(groupIds, { byGroup.getValue(it).title }, 20.dp, scroll, viewport, startEditing, ::moveGroup) { groupId, groupHandle ->
          val group = byGroup.getValue(groupId)
          val entries = group.items.associateBy(id)
          val ordered = SectionOrder.visible(saved, entries.keys.toList())
          fun moveCard(key: String, to: Int) {
            saved = SectionOrder.move(saved, ordered, key, to)
            prefs.edit().putString(prefKey, saved.joinToString("\n")).apply()
          }
          Column {
            if (group.title.isNotEmpty()) {
              MoveMenu(groupIds, groupId, editing, ::moveGroup) { open ->
                Box(groupHandle.then(if (editing) Modifier.clickable(onClick = open) else Modifier)
                  .fillMaxWidth().semantics { heading() }.padding(start = 4.dp, bottom = 6.dp)) {
                  Text(group.title, style = V3Type.callout, color = PhoneV3.colors.ink)
                }
              }
            }
            if (deskTiles) {
              BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = ((maxWidth + 12.dp) / 260.dp).toInt().coerceIn(1, 5)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  ordered.chunked(columns).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                      line.forEach { key -> Box(Modifier.weight(1f)) { content(entries.getValue(key)) } }
                      repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                    }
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
