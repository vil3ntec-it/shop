package ir.vil3ntec.tohid.ui.v3.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.R
import ir.vil3ntec.tohid.ui.theme.Brand
import ir.vil3ntec.tohid.ui.theme.PhoneV3

@Composable
internal fun BrandMark(size: Dp = 56.dp) {
  val c = PhoneV3.colors
  val shape = RoundedCornerShape(size * 0.3f)
  Box(
    Modifier
      .size(size)
      .shadow(6.dp, shape, clip = false, ambientColor = c.ink.copy(alpha = 0.10f), spotColor = c.ink.copy(alpha = 0.10f))
      .clip(shape)
      .background(Brand.logoBackdrop)
      .border(1.dp, c.hairline, shape),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(R.drawable.logo_mark),
      contentDescription = null,
      contentScale = ContentScale.Fit,
      modifier = Modifier.size(size * 0.64f),
    )
  }
}
