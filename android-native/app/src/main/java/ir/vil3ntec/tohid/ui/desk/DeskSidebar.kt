package ir.vil3ntec.tohid.ui.desk

import androidx.compose.ui.graphics.Brush
import ir.vil3ntec.tohid.ui.theme.TerminalRail
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Path
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrDesk
import ir.vil3ntec.tohid.core.i18n.StrDeskOff
import ir.vil3ntec.tohid.core.i18n.StrNav
import ir.vil3ntec.tohid.core.i18n.StrShell
import ir.vil3ntec.tohid.core.nav.Place
import ir.vil3ntec.tohid.ui.screens.DeliveryGate
import ir.vil3ntec.tohid.ui.screens.DeskMenu
import ir.vil3ntec.tohid.ui.screens.DeskOff
import ir.vil3ntec.tohid.ui.screens.DeskOffSheet
import ir.vil3ntec.tohid.ui.screens.MoreLayout
import ir.vil3ntec.tohid.ui.screens.RailMode
import ir.vil3ntec.tohid.ui.screens.StorefrontGate
import ir.vil3ntec.tohid.ui.v3.nav.ModuleFlags
import ir.vil3ntec.tohid.ui.v3.nav.V3Modules

/**
 *  منوی کناریِ کامپیوتر با گروه‌های تاشو و نشانگرِ صفحهٔ فعال.
 *  در پنجره‌های کوچک، منو به حالت آیکن می‌رود و انتخابِ کاربر حفظ می‌شود.
 *  • زیرِ ماوس، Tab/Enter ِ صفحه‌کلید و راهنمای هاور با میان‌بر (Ctrl+۱…۹، Ctrl+M). «تنظیمات» و «همهٔ بخش‌ها» همیشه پایین.
 *  • بخشِ «خاموش» همان برگهٔ «چطور روشن می‌شود» (`DeskOff`)؛ در حالتِ جمع، مثلِ پیش، نمی‌آید.
 *
 *  @param path مسیرِ کاملِ صفحهٔ باز (برای روشن کردنِ ردیفِ دقیق وقتی چند ردیف یک ریشه دارند)
 */
