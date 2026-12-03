package ir.vil3ntec.tohid.ui.v3.nav

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import ir.vil3ntec.tohid.core.nav.Move
import ir.vil3ntec.tohid.ui.v3.v3BehindSheet
import ir.vil3ntec.tohid.ui.v3.V3CurrentPane
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExploreOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ToggleOff
import androidx.compose.runtime.Composable
import ir.vil3ntec.tohid.ui.screens.Motion
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.nav.Need
import ir.vil3ntec.tohid.core.guide.GuideHelp
import ir.vil3ntec.tohid.ui.v3.InvoiceLinks
import ir.vil3ntec.tohid.ui.v3.LocalInvoiceLinks
import ir.vil3ntec.tohid.ui.v3.LocalV3Guide
import ir.vil3ntec.tohid.ui.v3.sales.SalesPaths
import ir.vil3ntec.tohid.ui.v3.V3EmptyState
import ir.vil3ntec.tohid.ui.v3.V3Scaffold

/**
 *  نمایشِ مسیرِ باز — جای `when (current) { … }`ِ پیشینِ `AppRoot`.
 *
 *  • صفحه‌ها با حرکتِ shared-axis جابه‌جا می‌شوند (رفتن/برگشت/تب، آینه در
 *    راست‌به‌چپ) و حالتِ ذخیره‌پذیرِ هر صفحه (جای پیمایش، فیلتر) با برگشت
 *    می‌ماند (`SaveableStateHolder`).
 *  • برگه (`SHEET`) روی صفحهٔ زیرش کشیده می‌شود، نه جای آن.
 *  • دروازه (`GATE`) تمام‌صفحه روی همه‌چیز.
 *  • صفحهٔ امروزِ بی‌سربرگ (`Chrome.SHELL`) روی گوشی در `V3Scaffold` با عنوان و
 *    برگشت پیچیده می‌شود؛ کامپیوتر سربرگِ خودش را دارد.
 *  • بی‌دسترسی (نقش/پرچم) یا مسیرِ ناشناس ⇐ صفحهٔ آرامِ «دسترسی ندارید» با برگشت —
 *    هرگز پرشِ بی‌صدا به «بیشتر».
 */
@Composable
fun V3RouteHost(nav: V3Nav, shell: ShellContext, modifier: Modifier = Modifier) {
  val dir = LocalLayoutDirection.current
  val saved = rememberSaveableStateHolder()
  val stack = nav.stack
  val top = stack.current
  val topIsSheet = remember(top) { nav.resolve(top)?.route?.kind == RouteKind.SHEET } && stack.canPop
  val base = if (!topIsSheet) top
  else stack.entries.dropLast(1).lastOrNull { nav.resolve(it)?.route?.kind != RouteKind.SHEET } ?: top

  //  حالتِ ذخیره‌شدهٔ مسیری که دیگر در هیچ پشته‌ای نیست پاک می‌شود — حافظه بالا نمی‌رود و
  //  بازکردنِ دوباره از بالای صفحه است، نه از پیمایشِ کهنه (AUDIT-NAV F6)
  val seen = remember { HashSet<String>() }
  LaunchedEffect(stack) {
    seen += stack.entries
    val alive = nav.alive
    seen.filter { it !in alive }.forEach { saved.removeState(it); seen.remove(it) }
  }

  //  برگشتِ پیش‌نما (اندروید ۱۴+): صفحه پا‌به‌پای انگشت کمی کنار می‌رود و کوچک می‌شود؛
  //  رها ⇒ برگشت، لغو ⇒ سرِ جا. اندرویدِ قدیم و کامپیوتر: همان برگشتِ ساده (AUDIT-NAV M2)
  var backProgress by remember { mutableFloatStateOf(0f) }
  PredictiveBackHandler(enabled = stack.canPop && nav.gate == null && !topIsSheet) { events ->
    try {
      events.collect { e -> if (Motion.enabled) backProgress = e.progress }
      nav.back()
    } finally {
      backProgress = 0f
    }
  }
  val endSign = if (dir == LayoutDirection.Rtl) -1f else 1f
  //  کشیدنِ راست به چپ (از لبه یا هر جای صفحه که فرزندی آن را نخورد) ⇒ برگشت (۱۴۰۵/۰۸/۲۵ و ۲۶، `EdgeSwipe`): فقط گوشی، فقط وقتی برگشت هست، نه زیرِ برگه، دروازه یا سبدِ بازِ صندوق
  var edgeProgress by remember { mutableFloatStateOf(0f) }
  val edgeScope = rememberCoroutineScope()
  val edgeOn = !nav.wide && nav.canBack && nav.gate == null && !topIsSheet && !ir.vil3ntec.tohid.ui.components.pos.PhoneCartUi.sheetOpen.value

  //  «روی فاکتور که بزنم همان فاکتور» (`claude/e-rows-63q`): هر «فاکتور #n» ِ صفحه‌ها (`InvoiceRef`) با همین دفتر پیدا و با
  //  همین ناوبری باز می‌شود — همان صفحهٔ «نمایشِ فاکتور»
  val invoiceLinks = remember(shell.data, nav) { InvoiceLinks.of(shell.data) { id -> nav.open(SalesPaths.invoice(id)) } }
  CompositionLocalProvider(LocalV3Nav provides nav, LocalInvoiceLinks provides invoiceLinks, LocalSectionAvailability provides shell.availability) {
    V3CurrentPane(
      target = base,
      //  صفحهٔ زیرِ برگه تا ۰٫۹۶ کوچک می‌شود (`V3Sheet` خودش را می‌شمارد)
      modifier = (if (base.substringBefore('?') == SalesPaths.SALE) modifier else modifier.v3BehindSheet())
        .edgeSwipeBack(edgeOn, edgeScope, onProgress = { if (Motion.enabled) edgeProgress = it }) { nav.back() }
        .graphicsLayer {
          val p = backProgress
          if (p > 0f) {
            translationX = endSign * size.width * 0.12f * p
            scaleX = 1f - 0.08f * p
            scaleY = scaleX
          }
          //  کشیدنِ لبه: صفحه پا‌به‌پای انگشت کمی به چپ (لبهٔ فیزیکیِ راست در هر زبان)
          if (edgeProgress > 0f) translationX = -size.width * 0.25f * edgeProgress
        },
      //  کامپیوتر/پهن: صفحه‌ها هم‌سطح‌اند ⇐ محو، نه لغزشِ تمام‌عرض
      direction = { _, _ ->
        if (nav.wide) 0 else when (nav.move) {
          Move.PUSH -> 1
          Move.POP -> -1
          Move.SWITCH -> if (nav.tabForward) 1 else -1
          Move.NONE -> 0
        }
      },
    ) { path ->
      //  PERF-SCREEN: صفحهٔ زیرِ دروازه (قفل) پوشیده است — چیزِ زنده‌اش (`V3Live`) می‌ایستد
      saved.SaveableStateProvider(path) { CompositionLocalProvider(ir.vil3ntec.tohid.ui.v3.LocalV3Covered provides (nav.gate != null)) { RouteContent(path, nav, shell) } }
    }
    if (topIsSheet) CompositionLocalProvider(ir.vil3ntec.tohid.ui.v3.LocalV3Covered provides (nav.gate != null)) { RouteContent(top, nav, shell) }
    nav.gate?.let { RouteContent(it, nav, shell) }
  }
}

