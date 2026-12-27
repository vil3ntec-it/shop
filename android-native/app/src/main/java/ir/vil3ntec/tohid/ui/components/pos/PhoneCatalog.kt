package ir.vil3ntec.tohid.ui.components.pos

import ir.vil3ntec.tohid.core.i18n.StrKit
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.RowScope
import ir.vil3ntec.tohid.core.i18n.StrSale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.AbsoluteAlignment
import ir.vil3ntec.tohid.ui.theme.ProductPhotoColors
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.theme.PhoneV3

/*
 *  کاتالوگِ صندوقِ گوشی (نسخهٔ ۳) — درونِ سطحِ روشنِ قابِ سبد (`PhoneSaleFrame`).
 *
 *  هدفِ صاحب محصول: فروشنده هر کالا را تند و دقیق برساند؛ کالای زیاد در دید، هیچ چیزِ
 *  درشت. پس فشرده و ثابت در بالا:
 *    ۱) برگشت · جستجو (نام، بارکد، کد) · اسکن · کاشی/فهرست   ← می‌ماند
 *    ۲) چیپ‌های کوچکِ دسته                                       ← می‌ماند
 *    ۳) «پرفروش‌ها»: قرص‌های یک‌ضربه‌ای (نام + قیمت) — هنگامِ جستجو پنهان
 *    ۴) کاشیِ سه‌ستونه (~۱۰۰dp) یا فهرستِ ۵۲dp، پرفروش‌ترین اول
 *  صندوقِ نسخهٔ ۳ (`till`، `TillCatalog.kt`): هیچ ردیفی پایین نیست. بالا برگشت، «فروش»، ذره‌بین، کاشی/فهرست و «…»؛ زیرش
 *  دسته‌ها و پرفروش‌ها. حالتِ تمرکز (۱۴۰۵/۰۸/۲۴): نوارِ شناورِ برنامه نیست و اسکن درونِ نوارِ سبد است (`TillFrame`).
 *  زدن ⇐ +۱ (لرزش و پرشِ کوچک)؛ کالای وزنی ⇐ صفحه‌کلید؛ نگه داشتن ⇐ صفحه‌کلید.
 *  در سبد ⇐ دایرهٔ رنگیِ مقدار و «−». رنگ‌ها فقط از `PhoneV3`.
 */

/** یک کالا — فقط داده‌ای که کاشی و ردیف نشان می‌دهند */
data class PhoneCatalogItem(
  val id: String,
  val name: String,
  val price: Double,
  val unit: String,
  val stock: Double,
  val hasPhoto: Boolean,
  /** مقدارِ همین کالا در سبد (۰ ⇐ بی‌نشان) */
  val inCart: Double,
  /** کالای وزنی/پیمانه‌ای (کیلو، لیتر، …): زدن ⇐ صفحه‌کلید، نه +۱ */
  val weighed: Boolean,
  /** PRD-09 کالای خدماتی/بی موجودی (`Product.stockless`): هرگز «تمام شد» نیست و «خدماتی» می‌گوید */
  val stockless: Boolean = false,
) {
  /** کاشیِ کم‌رنگ و «تمام شد» — کالای خدماتی هرگز */
  val soldOut: Boolean get() = stock <= 0 && !stockless
}

