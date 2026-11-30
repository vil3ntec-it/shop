package ir.vil3ntec.tohid.ui.v3.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import ir.vil3ntec.tohid.core.nav.DeepLink
import ir.vil3ntec.tohid.core.nav.Move
import ir.vil3ntec.tohid.core.nav.NavStack
import ir.vil3ntec.tohid.core.nav.RoutePaths

/**
 *  ناوبریِ برنامه — یک پشتهٔ نوع‌دار به‌جای `tab`/`sub` و دهها `var openX`ِ پیشین.
 *
 *  • `open(path)`: تبِ نوار ⇐ همان تب از نو؛ برگه و صفحه ⇐ رفتن به عمق (روی
 *    کامپیوتر صفحه‌ها هم‌سطح‌اند: تب + همین صفحه، مثلِ منوی کناری). نامِ قدیمی
 *    (`warehouse`) خودکار به مسیرِ امروز (`stock`) می‌رود.
 *  • `back()`: یک پله؛ در ریشهٔ تبی جز خانه ⇐ خانه؛ در خانه ⇐ false (برنامه بسته شود).
 *  • `openDeep(path)`: پیوندِ سرد (اعلان، `vill3n://app/…`) — پشته از زنجیرهٔ پدرها
 *    ساخته می‌شود تا «برگشت» به جای درست برود؛ وقتی پوسته پشتِ دروازه است (قفل،
 *    ساختِ دکان)، پیوند نگه داشته و بعد از عبور باز می‌شود.
 *  • `openForResult(path) { نتیجه -> }` و در مقصد `finish(نتیجه)` (مثلاً
 *    `debtors/new` ⇐ برگشت به صندوق با شناسهٔ قرض‌دارِ تازه). برگشتِ بی‌نتیجه ⇐ null.
 */
@Stable
class V3Nav(private val table: RouteTable, val home: String, initial: NavStack) {
  var stack: NavStack by mutableStateOf(initial)
    private set

  /** مسیرِ (پایهٔ) تب‌های نوارِ همین کاربر — پوسته می‌گذارد */
  var isTab: (String) -> Boolean = { it == home }

  /** چیدمانِ پهن (کامپیوتر/تبلتِ افقی): صفحه‌ها هم‌سطح */
  var wide: Boolean = false

  /**
   *  تبی که بخش‌های بیرون از نوار زیرش باز می‌شوند (گوشی: «بیشتر»؛ کامپیوتر: خانه). پیوندِ سرد
   *  به `stock/42` ⇐ `[more, stock, stock/42]`: «بیشتر» فعال است و برگشت به «بیشتر» می‌رود.
   */
  var sectionsRoot: String = home

  /** پوسته پشتِ دروازه است؟ (پیوندها نگه داشته می‌شوند) */
  var held: Boolean = false
    set(value) {
      field = value
      if (!value) pending?.let { p -> pending = null; openDeep(p) }
    }
  private var pending: String? = null
  private val results = HashMap<String, (String?) -> Unit>()

  /** دروازهٔ باز (`auth`، `lock`، …): تمام‌صفحه روی همه‌چیز، بیرونِ پشته */
  var gate: String? by mutableStateOf(null)
    private set

  val current: String get() = stack.current

  /** صفحهٔ زیرِ برگه‌ها (برگه روی صفحهٔ پیشین است و جایش را نمی‌گیرد) */
  val page: String get() = stack.entries.lastOrNull { table.resolve(it)?.route?.kind != RouteKind.SHEET } ?: stack.current
  val move: Move get() = stack.move
  /** «برگشت»ِ دستگاه کاری دارد؟ دروازهٔ باز هم بسته می‌شود (AUDIT-NAV N7) */
  val canBack: Boolean get() = gate != null || stack.canPop || stack.root != home

  fun resolve(path: String): Resolved? = table.resolve(path)

  fun open(path: String) {
    val p = table.canonical(path)
    val kind = table.resolve(p)?.route?.kind
    if (kind == RouteKind.GATE) { gate = p; return }
    //  رفتن درونِ صفحه همیشه روی پشته می‌نشیند، پهن یا باریک (AUDIT-NAV N3)؛ پرشِ هم‌سطح فقط `openFromRail`
    if (isTab(RoutePaths.normalize(p.substringBefore('?')))) toTab(p) else stack = stack.push(p)
  }

  /** Open a section under its directory, including destinations also used as tabs. */
  fun openFromMore(path: String) {
    val target = table.canonical(path)
    if (table.resolve(target)?.route?.kind == RouteKind.GATE) {
      gate = target
    } else {
      stack = stack.push(target)
    }
  }

