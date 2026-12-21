package ir.vil3ntec.tohid.ui.v3

import ir.vil3ntec.tohid.ui.desk.deskCard
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.layout.widthIn
import ir.vil3ntec.tohid.core.i18n.StrKit
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import ir.vil3ntec.tohid.ui.screens.isDark
import ir.vil3ntec.tohid.ui.screens.v3Text
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles
import ir.vil3ntec.tohid.ui.theme.V3ButtonKind
import ir.vil3ntec.tohid.ui.theme.V3Tone
import kotlinx.coroutines.launch

/** بستنِ برگه با همان حرکتِ پایین‌رفتن، سپس کارِ بعدی */
@Stable
class V3SheetCloser internal constructor(private val close: (after: () -> Unit) -> Unit) {
  fun close(after: () -> Unit = {}) = close.invoke(after)
}

/**
 *  برگهٔ پایینِ نسخهٔ ۳: کارتِ سفید (شب: سطحِ یک) با گوشهٔ بالای ۲۸، دستگیرهٔ
 *  کوچک، عنوانِ وسط و محتوا. با کشیدن، زدنِ بیرون یا «برگشت» بسته می‌شود —
 *  مگر `dismissible = false` (مثلاً نمایشِ یک‌بارهٔ کد): آن‌وقت فقط `closer` می‌بندد.
 *  محتوا `V3SheetCloser` می‌گیرد تا پس از انتخاب، برگه **با حرکت** برود و
 *  بعد کار انجام شود (نه پرشِ ناگهانی).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun V3Sheet(
  onDismiss: () -> Unit,
  title: String? = null,
  dismissible: Boolean = true,
  /**
   *  محتوا در برگه پیمایش می‌شود (پنجرهٔ کوتاه، نوشتهٔ درشت — AUDIT-NAV S5). فهرستِ Lazy درونِ
   *  برگه `heightIn(max = …)` می‌خواهد؛ برگه‌ای که خودش تمام‌قد Lazy دارد `scroll = false` بدهد.
   */
  scroll: Boolean = true,
  /**
   *  ایستگاه‌های نیمه/کامل: برگهٔ بلند اول تا نیمه باز می‌شود، با کشیدن کامل، و با سرعتِ رها کردن
   *  جا می‌افتد. برگهٔ کوتاه همان بلندیِ خودش است. تأیید و منو `false` (همیشه کامل).
   */
  detents: Boolean = true,
  /**
   *  جای کوچکِ پایانِ سطرِ عنوان (در راست‌به‌چپ: چپ)، روبه‌روی عنوانِ وسط — مثلاً تاریخِ زدنیِ «ثبتِ تراکنش».
   *  null ⇒ همان عنوانِ تنهای همیشه.
   */
  headerEnd: (@Composable () -> Unit)? = null,
  content: @Composable ColumnScope.(V3SheetCloser) -> Unit,
) {
  val c = PhoneV3.colors
  //  `closer` همیشه می‌بندد؛ زدنِ بیرون، کشیدن و «برگشت» فقط وقتی `dismissible`
  val layer = remember { V3Depth.sheets.intValue + 1 }
  DisposableEffect(Unit) {
    V3Depth.sheets.intValue++
    onDispose { V3Depth.sheets.intValue-- }
  }
  if (ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout.current) {
    val desk = ir.vil3ntec.tohid.ui.desk.Desk.colors
    val closer = V3SheetCloser { after -> onDismiss(); after() }
    Dialog(
      onDismissRequest = { if (dismissible) onDismiss() },
      properties = DialogProperties(
        dismissOnBackPress = dismissible, dismissOnClickOutside = dismissible,
        usePlatformDefaultWidth = false,
      ),
    ) {
      Column(
        Modifier.padding(20.dp).widthIn(max = 580.dp).fillMaxWidth().deskCard(desk)
          .then(if (title == null) Modifier else Modifier.semantics { paneTitle = title }),
      ) {
        if (title != null || dismissible || headerEnd != null) {
          Row(Modifier.fillMaxWidth().background(desk.surfaceAlt).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (dismissible) Spacer(Modifier.width(36.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
              if (title != null) Text(title, style = ir.vil3ntec.tohid.ui.desk.DeskType.sectionTitle, color = desk.ink)
            }
            headerEnd?.invoke()
            if (dismissible) ir.vil3ntec.tohid.ui.desk.DeskIconButton(Icons.Outlined.Close, StrKit.close, { closer.close() })
          }
          ir.vil3ntec.tohid.ui.desk.DeskDivider()
        }
        Column(Modifier.fillMaxWidth().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(16.dp)) {
          androidx.compose.runtime.CompositionLocalProvider(
            ir.vil3ntec.tohid.ui.v3.art.LocalArtLayer provides ir.vil3ntec.tohid.ui.v3.art.LocalArtLayer.current + 1,
            LocalV3Layer provides layer,
          ) { content(closer) }
        }
      }
    }
    return
  }
  val allowHide = remember { booleanArrayOf(false) }
  val canHide by rememberUpdatedState(dismissible)
  val state = rememberModalBottomSheetState(
    skipPartiallyExpanded = !detents,
    confirmValueChange = { it != SheetValue.Hidden || canHide || allowHide[0] },
  )
  val scope = rememberCoroutineScope()
  val closer = remember(state) {
    V3SheetCloser { after ->
      allowHide[0] = true
      //  S110: با «کاهشِ حرکت» برگه بی انیمیشنِ پایین‌رفتن همان دم کنار می‌رود و کارِ دکمه بی انتظار انجام می‌شود
      if (!ir.vil3ntec.tohid.ui.screens.Motion.enabled) { onDismiss(); after() }
      else scope.launch { state.hide() }.invokeOnCompletion { onDismiss(); after() }
    }
  }
  ModalBottomSheet(
    onDismissRequest = { if (canHide || allowHide[0]) onDismiss() },
    sheetState = state,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    containerColor = c.card,
    contentColor = c.ink,
    scrimColor = c.black.copy(alpha = if (c.isDark) 0.6f else 0.32f),
    dragHandle = {
      //  صفحه‌خوان کشیدن ندارد: دستگیره برایش دکمهٔ «بستن» است (فقط معنا؛ لمس و کشیدن همان می‌ماند)
      Box(
        Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 38.dp, height = 5.dp).clip(RoundedCornerShape(50)).background(c.hairline)
          .then(
            if (dismissible) Modifier.semantics { role = Role.Button; contentDescription = StrKit.close; onClick(StrKit.close) { closer.close(); true } }
            else Modifier,
          ),
      )
    },
  ) {
    Column(
      Modifier
        .fillMaxWidth()
        //  باز شدنِ برگه با نامش اعلام می‌شود، نه فقط «برگه»
        .then(if (title != null) Modifier.semantics { paneTitle = title } else Modifier)
        .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    ) {
      if (title != null) SheetTitle(title, headerEnd)
      //  تصویرِ صفحهٔ زیرِ برگه می‌ایستد؛ تصویرِ درونِ همین برگه می‌جنبد (`LocalArtLayer`، قاعدهٔ «فقط وقتی دیده می‌شود»)؛
      //  `LocalV3Layer` همان قاعده برای `V3Live` (۶۳f)
      androidx.compose.runtime.CompositionLocalProvider(
        ir.vil3ntec.tohid.ui.v3.art.LocalArtLayer provides ir.vil3ntec.tohid.ui.v3.art.LocalArtLayer.current + 1,
        LocalV3Layer provides layer,
      ) { content(closer) }
    }
  }
}

