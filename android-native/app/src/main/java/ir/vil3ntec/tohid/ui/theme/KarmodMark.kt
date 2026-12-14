package ir.vil3ntec.tohid.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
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

  fun DrawScope.frame(t: Float, markWidth: Float) {
    val stemIn = settle(phase(t, 0f, .37f))
    val legIn = settle(phase(t, .10f, .55f))
    val front = settle(phase(t, .20f, .71f))
    val polish = phase(t, .46f, .80f)
    val light = sin(kotlin.math.PI.toFloat() * phase(t, .06f, .85f))
    val k = min(markWidth, size.minDimension) / 256f
    translate(center.x - 128f * k, center.y - 128f * k) {
      scale(k, k, Offset.Zero) {
        drawCircle(bloom, 226f, Offset(128f, 128f), alpha = light)
        translate(top = (1f - stemIn) * 38f) {
          drawPath(stem, spineInk, alpha = stemIn)
          drawPath(heel, foldInk, alpha = stemIn)
        }
        translate(left = 28f * (1f - legIn), top = 22f * (1f - legIn)) {
          drawPath(leg, foldInk, alpha = legIn)
        }
        // The reveal plane travels *along* the front ribbon, from its fold to its tip.
        if (front > 0f) {
          val tip = -160f + 442f * front
          clipPath(ribbon) {
            val reveal = Path().apply {
              moveTo(-2f, -2f); lineTo(tip - 1f, -2f); lineTo(tip + 129f, 258f); lineTo(-2f, 258f); close()
            }
            clipPath(reveal) {
              drawPath(ribbon, ribbonInk)
              if (front < .99f) {
                val rim = Brush.linearGradient(listOf(clear, ice.copy(alpha = .86f)), Offset(tip - 18f, 0f), Offset(tip - 3.6f, -7.2f))
                drawPath(ribbon, rim)
              }
            }
            if (polish > 0f && polish < 1f) {
              val x = -145f + 480f * polish
              val sheen = Brush.linearGradient(listOf(clear, Color.White.copy(alpha = .52f), clear), Offset(x, 120f), Offset(x + 57f, 143f))
              drawPath(ribbon, sheen, alpha = sin(kotlin.math.PI.toFloat() * polish))
            }
          }
        }
      }
    }
  }

  companion object {
    const val durationMs = 1200
    fun opacity(t: Float) = ((1f - t) / .12f).coerceIn(0f, 1f)
  }
}