  /**
   *  منوی کناری، فهرستِ فرمان و میان‌برهای کامپیوتر: بخشِ هم‌سطح — ریشهٔ تازهٔ همان بخش
   *  (پهن: `[root, بخش]`)، نه رفتن به عمقِ صفحهٔ جاری.
   */
  fun openFromRail(path: String) {
    val p = table.canonical(path)
    val kind = table.resolve(p)?.route?.kind
    if (kind == RouteKind.GATE) { gate = p; return }
    if (isTab(RoutePaths.normalize(p.substringBefore('?')))) {
      tabStacks.remove(RoutePaths.normalize(p.substringBefore('?')))
      stack = stack.switchTab(p)
      return
    }
    stack = if (wide && kind != RouteKind.SHEET) stack.jump(p) else stack.push(p)
  }

  /**
   *  پشتهٔ هر تب نگه داشته می‌شود (AUDIT-NAV N6): «محصولات ⇐ کالای ۴۲» ⇐ خانه ⇐ «محصولات»
   *  دوباره همان کالای ۴۲. زدنِ دوبارهٔ تبِ باز ⇐ ریشهٔ همان تب.
   */
  private val tabStacks = HashMap<String, List<String>>()

  /** مسیرهایی که هنوز در پشته‌ای هستند (پشتهٔ جاری، پشتهٔ تب‌های دیگر، دروازه) — بقیه فراموش می‌شوند */
  internal val alive: Set<String> get() = stack.entries.toSet() + tabStacks.values.flatten() + listOfNotNull(gate)

  /** ترتیبِ تب‌های نوار (پوسته می‌گذارد) — جهتِ لغزشِ تب از روی همین */
  var tabOrder: List<String> = emptyList()

  /** آخرین عوض شدنِ تب رو به جلو (تبِ بعدی در نوار) بود؟ */
  var tabForward: Boolean = true
    private set

  private fun toTab(p: String) {
    val target = RoutePaths.normalize(p.substringBefore('?'))
    val from = RoutePaths.normalize(stack.root.substringBefore('?'))
    tabForward = tabOrder.indexOf(target) >= tabOrder.indexOf(from)
    if (target == from) { stack = stack.switchTab(p); return }
    tabStacks[from] = stack.entries
    val saved = tabStacks.remove(target)
    stack = if (saved != null && '?' !in p) NavStack(saved, Move.SWITCH) else stack.switchTab(p)
  }

  /** برگشت از **همین** مسیر؛ اگر دیگر بالا نیست (نتیجه داده و برداشته شده)، هیچ کاری نمی‌کند */
  fun backFrom(path: String): Boolean {
    val g = gate
    if (g != null) return if (g == RoutePaths.normalize(path)) back() else false
    return if (stack.isTop(path)) back() else false
  }

  fun back(): Boolean {
    if (gate != null) { gate = null; return true }
    if (stack.canPop) {
      val top = stack.current
      stack = stack.pop()
      results.remove(top)?.invoke(null)
      return true
    }
    if (stack.root != home) {
      stack = stack.switchTab(home)
      return true
    }
    return false
  }

  fun replace(path: String) {
    stack = stack.replaceTop(table.canonical(path))
  }

  /**
   *  مسیری که هنوز صفحهٔ خودش را ندارد به نزدیک‌ترین صفحهٔ امروز می‌رود: اگر همان
   *  صفحه زیرش است برمی‌گردد (تکرار نمی‌شود)، وگرنه جای همین مسیر می‌نشیند.
   */
  fun redirect(path: String) {
    val target = table.canonical(path)
    val below = stack.entries.getOrNull(stack.entries.size - 2)
    stack = if (below == target) stack.pop() else stack.replaceTop(target)
  }

  /** دروازه گذشت ⇒ بسته و پیوندِ نگه‌داشته (اگر بود) باز می‌شود */
  fun passGate() {
    gate = null
  }

  fun switchTab(path: String) = toTab(table.canonical(path))

  fun openForResult(path: String, onResult: (String?) -> Unit) {
    open(path)
    results[stack.current] = onResult
  }

  fun finish(result: String?) {
    val top = stack.current
    if (stack.canPop) stack = stack.pop()
    results.remove(top)?.invoke(result)
  }

  fun openDeep(path: String) {
    if (held) { pending = path; return }
    val chain = table.chain(path)
    if (chain.isEmpty()) return
    val root = chain.first()
    val entries = when {
      isTab(RoutePaths.normalize(root.substringBefore('?'))) || root == home -> chain
      root == sectionsRoot -> chain
      else -> listOf(sectionsRoot) + chain
    }
    stack = NavStack(entries.takeLast(NavStack.MAX_DEPTH), Move.PUSH)
  }

  fun openLink(link: DeepLink) = openDeep(link.path)

  companion object {
    fun saver(table: RouteTable, home: String) = listSaver<V3Nav, String>(
      save = { it.stack.entries },
      restore = { V3Nav(table, home, NavStack.restore(it, home)) },
    )
  }
}

@Composable
fun rememberV3Nav(table: RouteTable, home: String): V3Nav =
  rememberSaveable(table, home, saver = V3Nav.saver(table, home)) { V3Nav(table, home, NavStack.of(home)) }

/** ناوبری از هر جای صفحه (`LocalV3Nav.current?.open(...)`) */
val LocalV3Nav = staticCompositionLocalOf<V3Nav?> { null }