@Composable
fun PhoneCatalog(
  items: List<PhoneCatalogItem>,
  bestsellers: List<PhoneCatalogItem>,
  categories: List<String>,
  category: String?,
  onCategory: (String?) -> Unit,
  onCategoryHold: (String) -> Unit,
  onAddCategory: () -> Unit,
  search: String,
  onSearch: (String) -> Unit,
  listMode: Boolean,
  onToggleMode: () -> Unit,
  /** null ⇒ بی دکمهٔ برگشت */
  onBack: (() -> Unit)?,
  onScan: () -> Unit,
  scanning: Boolean,
  scanPanel: @Composable () -> Unit,
  emptyText: String,
  bottomGap: Dp,
  onTap: (PhoneCatalogItem) -> Unit,
  onHold: (PhoneCatalogItem) -> Unit,
  onMinus: (PhoneCatalogItem) -> Unit,
  /** «…» سربرگ (نسخهٔ ۳: قلمِ آزاد، فروشِ سریع، تاریخچه)؛ null ⇒ بی دکمه */
  onMenu: (() -> Unit)? = null,
  /** صندوقِ نسخهٔ ۳ (۶۳w): سربرگِ آرام، جستجوی بخش با دکمهٔ نوار و اسکن به‌صورتِ تنها دکمهٔ شناور. false ⇒ چیدمانِ پیشین */
  till: Boolean = false,
  tillScanInHeader: Boolean = false,
  heldStrip: (@Composable () -> Unit)? = null,
) {
  val v = PhoneV3.colors
  //  زیرِ نوارِ وضعیت؛ کمینهٔ ۲۴ (بلندیِ نوارِ وضعیتِ گوشی) تا در پنجرهٔ بی‌نوار هم همان‌جا بنشیند
  val top = maxOf(WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), 24.dp)
  val grid = rememberLazyGridState()
  val list = rememberLazyGridState()
  LaunchedEffect(scanning) {
    if (scanning) runCatching { if (listMode) list.scrollToItem(0) else grid.scrollToItem(0) }
  }
  val tools: @Composable RowScope.(Dp) -> Unit = { size ->
    CatalogTools(search, onSearch, onScan, scanning, listMode, onToggleMode, onMenu, size)
  }

  if (till) {
    TillCatalog(items, bestsellers, categories, category, onCategory, onCategoryHold, onAddCategory, search, onSearch, listMode, onToggleMode, onBack, onScan, emptyText, bottomGap, onTap, onHold, onMinus, onMenu, top, list, grid, tillScanInHeader, heldStrip)
    return
  }

  Column(Modifier.fillMaxSize()) {
    /* ---------- ۱) بالای ثابت: برگشت، جستجو، اسکن، کاشی/فهرست ---------- */
    Row(
      Modifier.fillMaxWidth().padding(top = top + 6.dp, start = 4.dp, end = 12.dp).height(44.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (onBack != null) {
        RoundButton(StrKit.back, onBack, 40.dp, null) { BackChevron(v.icon) }
        Spacer(Modifier.width(2.dp))
      } else Spacer(Modifier.width(8.dp))
      tools(44.dp)
    }

    /* ---------- ۲) چیپ‌های دسته ---------- */
    CategoryChips(categories, category, onCategory, onCategoryHold, onAddCategory)

    /* ---------- ۳) پرفروش‌ها (هنگامِ جستجو نه) ---------- */
    if (search.isBlank() && bestsellers.isNotEmpty()) BestsellerRow(bestsellers, onTap)

    /* ---------- ۴) کاشی یا فهرست ---------- */
    CatalogItems(items, listMode, scanning, scanPanel, emptyText, PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomGap), list, grid, onTap, onHold, onMinus, Modifier.weight(1f))
  }
}

/** جستجو (پهنای باقی‌مانده)، اسکن، کاشی/فهرست و «…» — ردیفِ بالای چیدمانِ پیشین */
@Composable
private fun RowScope.CatalogTools(
  search: String,
  onSearch: (String) -> Unit,
  onScan: () -> Unit,
  scanning: Boolean,
  listMode: Boolean,
  onToggleMode: () -> Unit,
  onMenu: (() -> Unit)?,
  size: Dp,
) {
  val v = PhoneV3.colors
  SearchField(search, onSearch, Modifier.weight(1f).height(size))
  Spacer(Modifier.width(8.dp))
  RoundButton(if (scanning) StrSale.closeScan else StrKit.scanBarcode, onScan, size, v.card) {
    Icon(if (scanning) Icons.Outlined.Close else Icons.Outlined.QrCodeScanner, null, tint = v.icon, modifier = Modifier.size(22.dp))
  }
  Spacer(Modifier.width(6.dp))
  RoundButton(if (listMode) StrSale.gridView else StrSale.listView, onToggleMode, size, v.card) {
    Icon(if (listMode) Icons.Outlined.GridView else Icons.Outlined.ViewList, null, tint = v.icon, modifier = Modifier.size(22.dp))
  }
  if (onMenu != null) {
    Spacer(Modifier.width(6.dp))
    RoundButton(StrKit.more, onMenu, size, v.card) {
      Icon(Icons.Outlined.MoreHoriz, null, tint = v.icon, modifier = Modifier.size(22.dp))
    }
  }
}

