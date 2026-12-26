package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.data.SalesEngine
import ir.vil3ntec.tohid.data.Product
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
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

internal data class TillCalculation(
  val product: Product? = null,
  val count: Double = 1.0,
  val previous: SalesEngine.CartLine? = null,
  val price: Double = 0.0,
)

internal interface TillCalculator {
  @Composable fun Inline(dismiss: () -> Unit)
  @Composable fun Show(
    request: TillCalculation, room: Double, dismiss: () -> Unit,
    add: (Double, Double) -> Unit,
  )
}

internal val calculatorTitle: String get() = ir.vil3ntec.tohid.core.i18n.StrSale.registerCalculator

@Composable
internal fun DeskTillToolbar(cartPage: Boolean, switch: (Boolean) -> Unit, count: Int, amount: Double, menu: TillMenu,
  onCancelCart: (() -> Unit)?, showCategories: Boolean, onCategories: ((Boolean) -> Unit)?,
  toolsOpen: Boolean, onCalculator: (() -> Unit)?, showSummary: Boolean = true, onToolsChange: (Boolean) -> Unit,
) {
  val c = Desk.colors
  val primary = DeskButtonKind.PRIMARY
  val secondary = DeskButtonKind.SECONDARY
  @OptIn(ExperimentalLayoutApi::class)
  FlowRow(
    Modifier.deskCard(c).padding(horizontal = 8.dp, vertical = 5.dp),
    itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DeskSpace.x2, Alignment.End),
    verticalArrangement = Arrangement.spacedBy(DeskSpace.x1),
  ) {
    DeskButton(Str.products, { switch(false) }, icon = deskIcon("products"), kind = if (cartPage) secondary else primary)
    DeskButton(StrSale.cart + "  ·  " + ir.vil3ntec.tohid.plain(count), { switch(true) },
      icon = Icons.Rounded.ShoppingCartCheckout, kind = if (cartPage) primary else secondary)
    if (onCancelCart != null) DeskButton(StrSale.cancelCart, onCancelCart, kind = DeskButtonKind.DANGER)
    if (onCategories != null) DeskDisclosure(StrSale.categories, showCategories, onCategories)
    if (onCalculator != null) DeskButton(calculatorTitle, onCalculator, icon = Icons.Outlined.Calculate)
    if (cartPage) {
      DeskDisclosure(ir.vil3ntec.tohid.core.i18n.StrA11y.moreActions, toolsOpen, onToolsChange)
    } else if (showSummary) {
      Row(Modifier.background(c.mist, DeskRadius.controlShape).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DeskSpace.x2)) {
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
