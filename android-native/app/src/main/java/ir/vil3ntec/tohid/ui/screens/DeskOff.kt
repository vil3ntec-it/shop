package ir.vil3ntec.tohid.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrDeskOff
import ir.vil3ntec.tohid.core.i18n.StrNav
import ir.vil3ntec.tohid.core.i18n.StrSupportAsk
import ir.vil3ntec.tohid.core.support.SupportProblem
import ir.vil3ntec.tohid.ui.theme.Shop
import ir.vil3ntec.tohid.ui.v3.account.AccountPaths
import ir.vil3ntec.tohid.ui.v3.account.support.supportAsk

/** Information shown when the delivery desk is unavailable. */
object DeskOff {
  val ids = setOf("off:delivery")

  data class Action(val label: String, val target: String, val primary: Boolean)

  data class Info(
    val title: String,
    val what: String,
    val status: String,
    val note: String?,
    /** کسی که پیامِ آماده ندارد: «برای روشن کردن با پشتیبانی تماس بگیرید» */
    val contact: String?,
    val actions: List<Action>,
  )

  /**
   *  @param owner صاحبِ دکان (`ShopRole.OWNER`) — پیامِ آماده به پشتیبانی
   *  @param canAdmin صاحب/مدیر — «چرا سفارشِ آنلاین نمی‌رسد» ِ تنظیمات
   */
  fun info(id: String, owner: Boolean, canAdmin: Boolean): Info? {
    if (id !in ids) return null
    val action = if (owner) {
      val issue = SupportProblem.code(SupportProblem.FLAG_OFF, "shop.delivery")
      Action(StrSupportAsk.button, AccountPaths.supportAsk(issue, mapOf("screen" to "desk:$id")), primary = true)
    } else Action(Str.support, AccountPaths.SUPPORT, primary = true)
    return Info(
      title = StrNav.deliveryDeskCourier,
      what = StrNav.deliverySub,
      status = if (owner || canAdmin) StrDeskOff.built else StrDeskOff.builtStaff,
      note = null,
      contact = if (owner) null else StrDeskOff.callSupport,
      actions = listOf(action),
    )
  }
}

/** نشانِ «خاموش» — متن + زمینهٔ کم‌رنگ، نه رنگِ تنها (همان شکلِ نشانِ «در دست ساخت») */
@Composable
internal fun DeskOffBadge(modifier: Modifier = Modifier) {
  Text(
    StrDeskOff.badge,
    style = MaterialTheme.typography.labelSmall,
    color = Shop.colors.muted,
    maxLines = 1,
    modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Shop.colors.muted.copy(alpha = 0.12f)).padding(horizontal = 6.dp, vertical = 1.dp),
  )
}

/** برگهٔ بخشِ خاموش؛ `onOpen` همان راهِ منو (`nav.openFromRail`) */
@Composable
internal fun DeskOffSheet(info: DeskOff.Info, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
  TohidBottomSheet(title = info.title, onDismiss = onDismiss) {
    SheetBody {
      DeskOffBadge()
      Text(info.status, style = MaterialTheme.typography.bodyMedium, color = Shop.colors.text)
      Text(StrDeskOff.whatTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Shop.colors.text, modifier = Modifier.padding(top = 4.dp))
      Text(info.what, style = MaterialTheme.typography.bodyMedium, color = Shop.colors.muted)
      info.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted) }
      info.contact?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Shop.colors.text, modifier = Modifier.padding(top = 4.dp)) }
      info.actions.forEach { a ->
        val go = { onDismiss(); onOpen(a.target) }
        if (a.primary) TohidButton(a.label, onClick = go, modifier = Modifier.fillMaxWidth())
        else TohidSecondaryButton(a.label, onClick = go, modifier = Modifier.fillMaxWidth())
      }
    }
  }
}