@Composable
fun DeskSidebar(
  current: String,
  onPick: (String) -> Unit,
  compact: Boolean = false,
  mode: String = RailMode.FULL,
  onMode: (String) -> Unit = {},
  badges: Map<String, Int> = emptyMap(),
  path: String = "",
) {
  val role = rememberDeskRole()
  val canAdmin = role.canAdmin
  val owner = role.owner
  val ordersLive = ir.vil3ntec.tohid.ui.OrdersLive.enabled
  val chatLive = ir.vil3ntec.tohid.data.ShopChatSync.config.value?.enabled == true
  val flags = ModuleFlags.on.value
  val storefront = StorefrontGate.visible
  val delivery = DeliveryGate.visible
  val availability = ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability.current
  val groups = remember(canAdmin, ordersLive, storefront, delivery, chatLive, flags, availability, ir.vil3ntec.tohid.core.i18n.I18n.lang) {
    val access = MoreLayout.access(canAdmin, ordersLive, chatLive, storefront, delivery, flags)
    val extras = V3Modules.entries(Place.MORE, access).mapNotNull { e -> e.group?.let { DeskMenu.Extra(e.id, e.label(), e.route, it) } }
    DeskMenu.sidebar(canAdmin, ordersLive = ordersLive, storefrontLive = storefront, deliveryLive = delivery, chatLive = chatLive, extras = extras)
      .mapNotNull { group ->
        val items = group.items.filter { availability.visible(it.target) }
        items.takeIf { it.isNotEmpty() }?.let { group.copy(items = it) }
      }
  }
  val footer = remember(canAdmin, ir.vil3ntec.tohid.core.i18n.I18n.lang) { DeskMenu.sidebarFooter(canAdmin) }
  val all = remember(groups, footer) { groups.flatMap { it.items } + footer }
  var picked by rememberSaveable { mutableStateOf<String?>(null) }
  val selected = remember(all, current, path, picked) { DeskSidebarModel.selected(all, current, path, picked) }
  LaunchedEffect(current, path) { if (picked != null && selected != picked) picked = null }
  var folded by rememberSaveable { mutableStateOf(emptyList<String>()) }
  LaunchedEffect(selected, compact) {
    if (!compact) groups.firstOrNull { g -> g.items.any { it.id == selected } }?.let { group ->
      if (group.title in folded) folded = folded - group.title
    }
  }
  var offSheet by remember { mutableStateOf<String?>(null) }
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val pick: (DeskMenu.Item) -> Unit = { item -> picked = item.id; onPick(item.target) }

  Column(
    Modifier
      .width(if (compact) DeskSize.sidebarCompact else DeskSize.sidebar)
      .fillMaxHeight()
      .background(Brush.verticalGradient(listOf(TerminalRail.base, TerminalRail.depth)))
      .sideEdge(TerminalRail.line)
      .semantics { contentDescription = StrDesk.mainNav },
  ) {
    Brand(compact)
    LazyColumn(
      Modifier.weight(1f).fillMaxWidth(),
      contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = if (compact) DeskSpace.x2 else DeskSpace.x3, vertical = DeskSpace.x2),
    ) {
      groups.forEachIndexed { gi, group ->
        val shown = if (compact) group.items.filter { it.state == DeskMenu.State.LIVE } else group.items
        if (shown.isEmpty()) return@forEachIndexed
        if (group.title.isNotEmpty()) {
          item(key = "g:" + group.title) {
            if (compact) DeskDivider(Modifier.padding(vertical = DeskSpace.x1, horizontal = DeskSpace.x2), color = TerminalRail.line)
            else {
              val closed = group.title in folded
              Row(
                Modifier.fillMaxWidth().padding(top = if (gi == 0) 0.dp else DeskSpace.x2)
                  .heightIn(min = 32.dp)
                  .deskClickable(label = group.title, hover = TerminalRail.hover) {
                    folded = if (closed) folded - group.title else folded + group.title
                  }
                  .padding(horizontal = DeskSpace.x2).semantics { heading() },
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(group.title, Modifier.weight(1f), style = DeskType.caption, color = TerminalRail.secondary)
                Icon(if (closed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                  null, tint = TerminalRail.secondary, modifier = Modifier.size(16.dp))
              }
            }
          }
        }
        if (!compact && group.title in folded) return@forEachIndexed
        items(shown, key = { "i:" + it.id }) { item ->
          when (item.state) {
            DeskMenu.State.LIVE -> SideItem(item, selected == item.id, badges[item.id] ?: 0, compact) { pick(item) }
            DeskMenu.State.OFF -> OffItem(item) { offSheet = item.id }
            //  «در دست ساخت»: دیده می‌شود ولی کلیک ندارد (امروز هیچ ردیفی چنین نیست — `DeskMenuTest`)
            DeskMenu.State.SOON -> SoonItem(item)
          }
        }
      }
    }
    //  پایینِ منو: تنظیمات و «همهٔ بخش‌ها»، سپس جمع/باز و پنهان
    DeskDivider(color = TerminalRail.line)
    Column(Modifier.padding(horizontal = DeskSpace.x3, vertical = DeskSpace.x2), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      footer.forEach { item -> SideItem(item, selected == item.id, 0, compact) { pick(item) } }
      val canToggle = mode == RailMode.FULL || mode == RailMode.COMPACT
      if (canToggle) {
        Spacer(Modifier.height(DeskSpace.x1))
        if (compact) {
          ModeButton(if (rtl) Icons.Outlined.ChevronLeft else Icons.Outlined.ChevronRight, StrShell.openMenu, Modifier.fillMaxWidth()) { onMode(RailMode.FULL) }
        } else Row(verticalAlignment = Alignment.CenterVertically) {
          ModeButton(if (rtl) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft, StrShell.collapseMenu, Modifier.weight(1f), label = StrShell.collapseMenu) {
            onMode(RailMode.COMPACT)
          }
          Spacer(Modifier.width(DeskSpace.x1))
          ModeButton(Icons.Outlined.VisibilityOff, StrDesk.hideMenu) { onMode(RailMode.HIDDEN) }
        }
      }
    }
  }
  offSheet?.let { id -> DeskOff.info(id, owner, canAdmin)?.let { DeskOffSheet(it, onPick, onDismiss = { offSheet = null }) } }
}

