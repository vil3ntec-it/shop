package ir.vil3ntec.tohid.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.min
import kotlin.math.sin

/** The three folded faces traced from the supplied K, in the mark's own 256-unit coordinate space. */
internal class KarmodMark {
  private val stem = Path().apply {
    moveTo(1f, 56f); lineTo(85f, 0f); lineTo(85f, 175f); lineTo(72f, 179f)
    lineTo(72f, 225f); lineTo(1f, 255f); close()
  }
  private val heel = Path().apply {
    moveTo(1f, 235f); lineTo(72f, 175f); lineTo(72f, 225f); lineTo(1f, 255f); close()
  }
  private val leg = Path().apply {
    moveTo(66f, 172f); lineTo(116f, 124f); lineTo(250f, 252f); lineTo(143f, 250f); close()
  }
  private val ribbon = Path().apply {
    moveTo(1f, 159f); lineTo(159f, 22f); lineTo(256f, 22f)
    lineTo(124f, 133f); lineTo(73f, 179f); lineTo(1f, 238f); close()
  }
  private val ice = Color(0xFF74C9FF)
  private val blue = Color(0xFF0054FF)
  private val navy = Color(0xFF001964)
  private val clear = Color.Transparent
  private val spineInk = Brush.linearGradient(listOf(Color(0xFF0C327F), navy), Offset(0f, 0f), Offset(80f, 200f))
  private val foldInk = Brush.linearGradient(listOf(Color(0xFF103C9C), navy), Offset(6f, 200f), Offset(200f, 240f))
  private val ribbonInk = Brush.linearGradient(listOf(Color(0xFF1248E2), blue, Color(0xFF0863FF)), Offset(0f, 228f), Offset(232f, 22f))
  private val bloom = Brush.radialGradient(listOf(ice.copy(alpha = 0.36f), ice.copy(alpha = 0.14f), ice.copy(alpha = 0f)), Offset(128f, 128f), 226f)

  private fun phase(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
  private fun settle(p: Float): Float {
    val rest = 1f - p
    return 1f - rest * rest * rest
  }

  private val hinge = Offset(1f, 238f)
  private val legJoint = Offset(103f, 145f)
  private val cutEdge = Color(0xFF153888)
  private val glint = Path().apply {
    moveTo(0f, -7f); lineTo(1.2f, -1f); lineTo(9f, 0f); lineTo(1.2f, 1f)
    lineTo(0f, 7f); lineTo(-1.2f, 1f); lineTo(-9f, 0f); lineTo(-1.2f, -1f); close()
  }

  private fun pulse(p: Float) = sin(kotlin.math.PI.toFloat() * p).coerceAtLeast(0f)

  private fun DrawScope.foldRibbon(t: Float) {
    val opening = phase(t, .19f, .62f)
    if (opening == 0f) return
    val spread = opening * opening * (3f - 2f * opening)
    val lift = pulse(opening)
    val sheen = phase(t, .41f, .80f)
    // Project the face around its lower diagonal edge, then settle it onto the two dark faces.
    rotate(-40.3f, hinge) {
      scale(1f, .045f + .955f * spread, hinge) {
        rotate(40.3f, hinge) {
          translate(left = 2f * lift, top = 7f * lift) {
            drawPath(ribbon, cutEdge, alpha = .85f * lift)
          }
          drawPath(ribbon, ribbonInk, alpha = phase(opening, 0f, .13f))
          clipPath(ribbon) {
            drawLine(ice, Offset(0f, 159f), Offset(159f, 22f), 4.5f, alpha = lift)
            drawLine(Color.White, Offset(159f, 22f), Offset(256f, 22f), 3f, alpha = lift)
            if (sheen > 0f && sheen < 1f) {
              val x = -124f + 475f * sheen
              val band = Brush.linearGradient(
                0f to clear, .33f to ice.copy(alpha = .48f), .49f to Color.White.copy(alpha = .83f),
                .54f to ice.copy(alpha = .62f), 1f to clear,
                start = Offset(x, 125f), end = Offset(x + 63f, 153f),
              )
              drawPath(ribbon, band, alpha = pulse(sheen))
            }
          }
        }
      }
    }
    // A pinpoint reflection follows the polished top bevel and dies away at the tip.
    val travel = phase(t, .51f, .74f)
    if (travel > 0f && travel < 1f) {
      val point = Offset(159f + 96f * travel, 22f)
      val flash = pulse(travel)
      val halo = Brush.radialGradient(listOf(ice.copy(alpha = .78f), ice.copy(alpha = 0f)), point, 21f)
      drawCircle(halo, 21f, point, alpha = flash)
      translate(point.x, point.y) { scale(flash, flash, Offset.Zero) { drawPath(glint, Color.White) } }
    }
  }

  fun DrawScope.frame(t: Float, markWidth: Float) {
    val stemIn = settle(phase(t, 0f, .34f))
    val legIn = settle(phase(t, .08f, .48f))
    val lift = pulse(phase(t, 0f, .78f))
    val k = min(markWidth, size.minDimension) / 256f
    translate(center.x - 128f * k, center.y - 128f * k) {
      scale(k, k, Offset.Zero) {
        drawCircle(bloom, 226f, Offset(128f, 128f), alpha = lift)
        translate(top = (1f - stemIn) * 25f) {
          scale(.12f + .88f * stemIn, 1f, Offset(1f, 156f)) {
            drawPath(stem, spineInk, alpha = stemIn)
            drawPath(heel, foldInk, alpha = stemIn)
            clipPath(stem) {
              drawLine(ice, Offset(1f, 56f), Offset(85f, 0f), 3.6f, alpha = lift * .82f)
            }
          }
        }
        rotate(-46f * (1f - legIn), legJoint) {
          scale(.15f + .85f * legIn, legIn, legJoint) {
            drawPath(leg, foldInk, alpha = legIn)
            clipPath(leg) {
              drawLine(ice, Offset(116f, 124f), Offset(250f, 252f), 3.8f, alpha = lift * .58f)
            }
          }
        }
        foldRibbon(t)
      }
    }
  }

  companion object {
    const val durationMs = 1450
    fun opacity(t: Float) = ((1f - t) / .12f).coerceIn(0f, 1f)
  }
}
