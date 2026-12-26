package ir.vil3ntec.tohid.ui.v3

import ir.vil3ntec.tohid.ui.desk.DeskType
import ir.vil3ntec.tohid.ui.desk.DeskRadius
import ir.vil3ntec.tohid.ui.desk.DeskChip
import ir.vil3ntec.tohid.ui.desk.Desk
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.heightIn
import ir.vil3ntec.tohid.ui.screens.MotionSpec
import ir.vil3ntec.tohid.ui.screens.MotionTokens
import ir.vil3ntec.tohid.ui.screens.isDark
import ir.vil3ntec.tohid.ui.screens.v3Text
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Palette
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles

/**
 *  تراشهٔ نسخهٔ ۳ (قرصی، گوشهٔ کامل): انتخاب‌نشده سطحِ کارت با مرزِ borderInput،
 *  انتخاب‌شده surfaceSelected با مرز و متنِ برند و تیکِ کوچک — رنگ هرگز تنها نیست.
 *  `count` شمارِ کوچکِ کنارِ برچسب («منقضی ۳»).
 */
@Composable
fun V3Chip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  count: Int? = null,
) {
  val c = PhoneV3.colors
  if (inDesktopWorkspace) {
    DeskChip(label, selected, onClick, modifier, count = count, icon = icon)
    return
  }
  val bg by animateColorAsState(if (selected) PhoneV3Palette.selected(c) else c.card, MotionSpec.tweenOf(MotionTokens.SHORT), label = "chipBg")
  val edge by animateColorAsState(if (selected) PhoneV3Roles.focus(c) else PhoneV3Roles.inputBorder(c), MotionSpec.tweenOf(MotionTokens.SHORT), label = "chipEdge")
  val ink = if (selected) PhoneV3Roles.brandText(c) else c.ink
  val shape = RoundedCornerShape(percent = 50)
  Row(
    modifier
      .v3Pressable(label = label, role = Role.Tab, onClick = onClick)
      .heightIn(min = ir.vil3ntec.tohid.ui.theme.V3ButtonSpec.chipHeight)
      .clip(shape)
      .background(bg)
      .border(1.dp, edge, shape)
      .semantics { this.selected = selected }
      .padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    when {
      selected -> { Icon(Icons.Outlined.Check, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)) }
      icon != null -> { Icon(icon, contentDescription = null, tint = c.icon, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)) }
    }
    Text(label, style = v3Text(14, FontWeight.Medium, 20), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (count != null) {
      Spacer(Modifier.width(6.dp))
      Text(
        count.toString(),
        style = v3Text(12, FontWeight.SemiBold, 16),
        color = if (selected) PhoneV3Roles.brandText(c) else c.inkMuted,
      )
    }
  }
}

/** تراشهٔ «+ تازه» — همان اندازه، با مرزِ خط‌چین‌نما (کم‌رنگ) */
@Composable
fun V3AddChip(label: String, onClick: () -> Unit) {
  val c = PhoneV3.colors
  val shape = RoundedCornerShape(percent = 50)
  Row(
    Modifier
      .v3Pressable(label = label, onClick = onClick)
      .heightIn(min = ir.vil3ntec.tohid.ui.theme.V3ButtonSpec.chipHeight)
      .clip(shape)
      .background(c.tile)
      .border(1.dp, c.hairline, shape)
      .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Outlined.Add, contentDescription = null, tint = PhoneV3Roles.brandText(c), modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(4.dp))
    Text(label, style = v3Text(14, FontWeight.Medium, 20), color = PhoneV3Roles.brandText(c))
  }
}

/**
 *  ردیفِ افقیِ تراشه‌ها با پیمایش (دسته‌ها، فیلترها). ۶۸c (صاحب‌کار: کادرِ «رسیدن:» نیمه‌بریده دیده می‌شد): هر لبه‌ای که پشتش
 *  تراشهٔ دیگری هست نرم محو می‌شود ([v3EdgeFade]) — تراشهٔ نیمه‌پیدا دیگر «بریده» نیست، نشانِ «بیشتر هست» است.
 */