/** انتخابِ ردیفِ روشن — خالص، برای آزمون */
internal object DeskSidebarModel {
  /**
   *  1) ردیفی که همین حالا زده شد و صفحهٔ باز مالِ آن است؛ 2) ردیفی که مسیرش دقیقاً صفحهٔ باز است؛ 3) شناسهٔ منوییِ صفحه
   *  (`V3Modules.railId`)؛ 4) ردیفی که ریشهٔ مسیرش همان ریشه است.
   */
  fun selected(items: List<DeskMenu.Item>, current: String, path: String, picked: String?): String? {
    val live = items.filter { it.state == DeskMenu.State.LIVE }
    fun root(target: String) = runCatching { V3Modules.railId(target) }.getOrDefault(target)
    fun base(p: String) = runCatching { ir.vil3ntec.tohid.core.nav.RoutePaths.normalize(V3Modules.table.canonical(p)) }.getOrDefault(p)
    live.firstOrNull { it.id == picked && root(it.target) == current }?.let { return it.id }
    if (path.isNotEmpty()) {
      val here = base(path)
      live.firstOrNull { base(it.target) == here }?.let { return it.id }
    }
    live.firstOrNull { it.id == current }?.let { return it.id }
    return live.firstOrNull { root(it.target) == current }?.id
  }
}

/** آیکنِ هر ردیف — همان آیکنِ ورودیِ ماژول («بیشتر» ِ گوشی)، و برای ردیف‌های بی‌ماژول آیکنِ هم‌معنا */
internal fun deskIcon(id: String): ImageVector {
  val key = id.removePrefix("off:")
  return when (key) {
    "dashboard", "home" -> Icons.Rounded.SpaceDashboard
    "sale" -> Icons.Rounded.PointOfSale
    "sales", "history" -> Icons.AutoMirrored.Rounded.ReceiptLong
    "debtors" -> Icons.Rounded.PeopleAlt
    "receipts" -> Icons.Rounded.SouthWest
    "promos" -> Icons.Rounded.Discount
    "orders" -> Icons.Rounded.ShoppingBag
    "fulfil", "delivery" -> Icons.Rounded.LocalShipping
    "storefront" -> Icons.Rounded.Storefront
    "products" -> Icons.Rounded.Inventory2
    "warehouse" -> Icons.Rounded.Warehouse
    "purchasing" -> Icons.Rounded.ShoppingCartCheckout
    "expenses" -> Icons.Rounded.AccountBalanceWallet
    "reports" -> Icons.Rounded.Insights
    "admin" -> Icons.Rounded.Hub
    "team" -> Icons.Rounded.Groups
    "app" -> Icons.Rounded.SystemUpdateAlt
    "devices" -> Icons.Rounded.Devices
    "settings" -> Icons.Rounded.Tune
    "profile", "account" -> Icons.Rounded.ManageAccounts
    "invoices", "sales/table" -> Icons.AutoMirrored.Rounded.ReceiptLong
    "more" -> Icons.Rounded.Apps
    else -> ENTRY_ICONS[key] ?: Icons.Rounded.Widgets
  }
}

private val ENTRY_ICONS: Map<String, ImageVector> by lazy {
  V3Modules.ALL.flatMap { it.entries }.associate { it.id to it.icon }
}

