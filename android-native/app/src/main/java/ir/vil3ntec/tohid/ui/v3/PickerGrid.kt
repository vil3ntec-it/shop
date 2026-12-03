package ir.vil3ntec.tohid.ui.v3

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ui.theme.PhoneV3

@Composable
internal fun PickerGrid(itemCount: Int, content: LazyGridScope.() -> Unit) {
  val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val cellWidth = if (maxWidth >= 460.dp) 66.dp else 78.dp
    val gap = 4.dp
    val capacity = ((maxWidth + gap) / (cellWidth * fontScale + gap)).toInt().coerceAtLeast(1)
    LazyVerticalGrid(
      columns = GridCells.Fixed(minOf(capacity, itemCount.coerceAtLeast(1))),
      modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
      horizontalArrangement = Arrangement.spacedBy(gap),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      content = content,
    )
  }
}

@Composable
internal fun PickerTile(name: String, selected: Boolean, detail: String? = null, onPick: () -> Unit) {
  val c = PhoneV3.colors
  val shape = RoundedCornerShape(10.dp)
  Column(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
      .background(if (selected) androidx.compose.ui.graphics.lerp(c.card, c.accentDeep, 0.12f) else c.card)
      .border(1.dp, if (selected) c.accentDeep else c.hairline, shape)
      .selectable(selected, role = Role.Button, onClick = onPick).padding(horizontal = 4.dp, vertical = 3.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
  ) {
    Text(name, style = V3Type.callout, color = c.ink, textAlign = TextAlign.Center,
      maxLines = if (detail == null) 3 else 2, overflow = TextOverflow.Ellipsis)
    if (detail != null) Text(detail, style = V3Type.footnote, color = c.inkMuted,
      textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}
