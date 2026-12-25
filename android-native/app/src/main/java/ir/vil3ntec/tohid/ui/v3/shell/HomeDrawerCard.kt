package ir.vil3ntec.tohid.ui.v3.shell

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import ir.vil3ntec.tohid.ui.theme.ChatColors
import ir.vil3ntec.tohid.ui.v3.v3LiveFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrA11y
import ir.vil3ntec.tohid.core.i18n.StrHome
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.ui.screens.MotionSpec
import ir.vil3ntec.tohid.ui.screens.v3Text
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.Shop
import ir.vil3ntec.tohid.ui.v3.V3HeroCard
import ir.vil3ntec.tohid.ui.v3.V3HeroChip
import ir.vil3ntec.tohid.ui.v3.rememberCountUp
import ir.vil3ntec.tohid.ui.v3.v3PagerItem
import ir.vil3ntec.tohid.ui.v3.v3Pressable

/** صفحه‌های کادرِ پنهان */
internal object DrawerPages {
  const val DRAWER = 0
  const val SAFE = 1
  const val COUNT = 2
}

/**
 *  سرخطِ خانه (HOME-V2 §۲٫۱): نامِ دکان با ˅ (⇐ حساب و انتخابِ دکان) و زنگ با نقطهٔ هشدار.
 *  بی هیچ چیزِ دیگر.
 */
