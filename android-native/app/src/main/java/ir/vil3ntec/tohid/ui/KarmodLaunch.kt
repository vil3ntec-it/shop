package ir.vil3ntec.tohid.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import ir.vil3ntec.tohid.ui.theme.Brand
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.R
import ir.vil3ntec.tohid.ui.screens.Motion

/** Reveal the supplied K in three strokes, then uncover the already composed first screen. */
@Composable
fun KarmodLaunch(showOnEntry: Boolean = true, content: @Composable () -> Unit) {
  var showing by remember { mutableStateOf(showOnEntry && Motion.enabled) }
  Box(Modifier.fillMaxSize()) {
    content()
    if (showing && Motion.enabled) {
      val progress = remember { Animatable(0f) }
      LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(560, easing = LinearEasing))
        showing = false
      }
      Box(
        Modifier.fillMaxSize().graphicsLayer {
          alpha = ((1f - progress.value) / 0.2f).coerceIn(0f, 1f)
        }.background(Brand.logoBackdrop),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painterResource(R.drawable.logo_mark), null,
          Modifier.size(94.dp, 90.dp).drawWithContent {
            val t = progress.value
            val joint = size.width * 0.33f
            val stem = (t / 0.31f).coerceIn(0f, 1f)
            val upper = ((t - 0.19f) / 0.40f).coerceIn(0f, 1f)
            val lower = ((t - 0.32f) / 0.40f).coerceIn(0f, 1f)
            val middle = size.height * 0.53f
            if (t >= 0.72f) drawContent() else {
              clipRect(right = joint, top = size.height * (1f - stem)) { this@drawWithContent.drawContent() }
              clipRect(left = joint, right = joint + (size.width - joint) * upper, bottom = middle) { this@drawWithContent.drawContent() }
              clipRect(left = joint, right = joint + (size.width - joint) * lower, top = middle) { this@drawWithContent.drawContent() }
            }
          },
        )
      }
    }
  }
}
