package ir.vil3ntec.tohid.ui.v3.account.support

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.theme.ChatColors
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.ThemeStore
import ir.vil3ntec.tohid.ui.v3.V3LiveEffect
import ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout
import ir.vil3ntec.tohid.ui.v3.rememberV3Live
import ir.vil3ntec.tohid.ui.v3.v3LiveFloat

@Composable
internal fun rememberChatLight(active: Boolean, bot: Boolean): ChatLight {
  val live = rememberV3Live()
  val hover = remember { MutableInteractionSource() }
  val hovered by hover.collectIsHoveredAsState()
  val desktop = LocalDeskLayout.current
  val animate = active && Motion.enabled
  val phase = when {
    !animate -> null
    desktop && !hovered -> {
      // Finish the sweep and release the frame clock while the desktop till is idle.
      val sweep = remember { Animatable(0f) }
      V3LiveEffect(bot, live = live) {
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(1320))
      }
      sweep.asState()
    }
    else -> v3LiveFloat(0f, 1f, infiniteRepeatable(tween(9600, easing = LinearEasing)), "chat-rim", live)
  }
  val ink = ChatColors.gradient(ThemeStore.theme, PhoneV3.colors.source.isDark)
  return remember(phase, ink, live, hover) {
    ChatLight(phase, ink, live.area.hoverable(hover))
  }
}

internal class ChatLight(private val phase: State<Float>?, private val ink: ChatColors.Gradient, private val area: Modifier) {
  fun icon(bot: Boolean) = if (bot) ink.end else ink.start

  // Mask the moving gradient to the outline, leaving the surface untouched.
  fun rim(radius: Dp): Modifier = area.drawWithCache {
    val r = minOf(radius.toPx(), size.height / 2, size.width / 2)
    val stroke = minOf(1.1.dp.toPx(), r)
    fun contour(inset: Float) = RoundRect(Rect(inset, inset, size.width - inset, size.height - inset), CornerRadius(r - inset))
    val ring = Path().apply {
      fillType = PathFillType.EvenOdd
      addRoundRect(contour(0f))
      addRoundRect(contour(stroke))
    }
    val spectrum = Brush.sweepGradient(listOf(
      ink.start.copy(alpha = .65f), ink.middle.copy(alpha = .48f), ink.end.copy(alpha = .8f),
      ink.middle.copy(alpha = .74f), ink.start.copy(alpha = .65f),
    ))
    onDrawWithContent {
      drawContent()
      clipPath(ring) {
        rotate((phase?.value ?: 0f) * 360f) { drawCircle(spectrum, radius = size.width + size.height) }
      }
    }
  }

  // Keep the gradient on the joined glyphs. The icon and container stay still.
  fun lettering() = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
      val cycle = listOf(ink.start, ink.middle, ink.end, ink.start, ink.middle, ink.end, ink.start)
      onDrawWithContent {
        drawContent()
        if (size.width > 0f) {
          val x = -(phase?.value ?: 0f) * size.width
          drawRect(Brush.horizontalGradient(cycle, x, x + size.width * 2f), blendMode = BlendMode.SrcIn)
        }
      }
    }
}
