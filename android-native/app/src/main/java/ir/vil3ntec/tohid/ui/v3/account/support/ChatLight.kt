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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.theme.ChatColors
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.V3LiveEffect
import ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout
import ir.vil3ntec.tohid.ui.v3.rememberV3Live
import ir.vil3ntec.tohid.ui.v3.v3LiveFloat
import kotlin.math.sin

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
    else -> v3LiveFloat(0f, 1f, infiniteRepeatable(tween(4400, easing = LinearEasing)), "chat-rim", live)
  }
  val ink = if (PhoneV3.colors.source.isDark) ChatColors.darkInk else ChatColors.lightInk
  return remember(phase, ink, live, hover) {
    ChatLight(phase, ink, live.area.hoverable(hover))
  }
}

internal class ChatLight(private val phase: State<Float>?, private val ink: List<Color>, private val area: Modifier) {
  // Two concentric contours mask the colour to the line. Only the three sparks extend outside it.
  fun rim(radius: Dp): Modifier = area.drawWithCache {
    val r = minOf(radius.toPx(), size.height / 2, size.width / 2)
    val stroke = minOf(1.8.dp.toPx(), r)
    fun contour(inset: Float) = RoundRect(Rect(inset, inset, size.width - inset, size.height - inset), CornerRadius(r - inset))
    val ring = Path().apply {
      fillType = PathFillType.EvenOdd
      addRoundRect(contour(0f))
      addRoundRect(contour(stroke))
    }
    val track = PathMeasure().apply { setPath(Path().apply { addRoundRect(contour(stroke / 2)) }, true) }
    val colors = ChatColors.rim
    val spectrum = Brush.sweepGradient(colors + colors.first())
    val sparks = listOf(colors[0], colors[2], colors[4])
    val halo = sparks.map { Brush.radialGradient(listOf(it.copy(.55f), it.copy(.16f), it.copy(0f)),
      center = Offset.Zero, radius = 7.dp.toPx()) }
    onDrawWithContent {
      val t = phase?.value ?: 0f
      drawContent()
      clipPath(ring) {
        rotate(t * 360f) { drawCircle(spectrum, radius = size.width + size.height) }
      }
      if (phase != null && track.length > 0f) {
        sparks.forEachIndexed { i, color ->
          val pos = track.getPosition(track.length * ((t + i / 3f) % 1f))
          val pulse = .8f + .2f * sin((t * 4f + i) * 6.283185f)
          translate(left = pos.x, top = pos.y) {
            drawCircle(halo[i], 7.dp.toPx(), Offset.Zero, alpha = pulse)
            drawCircle(color, 2.2.dp.toPx() * pulse, Offset.Zero)
            drawCircle(Color.White, 1.15.dp.toPx() * pulse, Offset.Zero)
          }
        }
      }
    }
  }

  // Animate the ink as one joined run so Arabic and Persian letters keep their shaping.
  fun lettering() = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
      val palette = ink + ink + ink.first()
      onDrawWithContent {
        drawContent()
        val x = -(phase?.value ?: 0f) * size.width
        drawRect(Brush.horizontalGradient(palette, x, x + size.width * 2f), blendMode = BlendMode.SrcIn)
      }
    }
}