@Composable
fun V3ChipRow(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
  content: @Composable () -> Unit,
) {
  val scroll = rememberScrollState()
  Row(
    modifier.fillMaxWidth().testTag(V3Anatomy.CHIPS).v3EdgeFade(scroll).horizontalScroll(scroll).padding(contentPadding),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) { content() }
}

/** پهنای محوِ لبهٔ ردیفِ پیمایشی */
val V3_EDGE_FADE = 28.dp

/**
 *  محوِ نرمِ لبه‌هایی از ردیفِ پیمایشیِ افقی که پشتشان چیزی هست (آغاز وقتی پیمایش شده، پایان وقتی هنوز مانده) — در راست‌به‌چپ
 *  آینه. فقط آلفا را کم می‌کند (لایهٔ جدا، `DstIn`)؛ رنگِ تازه‌ای نمی‌کشد.
 */
fun Modifier.v3EdgeFade(scroll: ScrollState, width: Dp = V3_EDGE_FADE): Modifier = composed {
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
      drawContent()
      val w = width.toPx().coerceAtMost(size.width / 3f)
      val startHidden = scroll.value > 0
      val endHidden = scroll.value < scroll.maxValue
      val leftHidden = if (rtl) endHidden else startHidden
      val rightHidden = if (rtl) startHidden else endHidden
      if (leftHidden) drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = w),
        size = Size(w, size.height), blendMode = BlendMode.DstIn,
      )
      if (rightHidden) drawRect(
        Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - w, endX = size.width),
        topLeft = Offset(size.width - w, 0f), size = Size(w, size.height), blendMode = BlendMode.DstIn,
      )
    }
}

/**
 *  تب‌های بخش‌بندی‌شده با نشانگرِ لغزان: قرصِ سفید (شب: سطحِ بالاتر) با سایهٔ نرم
 *  زیرِ گزینهٔ انتخاب‌شده، که با فنر به جای تازه می‌رود — در راست‌به‌چپ آینه.
 */
@Composable
fun V3Segmented(
  options: List<String>,
  selected: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val c = PhoneV3.colors
  val desk = inDesktopWorkspace
  val track = if (desk) DeskRadius.pillShape else RoundedCornerShape(12.dp)
  BoxWithConstraints(
    modifier
      .fillMaxWidth()
      //  درشتیِ نوشتهٔ سیستم (۱٫۳–۲×): بلندی با آن بزرگ می‌شود، نوشته بیرون نمی‌زند (AUDIT-NAV S4)
      .height(40.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
      .clip(track)
      .background(if (desk) Desk.colors.mist else if (c.isDark) c.tile else androidx.compose.ui.graphics.lerp(c.bg, c.hairline, 0.55f))
      .padding(3.dp),
  ) {
    val w = maxWidth / options.size.coerceAtLeast(1)
    val x by animateDpAsState(w * selected.coerceIn(0, options.lastIndex.coerceAtLeast(0)), MotionSpec.indicator(), label = "segX")
    Box(
      Modifier
        .offset { IntOffset(x.roundToPx(), 0) }
        .width(w)
        .fillMaxHeight()
        .shadow(if (desk) 0.dp else 3.dp, RoundedCornerShape(10.dp), clip = false, ambientColor = c.ink.copy(alpha = 0.12f), spotColor = c.ink.copy(alpha = 0.12f))
        .clip(if (desk) DeskRadius.pillShape else RoundedCornerShape(10.dp))
        .background(if (desk) Desk.colors.action else c.card),
    )
    Row(Modifier.fillMaxWidth().fillMaxHeight().selectableGroup()) {
      options.forEachIndexed { i, label ->
        val on = i == selected
        val ink by animateColorAsState(if (desk) { if (on) Desk.colors.actionText else Desk.colors.ink } else if (on) c.ink else c.inkMuted, MotionSpec.tweenOf(MotionTokens.SHORT), label = "segInk")
        Box(
          Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(
              interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
              indication = null,
              selected = on, enabled = enabled, role = Role.Tab, onClick = { onSelect(i) },
            ),
          contentAlignment = Alignment.Center,
        ) {
          Text(label, style = if (desk) DeskType.bodyStrong else v3Text(14, if (on) FontWeight.SemiBold else FontWeight.Medium, 20), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
  }
}
