package ir.vil3ntec.tohid.ui.v3.money

import androidx.compose.foundation.layout.widthIn
import ir.vil3ntec.tohid.core.i18n.StrA11y
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrMoney
import ir.vil3ntec.tohid.ui.screens.v3Text
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.screens.MotionSpec
import ir.vil3ntec.tohid.ui.v3.InvoicePiece
import ir.vil3ntec.tohid.ui.v3.InvoiceRef

/**
 *  ردیفِ یک‌خطیِ حساب (~۴۶dp، دستورِ صاحب محصول در #354): همهٔ ردیف به رنگِ نوعش — برد سرخ،
 *  رسید سبز — و فقط سه چیز: تاریخ، مبلغ با علامت، و ماندهٔ پس از همین ردیف. بقیه در برگهٔ
 *  جزئیات. زدن ⇐ برگه؛ نگه‌داشتن ⇐ کارها؛ کشیدن به سمتِ آغاز ⇐ حذف (با برگرداندن).
 *
 *  پیشنهادِ کیت (`Draft`): `V3ListRow` زمینهٔ رنگیِ ردیف را ندارد؛ کشیدن این‌جا `SwipeToDismissBox`
 *  ِ خودِ Compose است.
 *
 *  «فاکتور #۱۲» ِ یادداشتِ ردیف ([invoice]) زیرِ تاریخ، کوچک و زدنی (`InvoiceRef` ⇒ همان فاکتور؛ زدنش به زدنِ ردیف
 *  نمی‌رسد). ردیفِ بی فاکتور همان ردیفِ یک‌خطیِ پیشین است (تصمیمِ صاحب‌کار ۱۴۰۵/۰۸/۲۴، `claude/e-rows-65q`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LedgerRow(
  date: String,
  amount: String,
  after: String?,
  tone: LedgerTone,
  /** برد ↗ / رسید ↙ — نامِ نوع برای صفحه‌خوان */
  up: Boolean,
  kindLabel: String,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)?,
  onDelete: (() -> Unit)?,
  modifier: Modifier = Modifier,
  /** «فاکتور #۱۲» ِ یادداشت (`InvoiceRefs.split`)؛ null ⇒ فقط تاریخ */
  invoice: InvoicePiece? = null,
  /** مشتریِ همین حساب — برای شمارهٔ فاکتورِ دوپهلو */
  debtorId: String? = null,
) {
  val c = PhoneV3.colors
  val ink = tone.ink()
  val shape = RoundedCornerShape(PhoneV3.tileRadius)
  val haptic = LocalHapticFeedback.current
  //  فشار ۰٫۹۷ مثلِ همهٔ ردیف‌های کیت (`v3Pressable` نگه‌داشتن ندارد)
  val source = remember { MutableInteractionSource() }
  val down by source.collectIsPressedAsState()
  val press by animateFloatAsState(if (down && Motion.enabled) 0.97f else 1f, MotionSpec.press(), label = "ledgerPress")
  // This gesture requests confirmation. The row stays in the book until the store removes it.
  val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f
  val limit = with(LocalDensity.current) { 52.dp.toPx() }
  val delete by rememberUpdatedState(onDelete)
  var reveal by remember(direction, limit, onDelete != null) { mutableFloatStateOf(0f) }
  val gesture = if (onDelete == null) Modifier else Modifier.pointerInput(direction, limit) {
    detectHorizontalDragGestures(
      onDragCancel = { reveal = 0f },
      onDragEnd = {
        val confirm = reveal >= limit * .75f
        reveal = 0f
        if (confirm) {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          delete?.invoke()
        }
      },
    ) { _, delta -> reveal = (reveal + delta * direction).coerceIn(0f, limit) }
  }
  Box(modifier.fillMaxWidth().clip(shape).then(gesture)) {
    if (reveal > 0f) {
      Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = LedgerTone.OWE.ink(),
        modifier = Modifier.align(Alignment.CenterEnd).padding(horizontal = 16.dp).size(20.dp))
    }
    Row(
      Modifier
        .fillMaxWidth()
        //  کمینه همان ۴۶dp ِ یک‌خطی؛ نوشتهٔ درشتِ دستگاه ردیف را می‌بالاند، نمی‌بُرد
        .heightIn(min = 46.dp)
        .graphicsLayer { translationX = reveal * direction; scaleX = press; scaleY = press }
        .clip(shape)
        .background(tone.wash())
        .combinedClickable(
          interactionSource = source,
          indication = null,
          role = Role.Button,
          onClickLabel = StrMoney.details,
          onLongClickLabel = StrA11y.moreActions,
          onLongClick = onLongClick?.let { action -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); action() } },
          onClick = onClick,
        )
        //  کشیدن برای حذف جایگزینِ صفحه‌خوان می‌خواهد (همان `onDelete` ِ کشیدن، با همان «برگرداندن»)
        .semantics { if (onDelete != null) customActions = listOf(CustomAccessibilityAction(StrMoney.delete) { onDelete(); true }) }
        .padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(if (up) Icons.Outlined.NorthEast else Icons.Outlined.SouthWest, contentDescription = kindLabel, tint = ink, modifier = Modifier.size(15.dp))
      Spacer(Modifier.width(8.dp))
      //  پهنای کمینه: ستونِ تاریخ هم‌تراز می‌ماند و با درشتیِ نوشته بریده نمی‌شود
      if (invoice == null) {
        Text(date, style = v3Text(12, FontWeight.Normal, 16), color = c.inkMuted, maxLines = 1, modifier = Modifier.widthIn(min = 74.dp))
      } else {
        Column(Modifier.widthIn(min = 74.dp)) {
          Text(date, style = v3Text(12, FontWeight.Normal, 16), color = c.inkMuted, maxLines = 1)
          InvoiceRef(invoice, style = v3Text(11, FontWeight.Medium, 14), debtorId = debtorId)
        }
      }
      Text(amount, style = v3Text(15, FontWeight.Bold, 20), color = ink, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
      if (after != null) Text(after, style = v3Text(12, FontWeight.Medium, 16), color = c.inkMuted, maxLines = 1)
    }
  }
}
