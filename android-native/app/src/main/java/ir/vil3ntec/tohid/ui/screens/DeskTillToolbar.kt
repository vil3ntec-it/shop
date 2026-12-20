package ir.vil3ntec.tohid.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.ui.components.pos.TillMenu
import ir.vil3ntec.tohid.ui.desk.*

@Composable
internal fun DeskTillToolbar(cartPage: Boolean, switch: (Boolean) -> Unit, count: Int, amount: Double, menu: TillMenu,
  toolsOpen: Boolean, onToolsChange: (Boolean) -> Unit,
) {
  val c = Desk.colors
  val primary = DeskButtonKind.PRIMARY
  val secondary = DeskButtonKind.SECONDARY
  @OptIn(ExperimentalLayoutApi::class)
  FlowRow(
    Modifier.fillMaxWidth().padding(bottom = DeskSpace.x2),
    itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DeskSpace.x2, Alignment.CenterHorizontally),
    verticalArrangement = Arrangement.spacedBy(DeskSpace.x1),
  ) {
    DeskButton(Str.products, { switch(false) }, icon = Icons.Filled.Storefront, kind = if (cartPage) secondary else primary)
    DeskButton(StrSale.cart + "  ·  " + ir.vil3ntec.tohid.plain(count), { switch(true) },
      icon = Icons.Filled.ShoppingBasket, kind = if (cartPage) primary else secondary)
    if (cartPage) {
      DeskDisclosure(ir.vil3ntec.tohid.core.i18n.StrA11y.moreActions, toolsOpen, onToolsChange)
    } else {
      Row(Modifier.padding(horizontal = DeskSpace.x2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DeskSpace.x2)) {
        Text(StrSale.payable, style = DeskType.label, color = c.inkSecondary)
        Text(money(amount) + " ؋", style = DeskType.kpiSmall, color = c.brandInk)
      }
    }
    val note = menu.notices.joinToString(" · ")
    if (note.isNotEmpty()) DeskTooltip(note) {
      Text(note, Modifier.widthIn(max = 244.dp), style = DeskType.secondary, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val actions = menu.actions
    if (actions.isNotEmpty()) {
      var expanded by remember { mutableStateOf(false) }
      Box {
        DeskIconButton(Icons.Filled.MoreHoriz, StrSale.cartMore, { expanded = true })
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.width(310.dp)) {
          actions.forEachIndexed { index, action ->
            if (index > 0 && actions[index - 1].group != action.group) DeskDivider()
            DropdownMenuItem(
              text = {
                Column {
                  Text(action.title, style = DeskType.bodyStrong, color = c.ink)
                  if (action.hint.isNotBlank()) Text(action.hint, style = DeskType.secondary, color = c.inkSecondary)
                }
              },
              leadingIcon = { Icon(action.icon, null, tint = DeskHues.tone(action.hue).glyph) },
              onClick = { expanded = false; action.onClick() },
            )
          }
        }
      }
    }
  }
}