@Composable
internal fun DashboardChat(onOpen: (String) -> Unit, dashboardVisible: Boolean, data: ir.vil3ntec.tohid.data.ShopData?) {
  val p = PhoneV3.colors
  val support = ir.vil3ntec.tohid.ui.v3.account.AccountPaths.SUPPORT
  if (ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability.current.visible(support)) {
    val enabled = ir.vil3ntec.tohid.ui.v3.account.support.assistantAllowed()
    val live = ir.vil3ntec.tohid.ui.v3.rememberV3Live()
    var robot by remember(enabled, dashboardVisible) { mutableStateOf(false) }
    if (enabled && dashboardVisible) {
      ir.vil3ntec.tohid.ui.v3.V3LiveEffect(live = live) {
        robot = false
        while (true) {
          kotlinx.coroutines.delay(5000L)
          robot = !robot
        }
      }
    }
    val unread = enabled && dashboardVisible && data != null &&
      ir.vil3ntec.tohid.ui.v3.money.shoppingUnread(data)
    val phase = if (dashboardVisible && ir.vil3ntec.tohid.ui.screens.Motion.enabled) {
      v3LiveFloat(0f, 360f, infiniteRepeatable(tween(3600, easing = LinearEasing)), "chat-rim", live)
    } else null
    androidx.compose.animation.Crossfade(targetState = robot, modifier = live.area,
      animationSpec = MotionSpec.tweenOf(180), label = "support-switch") { assistant ->
      val accent = ir.vil3ntec.tohid.ui.v3.account.support.chatAccent(assistant)
      val edge = ChatColors.edge(assistant)
      val label = if (assistant) ir.vil3ntec.tohid.core.i18n.StrSimpleAsk.assistant else ir.vil3ntec.tohid.core.i18n.Str.support
      val glow = edge.copy(alpha = .48f)
      Box {
        Row(
          Modifier.widthIn(min = 106.dp, max = 132.dp).heightIn(min = 42.dp)
            .shadow(6.dp, CircleShape, ambientColor = glow, spotColor = glow)
            .clip(CircleShape).background(p.card)
            .background(Brush.horizontalGradient(listOf(edge.copy(.13f), accent.copy(.04f))))
            .drawWithCache {
              val rim = Brush.sweepGradient(listOf(accent, edge, edge.copy(.32f), accent, p.card, edge, accent))
              val radius = CornerRadius(size.height / 2f)
              val stroke = Stroke(3.5.dp.toPx())
              onDrawWithContent {
                drawContent()
                val x = (phase?.value ?: 0f) / 360f * size.width * 1.8f - .4f * size.width
                drawRoundRect(rim, cornerRadius = radius, style = stroke)
                if (phase != null) {
                  val shine = Brush.horizontalGradient(listOf(edge.copy(0f), edge, p.card, edge, edge.copy(0f)),
                    x - size.width * .24f, x + size.width * .24f)
                  drawRoundRect(shine, cornerRadius = radius, style = stroke)
                }
              }
            }
            .v3Pressable(label = label) { onOpen(if (assistant) "$support?mode=assistant" else support) }
            .padding(horizontal = 10.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
          Icon(if (assistant) Icons.Outlined.SmartToy else Icons.Outlined.SupportAgent,
            contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
          Text(label, style = v3Text(14, FontWeight.Bold, 20), color = accent, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
        if (assistant && unread) Box(Modifier.align(Alignment.TopEnd)) { ir.vil3ntec.tohid.ui.v3.money.Dot() }
      }
    }
    Spacer(Modifier.width(8.dp))
  }
}

@Composable
internal fun HomeHeader(view: HomeView, onOpen: (String) -> Unit, modifier: Modifier = Modifier, dashboardVisible: Boolean = true, data: ir.vil3ntec.tohid.data.ShopData? = null) {
  val p = PhoneV3.colors
  //  بلندی کمینه است: با درشتیِ نوشتهٔ ×۲ نامِ دکان بریده نمی‌شود
  Row(modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
    val menu = LocalBusinessMenu.current
    val title = menu?.title ?: view.shopName
    var expanded by remember(title) { mutableStateOf(false) }
    Box(Modifier.weight(1f)) {
      Row(
        Modifier.clip(RoundedCornerShape(12.dp)).v3Pressable(label = title) {
            if (menu == null) onOpen(ShellTargets.PROFILE) else expanded = true
          }
          .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(title, color = p.ink, style = v3Text(20, FontWeight.Bold, 28), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(2.dp))
        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = p.inkMuted, modifier = Modifier.size(22.dp))
      }
      if (menu != null) BusinessDropdown(menu, expanded, { expanded = false }, onOpen)
    }
    DashboardChat(onOpen, dashboardVisible, data)
    Box(
      Modifier.v3Pressable(label = StrKit.notifications, scale = 0.92f) { onOpen(ShellTargets.notifications()) }
        .size(42.dp).clip(CircleShape).background(p.card).border(1.dp, p.hairline, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Outlined.Notifications, contentDescription = StrKit.notifications, tint = p.ink, modifier = Modifier.size(22.dp))
      if (view.bellDot) Box(
        Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 10.dp).size(9.dp).clip(CircleShape)
          .background(Shop.colors.danger).border(1.5.dp, p.card, CircleShape),
      )
    }
  }
}

/**
 *  نشانهٔ کادرِ پنهان: دستگیرهٔ ۳۶×۴ زیرِ سرخط و تا نخستین باز شدن یک بار «برای صندوق پایین
 *  بکشید». با کشیدن دستگیره کمی پهن می‌شود و راهنما محو (`progress`، فقط در draw). زدن هم
 *  کادر را باز/بسته می‌کند — برای کسی که کشیدن برایش سخت است. صفحه‌خوان: «صندوق، بسته/باز» (دستگیره بی نوشته است).
 */
@Composable
internal fun PullHandle(shown: Boolean, hint: Boolean, progress: () -> Float, onToggle: () -> Unit, modifier: Modifier = Modifier) {
  val p = PhoneV3.colors
  Column(
    modifier
      .fillMaxWidth()
      .v3Pressable(label = if (shown) StrHome.hideDrawer else StrHome.showDrawer, role = Role.Button, scale = 1f, onClick = onToggle)
      .semantics {
        contentDescription = StrHome.drawer
        stateDescription = if (shown) StrA11y.expanded else StrA11y.collapsed
      }
      .padding(top = 2.dp, bottom = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      Modifier
        .graphicsLayer { scaleX = 1f + 0.35f * progress() }
        .size(width = 36.dp, height = 4.dp)
        .clip(CircleShape)
        .background(p.chevron),
    )
    if (hint && !shown) {
      Spacer(Modifier.height(6.dp))
      Text(
        StrHome.pullHint,
        style = v3Text(12, FontWeight.Medium, 16),
        color = p.inkMuted,
        maxLines = 1,
        modifier = Modifier.graphicsLayer { alpha = 1f - progress() },
      )
    }
  }
}

/**
 *  محتوای کادرِ پنهان (HOME-V2 §۱): ورق‌خورِ افقیِ «صندوق» و «گاوصندوق»، هر صفحه همان
 *  `V3HeroCard` ِ کادرِ اصلی (شعاعِ ۲۸، گرادیانِ تم، دو دایرهٔ نرم) با نشانگرِ صفحه پایینِ کادر.
 *  ورق با انگشت ۱:۱ و نشستنِ فنری؛ صفحهٔ کناری کمی کوچک و کم‌رنگ (`v3PagerItem`).
 */
@Composable
internal fun HomeDrawerPager(view: HomeView, state: PagerState, onOpen: (String) -> Unit, modifier: Modifier = Modifier, inset: Dp = 16.dp) {
  HorizontalPager(
    state = state,
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = inset),
    pageSpacing = 10.dp,
    flingBehavior = PagerDefaults.flingBehavior(state, snapAnimationSpec = MotionSpec.sheet()),
    key = { it },
  ) { page ->
    val m = Modifier.v3PagerItem(state, page)
    if (page == DrawerPages.DRAWER) DrawerFace(view, onOpen, m) else SafeFace(m)
  }
}

/** «صندوق»: نقدِ دخل همین حالا (همان قاعدهٔ `CashShift`)، سودِ امروز (برای کسی که می‌بیند)، دریافت / + / پرداخت */
@Composable
private fun DrawerFace(view: HomeView, onOpen: (String) -> Unit, modifier: Modifier) {
  val cash = rememberCountUp(view.cash)
  val profit = view.profit
  V3HeroCard(
    title = StrHome.drawer,
    label = if (view.shiftOpen) StrHome.drawerCash else StrHome.todayCashClosed,
    value = "${money(cash)} ؋",
    caption = when {
      profit == null -> StrHome.invoicesToday(view.todayCount)
      profit < 0 -> StrHome.todayLoss + " " + "${money(kotlin.math.abs(profit))} ؋"
      else -> StrHome.todayProfit + " " + "${money(profit)} ؋"
    },
    chips = listOf(
      V3HeroChip(StrHome.receive, Icons.Outlined.SouthWest) { onOpen(ShellTargets.RECEIVE) },
      V3HeroChip(StrHome.newSale, Icons.Rounded.Add) { onOpen(ShellTargets.NEW_SALE) },
      V3HeroChip(StrHome.pay, Icons.Outlined.NorthEast) { onOpen(ShellTargets.PAY) },
    ),
    pages = DrawerPages.COUNT,
    page = DrawerPages.DRAWER,
    modifier = modifier,
  )
}

/** «گاوصندوق»: جای‌نگهدار تا `SafeEngine` (SAFE-V1) — همان قالب، بی عددِ ساختگی */
@Composable
private fun SafeFace(modifier: Modifier) {
  V3HeroCard(
    title = StrHome.safe,
    value = "—",
    caption = StrHome.safeSoon,
    pages = DrawerPages.COUNT,
    page = DrawerPages.SAFE,
    modifier = modifier,
  )
}