@Composable
private fun Brand(compact: Boolean) {
  Row(
    Modifier.fillMaxWidth().height(DeskSize.header).padding(horizontal = if (compact) 0.dp else DeskSpace.x4),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start,
  ) {
    Box(Modifier.semantics { contentDescription = Str.appName }) {
      ir.vil3ntec.tohid.ui.v3.onboarding.BrandMark(36.dp)
    }
    if (!compact) {
      Spacer(Modifier.width(DeskSpace.x3))
      Column(Modifier.weight(1f)) {
        Text(Str.appName, style = DeskType.bodyStrong.copy(fontWeight = FontWeight.Bold), color = TerminalRail.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(StrNav.shopManagement, style = DeskType.caption.copy(fontWeight = FontWeight.Medium), color = TerminalRail.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
  DeskDivider(color = TerminalRail.line)
}

@Composable
private fun SideItem(item: DeskMenu.Item, selected: Boolean, badge: Int, compact: Boolean, onClick: () -> Unit) {
  val c = Desk.colors
  val glyph = if (selected) DeskHues.tone(item.id).ink else when (item.id) {
    "debtors", "expenses" -> TerminalRail.rose
    "receipts", "sale", "reports" -> TerminalRail.mint
    "products", "home", "dashboard", "team" -> TerminalRail.sky
    "sales", "history", "warehouse", "admin" -> TerminalRail.lilac
    "purchasing", "promos", "orders" -> TerminalRail.amber
    else -> TerminalRail.secondary
  }
  val selectedShape = RoundedCornerShape(50, 0, 0, 50)
  val icon = remember(item.id) { deskIcon(item.id) }
  val tip = item.key.takeIf { it.isNotEmpty() }
  if (compact) {
    DeskTooltip(item.label, tip) {
      Box(
        Modifier
          .fillMaxWidth()
          .height(DeskSize.navItem + 2.dp)
          .then(if (selected) Modifier.joinWorkspace(c.app, compact) else Modifier)
          .deskClickable(hover = TerminalRail.hover, label = item.label, selected = selected, shape = if (selected) selectedShape else DeskRadius.controlShape, selectedFill = c.app) { onClick() }
          .semantics { this.selected = selected; contentDescription = item.label },
        contentAlignment = Alignment.Center,
      ) {
        Box(
          Modifier.size(DeskSize.navTile + 4.dp),
          contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = glyph, modifier = Modifier.size(DeskSize.navIcon)) }
        if (badge > 0) DeskBadge(badge, Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = 2.dp))
      }
    }
    return
  }
  val row: @Composable () -> Unit = {
    Row(
      Modifier
        .fillMaxWidth()
        .height(DeskSize.navItem)
        .then(if (selected) Modifier.joinWorkspace(c.app, compact) else Modifier)
        .deskClickable(hover = TerminalRail.hover, label = item.label, selected = selected, shape = if (selected) selectedShape else DeskRadius.controlShape, selectedFill = c.app) { onClick() }
        .semantics(mergeDescendants = true) { this.selected = selected }
        .padding(start = DeskSpace.x2, end = DeskSpace.x2),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        Modifier.size(DeskSize.navTile),
        contentAlignment = Alignment.Center,
      ) { Icon(icon, contentDescription = null, tint = glyph, modifier = Modifier.size(DeskSize.navIcon)) }
      Spacer(Modifier.width(DeskSpace.x3))
      Text(
        item.label,
        Modifier.weight(1f),
        style = if (selected) DeskType.navItem.copy(fontWeight = FontWeight.SemiBold) else DeskType.navItem,
        color = if (selected) c.brandInk else TerminalRail.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (badge > 0) {
        Spacer(Modifier.width(DeskSpace.x1))
        DeskBadge(badge)
      }
    }
  }
  if (tip != null) DeskTooltip(item.label, tip) { row() } else row()
}

/** بخشِ ساخته‌شده‌ای که برای این دکان خاموش است — کم‌رنگ با نشانِ «خاموش»؛ زدن ⇒ برگهٔ «چطور روشن می‌شود» */
@Composable
private fun OffItem(item: DeskMenu.Item, onOpen: () -> Unit) {
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = DeskSize.navItem)
      .deskClickable(hover = TerminalRail.hover, label = StrDeskOff.whyOff, onClick = onOpen)
      .semantics { stateDescription = StrDeskOff.badge }
      .padding(start = DeskSpace.x2, end = DeskSpace.x2),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(DeskSize.navTile).clip(DeskRadius.tileShape).background(TerminalRail.hover), contentAlignment = Alignment.Center) {
      Icon(deskIcon(item.id), contentDescription = null, tint = TerminalRail.secondary, modifier = Modifier.size(DeskSize.navIcon))
    }
    Spacer(Modifier.width(DeskSpace.x3))
    Text(item.label, Modifier.weight(1f, fill = false), style = DeskType.navItem, color = TerminalRail.secondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.width(DeskSpace.x2))
    Text(
      StrDeskOff.badge,
      Modifier.clip(DeskRadius.pillShape).background(TerminalRail.hover).padding(horizontal = 6.dp, vertical = 1.dp),
      style = DeskType.badge,
      color = TerminalRail.secondary,
      maxLines = 1,
    )
  }
}