/**
 *  عنوانِ وسطِ برگه؛ با [end] همان عنوان هنوز دقیقاً وسط است و دو سویش به پهنای [end] خالی می‌ماند تا روی هم نیفتند.
 */
@Composable
private fun SheetTitle(title: String, end: (@Composable () -> Unit)?) {
  val c = PhoneV3.colors
  var endWidth by remember { mutableIntStateOf(0) }
  val inset = with(LocalDensity.current) { endWidth.toDp() }
  Box(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
    Text(
      title,
      style = v3Text(17, FontWeight.SemiBold, 24),
      color = c.ink,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(horizontal = inset).align(Alignment.Center).semantics { heading() },
    )
    if (end != null) Box(Modifier.align(Alignment.CenterEnd).onSizeChanged { endWidth = it.width }) { end() }
  }
}

/**
 *  تأییدِ کارِ پاک‌کننده — برگه، نه پنجرهٔ وسط: آیکن در دایرهٔ رنگِ خطا، عنوان،
 *  توضیحِ پیامدِ کار (از موتور، مثلِ `deleteWarning`)، دکمهٔ قرمزِ کار و دکمهٔ
 *  خنثیِ انصراف. جایی که کار برگشت‌پذیر است، به‌جای این برگه `V3Snackbar.undo`.
 */
