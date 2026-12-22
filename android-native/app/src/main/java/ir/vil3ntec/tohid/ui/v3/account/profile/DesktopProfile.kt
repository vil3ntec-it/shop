package ir.vil3ntec.tohid.ui.v3.account.profile

import ir.vil3ntec.tohid.ui.desk.DeskBrief
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.plain
import ir.vil3ntec.tohid.ui.desk.*
import ir.vil3ntec.tohid.ui.v3.account.AccountLinks
import ir.vil3ntec.tohid.ui.v3.account.AccountPaths
import ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability

@Composable
internal fun DesktopProfile(ui: ProfileUi, onOpen: (String) -> Unit, modes: (@Composable () -> Unit)?) {
  val c = Desk.colors
  val availability = LocalSectionAvailability.current
  val account = ui.account
  val banner = ui.banner
  val signIn = banner.action == ProfileHomeModel.Action.SIGN_IN
  val contact = ProfileHomeModel.contact(account, ui.shopName)
  val doors = ui.doors.filter { availability.visible(it.route) }
  val sessions = ui.menu.filter { it.danger }
  val links = ui.menu.filter { !it.danger && availability.visible(it.route) }
  BoxWithConstraints(Modifier.fillMaxSize().background(c.app), contentAlignment = Alignment.TopCenter) {
    val split = maxWidth >= 760.dp
    @Composable fun Metrics() {
      if (doors.isNotEmpty()) DeskKpiRow {
        doors.forEach { door ->
          val id = when (door.route) {
            AccountLinks.SALES -> "sales"
            AccountLinks.PRODUCTS -> "products"
            else -> "debtors"
          }
          DeskFilterTile(door.label, plain(door.count), deskIcon(id), DeskHues.tone(id),
            Modifier.weight(1f), onClick = { onOpen(door.route) })
        }
      }

    }
    @Composable fun AccountPanel() {
      DeskCard {
        val edit = if (account.signedIn) AccountPaths.EDIT else AccountLinks.SIGN_IN
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(5.dp)) {
          ProfileAvatar(ui.accountId, ui.avatarVersion, 56.dp, Modifier.deskClickable(label = StrAccount.changePhotoA11y, shape = CircleShape) { onOpen(edit) })
          DeskBrief(ProfileHomeModel.displayName(account), style = DeskType.sectionTitle)
          if (contact.isNotBlank()) DeskBrief(contact, color = c.inkSecondary,
            style = if (account.signedIn) DeskType.body.copy(textDirection = TextDirection.Ltr) else DeskType.body)
          ProfileHomeModel.badge(account)?.let {
            DeskBrief(it, Modifier.background(c.mist, DeskRadius.pillShape).padding(horizontal = 10.dp, vertical = 3.dp), color = c.ink, style = DeskType.label)
          }
        }
        Spacer(Modifier.height(12.dp))
        DeskDivider()
        Box {
          DeskMenuRow(StrKit.notifications, icon = Icons.Outlined.Notifications) { onOpen(AccountLinks.NOTIFICATIONS) }
          if (ui.alerts) Box(Modifier.align(Alignment.TopStart).size(9.dp).background(c.negative, CircleShape))
        }
        links.forEach { item ->
          DeskDivider()
          DeskMenuRow(item.label, icon = menuIcon(item.item)) { onOpen(item.route) }
        }
        if (sessions.isNotEmpty()) {
          DeskDivider()
          var open by remember { mutableStateOf(false) }
          Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)) {
            DeskDisclosure(StrAccount.groupSessions, open, { open = it })
            DeskMenu(open, { open = false }) {
              sessions.forEach { item ->
                DeskMenuRow(item.label, icon = menuIcon(item.item), danger = true) {
                  open = false
                  onOpen(item.route)
                }
              }
            }
          }
        }
      }

    }
    @Composable fun Services() {
      if (signIn || availability.visible("subscription")) {
        DeskCard(title = banner.title, icon = deskIcon("receipts"), tone = DeskHues.tone("receipts")) {
          Text(banner.subtitle, Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = DeskType.body, color = c.inkSecondary)
          Spacer(Modifier.height(12.dp))
          DeskToolbar {
            DeskButton(banner.button, { onOpen(banner.action.route) }, kind = DeskButtonKind.PRIMARY)
            if (!signIn) DeskButton(StrAccount.menuPlan, { onOpen(AccountPaths.SUBSCRIPTION) })
          }
        }
      }
      ir.vil3ntec.tohid.ui.v3.branches.BranchProfileCard(onOpen)
      modes?.invoke()
    }
    val spacing = Arrangement.spacedBy(DeskSpace.gap)
    Column(
      Modifier.widthIn(max = 1480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(DeskSpace.page),
      verticalArrangement = spacing,
    ) {
      if (split) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = spacing) {
          Column(Modifier.weight(.39f), verticalArrangement = spacing) { AccountPanel() }
          Column(Modifier.weight(.61f), verticalArrangement = spacing) {
            Metrics()
            Services()
          }
        }
      } else {
        AccountPanel()
        Metrics()
        Services()
      }
    }
  }
}
