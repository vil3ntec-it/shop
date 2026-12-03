package ir.vil3ntec.tohid.ui.components.pos

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Palette
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles
import ir.vil3ntec.tohid.ui.v3.LocalV3NavSearch
import ir.vil3ntec.tohid.ui.v3.V3Search
import ir.vil3ntec.tohid.ui.v3.V3SearchBar
import ir.vil3ntec.tohid.ui.v3.rememberV3SearchToggle
import ir.vil3ntec.tohid.ui.screens.v3Text

/**
 *  صندوقِ نسخهٔ ۳ (۶۳w، حالتِ تمرکزِ ۱۴۰۵/۰۸/۲۴): سربرگ (برگشت، «فروش»، ذره‌بین، کاشی/فهرست، «…») یا — وقتی جستجو باز است —
 *  نوارِ جستجو با اسکن درونِ کادر؛ زیرش دسته‌ها و پرفروش‌ها، سپس کالاها. نوارِ شناورِ برنامه این‌جا نیست، پس ذره‌بینِ سربرگ همیشه
 *  هست (`LocalV3NavSearch` = false)؛ اسکن درونِ نوارِ سبدِ پایین است (`TillFrame`)، نه دکمهٔ شناورِ جدا. صفحه‌کلید فقط با زدنِ کادر.
 */
@Composable
internal fun TillCatalog(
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
  onBack: (() -> Unit)?,
  onScan: () -> Unit,
  emptyText: String,
  bottomGap: Dp,
  onTap: (PhoneCatalogItem) -> Unit,
  onHold: (PhoneCatalogItem) -> Unit,
  onMinus: (PhoneCatalogItem) -> Unit,
  onMenu: (() -> Unit)?,
  top: Dp,
  list: androidx.compose.foundation.lazy.grid.LazyGridState,
  grid: androidx.compose.foundation.lazy.grid.LazyGridState,
  scanInHeader: Boolean,
) {
  val v = PhoneV3.colors
  val spec = V3Search(search, onSearch, StrSale.catalogHint, onScan = onScan)
  val finder = rememberV3SearchToggle(spec)
  val navSearch = LocalV3NavSearch.current
  Column(Modifier.fillMaxSize()) {
    if (finder.shown) {
      //  `V3SearchBar` خودش زیرِ نوارِ وضعیت می‌نشیند؛ فقط کمینهٔ ۲۴ ِ همین قاب افزوده می‌شود
      val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
      Box(Modifier.padding(top = (top - inset).coerceAtLeast(0.dp))) { V3SearchBar(spec, finder.close) }
    } else {
      Row(
        Modifier.fillMaxWidth().padding(top = top + 6.dp, start = 4.dp, end = 10.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (onBack != null) {
          RoundButton(StrKit.back, onBack, 44.dp, null) { BackChevron(v.icon) }
          Spacer(Modifier.width(4.dp))
        } else Spacer(Modifier.width(12.dp))
        Text(Str.sale, color = v.ink, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() })
        if (scanInHeader) TillIcon(StrKit.scanBarcode, Icons.Outlined.QrCodeScanner, onScan)
        if (!navSearch) TillIcon(StrKit.search, Icons.Outlined.Search, finder.open)
        TillIcon(if (listMode) StrSale.gridView else StrSale.listView, if (listMode) Icons.Outlined.GridView else Icons.Outlined.ViewList, onToggleMode)
        if (onMenu != null) TillIcon(StrKit.more, Icons.Outlined.MoreHoriz, onMenu)
      }
    }
    Box(Modifier.padding(top = 4.dp)) { CategoryChips(categories, category, onCategory, onCategoryHold, onAddCategory) }
    if (search.isBlank() && bestsellers.isNotEmpty()) BestsellerRow(bestsellers, onTap)
    //  پایین: جای نوارِ سبد (`bottomGap`) تا آخرین ردیف پشتش نماند
    CatalogItems(
      items, listMode, false, {}, emptyText, PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomGap),
      list, grid, onTap, onHold, onMinus, Modifier.weight(1f).fillMaxSize(), till = true,
    )
  }
}

/** آیکنِ گردِ ۴۴dp ِ سربرگِ صندوق — همان آیکن و همان دایرهٔ کارتیِ مرزدارِ ردیفِ پیشین (آیکن‌ها عوض نمی‌شوند) */
@Composable
private fun TillIcon(label: String, icon: ImageVector, onClick: () -> Unit) {
  val v = PhoneV3.colors
  Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
    .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
    Box(Modifier.size(34.dp).background(v.card, CircleShape).border(1.dp, v.hairline, CircleShape),
      contentAlignment = Alignment.Center) {
      Icon(icon, null, tint = v.icon, modifier = Modifier.size(18.dp))
    }
  }
}