@Composable
private fun RouteContent(path: String, nav: V3Nav, shell: ShellContext) {
  val r = remember(path) { nav.resolve(path) }
  when {
    !shell.availability.enabled(path) -> Blocked(StrKit.notOnTitle, null, Icons.Outlined.ToggleOff, nav)
    r == null -> Blocked(StrKit.unknownRouteTitle, null, Icons.Outlined.ExploreOff, nav)
    !r.allowed(shell.access) -> {
      val serverFlag = (r.module.needs + r.route.needs).any { it != Need.MANAGE && it != Need.AUDIT && it !in shell.access.granted }
      val moduleOff = (r.module.flag != null && r.module.flag !in shell.access.flags) || (r.route.flag != null && r.route.flag !in shell.access.flags)
      if (serverFlag || moduleOff) Blocked(StrKit.notOnTitle, r.route.title(), Icons.Outlined.ToggleOff, nav)
      else Blocked(StrKit.noAccessTitle, r.route.title(), Icons.Outlined.Lock, nav, r.route.deniedBody?.invoke() ?: StrKit.noAccessBody)
    }
    else -> {
      val scope = RouteScope(r.args, nav, shell)
      //  OPS-06: راهنمای آمادهٔ صفحهٔ ریشهٔ هر بخش (`GuideHelp.forRoute`) برای دکمهٔ «راهنما» ِ سربرگ؛ برگه هیچ، و کامپیوتر
      //  دکمه را در سربرگِ خودش (`DeskHeader`) دارد
      val desk = LocalDeskLayout.current
      val guide = remember(path, desk) {
        if (desk || r.route.kind == RouteKind.SHEET) null else GuideHelp.forRoute(ir.vil3ntec.tohid.core.nav.RoutePaths.parse(path).first)
      }
      CompositionLocalProvider(LocalV3Guide provides guide, ir.vil3ntec.tohid.ui.v3.art.LocalCharacterRoute provides path) {
        //  هر جا که سربرگِ کامپیوتر (DeskHeader) نیست — گوشی و تبلت، باریک یا پهن (AUDIT-NAV N9) —
        //  صفحهٔ قدیم سربرگِ نسخهٔ ۳ می‌گیرد؛ برگشت فقط وقتی چیزی زیرش است (N8)
        if (r.route.chrome == Chrome.SHELL && !desk && r.route.kind != RouteKind.SHEET) {
          V3Scaffold(title = r.route.title(), onBack = scope.backOrNull) { pad ->
            Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) { r.route.content(scope) }
          }
        } else r.route.content(scope)
      }
    }
  }
}

/** «دسترسی ندارید» / «روشن نیست» / «پیدا نشد» — با برگشت */
@Composable
private fun Blocked(title: String, page: String?, icon: androidx.compose.ui.graphics.vector.ImageVector, nav: V3Nav, body: String? = null) {
  V3Scaffold(title = page ?: title, onBack = { nav.back() }, largeTitle = false) { pad ->
    Column(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
      V3EmptyState(icon, title, body = body, action = StrKit.back, onAction = { nav.back() })
    }
  }
}