@Composable
fun V3ConfirmSheet(
  title: String,
  message: String,
  confirm: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
  icon: ImageVector? = null,
  danger: Boolean = true,
) {
  //  کامپیوتر (`claude/e-desk-d3c`): پنجرهٔ تأییدِ `ui/desk` (همان نوشته‌ها و ترتیبِ «بستن ⇐ کار»)، نه برگهٔ پایینِ گوشی؛ گوشی همان برگه
  if (ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout.current) {
    ir.vil3ntec.tohid.ui.desk.DeskConfirmDialog(title, message, confirm, onConfirm, onDismiss, icon, danger)
    return
  }
  val c = PhoneV3.colors
  V3Sheet(onDismiss = onDismiss, detents = false) { closer ->
    if (icon != null) {
      val tone = PhoneV3Roles.tone(c, if (danger) V3Tone.ERROR else V3Tone.INFO)
      Box(
        Modifier.align(Alignment.CenterHorizontally).size(56.dp).clip(RoundedCornerShape(50)).background(tone.bg),
        contentAlignment = Alignment.Center,
      ) { Icon(icon, contentDescription = null, tint = tone.fg, modifier = Modifier.size(26.dp)) }
      Spacer(Modifier.height(12.dp))
    }
    Text(title, style = v3Text(18, FontWeight.Bold, 26), color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(6.dp))
    Text(message, style = v3Text(14, FontWeight.Medium, 21), color = c.inkMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      V3Button(StrKit.cancel, { closer.close() }, Modifier.weight(1f), kind = V3ButtonKind.NEUTRAL)
      V3Button(confirm, { closer.close(onConfirm) }, Modifier.weight(1f), kind = if (danger) V3ButtonKind.DANGER else V3ButtonKind.PRIMARY, haptic = true)
    }
  }
}

/**
 *  برگهٔ انتخاب از فهرست (دسته، واحد، تأمین‌کننده): جست‌وجو بالای فهرست وقتی
 *  گزینه‌ها زیادند، تیکِ برند کنارِ انتخابِ فعلی، و ردیفِ «+ تازه» که همان‌جا
 *  نامِ تازه را می‌گیرد. انتخاب ⇐ برگه با حرکت بسته و بعد `onPick`.
 */
@Composable
fun V3PickerSheet(
  title: String,
  options: List<String>,
  selected: String?,
  onPick: (String) -> Unit,
  onDismiss: () -> Unit,
  allowNew: Boolean = true,
  newLabel: String = StrKit.addNew,
) {
  val c = PhoneV3.colors
  var query by remember { mutableStateOf("") }
  var adding by remember { mutableStateOf(false) }
  V3Sheet(onDismiss = onDismiss, title = title) { closer ->
    if (options.size > 6 || adding) {
      V3TextField(
        value = query,
        onValueChange = { query = it },
        label = if (adding) newLabel else StrKit.search,
        placeholder = if (adding) null else StrKit.searchHint,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(Modifier.height(10.dp))
    }
    val shown = if (adding) emptyList() else options.filter { query.isBlank() || it.contains(query.trim(), ignoreCase = true) }
    if (shown.isNotEmpty()) {
      LazyColumn(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.5f).dp).clip(RoundedCornerShape(16.dp)).background(if (c.isDark) c.tile else c.bg)) {
        itemsIndexed(shown, key = { _, o -> o }) { i, o ->
          if (i > 0) V3Divider(start = 16.dp)
          V3ListRow(
            title = o,
            minHeight = 50.dp,
            chevron = false,
            trailing = if (o == selected) ({ Icon(Icons.Outlined.Check, contentDescription = StrKit.selected, tint = PhoneV3Roles.brandText(c), modifier = Modifier.size(20.dp)) }) else null,
            onClick = { closer.close { onPick(o) } },
          )
        }
      }
    } else if (!adding && query.isNotBlank()) {
      Text(StrKit.nothingFound, style = v3Text(14, FontWeight.Medium, 20), color = c.inkMuted, modifier = Modifier.padding(vertical = 12.dp))
    }
    if (allowNew) {
      Spacer(Modifier.height(12.dp))
      if (adding) {
        V3Button(
          StrKit.add,
          { val v = query.trim(); if (v.isNotEmpty()) closer.close { onPick(v) } },
          Modifier.fillMaxWidth(),
          enabled = query.isNotBlank(),
        )
      } else {
        V3Button(newLabel, { adding = true; query = "" }, Modifier.fillMaxWidth(), kind = V3ButtonKind.SECONDARY, icon = Icons.Outlined.Add)
      }
    }
  }
}
