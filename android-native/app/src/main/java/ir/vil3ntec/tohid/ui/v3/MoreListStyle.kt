package ir.vil3ntec.tohid.ui.v3

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ui.theme.PhoneV3

internal object MoreListStyle {
  val rowHeight = 48.dp
  val inset = 20.dp
  val icon = 22.dp
  val iconGap = 12.dp
  val divider = 5.dp
  val surface @Composable get() = PhoneV3.colors.run { if (bg.luminance() < .5f) bg else card }
}