/** کاشیِ سه‌ستونه یا فهرست — پرفروش‌ترین اول */
@Composable
internal fun CatalogItems(
  items: List<PhoneCatalogItem>,
  listMode: Boolean,
  scanning: Boolean,
  scanPanel: @Composable () -> Unit,
  emptyText: String,
  pad: PaddingValues,
  list: androidx.compose.foundation.lazy.grid.LazyGridState,
  grid: androidx.compose.foundation.lazy.grid.LazyGridState,
  onTap: (PhoneCatalogItem) -> Unit,
  onHold: (PhoneCatalogItem) -> Unit,
  onMinus: (PhoneCatalogItem) -> Unit,
  modifier: Modifier,
  /** صندوقِ نسخهٔ ۳: ردیفِ آرامِ فهرست (`TillListRow`، −/+ فقط برای کالای درونِ سبد) */
  till: Boolean = false,
) {
  BoxWithConstraints(modifier.fillMaxWidth()) {
    val available = maxWidth - pad.calculateLeftPadding(LayoutDirection.Ltr) - pad.calculateRightPadding(LayoutDirection.Ltr)
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val columns = if (listMode) {
      val minCell = if (till) 182.dp else 192.dp
      if (available >= minCell * (2f * fontScale) + 8.dp) 2 else 1
    } else {
      phoneProductColumns(available, fontScale)
    }
    val photoGrid = !listMode && showTilePhotos(items)
    val paired = listMode && columns == 2
    val gap = if (listMode) 8.dp else 6.dp
    val cellWidth = (available - gap * (columns - 1)) / columns
    val inlineDetails = cellWidth >= 64.dp + 190.dp * fontScale
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      state = if (listMode) list else grid,
      modifier = Modifier.fillMaxSize(),
      contentPadding = pad,
      horizontalArrangement = Arrangement.spacedBy(gap),
      verticalArrangement = Arrangement.spacedBy(if (listMode && !paired && !till) 0.dp else gap),
    ) {
      if (scanning) item(key = "scan", span = { GridItemSpan(maxLineSpan) }) { scanPanel() }
      if (items.isEmpty()) item(key = "empty", span = { GridItemSpan(maxLineSpan) }) { EmptyText(emptyText) }
      itemsIndexed(items, key = { _, item -> item.id }) { i, item ->
        val first = paired || i == 0
        val last = paired || i == items.lastIndex
        when {
          !listMode -> PhoneTile(item, onTap, onHold, onMinus, photoGrid)
          till -> TillListRow(item, onTap, onHold, onMinus, inlineDetails)
          else -> PhoneListRow(item, first, last, onTap, onHold, onMinus)
        }
      }
    }
  }
}

/** Fit 3 cards at 320dp and 4 at 390dp of usable width. Honour text scaling. */
internal fun phoneProductColumns(available: Dp, fontScale: Float): Int {
  val minimum = if (available >= 600.dp) 106.dp else 92.dp
  return ((available + 6.dp) / (minimum * fontScale.coerceAtLeast(1f) + 6.dp)).toInt().coerceAtLeast(1)
}

@Composable
internal fun EmptyText(text: String) {
  Text(
    text,
    color = PhoneV3.colors.inkMuted,
    fontSize = 14.sp,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
  )
}

