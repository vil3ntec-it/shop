package ir.vil3ntec.tohid.desktop

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** The window includes the side rail, title bar and any banners. Measure the remaining client area. */
@Composable
internal fun DesktopWorkArea(page: String, content: @Composable () -> Unit) {
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val x = rememberScrollState()
    val y = rememberScrollState()
    LaunchedEffect(page) { x.scrollTo(0); y.scrollTo(0) }
    val minimum = when (page) {
      "dashboard", "home", "profile", "more", "admin" -> 352.dp
      "sale", "products", "debtors", "sales", "warehouse", "purchase", "settings", "reports" -> 740.dp
      else -> 540.dp
    }
    // Reserve the scrollbar gutters only when needed. The shell stays pinned at high DPI.
    val short = maxHeight < 468.dp || (maxWidth < minimum && maxHeight < 480.dp)
    val available = maxWidth - if (short) 12.dp else 0.dp
    val narrow = available < minimum
    val width = maxOf(available, minimum)
    val height = maxOf(468.dp, maxHeight - if (narrow) 12.dp else 0.dp)
    val viewport = Modifier.fillMaxSize()
      .padding(end = if (short) 12.dp else 0.dp, bottom = if (narrow) 12.dp else 0.dp)
      .then(if (narrow) Modifier.horizontalScroll(x).width(width) else Modifier)
      .then(if (short) Modifier.verticalScroll(y).height(height) else Modifier)
    Box(viewport) {
      val size = remember(width, height) { Configuration(width.value.toInt(), height.value.toInt()) }
      CompositionLocalProvider(LocalConfiguration provides size) { content() }
    }
    if (narrow) DeskHorizontalBar(x, Modifier.align(Alignment.BottomCenter).padding(end = if (short) 12.dp else 0.dp))
    if (short) VerticalScrollbar(rememberScrollbarAdapter(y), Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(12.dp))
  }
}

@Composable
internal fun DeskHorizontalBar(scroll: ScrollState, modifier: Modifier) {
  HorizontalScrollbar(rememberScrollbarAdapter(scroll), modifier.fillMaxWidth().height(12.dp))
}
