package ir.vil3ntec.tohid.ui.v3

import androidx.compose.runtime.getValue
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.screens.MotionSpec
import ir.vil3ntec.tohid.ui.screens.MotionTokens
import kotlinx.coroutines.delay

/**
 *  حرکت‌های کیتِ نسخهٔ ۳ — از واژه‌نامهٔ `MotionTokens`/`MotionSpec` (`Motion.kt`).
 *
 *  • `V3PageSwitch`: فقط محتوای مقصد با حرکت کوتاه وارد می‌شود.
 *  • `V3ContainerTransform`: کارتِ فهرست تا صفحهٔ جزئیات بزرگ می‌شود و برمی‌گردد.
 *  • `rememberV3Stagger` + `Modifier.v3Stagger`: ورودِ پلکانیِ ردیف‌ها فقط بارِ اول.
 *  • `Modifier.v3Pressable`: کوچک‌شدنِ فنری + لرزشِ اختیاری + زدن.
 *  • `rememberCountUp`: شمارندهٔ عدد (پول/آمار) — عددِ پایانی همیشه دقیق.
 *  با «کاهشِ حرکت» (`Motion.enabled = false`) همه بی‌درنگ‌اند.
 */
@Composable
internal fun <T> V3CurrentPane(
  target: T,
  modifier: Modifier = Modifier,
  direction: (T, T) -> Int = { _, _ -> 0 },
  content: @Composable (T) -> Unit,
) {
  val previous = remember { mutableStateOf(target) }
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val motion = Motion.enabled
  // Only the destination owns focus, semantics and pixels, including interrupted transitions.
  key(target) {
    val offset = remember { direction(previous.value, target) }
    val progress = remember { Animatable(if (previous.value == target || !motion) 1f else 0f) }
    LaunchedEffect(motion) {
      if (motion && progress.value < 1f) progress.animateTo(1f, tween(MotionTokens.SHORT, easing = MotionTokens.EmphasizedDecelerate))
      else progress.snapTo(1f)
    }
    Box(modifier.graphicsLayer {
      val remaining = if (motion) 1f - progress.value else 0f
      alpha = 1f - 0.18f * remaining
      translationX = (if (rtl) -1 else 1) * offset * 8.dp.toPx() * remaining
    }, propagateMinConstraints = true) { content(target) }
  }
  SideEffect { previous.value = target }
}

@Composable
fun <T> V3PageSwitch(target: T, depth: (T) -> Int, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
  V3CurrentPane(target, modifier, { from, to -> depth(to).compareTo(depth(from)) }, content)
}

/**
 *  زدنی با کوچک‌شدنِ فنری (۰٫۹۷) و لرزشِ کوتاهِ اختیاری — همهٔ کاشی‌ها،
 *  ردیف‌ها، کارت‌ها و دکمه‌های کیت همین را دارند. [interaction] (اختیاری): همان منبعِ لمس را دکمه‌ها برای
 *  حالتِ فشرده و حلقهٔ تمرکز می‌خوانند (`V3Button`، `V3Fab`، ۶۹ p3).
 */
fun Modifier.v3Pressable(
  enabled: Boolean = true,
  label: String? = null,
  role: Role = Role.Button,
  scale: Float = 0.97f,
  haptic: Boolean = false,
  interaction: MutableInteractionSource? = null,
  onClick: () -> Unit,
): Modifier = composed {
  val own = remember { MutableInteractionSource() }
  val src = interaction ?: own
  val down by src.collectIsPressedAsState()
  val s by animateFloatAsState(if (down && enabled && Motion.enabled) scale else 1f, MotionSpec.press(), label = "v3press")
  val feedback = LocalHapticFeedback.current
  this
    .graphicsLayer { scaleX = s; scaleY = s }
    .clickable(src, indication = null, enabled = enabled, onClickLabel = label, role = role) {
      if (haptic) feedback.performHapticFeedback(HapticFeedbackType.LongPress)
      onClick()
    }
}

/**
 *  ورودِ پلکانی: هر کلید فقط **یک بار** و فقط تا `STAGGER_MAX` ردیفِ اول با
 *  تأخیر می‌آید؛ ردیفی که با پیمایش دوباره دیده شود بی‌درنگ است (برخلافِ
 *  `StaggeredItem`ِ قدیم که در فهرستِ بلند ردیفِ دور را دیر می‌آورد).
 */