/** بخشِ ساخته‌نشده — بی‌کلیک، با نشانِ «در دست ساخت» (متن + رنگ) */
@Composable
private fun SoonItem(item: DeskMenu.Item) {
  Row(Modifier.fillMaxWidth().height(DeskSize.navItem).padding(horizontal = DeskSpace.x2), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(DeskSize.navTile).clip(DeskRadius.tileShape).background(TerminalRail.hover), contentAlignment = Alignment.Center) {
      Icon(deskIcon(item.id), contentDescription = null, tint = TerminalRail.secondary, modifier = Modifier.size(DeskSize.navIcon))
    }
    Spacer(Modifier.width(DeskSpace.x3))
    Text(item.label, Modifier.weight(1f, fill = false), style = DeskType.navItem, color = TerminalRail.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.width(DeskSpace.x2))
    Text(DeskMenu.SOON_LABEL, style = DeskType.badge, color = TerminalRail.secondary, maxLines = 1)
  }
}

@Composable
private fun ModeButton(icon: ImageVector, tip: String, modifier: Modifier = Modifier, label: String? = null, onClick: () -> Unit) {
  DeskTooltip(tip) {
    Row(
      modifier.height(DeskSize.controlSmall).deskClickable(hover = TerminalRail.hover, label = tip, role = Role.Button, onClick = onClick).padding(horizontal = DeskSpace.x2),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = if (label == null) Arrangement.Center else Arrangement.Start,
    ) {
      Icon(icon, contentDescription = if (label == null) tip else null, tint = TerminalRail.secondary, modifier = Modifier.size(18.dp))
      if (label != null) {
        Spacer(Modifier.width(DeskSpace.x2))
        Text(label, style = DeskType.secondary, color = TerminalRail.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

/** نوارِ رنگیِ ۳dp لبهٔ آغازِ ردیفِ فعال (در راست‌به‌چپ لبهٔ راست) */
// Continue the active tab through the gutter. Mirror the two small concave joins in RTL.
private fun Modifier.joinWorkspace(color: Color, compact: Boolean): Modifier = drawWithCache {
  val edge = (if (compact) DeskSpace.x2 else DeskSpace.x3).toPx()
  val side = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
  val x = (if (side < 0) 0f else size.width) + side * edge
  val r = edge * 0.9f
  val h = size.height
  val path = Path().apply {
    moveTo(x, -r)
    quadraticTo(x, 0f, x - side * r, 0f)
    lineTo(x - side * (edge + 1f), 0f)
    lineTo(x - side * (edge + 1f), h)
    lineTo(x - side * r, h)
    quadraticTo(x, h, x, h + r)
    close()
  }
  onDrawBehind { drawPath(path, color) }
}

private fun Modifier.sideEdge(color: Color): Modifier = drawBehind {
  val x = if (layoutDirection == LayoutDirection.Rtl) 0.5f else size.width - 0.5f
  drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
}
