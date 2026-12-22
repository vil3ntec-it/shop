package ir.vil3ntec.tohid.ui.v3

import androidx.compose.foundation.layout.FlowRow
import ir.vil3ntec.tohid.ui.desk.Desk
import ir.vil3ntec.tohid.ui.desk.DeskType
import ir.vil3ntec.tohid.ui.desk.DeskButtonKind
import ir.vil3ntec.tohid.ui.desk.DeskButton
import ir.vil3ntec.tohid.core.i18n.StrKit
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.ui.screens.v3Text
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.V3ButtonKind

internal val LocalFormUsesShellBack = androidx.compose.runtime.staticCompositionLocalOf { false }
internal val LocalFormWidth = androidx.compose.runtime.staticCompositionLocalOf { 640.dp }

internal const val V3_FORM_PRIMARY_TAG = "v3-form-primary"

/**
 *  فرمِ نسخهٔ ۳: سربرگِ `V3Scaffold` (عنوانِ کوچکِ وسط، برگشت)، بدنهٔ پیمایش‌پذیر
 *  از `V3Section`ها با کادرهای `V3TextField`، و نوارِ **چسبانِ** پایین با دکمهٔ
 *  اصلی (و دومِ اختیاری) که بالای صفحه‌کلید می‌ماند. `summary` یک خطِ کوتاه
 *  بالای دکمه‌ها («۳ کالا آمادهٔ ثبت»).
 *
 *  `dirty`: برگشت با نوشتهٔ ذخیره‌نشده اول می‌پرسد (برگهٔ «دور انداختن»).
 *
 *  سنجش درجا کارِ صفحه است (خطای هر کادر زیرِ خودش)، و دکمهٔ اصلی تا وقتی
 *  فرم آماده نیست غیرفعال می‌ماند یا با زدن اولین خطا را نشان می‌دهد.
 */
@Composable
fun V3Form(
  title: String,
  primary: String,
  onPrimary: () -> Unit,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
  actions: List<V3Action> = emptyList(),
  primaryEnabled: Boolean = true,
  loading: Boolean = false,
  secondary: String? = null,
  onSecondary: (() -> Unit)? = null,
  summary: String? = null,
  /** نوشته‌ای ذخیره‌نشده هست ⇒ «برگشت» (دکمه یا کلیدِ گوشی) اول برگهٔ «دور ریخته شود؟» */
  dirty: Boolean = false,
  listContent: (LazyListScope.() -> Unit)? = null,
  listState: LazyListState? = null,
  content: @Composable ColumnScope.() -> Unit = {},
) {
  val c = PhoneV3.colors
  var askDiscard by remember { mutableStateOf(false) }
  BackHandler(enabled = dirty && onBack != null) { askDiscard = true }
  if (askDiscard && onBack != null) {
    V3ConfirmSheet(
      title = StrKit.discardTitle,
      message = StrKit.discardBody,
      confirm = StrKit.discard,
      onConfirm = onBack,
      onDismiss = { askDiscard = false },
    )
  }
  V3Scaffold(
    title = title,
    modifier = modifier,
    onBack = if (LocalFormUsesShellBack.current && LocalDeskPageTitle.current == title) null else onBack?.let { back -> { if (dirty) askDiscard = true else back() } },
    actions = actions,
    largeTitle = false,
    notice = null,
    bottomBar = {
      V3FormBar(primary, onPrimary, primaryEnabled, loading, secondary, onSecondary, summary)
    },
  ) { pad ->
    val canvas = if (inDesktopWorkspace) Desk.colors.app else c.bg
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      if (listContent != null) LazyColumn(
        Modifier.widthIn(max = LocalFormWidth.current).fillMaxWidth().background(canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = pad.calculateBottomPadding()),
        state = listState ?: rememberLazyListState(),
        content = listContent,
      ) else Column(
        Modifier
          .widthIn(max = LocalFormWidth.current)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 16.dp, end = 16.dp, bottom = pad.calculateBottomPadding())
          .background(canvas),
        content = content,
      )
    }
  }
}

/** نوارِ چسبانِ پایینِ فرم — بالای صفحه‌کلید و نوارِ سیستم */
@Composable
fun V3FormBar(
  primary: String,
  onPrimary: () -> Unit,
  primaryEnabled: Boolean = true,
  loading: Boolean = false,
  secondary: String? = null,
  onSecondary: (() -> Unit)? = null,
  summary: String? = null,
) {
  val c = PhoneV3.colors
  if (inDesktopWorkspace) {
    Column(Modifier.fillMaxWidth().background(Desk.colors.chrome), horizontalAlignment = Alignment.CenterHorizontally) {
      ir.vil3ntec.tohid.ui.desk.DeskDivider()
      FlowRow(Modifier.widthIn(max = LocalFormWidth.current).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically) {
        if (summary != null) Text(summary, Modifier.weight(1f), style = DeskType.bodyStrong, color = Desk.colors.ink)
        if (secondary != null && onSecondary != null) DeskButton(secondary, onSecondary)
        DeskButton(primary, onPrimary, Modifier.widthIn(min = 168.dp).testTag(V3_FORM_PRIMARY_TAG),
          kind = DeskButtonKind.PRIMARY, enabled = primaryEnabled && !loading)
      }
    }
    return
  }
  Column(
    Modifier
      .fillMaxWidth()
      .background(c.bg)
      .windowInsetsPadding(if (LocalV3SystemBottom.current != null) WindowInsets.ime.exclude(WindowInsets.navigationBars) else WindowInsets.ime.union(WindowInsets.navigationBars)),
  ) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)) {
      if (summary != null) {
        Text(
          summary,
          style = v3Text(12, FontWeight.Medium, 17),
          color = c.inkMuted,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (secondary != null && onSecondary != null) {
          V3Button(secondary, onSecondary, Modifier.weight(1f), kind = V3ButtonKind.SECONDARY)
        }
        V3Button(primary, onPrimary, Modifier.weight(if (secondary != null) 1.4f else 1f).testTag(V3_FORM_PRIMARY_TAG), enabled = primaryEnabled, loading = loading, haptic = true)
      }
    }
  }
}
