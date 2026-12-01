package ir.vil3ntec.tohid.ui.v3

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.LedgerOwner
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import kotlinx.coroutines.launch

@Composable
internal fun <T> PersonalSectionList(
  page: String,
  entries: List<T>,
  id: (T) -> String,
  title: (T) -> String,
  modifier: Modifier = Modifier,
  scrollToEnd: Boolean = false,
  content: @Composable (T) -> Unit,
) {
  val context = LocalContext.current
  val prefs = remember(context) { context.getSharedPreferences("section-order", 0) }
  val user = LedgerOwner.currentUser(context)
  val shop = LedgerOwner.currentShop(context)
  val prefKey = "$page/${user.length}/$user/$shop"
  var saved by remember(prefs, prefKey) {
    mutableStateOf(prefs.getString(prefKey, null).orEmpty().lines().filter { it.isNotBlank() })
  }
  var editing by remember(prefKey) { mutableStateOf(false) }
  val byId = entries.associateBy(id)
  val available = byId.keys.toList()
  val ordered = SectionOrder.visible(saved, available)
  val list = rememberLazyListState()
  val scope = rememberCoroutineScope()
  LaunchedEffect(scrollToEnd, ordered.size) {
    if (scrollToEnd && ordered.isNotEmpty()) list.scrollToItem(ordered.lastIndex)
  }
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 16.dp)) {
      if (ordered.size > 1) {
        TextButton(onClick = { editing = !editing }, modifier = Modifier.align(Alignment.End)) {
          Text(if (editing) StrKit.done else StrStockDecisions.editOrder, color = PhoneV3.colors.accentDeep)
        }
      }
      LazyColumn(state = list, contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(ordered, key = { _, key -> key }) { index, key ->
          val entry = byId.getValue(key)
          V3Card(padding = PaddingValues(0.dp)) {
            if (editing) {
              var menu by remember { mutableStateOf(false) }
              Box {
                V3NavRow(title(entry), Icons.Outlined.SwapVert, hue = null, chevron = false, onClick = { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                  val moves = listOf(
                    StrStockDecisions.moveFirst to 0, StrStockDecisions.moveUp to index - 1,
                    StrStockDecisions.moveDown to index + 1, StrStockDecisions.moveLast to ordered.lastIndex,
                  )
                  moves.forEach { (label, target) ->
                    DropdownMenuItem(text = { Text(label) }, enabled = target in ordered.indices && target != index, onClick = {
                      menu = false
                      saved = SectionOrder.move(saved, available, key, target)
                      prefs.edit().putString(prefKey, saved.joinToString("\n")).apply()
                      scope.launch { list.scrollToItem(target) }
                    })
                  }
                }
              }
            } else content(entry)
          }
        }
      }
    }
  }
}
