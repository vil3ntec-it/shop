package ir.vil3ntec.tohid.ui.v3

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

/** Attach the handle to a card or to a group heading. Keep the measured slots still until drop. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun SectionDragColumn(
  ids: List<String>,
  title: (String) -> String,
  gap: Dp,
  scroll: ScrollState,
  viewport: () -> ClosedFloatingPointRange<Float>,
  onHold: () -> Unit,
  onMove: (String, Int) -> Unit,
  holdOnRelease: Boolean = false,
  row: @Composable (String, Modifier) -> Unit,
) {
  val density = LocalDensity.current
  val gapPx = with(density) { gap.roundToPx() }
  val edge = with(density) { 48.dp.toPx() }
  val step = with(density) { 12.dp.toPx() }
  val heights = remember { mutableMapOf<String, Int>() }
  var drag by remember(ids) { mutableStateOf<SectionDrag?>(null) }
  val move by rememberUpdatedState(onMove)
  val hold by rememberUpdatedState(onHold)
  V3LiveEffect(drag?.item?.id) {
    while (true) {
      val active = drag ?: break
      val bounds = viewport()
      val offset = active.distance(scroll.value)
      val speed = when {
        active.finger < bounds.start + edge && active.item.top + offset > active.slots.first().top ->
          -((bounds.start + edge - active.finger) / edge).coerceIn(0f, 1f)
        active.finger > bounds.endInclusive - edge && active.item.bottom + offset < active.slots.last().bottom ->
          ((active.finger - bounds.endInclusive + edge) / edge).coerceIn(0f, 1f)
        else -> 0f
      }
      if (speed != 0f) scroll.scrollBy(speed * step)
      delay(16)
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(gap)) {
    ids.forEachIndexed { index, id -> key(id) {
      var handleTop by remember { mutableFloatStateOf(0f) }
      val handle = if (ids.size < 2) Modifier else Modifier
        .semantics(mergeDescendants = true) {
          contentDescription = title(id) + "، " + StrStockDecisions.editOrder
          customActions = buildList {
            if (index > 0) add(CustomAccessibilityAction(StrStockDecisions.moveUp) { move(id, index - 1); true })
            if (index < ids.lastIndex) add(CustomAccessibilityAction(StrStockDecisions.moveDown) { move(id, index + 1); true })
          }
        }
        .onGloballyPositioned { handleTop = it.positionInRoot().y }
        .pointerInput(ids, gapPx, scroll) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            if (ids.any { it !in heights }) return@awaitEachGesture
            var y = 0
            val slots = ids.map { item ->
              SectionSlot(item, y, heights.getValue(item)).also { y = it.bottom + gapPx }
            }
            // Pointer deltas use the same local transform for both positions, even as the card moves.
            var active = SectionDrag(slots, index, handleTop + press.position.y, scroll.value)
            drag = active
            if (!holdOnRelease) hold()
            try {
              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == press.id } ?: break
                if (change.isConsumed || event.changes.any { it.id != press.id && it.pressed }) break
                active = active.copy(finger = active.finger + change.position.y - change.previousPosition.y)
                drag = active
                change.consume()
                if (!change.pressed) {
                  val target = active.target(scroll.value)
                  if (target != index) move(id, target)
                  if (holdOnRelease) hold()
                  break
                }
              }
            } finally { drag = null }
          }
        }
      val held = drag?.item?.id == id
      Box(Modifier.fillMaxWidth().onSizeChanged { heights[id] = it.height }.zIndex(if (held) 1f else 0f)
        .graphicsLayer {
          translationY = drag?.translation(index, gapPx, scroll.value) ?: 0f
          scaleX = if (held) 1.015f else 1f
          alpha = if (held) 0.94f else 1f
        }) { row(id, handle) }
    } }
  }
}