@Stable
class V3StaggerState internal constructor() {
  internal val seen = mutableStateMapOf<Any, Boolean>()
}

@Composable
fun rememberV3Stagger(vararg keys: Any?): V3StaggerState = remember(*keys) { V3StaggerState() }

fun Modifier.v3Stagger(state: V3StaggerState, key: Any, index: Int): Modifier = composed {
  val first = remember(key) { state.seen.put(key, true) == null }
  val animate = first && Motion.enabled && index < MotionTokens.STAGGER_MAX
  val p = remember(key) { Animatable(if (animate) 0f else 1f) }
  LaunchedEffect(key) {
    if (p.value < 1f) {
      delay((index * MotionTokens.STAGGER_STEP).toLong())
      p.animateTo(1f, tween(MotionTokens.LONG, easing = MotionTokens.EmphasizedDecelerate))
    }
  }
  graphicsLayer {
    alpha = p.value
    translationY = (1f - p.value) * 14.dp.toPx()
  }
}

/**
 *  شمارندهٔ عدد: از عددِ پیشین تا عددِ تازه در `COUNT_UP` میلی‌ثانیه. محاسبه
 *  `Double` است (پولِ میلیاردی دقیق می‌ماند) و در پایان دقیقاً خودِ `target`.
 */
@Composable
fun rememberCountUp(target: Double): Double = rememberCountUpState(target).value

/**
 *  PERF-SCREEN — همان [rememberCountUp] (همان عدد در هر قاب)، ولی به‌صورتِ `State`: هر قابِ شمارش فقط جایی را از نو
 *  می‌سازد که `.value` را می‌خواند (کارتِ عدد)، نه کلِ صفحه‌ای که شمارنده را نگه داشته است.
 */
@Composable
fun rememberCountUpState(target: Double): State<Double> {
  val from = remember { doubleArrayOf(if (Motion.enabled) 0.0 else target) }
  val progress = remember { Animatable(if (Motion.enabled) 0f else 1f) }
  //  PERF-SCREEN: دیده نمی‌شود (زیرِ برگه، پس‌زمینه) ⇒ همان عددِ پایانی، بی قاب (`V3Live`)
  val live = rememberV3Live().active
  LaunchedEffect(target, live) {
    if (!Motion.enabled || !live) { progress.snapTo(1f); from[0] = target; return@LaunchedEffect }
    if (from[0] == target && progress.value >= 1f) return@LaunchedEffect
    progress.snapTo(0f)
    progress.animateTo(1f, tween(MotionTokens.COUNT_UP, easing = MotionTokens.EmphasizedDecelerate))
    from[0] = target
  }
  return remember(target) {
    derivedStateOf {
      val p = progress.value
      if (p >= 1f) target else from[0] + (target - from[0]) * p
    }
  }
}

/**
 *  بزرگ‌شدنِ کارت تا صفحه (container transform): فهرست با `Modifier.v3Container(key)`
 *  روی هر کارت، و جزئیات با همان کلید روی ظرفِ خودش؛ انتخاب که عوض شود، مرزِ
 *  کارت تا مرزِ جزئیات می‌کشد. بی‌حرکت ⇐ جابه‌جاییِ ساده.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
class V3ContainerScope internal constructor(
  internal val shared: SharedTransitionScope,
  internal val visibility: AnimatedVisibilityScope,
) {
  @Composable
  fun Modifier.v3Container(key: Any): Modifier =
    if (!Motion.enabled) this else with(shared) {
      this@v3Container.sharedBounds(
        rememberSharedContentState(key),
        visibility,
        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
      )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun <K : Any> V3ContainerTransform(
  selected: K?,
  modifier: Modifier = Modifier,
  list: @Composable V3ContainerScope.() -> Unit,
  detail: @Composable V3ContainerScope.(K) -> Unit,
) {
  SharedTransitionLayout(modifier) {
    AnimatedContent(
      targetState = selected,
      transitionSpec = {
        if (!Motion.enabled) EnterTransition.None togetherWith ExitTransition.None
        else fadeIn(tween(MotionTokens.MEDIUM)) togetherWith fadeOut(tween(MotionTokens.SHORT))
      },
      label = "v3container",
    ) { key ->
      val scope = V3ContainerScope(this@SharedTransitionLayout, this)
      if (key == null) scope.list() else scope.detail(key)
    }
  }
}

