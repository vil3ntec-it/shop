package ir.vil3ntec.tohid.ui.v3

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Short fields share a line when they fit. Names and barcodes get a full line on phones. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun V3FieldGrid(content: @Composable (cellWidth: Dp, textWidth: Dp) -> Unit) {
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val density = LocalDensity.current
    val gap = 8.dp
    val minimum = 146.dp * density.fontScale.coerceAtLeast(1f)
    val columns = ((maxWidth + gap) / (minimum + gap)).toInt().coerceIn(1, 3)
    val cellWidth = with(density) { ((constraints.maxWidth - gap.roundToPx() * (columns - 1)) / columns).toDp() }
    val textWidth = if (columns < 3) maxWidth else cellWidth
    FlowRow(
      Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap),
      verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = columns,
    ) {
      content(cellWidth, textWidth)
    }
  }
}
