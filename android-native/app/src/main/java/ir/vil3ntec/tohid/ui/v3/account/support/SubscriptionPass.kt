package ir.vil3ntec.tohid.ui.v3.account.support

import ir.vil3ntec.tohid.ui.theme.SubscriptionPassColors as PassColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import ir.vil3ntec.tohid.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.Image
import ir.vil3ntec.tohid.data.ChatSubscription.Reply
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.i18n.StrSimpleAsk
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.v3.V3LiveSpinner
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.rememberV3Live
import ir.vil3ntec.tohid.ui.v3.v3LiveFloat
import ir.vil3ntec.tohid.ui.v3.v3Pressable

// The same mark as the app icon, printed in a single ink on the pass.
@Composable
private fun Wordmark() {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      Image(painterResource(R.drawable.logo_mark), null, Modifier.size(18.dp),
        colorFilter = ColorFilter.tint(PassColors.primary))
      Text("KARMOD3", color = PassColors.primary, style = V3Type.caption.copy(
        letterSpacing = .8.sp, fontWeight = FontWeight.Bold))
    }
  }
}

/** A visible offer is never evidence of a grant. Only the verified reply gets the green seal. */
@Composable
internal fun SubscriptionPass(
  result: Reply?,
  busy: Boolean,
  modifier: Modifier = Modifier,
  code: String? = null,
  enabled: Boolean = false,
  onActivate: (() -> Unit)? = null,
) {
  val active = result == Reply.ACTIVE
  val retry = onActivate != null && (result == null || result == Reply.UNCONFIRMED || result == Reply.SIGN_IN || result == Reply.BUSY)
  val live = rememberV3Live()
  // Read only during drawing, so the conversation never recomposes on animation frames.
  val phase = if (Motion.enabled && (retry || busy)) {
    v3LiveFloat(0f, 1f, infiniteRepeatable(tween(4600, easing = LinearEasing)), "subscription-light", live)
  } else null
  val accent = if (active) PassColors.mint else PassColors.ice
  val deep = if (active) PassColors.teal else PassColors.sapphire
  val sea = if (active) PassColors.emerald else PassColors.blue
  val base = remember(active) { Brush.linearGradient(listOf(deep, PassColors.navy, PassColors.midnight)) }
  val touch = if (retry)
    Modifier.v3Pressable(enabled = enabled && !busy, label = StrSimpleAsk.chatActivate, haptic = true, onClick = onActivate)
  else Modifier
  Column(
    modifier.widthIn(max = 318.dp).fillMaxWidth().then(live.area).then(touch)
      .clip(RoundedCornerShape(20.dp))
      .drawWithCache {
        val w = size.width
        val h = size.height
        val edge = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx())
        val border = Stroke(1.dp.toPx())
        val hairline = Stroke(.55.dp.toPx())
        val light = Brush.radialGradient(listOf(sea.copy(.30f), Color.Transparent),
          Offset(w, h * .23f), w * .65f)
        val foil = Brush.linearGradient(listOf(accent.copy(.9f), sea.copy(.25f), accent.copy(.7f)))
        val ink = Brush.horizontalGradient(listOf(accent, sea, sea.copy(.1f), sea, accent))
        val strength = if (result == null && code?.length == 6) 1f else .36f
        // Fine engraved lines, cached at the actual card size. Leave the code area clear.
        val lines = List(30) { i ->
          val t = i / 29f
          Path().apply {
            moveTo(-w * .05f, h * (.29f + .48f * t))
            cubicTo(w * .23f, h * (.26f + .16f * t),
              w * .34f, h * (1.08f - .29f * t), w * .67f, h * (.72f - .13f * t))
            cubicTo(w * .9f, h * (.50f - .19f * t),
              w * .93f, h * (.41f + .32f * t), w * 1.06f, h * (.23f + .47f * t))
          }
        }
        onDrawBehind {
          drawRect(base)
          drawRect(light)
          lines.forEachIndexed { i, line ->
            drawPath(line, ink, alpha = strength * (.10f + .34f * (1f - i / 30f)), style = hairline)
          }
          drawRoundRect(foil, cornerRadius = edge, style = border)
          val x = (phase?.value ?: 0f) * 1.9f - .38f
          if (x in -.3f..1.3f) {
            val sheen = Brush.linearGradient(listOf(Color.Transparent, accent, Color.Transparent),
              Offset((x-.17f)*w, 0f), Offset((x+.17f)*w, h*.28f))
            drawRoundRect(sheen, cornerRadius = edge, style = Stroke(2.dp.toPx()))
            drawRect(sheen, alpha = .065f)
          }
        }
      }.padding(17.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      val title = if (code != null && code.length > 6) StrAccount.offlineCode else StrSimpleAsk.passTitle
      Text(title, modifier = Modifier.weight(1f),
        style = V3Type.body.copy(brush = Brush.horizontalGradient(listOf(PassColors.primary, accent)),
          shadow = Shadow(accent.copy(.4f), Offset.Zero, 10f), fontWeight = FontWeight.SemiBold))
      Spacer(Modifier.width(8.dp))
      Wordmark()
    }
    if (code != null && code.length == 6 && !active) {
      val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
      Text(code, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = PassColors.primary,
        style = V3Type.figure.copy(
          textDirection = TextDirection.Ltr, fontSize = (30f * minOf(1f, 1.25f / fontScale)).sp,
          lineHeight = 40.sp, letterSpacing = (5f / fontScale).sp,
          shadow = Shadow(PassColors.ice.copy(.48f), Offset.Zero, 12f)))
    }
    if (result != null && !busy) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (active) Icon(Icons.Filled.Check, null, tint = PassColors.mint, modifier = Modifier.size(21.dp))
        Text(result.text, style = V3Type.body, color = if (active) PassColors.mint else PassColors.primary)
      }
    }
    if (busy || retry) {
      val pill = RoundedCornerShape(12.dp)
      Row(Modifier.fillMaxWidth().clip(pill)
        .background(Brush.horizontalGradient(listOf(PassColors.buttonStart, PassColors.buttonEnd)))
        .heightIn(min = 46.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val ink = PassColors.buttonText
        Text(if (busy) StrSimpleAsk.chatChecking else StrSimpleAsk.chatActivate,
          modifier = Modifier.weight(1f, fill = false), style = V3Type.body, fontWeight = FontWeight.Bold, color = ink)
        Spacer(Modifier.width(8.dp))
        if (busy) V3LiveSpinner(Modifier.size(18.dp), color = ink, strokeWidth = 2.dp)
        else Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = ink, modifier = Modifier.size(19.dp))
      }
    }
  }
}