@Composable
internal fun RoundButton(label: String, onClick: () -> Unit, size: Dp, bg: Color?, content: @Composable () -> Unit) {
  Box(
    Modifier
      .size(size)
      .clip(CircleShape)
      .then(if (bg != null) Modifier.background(bg).border(1.dp, PhoneV3.colors.hairline, CircleShape) else Modifier)
      .clickable(role = Role.Button, onClick = onClick)
      .semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
  ) { content() }
}

/** پیکانِ نازکِ برگشت — در راست‌به‌چپ رو به راست */
@Composable
internal fun BackChevron(color: Color) {
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  Canvas(Modifier.size(20.dp)) {
    val w = size.width
    val h = size.height
    fun x(f: Float) = if (rtl) w - w * f else w * f
    val path = Path().apply {
      moveTo(x(0.64f), h * 0.16f)
      lineTo(x(0.31f), h * 0.5f)
      lineTo(x(0.64f), h * 0.84f)
    }
    drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

/**
 *  کادرِ جستجو — نام، بارکد یا کد؛ فارسی/عربی و رقم‌ها یکی (`CatalogSearch`). با باز
 *  شدنِ صفحه فوکوس نمی‌گیرد تا صفحه‌کلید روی کاتالوگ نپرد.
 */
@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier) {
  val v = PhoneV3.colors
  Row(
    modifier
      .height(44.dp)
      .clip(RoundedCornerShape(percent = 50))
      .background(v.card)
      .border(1.dp, v.hairline, RoundedCornerShape(percent = 50))
      .padding(start = 14.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Outlined.Search, contentDescription = null, tint = v.inkMuted, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(8.dp))
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
      if (value.isEmpty()) Text(StrSale.catalogHint, color = v.inkMuted, fontSize = 14.sp, maxLines = 1)
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = v.ink, fontSize = 14.sp),
        cursorBrush = SolidColor(v.ink),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = StrSale.searchItems },
      )
    }
    if (value.isNotEmpty()) {
      RoundButton(StrKit.clear, { onValueChange("") }, 36.dp, null) {
        Icon(Icons.Outlined.Close, contentDescription = null, tint = v.icon, modifier = Modifier.size(18.dp))
      }
    } else {
      Spacer(Modifier.width(10.dp))
    }
  }
}

