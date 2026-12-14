package ir.vil3ntec.tohid.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.theme.Brand
import ir.vil3ntec.tohid.ui.theme.KarmodMark

@Composable
fun KarmodLaunch(showOnEntry: Boolean = true, content: @Composable () -> Unit) {
  var showing by remember { mutableStateOf(showOnEntry && Motion.enabled) }
  Box(Modifier.fillMaxSize()) {
    content()
    if (showing && Motion.enabled) {
      val mark = remember { KarmodMark() }
      val progress = remember { Animatable(0f) }
      LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(KarmodMark.durationMs, easing = LinearEasing))
        showing = false
      }
      Canvas(Modifier.fillMaxSize().graphicsLayer {
        alpha = KarmodMark.opacity(progress.value)
      }.background(Brand.logoBackdrop)) {
        with(mark) { frame(progress.value, (size.minDimension * .40f).coerceAtMost(192.dp.toPx())) }
      }
    }
  }
}
