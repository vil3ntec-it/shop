package ir.vil3ntec.tohid.ui.v3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ir.vil3ntec.tohid.ui.screens.v3Text
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles

/**
 *  بخشِ گروهی — سرخطِ خاکستری **بیرونِ** کارت، کارتِ سفیدِ گرد با مرزِ دیدنی
 *  (`V3Card`: سطحِ یک روی زمینهٔ سطحِ صفر، VILL3N §۶)، و پانویسِ اختیاری.
 *  `action` پیوندِ کوچکِ برندرنگ در پایانِ سرخط («همه»، «ویرایش»).
 *  ردیف‌ها داخلش `V3ListRow`اند و میانشان `V3Divider`.
 */
@Composable
fun V3Section(
  title: String?,
  modifier: Modifier = Modifier,
  footer: String? = null,
  action: String? = null,
  onAction: (() -> Unit)? = null,
  padding: PaddingValues = PaddingValues(0.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  val c = PhoneV3.colors
  Column(modifier.fillMaxWidth().background(MoreListStyle.surface)) {
    Spacer(Modifier.fillMaxWidth().height(MoreListStyle.divider).background(c.hairline))
    if (title != null || action != null) {
      Row(Modifier.fillMaxWidth().padding(start = MoreListStyle.inset, end = MoreListStyle.inset, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (title != null) Text(title, Modifier.weight(1f).semantics { heading() }, style = V3Type.subhead, color = c.inkMuted)
        else Spacer(Modifier.weight(1f))
        if (action != null && onAction != null) {
          Text(
            action,
            style = v3Text(14, FontWeight.SemiBold, 20),
            color = PhoneV3Roles.brandText(c),
            modifier = Modifier.v3Pressable(label = action, onClick = onAction).padding(horizontal = 4.dp),
          )
        }
      }
    }
    Column(Modifier.fillMaxWidth().padding(padding), content = content)
    if (footer != null) {
      Text(
        footer,
        style = v3Text(12, FontWeight.Medium, 17),
        color = c.inkMuted,
        modifier = Modifier.padding(start = MoreListStyle.inset, end = MoreListStyle.inset, top = 6.dp, bottom = 8.dp),
      )
    }
  }
}

/** خطِ مویی میانِ ردیف‌های یک کارت (از `start` به بعد، زیرِ متن نه زیرِ آیکن) */
@Composable
fun V3Divider(start: Dp = 0.dp) {
  Row(Modifier.fillMaxWidth()) {
    Spacer(Modifier.width(start))
    Box(Modifier.weight(1f).height(1.dp).background(PhoneV3.colors.hairline))
  }
}