/** چیپ‌های کوچکِ دسته: «همه»، دسته‌ها و «+» (دستهٔ تازه)؛ نگه داشتنِ دسته ⇐ حذف (با تأیید) */
@Composable
internal fun CategoryChips(
  categories: List<String>,
  category: String?,
  onCategory: (String?) -> Unit,
  onHold: (String) -> Unit,
  onAdd: () -> Unit,
) {
  Row(
    Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(start = 12.dp, end = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Chip(StrSale.allChip, selected = category == null, onClick = { onCategory(null) }, onHold = null)
    categories.forEach { c ->
      Chip(c, selected = category == c, onClick = { onCategory(if (category == c) null else c) }, onHold = { onHold(c) })
    }
    //  جای لمسِ ۴۸dp (کارِ یک‌دستی)؛ نمای ۳۲dp همان
    Box(Modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
      RoundButton(StrSale.newCategory, onAdd, 32.dp, PhoneV3.colors.card) {
        Icon(Icons.Outlined.Add, contentDescription = null, tint = PhoneV3.colors.icon, modifier = Modifier.size(16.dp))
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit, onHold: (() -> Unit)?) {
  val v = PhoneV3.colors
  Box(
    Modifier
      //  جای لمسِ ۴۸dp (کارِ یک‌دستی)؛ نمای ۳۲dp همان
      .minimumInteractiveComponentSize()
      .heightIn(min = 32.dp)
      .clip(RoundedCornerShape(percent = 50))
      //  انتخاب ⇐ رنگِ برند (نشانِ روشنِ فعال)؛ بقیه کارت با مرز
      .background(if (selected) v.accent else v.card)
      .border(1.dp, if (selected) v.accent else v.hairline, RoundedCornerShape(percent = 50))
      .combinedClickable(
        role = Role.Tab,
        onLongClickLabel = if (onHold != null) StrSale.manageCategory else null,
        onLongClick = onHold,
        onClick = onClick,
      )
      .padding(horizontal = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text,
      color = if (selected) v.onAccent else v.ink,
      fontSize = 12.sp,
      lineHeight = 16.sp,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.widthIn(max = 152.dp),
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      maxLines = 1,
    )
  }
}

/** «پرفروش‌ها»: قرص‌های یک‌ضربه‌ای (نام + قیمت) — سریع‌ترین راه به کالاهای همیشگی */
@Composable
internal fun BestsellerRow(items: List<PhoneCatalogItem>, onTap: (PhoneCatalogItem) -> Unit) {
  val v = PhoneV3.colors
  val haptic = LocalHapticFeedback.current
  Row(
    Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(start = 12.dp, end = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(StrSale.bestsellers, color = v.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    items.forEach { b -> key(b.id) {
      val pop = rememberAddPop(b.inCart)
      Row(
        Modifier
          .minimumInteractiveComponentSize()
          .heightIn(min = 32.dp)
          .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
          .alpha(if (b.soldOut) SOLD_OUT_ALPHA else 1f)
          .clip(RoundedCornerShape(percent = 50))
          .background(if (b.inCart > 0) v.cart else v.card)
          .border(1.dp, if (b.inCart > 0) v.cart else v.hairline, RoundedCornerShape(percent = 50))
          .clickable(role = Role.Button, onClickLabel = if (b.weighed) StrSale.weigh else StrSale.addOne) {
            if (!b.soldOut) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTap(b)
          }
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val on = if (b.inCart > 0) v.onCart else v.ink
        Text(b.name, color = on, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 116.dp))
        Spacer(Modifier.width(6.dp))
        Text(PhoneSaleText.amount(b.price), color = on, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
      }
    } }
  }
}

/** کالای «تمام شد»: محتوا کم‌رنگ (۴۵٪)، بی لرزش و بی پرش؛ زدنش پیامِ موجودی می‌دهد */
internal const val SOLD_OUT_ALPHA = 0.45f

/** پرشِ کوچکِ کاشی وقتی مقدارش در سبد بیشتر شد (بندِ G) */
@Composable
internal fun rememberAddPop(inCart: Double): Animatable<Float, AnimationVector1D> {
  val pop = remember { Animatable(1f) }
  val last = remember { mutableStateOf(inCart) }
  LaunchedEffect(inCart) {
    val grew = inCart > last.value
    last.value = inCart
    if (grew && Motion.enabled) {
      pop.snapTo(1.06f)
      pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 700f))
    }
  }
  return pop
}

/**
 *  دایرهٔ ۳۲dpِ آغازِ کاشی/ردیف: عکس، یا حرفِ اول؛ در سبد ⇐ رنگیِ سبد با مقدار (نشانِ مقدار).
 *  عکس‌دار و در سبد ⇐ نشانِ کوچکِ رنگِ سبد روی گوشهٔ عکس.
 */
@Composable
private fun ItemThumb(item: PhoneCatalogItem, size: Dp = 32.dp) {
  val v = PhoneV3.colors
  val image = rememberProductImage(item.id, item.hasPhoto)
  val inCart = item.inCart > 0
  val qtyText = qty(item.inCart)
  Box(Modifier.size(size)) {
    Box(
      Modifier.size(size).clip(CircleShape).background(if (inCart && image == null) v.cart else androidx.compose.ui.graphics.lerp(v.card, v.accentDeep, 0.12f)),
      contentAlignment = Alignment.Center,
    ) {
      when {
        image != null -> Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        inCart -> Text(qtyText, color = v.onCart, fontSize = if (qtyText.length <= 3) 12.sp else 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        else -> Text(CartSummary.initials(item.name), color = v.inkMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
      }
    }
    if (image != null && inCart) {
      Box(
        Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(18.dp).clip(CircleShape).background(v.cart),
        contentAlignment = Alignment.Center,
      ) {
        Text(qtyText, color = v.onCart, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
      }
    }
  }
}

/** «−» کوچکِ کالای درونِ سبد */
@Composable
internal fun MinusButton(item: PhoneCatalogItem, size: Dp, onMinus: (PhoneCatalogItem) -> Unit) {
  RoundButton(StrSale.oneLess(item.name), { onMinus(item) }, size, PhoneV3.colors.bg) {
    Icon(Icons.Outlined.Remove, contentDescription = null, tint = PhoneV3.colors.icon, modifier = Modifier.size(size * 0.6f))
  }
}

/** Reserve image space only for catalogues with photos. Keep rows aligned while images load. */
@Composable
internal fun showTilePhotos(items: List<PhoneCatalogItem>): Boolean {
  val prefs = ir.vil3ntec.tohid.ui.screens.PhotoPrefs
  prefs.load(androidx.compose.ui.platform.LocalContext.current)
  return prefs.cardPhotos && remember(items) { items.any { it.hasPhoto } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneTile(
  item: PhoneCatalogItem,
  onTap: (PhoneCatalogItem) -> Unit,
  onHold: (PhoneCatalogItem) -> Unit,
  onMinus: (PhoneCatalogItem) -> Unit,
  photoGrid: Boolean = item.hasPhoto,
) {
  val v = PhoneV3.colors
  val haptic = LocalHapticFeedback.current
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val motion = Motion.enabled
  val press by animateFloatAsState(
    targetValue = if (pressed && motion) 0.96f else 1f,
    animationSpec = if (motion) spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium) else snap(),
    label = "tilePress",
  )
  val pop = rememberAddPop(item.inCart)
  val priceText = PhoneSaleText.amount(item.price)
  val stockText = PhoneSaleText.stock(item)
  val out = item.soldOut
  val chosen = item.inCart > 0
  val image = if (photoGrid) rememberProductImage(item.id, item.hasPhoto) else null
  val cardShape = RoundedCornerShape(14.dp)
  Column(
    Modifier
      .fillMaxWidth()
      .graphicsLayer { val s = press * pop.value; scaleX = s; scaleY = s }
      .clip(cardShape)
      .background(v.card)
      .border(if (chosen) 2.5.dp else 1.dp, if (chosen) v.cart else lerp(v.card, v.ink, .36f), cardShape)
      .combinedClickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onClickLabel = if (item.weighed) StrSale.weigh else StrSale.addOne,
        onLongClickLabel = StrSale.typeQty,
        onLongClick = { onHold(item) },
        onClick = {
          if (!out) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onTap(item)
        },
      )
      .semantics(mergeDescendants = true) {
        contentDescription = "${item.name}، $priceText، $stockText" +
          if (item.inCart > 0) "، ${StrSale.inCartQty(qty(item.inCart))}" else ""
      }
      .padding(1.dp),
  ) {
    val count = qty(item.inCart)
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    CompactProductFace(item.name, priceText, stockText, image, photoGrid, chosen, out,
      cornerWidth = if (chosen) maxOf(32.dp, 8.dp + 7.dp * count.length * scale) else 0.dp,
      showPhotoStock = out,
    ) { width, photo ->
      if (chosen) SaleCardCount(item.name, count, if (photo) ProductPhotoColors.selected else PhoneV3Roles.brandText(v),
        onMinus = { onMinus(item) }, onPlus = { onTap(item) },
        modifier = Modifier.align(AbsoluteAlignment.TopRight).width(width))
    }
  }
}

/** Shared card face. Selection, editing and sale gestures belong to the caller. */
@Composable
internal fun CompactProductFace(
  name: String,
  priceText: String,
  stockText: String,
  image: androidx.compose.ui.graphics.ImageBitmap?,
  photoGrid: Boolean,
  chosen: Boolean,
  out: Boolean,
  cornerWidth: Dp,
  showPhotoStock: Boolean,
  corner: @Composable androidx.compose.foundation.layout.BoxScope.(Dp, Boolean) -> Unit,
) {
  val v = PhoneV3.colors
  Column(Modifier.fillMaxWidth()) {
    val tint = if (chosen) lerp(v.card, v.cart, .11f) else v.card
    val photo = photoGrid && image != null
    Box(Modifier.fillMaxWidth().background(if (photo) Color.White else tint)) {
      if (photo && image != null) {
        Image(image, null, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 41.dp).height(74.dp),
          contentScale = ContentScale.Fit)
      }
      Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(horizontal = 4.dp, vertical = 3.dp)) {
          val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
          val countWidth = cornerWidth.coerceAtMost(maxWidth)
          val stacked = countWidth > 0.dp && maxWidth < countWidth + (6.dp + 6.6.dp * priceText.length) * scale
          SaleCardPrice(priceText, Modifier.align(AbsoluteAlignment.TopLeft)
            .absolutePadding(right = if (stacked) 0.dp else countWidth, top = if (stacked) 29.dp else 0.dp),
            ink = if (photo) ProductPhotoColors.ink else v.ink)
          corner(countWidth, photo)
        }
        if (photoGrid) {
          Box(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            if (showPhotoStock || !photo) {
              Text(stockText, Modifier.align(if (photo) AbsoluteAlignment.BottomLeft else Alignment.Center).background(v.card, CircleShape).padding(horizontal = 5.dp, vertical = 2.dp),
                color = if (out) v.negative else v.inkMuted, textAlign = TextAlign.Center, fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
          }
        }
        val base = ProductPhotoColors.scrim
        Box(Modifier.fillMaxWidth().then(if (photo) Modifier.background(Brush.verticalGradient(
          0f to Color.Transparent, .32f to base.copy(alpha = .91f), 1f to base,
        )) else Modifier).padding(start = 4.dp, end = 4.dp, top = if (photoGrid) 12.dp else 1.dp, bottom = 4.dp),
          contentAlignment = Alignment.Center) {
          Text(name, color = if (photo) Color.White else v.ink, fontSize = 13.sp,
            lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (!photoGrid) {
          Box(Modifier.fillMaxWidth().heightIn(min = 26.dp).padding(horizontal = 4.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center) {
            Text(stockText, color = if (out) v.negative else v.inkMuted, fontSize = 11.sp,
              fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
  }
}

/** Price stays at the physical left in both reading directions. Never ellipsize a monetary value. */
@Composable
internal fun SaleCardPrice(priceText: String, modifier: Modifier, ink: Color, desktop: Boolean = false) {
  val size = if (desktop) 13 else 12
  Text(priceText, modifier.padding(horizontal = 3.dp).heightIn(min = 32.dp)
    .wrapContentHeight(Alignment.CenterVertically),
    color = ink, fontSize = size.sp, lineHeight = (size + 3).sp, fontWeight = FontWeight.SemiBold,
    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = size.sp, stepSize = 1.sp),
    textAlign = TextAlign.Left)
}

@Composable
internal fun SaleCardCount(
  name: String,
  count: String,
  ink: Color,
  onMinus: () -> Unit,
  onPlus: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val expanded = remember(name) { mutableStateOf(false) }
  val label = StrSale.inCartQty(count)
  Box(modifier) {
    Box(
      Modifier.clickable(role = Role.Button, onClickLabel = label) { expanded.value = true }
        .semantics { contentDescription = label }
        .widthIn(min = 32.dp).heightIn(min = 32.dp).padding(horizontal = 4.dp),
      contentAlignment = AbsoluteAlignment.CenterRight,
    ) {
      Text(count, color = ink, fontWeight = FontWeight.Bold, fontSize = 12.sp,
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 12.sp, stepSize = 1.sp), maxLines = 1, textAlign = TextAlign.Center)
    }
    if (expanded.value) {
      DropdownMenu(expanded = true, onDismissRequest = { expanded.value = false }) {
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
          val less = StrSale.oneLess(name)
          val more = StrSale.oneMore(name)
          Box(Modifier.size(44.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = less) { expanded.value = false; onMinus() },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Remove, contentDescription = less, tint = PhoneV3.colors.negative, modifier = Modifier.size(22.dp))
          }
          Text(count, Modifier.padding(horizontal = 10.dp), fontWeight = FontWeight.Bold, fontSize = 16.sp)
          Box(Modifier.size(44.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = more) { expanded.value = false; onPlus() },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Add, contentDescription = more, tint = PhoneV3.colors.accentDeep, modifier = Modifier.size(22.dp))
          }
        }
      }
    }
  }
}

/**
 *  ردیفِ فهرست (۵۲dp): دایره، نام، قیمت · موجودی. زدنِ ردیف ⇐ +۱ (وزنی ⇐ صفحه‌کلید)؛
 *  در سبد ⇐ دایرهٔ رنگیِ مقدار و «−»ِ کوچک در انتها — مثلِ کاشی، نه بزرگ‌تر.
 *  ردیف‌ها یک کارتِ سفیدِ پیوسته با خطِ مویی‌اند (مثلِ گروه‌های r5).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneListRow(
  item: PhoneCatalogItem,
  first: Boolean,
  last: Boolean,
  onTap: (PhoneCatalogItem) -> Unit,
  onHold: (PhoneCatalogItem) -> Unit,
  onMinus: (PhoneCatalogItem) -> Unit,
) {
  val v = PhoneV3.colors
  val haptic = LocalHapticFeedback.current
  val pop = rememberAddPop(item.inCart)
  val r = PhoneV3.tileRadius
  val shape = RoundedCornerShape(
    topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
    bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
  )
  val priceText = PhoneSaleText.amount(item.price)
  val stockText = PhoneSaleText.stock(item)
  val hairline = v.hairline
  val out = item.soldOut
  val dim = if (out) SOLD_OUT_ALPHA else 1f
  Row(
    Modifier
      .fillMaxWidth()
      .height(52.dp)
      .clip(shape)
      .background(v.card)
      .drawBehind {
        //  مرزِ کلِ گروه: مستطیلِ گردی که برای ردیفِ میانی از بالا و پایین بیرون می‌زند و
        //  بریده می‌شود ⇐ فقط لبه‌های همین ردیف می‌مانند (بی خطِ دوتایی میانِ ردیف‌ها)
        val sw = 1.dp.toPx()
        val rad = r.toPx()
        val top = if (first) sw / 2 else -rad * 2
        val bottom = if (last) size.height - sw / 2 else size.height + rad * 2
        drawRoundRect(
          hairline,
          topLeft = Offset(sw / 2, top),
          size = Size(size.width - sw, bottom - top),
          cornerRadius = CornerRadius(rad, rad),
          style = Stroke(width = sw),
        )
        if (!last) {
          val y = size.height - sw / 2
          drawLine(hairline, Offset(0f, y), Offset(size.width, y), strokeWidth = sw)
        }
      }
      .combinedClickable(
        role = Role.Button,
        onClickLabel = if (item.weighed) StrSale.weigh else StrSale.addOne,
        onLongClickLabel = StrSale.typeQty,
        onLongClick = { onHold(item) },
        onClick = {
          if (!out) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onTap(item)
        },
      )
      .padding(start = 10.dp, end = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.alpha(dim).graphicsLayer { scaleX = pop.value; scaleY = pop.value }) { ItemThumb(item) }
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f).alpha(dim)) {
      Text(item.name, color = v.ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(priceText, color = v.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
          "  ·  $stockText",
          color = if (item.soldOut) v.negative else v.inkMuted,
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    //  مقدار همان دایرهٔ رنگیِ آغاز است (مثلِ کاشی)؛ این‌جا فقط «−»ِ کوچک
    if (item.inCart > 0) Box(Modifier.alpha(dim)) { MinusButton(item, 28.dp, onMinus) }
  }
}