/** Photo, price and stock occupy the same slots before and after adding an item. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TillListRow(
  item: PhoneCatalogItem,
  onTap: (PhoneCatalogItem) -> Unit,
  onHold: (PhoneCatalogItem) -> Unit,
  onMinus: (PhoneCatalogItem) -> Unit,
  inlineDetails: Boolean,
) {
  val v = PhoneV3.colors
  val haptic = LocalHapticFeedback.current
  val shape = RoundedCornerShape(12.dp)
  val selected = item.inCart > 0
  Row(
    Modifier.fillMaxWidth().clip(shape).background(v.card)
      .border(1.dp, if (selected) v.accent else v.hairline, shape)
      .combinedClickable(
        role = Role.Button,
        onClickLabel = if (item.weighed) StrSale.weigh else StrSale.addOne,
        onLongClickLabel = StrSale.typeQty,
        onLongClick = { onHold(item) },
        onClick = {
          if (!item.soldOut) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onTap(item)
        },
      )
      .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.CenterStart) {
      TillThumb(item)
      if (selected) {
        var edit by remember(item.id) { mutableStateOf(false) }
        val count = qty(item.inCart)
        Box(
          Modifier.fillMaxSize().clip(shape)
            .clickable(role = Role.Button, onClickLabel = StrSale.typeQty) { edit = true }
            .semantics { contentDescription = StrSale.inCartQty(count) },
        ) {
          Text(count, modifier = Modifier.align(Alignment.BottomStart).clip(shape)
            .background(v.accent).padding(horizontal = 4.dp), color = v.onAccent,
            style = v3Text(12, FontWeight.Bold, 15), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = edit, onDismissRequest = { edit = false }) {
          Box(Modifier.padding(horizontal = 8.dp)) {
            TillQtyStepper(count, Icons.Outlined.Remove, StrSale.oneLess(item.name), v.ink,
              if (item.weighed) StrSale.weigh else StrSale.oneMore(item.name), StrSale.typeQty,
              onMinus = { onMinus(item) }, onPlus = { onTap(item) },
              onQty = { edit = false; onHold(item) })
          }
        }
      }
    }
    Spacer(Modifier.width(4.dp))
    Column(Modifier.weight(1f)) {
      Text(item.name, style = v3Text(16, FontWeight.SemiBold, 21), color = v.ink,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
      if (inlineDetails) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
          TillPrice(item, Modifier.weight(1f, fill = false))
          Spacer(Modifier.width(6.dp))
          TillStock(item)
        }
      } else {
        TillPrice(item)
        TillStock(item)
      }
    }
  }
}

@Composable
private fun TillPrice(item: PhoneCatalogItem, modifier: Modifier = Modifier) {
  Text(PhoneSaleText.amount(item.price), modifier = modifier, style = v3Text(15, FontWeight.SemiBold, 20),
    color = PhoneV3.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TillStock(item: PhoneCatalogItem) {
  val v = PhoneV3.colors
  Text(PhoneSaleText.stock(item), style = v3Text(13, FontWeight.Medium, 17),
    color = if (item.soldOut) PhoneV3Roles.errorText(v) else v.inkMuted,
    maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TillThumb(item: PhoneCatalogItem) {
  val v = PhoneV3.colors
  val image = rememberProductImage(item.id, item.hasPhoto)
  val shape = RoundedCornerShape(8.dp)
  Box(Modifier.size(36.dp).clip(shape).background(v.tile), contentAlignment = Alignment.Center) {
    if (image != null) {
      Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    } else {
      val hue = ir.vil3ntec.tohid.ui.v3.v3ThumbHue(item.name)
      Text(CartSummary.initials(item.name), style = v3Text(13, FontWeight.Bold, 17),
        color = PhoneV3Palette.glyph(v, hue), maxLines = 1)
    }
  }
}
/** −/+ ِ قرصیِ مرزدارِ صندوق (فهرستِ کالا و سبدِ باز) — مقدارِ میانه زدنی */
@Composable
internal fun TillQtyStepper(
  qty: String,
  minusIcon: ImageVector,
  minusLabel: String,
  minusTint: Color,
  plusLabel: String,
  qtyLabel: String,
  onMinus: () -> Unit,
  onPlus: () -> Unit,
  onQty: () -> Unit,
) {
  val v = PhoneV3.colors
  val shape = RoundedCornerShape(percent = 50)
  Row(Modifier.height(40.dp).clip(shape).border(1.dp, PhoneV3Roles.inputBorder(v), shape), verticalAlignment = Alignment.CenterVertically) {
    TillStepButton(minusIcon, minusLabel, minusTint, onMinus)
    Text(
      qty,
      style = v3Text(15, FontWeight.SemiBold, 20).copy(fontFeatureSettings = "tnum"),
      color = v.ink,
      maxLines = 1,
      modifier = Modifier
        .widthIn(min = 24.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable(role = Role.Button, onClickLabel = qtyLabel, onClick = onQty)
        .padding(horizontal = 4.dp, vertical = 8.dp),
    )
    TillStepButton(Icons.Outlined.Add, plusLabel, v.ink, onPlus)
  }
}

@Composable
private fun TillStepButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
  Box(
    Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
  ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
}
