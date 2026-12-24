package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.ui.desk.cellOf
import ir.vil3ntec.tohid.ui.theme.TerminalRail
import ir.vil3ntec.tohid.ui.desk.DeskBrief
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.Image
import ir.vil3ntec.tohid.ui.theme.ProductPhotoColors
import androidx.compose.ui.graphics.Brush
import ir.vil3ntec.tohid.ui.components.pos.SaleCardCount
import ir.vil3ntec.tohid.ui.components.pos.SalePricePill
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrDeskWork
import ir.vil3ntec.tohid.core.i18n.StrPos
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.SalesEngine
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.components.common.ViewMode
import ir.vil3ntec.tohid.ui.components.common.ViewModeState
import ir.vil3ntec.tohid.ui.components.pos.PosCategory
import ir.vil3ntec.tohid.ui.components.pos.PosPayMethod
import ir.vil3ntec.tohid.ui.components.pos.PosProductCallbacks
import ir.vil3ntec.tohid.ui.components.pos.PosSummaryRow
import ir.vil3ntec.tohid.ui.components.pos.ProductThumb
import ir.vil3ntec.tohid.ui.desk.Desk
import ir.vil3ntec.tohid.ui.desk.DeskBadge
import ir.vil3ntec.tohid.ui.desk.DeskBadgeKind
import ir.vil3ntec.tohid.ui.desk.DeskButton
import ir.vil3ntec.tohid.ui.desk.DeskButtonKind
import ir.vil3ntec.tohid.ui.desk.DeskChip
import ir.vil3ntec.tohid.ui.desk.DeskChipRow
import ir.vil3ntec.tohid.ui.desk.DeskColumn
import ir.vil3ntec.tohid.ui.desk.DeskDivider
import ir.vil3ntec.tohid.ui.desk.DeskEmpty
import ir.vil3ntec.tohid.ui.desk.DeskHue
import ir.vil3ntec.tohid.ui.desk.DeskIconButton
import ir.vil3ntec.tohid.ui.desk.DeskIconTile
import ir.vil3ntec.tohid.ui.desk.DeskRadius
import ir.vil3ntec.tohid.ui.desk.DeskToolbar
import ir.vil3ntec.tohid.ui.desk.DeskSegmented
import ir.vil3ntec.tohid.ui.desk.DeskShortcut
import ir.vil3ntec.tohid.ui.desk.DeskSize
import ir.vil3ntec.tohid.ui.desk.DeskSpace
import ir.vil3ntec.tohid.ui.desk.DeskStepper
import ir.vil3ntec.tohid.ui.desk.DeskTableHead
import ir.vil3ntec.tohid.ui.desk.DeskType
import ir.vil3ntec.tohid.ui.desk.deskCard
import ir.vil3ntec.tohid.ui.desk.deskClickable

/*
 *  اجزای صندوقِ **کامپیوتر** (`DeskSaleScreen`، `claude/e-desk-d3a`) روی سیستمِ طراحیِ `ui/desk`: کاتالوگِ جدولی/کارتی،
 *  جدولِ سبد (کالا، تعداد، قیمت، تخفیف، جمع)، گزینشِ مشتری، جمع‌ها، روشِ پرداخت و دکمه‌های بزرگِ ثبت/چاپ.
 *  ردیف آرام است (خواستِ صاحب‌کار ۱۴۰۵/۰۸/۲۴): یک خطِ عنوان، یک خطِ کم‌رنگ، بی نشانِ رنگی، حداکثر یک کار.
 *  همه فقط نمایش‌اند؛ هر کار و کلید از صفحه می‌آید (همان `PosKeys`/`KeyMap`). گوشی این‌ها را نمی‌کشد.
 */

/** چیدمانِ کامپیوتر: سبد نزدیکِ نیمِ پهنا تا نامِ کالا در جدولِ پنج‌ستونه جا شود؛ کاتالوگ همیشه بیشترِ جا را دارد */
internal object DeskSaleLayout {
  fun cartWidth(widthDp: Float): Float = (widthDp * 0.47f).coerceIn(440f, 640f)
}

/** نمای جدول/کارت با `DeskSegmented` (همان ترجیحِ ذخیره‌شدهٔ `ViewModeState`) */
@Composable
internal fun DeskViewToggle(state: ViewModeState, onDone: () -> Unit) {
  if (!state.toggleVisible) return
  DeskSegmented(
    options = listOf(ViewMode.TABLE to Str.tableView, ViewMode.CARD to Str.cardView),
    selected = state.mode,
    onSelect = { state.set(it); onDone() },
  )
}

/** دسته‌ها: «همه» و دسته‌های دکان با شمارِ کالای فعال — تراشهٔ آرام، انتخاب‌شده به رنگِ بخش */
@Composable
internal fun DeskCategoryRail(categories: List<PosCategory>, selected: String?, onSelect: (String?) -> Unit) {
  val c = Desk.colors
  Column(Modifier.width(176.dp).heightIn(max = 600.dp).deskCard(c).padding(8.dp)) {
    Text(ir.vil3ntec.tohid.core.i18n.StrGrid.category, Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      style = DeskType.sectionTitle, color = c.ink)
    DeskDivider(Modifier.padding(bottom = 6.dp))
    Column(Modifier.selectableGroup().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      categories.forEach { cat ->
        val active = selected == cat.name
        val fg = if (active) c.actionText else c.ink
        Row(
          Modifier.fillMaxWidth().heightIn(min = 38.dp)
            .deskClickable(label = cat.label, shape = DeskRadius.controlShape, selected = active, selectedFill = c.action) { onSelect(cat.name) }
            .semantics { this.selected = active }
            .padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DeskBrief(cat.label, Modifier.weight(1f), style = DeskType.bodyStrong, color = fg)
          Text(ir.vil3ntec.tohid.plain(cat.count), style = DeskType.label, color = fg)
        }
      }
    }
  }
}

@Composable
internal fun DeskCategoryChips(categories: List<PosCategory>, selected: String?, tone: DeskHue, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
  DeskChipRow(modifier.selectableGroup()) {
    categories.forEach { cat -> DeskChip(cat.label, selected = cat.name == selected, onClick = { onSelect(cat.name) }, tone = tone, count = cat.count) }
  }
}

/** موجودیِ کاتالوگ — همان واژه‌های کاشیِ پیشین (`StockLine`)، ولی فقط نوشتهٔ آرام (رنگ تنها نیست، رنگی هم نیست) */
internal fun deskStockText(p: Product, stock: Double): String {
  val unit = if (p.unit.isNotBlank()) " ${p.unit}" else ""
  return when {
    p.stockless == true -> ir.vil3ntec.tohid.core.i18n.StrProduct.serviceTag
    stock <= 0 -> Str.outOfStock
    p.minStock > 0 && stock <= p.minStock -> StrSale.lowQty(qty(stock) + unit)
    else -> StrSale.inStockQty(qty(stock) + unit)
  }
}

/** Share each track with its header, including at the narrow checkout breakpoint. */
@Composable
private fun SaleTableHead(columns: List<DeskColumn>, showPhotos: Boolean) {
  val c = Desk.colors
  Row(Modifier.fillMaxWidth().padding(bottom = 4.dp).background(c.tableBand, DeskRadius.controlShape)
    .heightIn(min = DeskSize.tableHead).padding(horizontal = DeskSpace.x3, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DeskSpace.x3)) {
    columns.forEachIndexed { i, col ->
      val inset = if (i == 0 && showPhotos) DeskSize.avatar + DeskSpace.x2 else 0.dp
      DeskBrief(col.title, cellOf(col).padding(start = inset), style = DeskType.tableHead, color = c.tableInk,
        textAlign = if (i == 0) TextAlign.Start else TextAlign.Center)
    }
  }
}

private fun Modifier.saleRow(c: ir.vil3ntec.tohid.ui.desk.DeskColors, active: Boolean, added: Boolean = false) =
  this.clip(DeskRadius.controlShape)
    .background(if (added) c.selected else if (active) c.mist else c.surface)
    .border(DeskSize.hairline, if (added) c.focus else c.panelEdge, DeskRadius.controlShape)
    .then(if (active) Modifier.border(1.5.dp, c.focus, DeskRadius.controlShape) else Modifier)

@Composable
internal fun DeskCatalogTable(
  items: List<Product>,
  highlight: Int,
  showPhotos: Boolean,
  cb: PosProductCallbacks,
  state: LazyListState,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(highlight, items) {
    //  برجسته دیده می‌ماند؛ فهرستِ تازه فقط اگر از سر رفته بود به سر برمی‌گردد (بارِ نخست منتظرِ چیدمان نمی‌ماند)
    runCatching {
      if (highlight in items.indices) state.animateScrollToItem(highlight)
      else if (state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset > 0) state.scrollToItem(0)
    }
  }
  val c = Desk.colors
  androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
  //  کاتالوگِ پهن (مانیتورِ بزرگ): سهمِ وزنی تا موجودی و قیمت کنارِ نام بمانند، نه ته جدول
  val showCode = maxWidth >= 790.dp && LocalDensity.current.fontScale <= 1.35f
  val compact = maxWidth < 660.dp
  val product = DeskColumn(Str.product, weight = 2.5f)
  val barcode = DeskColumn(StrDeskWork.colCode, weight = 1.35f)
  val inventory = DeskColumn(StrSale.stock, width = if (compact) 110.dp else 148.dp)
  val price = DeskColumn(StrSale.price, width = if (compact) 88.dp else 122.dp)
  val cart = DeskColumn(StrPos.inCart, width = if (compact) 82.dp else 112.dp)
  val cols = listOfNotNull(product, barcode.takeIf { showCode }, inventory, price, cart)
  Column(Modifier.fillMaxSize()) {
    SaleTableHead(cols, showPhotos)
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = state, contentPadding = PaddingValues(bottom = DeskSpace.x2)) {
      itemsIndexed(items, key = { _, p -> p.id }) { i, p ->
        val on = i == highlight
        val inCart = cb.qtyOf(p.id)
        val stock = cb.stockOf(p.id)
        Column {
          Row(
            Modifier
              .fillMaxWidth()
              .heightIn(min = DeskSize.tableRow + 4.dp)
              .saleRow(c, on, inCart > 0)
              .deskClickable(label = StrSale.addToCart, selected = on, onClick = { cb.onAdd(p) })
              .semantics { selected = on }
              .padding(horizontal = DeskSpace.x3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DeskSpace.x3),
          ) {
            Row(cellOf(product), verticalAlignment = Alignment.CenterVertically) {
              if (showPhotos) {
                ProductThumb(p.id, p.name, DeskSize.avatar, true, tintKey = p.category)
                Spacer(Modifier.width(DeskSpace.x2))
              }
              Column(Modifier.weight(1f)) {
                DeskBrief(p.name, style = DeskType.bodyStrong, color = c.ink)
                val meta = listOf(p.category, if (showCode) "" else p.barcodes.firstOrNull().orEmpty()).filter { it.isNotBlank() }.joinToString(" • ")
                if (meta.isNotEmpty()) DeskBrief(meta, style = DeskType.caption.copy(fontWeight = DeskType.secondary.fontWeight), color = c.inkSecondary)
              }
            }
            if (showCode) DeskBrief(p.barcodes.firstOrNull().orEmpty().ifBlank { "—" }, cellOf(barcode),
              style = DeskType.table, color = c.inkSecondary, textAlign = TextAlign.Center)
            val status = when {
              p.stockless == true -> c.inkSecondary
              stock <= 0 -> c.negative
              p.minStock > 0 && stock <= p.minStock -> c.attention
              else -> c.positive
            }
            Box(cellOf(inventory), contentAlignment = Alignment.Center) {
              DeskBrief(deskStockText(p, stock), Modifier.background(status.copy(alpha = .09f), DeskRadius.pillShape)
                .padding(horizontal = 8.dp, vertical = 3.dp), style = DeskType.label, color = status, textAlign = TextAlign.Center)
            }
            DeskBrief("${money(ir.vil3ntec.tohid.data.ProductPlansMap.price(p))} ؋", cellOf(price), style = DeskType.number,
              color = c.ink, textAlign = TextAlign.Center)
            Box(cellOf(cart), contentAlignment = Alignment.Center) {
              if (inCart > 0) DeskCatalogQuantity(p, inCart, cb)
          else Box(Modifier.size(DeskSize.avatar).clip(DeskRadius.pillShape).background(c.action), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, null, tint = c.actionText, modifier = Modifier.size(DeskSize.glyph))
          }
            }
          }
          Spacer(Modifier.height(3.dp))
        }
      }
    }
  }
  }
}

/**
 *  نتیجه‌ها به‌شکلِ کارت: نام (دو خط)، خطِ کم‌رنگِ موجودی، قیمتِ درشت و «×n» ِ در سبد — بی رنگِ وضعیت. کارتِ برجسته
 *  حلقهٔ تمرکز دارد؛ کارتِ «در سبد» خطِ برند. شبکهٔ تنبل.
 */
@Composable
internal fun DeskCatalogGrid(
  items: List<Product>,
  highlight: Int,
  showPhotos: Boolean,
  cb: PosProductCallbacks,
  state: LazyGridState,
  minCell: Dp,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(highlight, items) {
    //  برجسته دیده می‌ماند؛ فهرستِ تازه فقط اگر از سر رفته بود به سر برمی‌گردد (بارِ نخست منتظرِ چیدمان نمی‌ماند)
    runCatching {
      if (highlight in items.indices) state.animateScrollToItem(highlight)
      else if (state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset > 0) state.scrollToItem(0)
    }
  }
  val c = Desk.colors
  val photoGrid = showPhotos && remember(items) { items.any { it.photo } }
  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = minCell),
    state = state,
    modifier = modifier,
    contentPadding = PaddingValues(DeskSpace.x1),
    horizontalArrangement = Arrangement.spacedBy(DeskSpace.x2),
    verticalArrangement = Arrangement.spacedBy(DeskSpace.x2),
  ) {
    gridItemsIndexed(items, key = { _, p -> p.id }) { i, p ->
      val on = i == highlight
      val inCart = cb.qtyOf(p.id)
      val stock = cb.stockOf(p.id)
      val price = ir.vil3ntec.tohid.data.ProductPlansMap.price(p)
      val label = buildString {
        append(p.name); append(Str.listSep + " "); append(money(price)); append(" " + Str.afghani)
        if (inCart > 0) { append(Str.listSep + " " + StrPos.inCartColon + " "); append(qty(inCart)) }
      }
      val shape = androidx.compose.foundation.shape.RoundedCornerShape(15.dp)
      val edge = when {
        inCart > 0 -> c.brand
        on -> c.focus
        else -> androidx.compose.ui.graphics.lerp(c.surface, c.ink, .36f)
      }
      Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface)
          .border(when { inCart > 0 -> 2.5.dp; on -> DeskSize.focusRing; else -> 1.dp }, edge, shape)
          .semantics { selected = on; contentDescription = label }
          .deskClickable(label = StrSale.addToCart, shape = shape, onClick = { cb.onAdd(p) }),
      ) {
        val photo = if (photoGrid) ir.vil3ntec.tohid.ui.components.pos.rememberProductImage(p.id, p.photo) else null
        val ink = ProductPhotoColors.ink
        val out = stock <= 0 && p.stockless != true
        val dir = LocalLayoutDirection.current
        Box(Modifier.fillMaxWidth().padding(2.dp).clip(shape)
          .background(if (photo != null) Color.White else if (inCart > 0) c.selected else c.surface)) {
          if (photo != null) Image(photo, null,
            modifier = Modifier.fillMaxWidth().height(134.dp).padding(top = 24.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit)
          Column(Modifier.fillMaxWidth()) {
            // Price is always leftmost. Wide prices can move controls to the next line.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              FlowRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp).heightIn(min = 34.dp),
                horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                CompositionLocalProvider(LocalLayoutDirection provides dir) {
                  SalePricePill("${money(price)} ؋", Modifier, compact = false,
                    accent = if (photo != null) ink else c.ink, surface = if (photo != null) Color.White else c.surface,
                    desktop = true)
                  if (inCart > 0) SaleCardCount(p.name, qty(inCart), c.action, c.actionText,
                    onMinus = { cb.onMinus(p.id) }, onPlus = { cb.onAdd(p) })
                  else Icon(Icons.Rounded.Add, StrSale.addToCart, tint = c.actionText,
                    modifier = Modifier.background(c.action, DeskRadius.pillShape).padding(4.dp).size(DeskSize.glyph))
                }
              }
            }
            if (photoGrid) Box(Modifier.fillMaxWidth().height(82.dp), contentAlignment = Alignment.Center) {
              if (photo == null) ProductThumb(p.id, p.name, 42.dp, false, tintKey = p.category)
            }
            Column(Modifier.fillMaxWidth().then(if (photo != null) Modifier.background(Brush.verticalGradient(
              0f to Color.Transparent, .32f to ink.copy(alpha = .92f), 1f to ink,
            )) else Modifier).padding(start = 8.dp, end = 8.dp, top = if (photoGrid) 16.dp else 4.dp, bottom = 6.dp)) {
              DeskBrief(p.name, Modifier.fillMaxWidth(), style = DeskType.bodyStrong.copy(fontSize = 13.sp),
                color = if (photo != null) Color.White else c.ink)
              DeskBrief(deskStockText(p, stock), Modifier.fillMaxWidth(), style = DeskType.secondary,
                color = when {
                  photo != null -> if (out) ProductPhotoColors.soldOut else ProductPhotoColors.stock
                  out -> c.negative
                  else -> c.inkSecondary
                })
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DeskCatalogQuantity(product: Product, quantity: Double, cb: PosProductCallbacks) {
  val c = Desk.colors
  val shape = DeskRadius.pillShape
  Row(
    Modifier.widthIn(max = 98.dp).background(c.surface, shape)
      .border(DeskSize.hairline, c.panelEdge, shape).padding(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    DeskIconButton(
      Icons.Outlined.Remove, StrSale.oneLess(product.name),
      modifier = Modifier.clip(shape).background(c.negativeSoft),
      size = 26.dp, iconSize = DeskSize.glyph, tint = c.negative,
      onClick = { cb.onMinus(product.id) },
    )
    DeskBrief(qty(quantity), Modifier.weight(1f, fill = false).widthIn(min = 26.dp),
      style = DeskType.number, color = c.ink, textAlign = TextAlign.Center)
    DeskIconButton(
      Icons.Rounded.Add, StrSale.oneMore(product.name),
      modifier = Modifier.clip(shape).background(c.selected),
      size = 26.dp, iconSize = DeskSize.glyph, tint = c.brandInk,
      onClick = { cb.onAdd(product) },
    )
  }
}

/** حالتِ بی‌نتیجه/بی‌کالا ِ کاتالوگ */
@Composable
internal fun DeskCatalogEmpty(title: String, body: String, tone: DeskHue) {
  DeskEmpty(Icons.Outlined.Inventory2, title, body, tone)
}

/** یک ردیفِ سبد برای جدول */
@Immutable
internal class DeskCartLine(
  val id: String,
  val name: String,
  val unit: String,
  val quantity: Double,
  /** قیمتِ هر واحد در سبد (دستی یا فهرست) */
  val price: Double,
  /** قیمتِ فهرست — تخفیفِ ردیف = (فهرست − قیمت) × تعداد وقتی قیمت پایین‌تر است */
  val listPrice: Double,
  val customPrice: Boolean,
  val category: String,
) {
  val total: Double get() = SalesEngine.lineTotal(price, quantity)
  val discount: Double get() = if (price < listPrice) SalesEngine.lineTotal(listPrice - price, quantity) else 0.0
}

/** Live readout of the same cart. Only the existing checkout flow commits a sale. */
@Composable
internal fun DeskReceiptPanel(
  lines: List<DeskCartLine>,
  selected: String?,
  amount: Double,
  showPhotos: Boolean,
  calculator: TillCalculator?,
  onEdit: (String) -> Unit,
  onCheckout: () -> Unit,
  onFocusBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = Desk.colors
  val list = androidx.compose.foundation.lazy.rememberLazyListState()
  var expanded by remember { androidx.compose.runtime.mutableStateOf(false) }
  fun collapse() { expanded = false; onFocusBack() }
  LaunchedEffect(selected, lines.size, expanded) {
    val index = lines.indexOfFirst { it.id == selected }
    // The receipt can be remounted while switching from cart to scan.
    // Queue the scroll for layout instead of forcing a nested measurement.
    val layout = list.layoutInfo
    if (index >= 0 && layout.visibleItemsInfo.none {
        it.index == index && it.offset >= layout.viewportStartOffset && it.offset + it.size <= layout.viewportEndOffset
      }) list.requestScrollToItem(index)
  }
  Column(modifier.deskCard(c).padding(DeskSpace.x3), verticalArrangement = Arrangement.spacedBy(DeskSpace.x2)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Filled.ShoppingBasket, null, Modifier.size(DeskSize.glyph), tint = c.brandInk)
      Spacer(Modifier.width(DeskSpace.x2))
      DeskBrief(StrSale.cart + " · " + ir.vil3ntec.tohid.plain(lines.size), Modifier.weight(1f), style = DeskType.bodyStrong, color = c.ink)
      if (calculator != null) {
        ir.vil3ntec.tohid.ui.desk.DeskDisclosure(calculatorTitle, expanded) { if (it) expanded = true else collapse() }
      }
    }
    DeskDivider()
    if (expanded && calculator != null) {
      Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
        calculator.Inline(::collapse)
      }
      DeskDivider()
    }
    if (lines.isEmpty()) {
      Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(StrSale.cartEmptyHint, style = DeskType.secondary, color = c.inkSecondary, textAlign = TextAlign.Center)
      }
    } else LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
      itemsIndexed(lines, key = { _, line -> line.id }) { i, line ->
        if (i > 0) DeskDivider()
        Row(
          Modifier.fillMaxWidth().deskClickable(label = StrSale.editQtyPrice, selected = line.id == selected) { onEdit(line.id) }
            .padding(horizontal = DeskSpace.x1, vertical = DeskSpace.x2),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (showPhotos) {
            ProductThumb(line.id, line.name, 32.dp, true, tintKey = line.category)
            Spacer(Modifier.width(DeskSpace.x2))
          }
          Column(Modifier.weight(1f)) {
            DeskBrief(line.name, style = DeskType.bodyStrong, color = c.ink)
            DeskBrief(qty(line.quantity) + " " + line.unit + " × " + money(line.price),
              style = DeskType.secondary, color = c.inkSecondary)
          }
          DeskBrief(money(line.total) + " ؋", Modifier.widthIn(max = 104.dp), style = DeskType.number, color = c.ink)
        }
      }
    }
    DeskDivider()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      DeskBrief(StrSale.payable, Modifier.weight(1f), style = DeskType.label, color = c.inkSecondary)
      DeskBrief(money(amount) + " ؋", Modifier.weight(1f), style = DeskType.kpiSmall, color = c.brandInk, textAlign = TextAlign.End)
    }
    DeskButton(ir.vil3ntec.tohid.core.i18n.StrTillPay.payTitle, onCheckout, Modifier.fillMaxWidth(),
      kind = DeskButtonKind.PRIMARY, icon = Icons.Outlined.Payments, enabled = lines.isNotEmpty())
  }
}

/** ستون‌های جدولِ سبد — پهنای ثابتِ عددها، باقی مالِ نام */
private val CART_QTY = 146.dp
private val CART_PRICE = 78.dp
private val CART_OFF = 64.dp
private val CART_TOTAL = 88.dp

internal fun deskCartColumns(): List<DeskColumn> = listOf(
  DeskColumn(Str.product, weight = 1f),
  DeskColumn(StrDeskWork.colQty, width = CART_QTY),
  DeskColumn(StrSale.price, width = CART_PRICE, end = true),
  DeskColumn(Str.discount, width = CART_OFF, end = true),
  DeskColumn(StrDeskWork.colLineTotal, width = CART_TOTAL, end = true),
)

/**
 *  جدولِ سبد: کالا (نام + «قیمتِ واحد × واحد» کم‌رنگ)، شمارندهٔ − n +، قیمت، تخفیفِ ردیف و جمع. ردیفِ انتخاب‌شده (↑↓)
 *  زمینهٔ انتخاب دارد و راهنمای کلیدهایش زیرِ نام؛ زدنِ قیمت یا عدد ⇐ ویرایشِ تعداد و قیمت (F3).
 */
@Composable
internal fun DeskCartTable(
  lines: List<DeskCartLine>,
  selected: String?,
  state: LazyListState,
  showPhotos: Boolean,
  onSelect: (String) -> Unit,
  onEdit: (String) -> Unit,
  onMinus: (String) -> Unit,
  onPlus: (String) -> Unit,
  modifier: Modifier = Modifier,
  rowHints: List<String> = emptyList(),
  footer: (@Composable () -> Unit)? = null,
) {
  val c = Desk.colors
  val cols = deskCartColumns()
  Column(modifier) {
    SaleTableHead(cols, showPhotos)
    if (lines.isEmpty()) {
      Column(Modifier.weight(1f).fillMaxWidth().padding(DeskSpace.x6), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.ShoppingBasket, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(DeskSpace.x2))
        Text(Str.cartEmpty, style = DeskType.bodyStrong, color = c.ink)
        Spacer(Modifier.height(DeskSpace.x1))
        Text(StrPos.scanHintCard, Modifier.widthIn(max = 320.dp), style = DeskType.secondary, color = c.inkSecondary, textAlign = TextAlign.Center)
      }
      return@Column
    }
    LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth(), state = state) {
      itemsIndexed(lines, key = { _, l -> l.id }) { _, line ->
        val on = line.id == selected
        Column {
          Row(
            Modifier
              .fillMaxWidth()
              .heightIn(min = DeskSize.tableRow + 4.dp)
              .saleRow(c, on)
              .deskClickable(label = StrSale.selectRow, selected = on, onClick = { onSelect(line.id) })
              .semantics { this.selected = on }
              .padding(horizontal = DeskSpace.x3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DeskSpace.x3),
          ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
              if (showPhotos) {
                ProductThumb(line.id, line.name, DeskSize.avatar, true, tintKey = line.category)
                Spacer(Modifier.width(DeskSpace.x2))
              }
              Column(Modifier.weight(1f)) {
                DeskBrief(line.name, style = DeskType.bodyStrong, color = c.ink)
                //  خطِ کم‌رنگ: دسته (قیمت ستونِ خودش را دارد)؛ قیمتِ دستی ⇒ «قیمتِ فهرست ۶۰ ؋»
                val meta = if (line.customPrice && line.listPrice > 0 && line.listPrice != line.price) StrDeskWork.listPrice(money(line.listPrice)) else line.category
                if (meta.isNotBlank()) DeskBrief(meta, style = DeskType.caption.copy(fontWeight = DeskType.secondary.fontWeight), color = c.inkSecondary)
                if (on && rowHints.isNotEmpty()) {
                  Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(DeskSpace.x1)) { rowHints.forEach { DeskShortcut(it) } }
                }
              }
            }
            Box(Modifier.width(CART_QTY), contentAlignment = Alignment.Center) {
              DeskStepper(
                modifier = Modifier.fillMaxWidth(),
                text = if (line.unit.isNotBlank()) "${qty(line.quantity)} ${line.unit}" else qty(line.quantity),
                minusLabel = StrSale.oneLess(line.name), plusLabel = StrSale.oneMore(line.name),
                onMinus = { onMinus(line.id) }, onPlus = { onPlus(line.id) },
                minusEnabled = line.quantity > 0,
                valueLabel = StrSale.editQtyPrice, onValue = { onEdit(line.id) },
              )
            }
            //  زدنِ قیمت ⇐ برگهٔ تعداد و قیمت (همان F3)
            Box(Modifier.width(CART_PRICE), contentAlignment = Alignment.Center) {
              Text(
                money(line.price), Modifier.fillMaxWidth().background(c.surface, DeskRadius.controlShape).deskClickable(label = StrSale.editQtyPrice, onClick = { onEdit(line.id) }).padding(horizontal = DeskSpace.x1, vertical = 2.dp),
                style = DeskType.table, color = if (line.customPrice) c.brandInk else c.ink, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
              )
            }
            DeskBrief(if (line.discount > 0) money(line.discount) else "—", Modifier.width(CART_OFF), style = DeskType.table, color = if (line.discount > 0) c.positive else c.inkMuted, textAlign = TextAlign.Center)
            DeskBrief(money(line.total), Modifier.width(CART_TOTAL), style = DeskType.number, color = c.ink, textAlign = TextAlign.Center)
          }
          Spacer(Modifier.height(3.dp))
        }
      }
      if (footer != null) item(key = "desk-cart-footer") { Box(Modifier.padding(horizontal = DeskSpace.x3, vertical = DeskSpace.x2)) { footer() } }
    }
  }
}

/** کارِ کوچکِ سربرگِ سبد (قلمِ آزاد، برگشت، تحویلِ بعدی، خالی کردن) — دکمهٔ بی‌زمینه با میان‌بر */
@Composable
internal fun DeskCartAction(label: String, icon: ImageVector, hint: String?, enabled: Boolean = true, onClick: () -> Unit) {
  DeskButton(label, onClick, icon = icon, kind = DeskButtonKind.GHOST, shortcut = hint, enabled = enabled)
}

/**
 *  گزینشِ مشتری: کاشیِ آدمک، نام (یا «مشتریِ گذری» کم‌رنگ)، یک خطِ کم‌رنگِ حسابِ قرض، F2 و × برای برداشتن. کلِ ردیف زدنی.
 */
@Composable
internal fun DeskCustomerPicker(name: String?, detail: String?, pickHint: String, tone: DeskHue, onPick: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
  val c = Desk.colors
  Row(
    modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .border(DeskSize.hairline, c.hairline, DeskRadius.controlShape)
      .deskClickable(label = StrPos.pickCustomer, rest = c.surface, onClick = onPick)
      .padding(horizontal = DeskSpace.x3),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (name != null) DeskIconTile(Icons.Filled.Person, tone, size = DeskSize.avatar, iconSize = DeskSize.glyph)
    else Box(Modifier.size(30.dp).clip(DeskRadius.tileShape).background(c.surfaceAlt), contentAlignment = Alignment.Center) {
      Icon(Icons.Filled.Person, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(DeskSize.glyph))
    }
    Spacer(Modifier.width(DeskSpace.x3))
    Column(Modifier.weight(1f)) {
      DeskBrief(name ?: Str.walkIn, style = if (name != null) DeskType.bodyStrong else DeskType.body, color = if (name != null) c.ink else c.inkSecondary)
      if (detail != null) DeskBrief(detail, style = DeskType.caption.copy(fontWeight = DeskType.secondary.fontWeight), color = c.inkSecondary)
    }
    DeskShortcut(pickHint)
    if (name != null) {
      Spacer(Modifier.width(DeskSpace.x1))
      DeskIconButton(Icons.Filled.Close, StrPos.removeCustomer, size = 28.dp, iconSize = DeskSize.glyph, onClick = onRemove)
    }
  }
}

/** قابِ سبد: کارت با سرخط (شمار و کارها)، مشتری، جدولِ اقلام، جمع‌ها، روشِ پرداخت و دکمه‌ها — هر بخش یک جا */
@Composable
internal fun DeskCartPanel(
  modifier: Modifier = Modifier,
  toolsOpen: Boolean,
  headerActions: @Composable () -> Unit,
  customer: @Composable ColumnScope.() -> Unit,
  items: @Composable ColumnScope.() -> Unit,
  summary: @Composable ColumnScope.() -> Unit,
  methods: @Composable ColumnScope.() -> Unit,
  actions: @Composable ColumnScope.() -> Unit,
) {
  val c = Desk.colors
  BoxWithConstraints(modifier) {
    // Keep line editing separate from tender selection, even when the rail is expanded.
    val side = maxWidth >= 940.dp && maxHeight >= 430.dp && LocalDensity.current.fontScale <= 1.2f
    val receipt: @Composable (Modifier) -> Unit = { area ->
      Column(area.deskCard(c)) {
        if (toolsOpen) {
          DeskToolbar(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState()).padding(DeskSpace.x2)) {
            headerActions()
          }
          DeskDivider()
        }
        customer()
        Spacer(Modifier.height(DeskSpace.x2))
        Column(Modifier.weight(1f, fill = !side).fillMaxWidth().padding(horizontal = DeskSpace.x2)) { items() }
      }
    }
    if (side) {
      Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(DeskSpace.gap)) {
        receipt(Modifier.weight(1f))
        Column(
          Modifier.width((this@BoxWithConstraints.maxWidth * .30f).coerceIn(320.dp, 410.dp)).deskCard(c)
            .verticalScroll(rememberScrollState()).padding(DeskSpace.x3),
          verticalArrangement = Arrangement.spacedBy(DeskSpace.x3),
        ) {
          summary()
          DeskDivider()
          methods()
          actions()
        }
      }
    } else Column(Modifier.fillMaxSize()) {
      receipt(Modifier.weight(1f).fillMaxWidth())
      Column(
        Modifier.align(Alignment.CenterHorizontally).padding(top = DeskSpace.x2)
          .widthIn(max = 1000.dp).fillMaxWidth()
          .heightIn(max = this@BoxWithConstraints.maxHeight * .6f).verticalScroll(rememberScrollState())
          .deskCard(c)
          .padding(horizontal = DeskSpace.x3, vertical = DeskSpace.x2),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DeskSpace.x2),
      ) {
        // On a short register keep the payable amount and primary payment action in view together.
        if (this@BoxWithConstraints.maxWidth >= 676.dp && LocalDensity.current.fontScale <= 1.2f) {
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { summary() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              methods()
              actions()
            }
          }
        } else {
          summary()
          actions()
          methods()
        }
      }
    }
  }
}

/** جمع‌ها: ردیف‌های موتور (جمع، تخفیف، مالیات، گرد) کم‌رنگ، جای کادرِ تخفیف، و «مبلغِ قابلِ پرداخت» با عددِ درشت */
@Composable
internal fun DeskTotals(rows: List<PosSummaryRow>, payable: Double, extra: @Composable ColumnScope.() -> Unit = {}) {
  val c = Desk.colors
  Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    rows.forEach { r ->
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(r.label, Modifier.weight(1f), style = DeskType.body, color = c.inkSecondary)
        Text("\u2066${if (r.negative) "−" else ""}${money(r.amount)}\u2069 ؋", style = DeskType.number, color = if (r.negative) c.negative else c.ink)
      }
    }
    extra()
    Row(Modifier.fillMaxWidth().background(TerminalRail.hover, DeskRadius.cardShape).padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(StrSale.payable, Modifier.weight(1f), style = DeskType.bodyStrong, color = TerminalRail.text)
      DeskBrief("\u2066${money(payable)}\u2069 ؋", Modifier.weight(1.4f, fill = false), style = DeskType.kpiSmall, color = TerminalRail.marker)
    }
  }
}

/**
 *  روشِ پرداخت — فقط روش‌هایی که موتور ثبت می‌کند (`PosPayments.configured()`): دکمه‌های بزرگِ ۴۴dp با آیکن، انتخاب‌شده به
 *  رنگِ بخش با خطِ همان. نسیه بی مشتری ⇒ صفحه فهرستِ مشتری را باز می‌کند.
 */
@Composable
internal fun DeskPayMethods(methods: List<PosPayMethod>, selected: SalesEngine.Payment, tone: DeskHue, onSelect: (PosPayMethod) -> Unit) {
  val c = Desk.colors
  Row(Modifier.fillMaxWidth().padding(top = DeskSpace.x2).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(DeskSpace.x2)) {
    methods.forEach { m ->
      val on = m.payment == selected
      val icon = if (m.payment == SalesEngine.Payment.CASH) Icons.Outlined.Payments else Icons.Outlined.AccountBalanceWallet
      Row(
        Modifier
          .weight(1f)
          .height(42.dp)
          .clip(DeskRadius.controlShape)
          .background(if (on) tone.tile else c.surface)
          .border(if (on) 1.5.dp else DeskSize.hairline, if (on) tone.solid else c.hairline, DeskRadius.controlShape)
          .selectable(selected = on, role = Role.RadioButton) { onSelect(m) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(icon, contentDescription = null, tint = if (on) tone.glyph else c.inkSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(DeskSpace.x2))
        Text(m.label, style = DeskType.bodyStrong, color = if (on) tone.ink else c.ink, maxLines = 1)
      }
    }
  }
}

/**
 *  e-paymethods — کاشی‌های روش‌های دکان برای صندوقِ کامپیوتر (فقط با پنلِ پرداخت): روش‌های روشنِ پنل (کارتِ هدیه و اعتبار با
 *  `GiftCardPref`، برداشته‌های `PayMethodsPref` بیرون) و حالِ حساب‌پیِ خودِ دکان (`HesabPayEnv.till`، یک دقیقه در حافظه).
 *  [hesabOk] = پول گرفتنی است (نه تخفیفِ تأییدنشده یا ممنوع) ⇒ وگرنه کاشیِ حساب‌پی خاموش.
 */
@Composable
internal fun rememberDeskPayTiles(
  payV2: Boolean,
  gateways: ir.vil3ntec.tohid.ui.components.pos.GatewayHook,
  saleKey: String?,
  hesabOk: Boolean,
): List<ir.vil3ntec.tohid.core.pay.TillMethods.Tile> {
  if (!payV2) return emptyList()
  val context = androidx.compose.ui.platform.LocalContext.current
  val gift = remember { ir.vil3ntec.tohid.data.GiftCardPref.on(context) }
  val off = remember { ir.vil3ntec.tohid.data.PayMethodsPref.off(context) }
  val till by androidx.compose.runtime.produceState(ir.vil3ntec.tohid.core.gateway.TillHesab.OFF, saleKey) { value = gateways.env.till() }
  val hesab = ir.vil3ntec.tohid.core.pay.TillMethods.hesab(till, ir.vil3ntec.tohid.data.ReportBridge.nowMs())
  return ir.vil3ntec.tohid.core.pay.TillMethods.tiles(ir.vil3ntec.tohid.data.PayFlow.panelMethods(gift, off), hesab).map { t ->
    if (t.kind == ir.vil3ntec.tohid.core.pay.TillMethods.Kind.HESABPAY && t.enabled && !hesabOk) t.copy(enabled = false) else t
  }
}

/**
 *  e-paymethods — با پنلِ پرداخت (`payV2`): همهٔ روش‌های دکان (`core/pay/TillMethods`) کنارِ سبد، سه در هر سطر، به همان ریختِ
 *  [DeskPayMethods]. زدن ⇒ پنلِ پرداخت با همان روش (`PayPanelDialog.initial`). حساب‌پیِ ۲۴ ساعتِ در انتظار ⇒ کاشیِ خاموش و
 *  زیرش زمانِ فعال شدن. نام و آیکن همان کاشی‌های گوشی (`tileLabel`/`tileIcon`).
 */
@Composable
internal fun DeskPayTiles(tiles: List<ir.vil3ntec.tohid.core.pay.TillMethods.Tile>, enabled: Boolean, tone: DeskHue, onPick: (ir.vil3ntec.tohid.core.pay.TillMethods.Tile) -> Unit) {
  if (tiles.isEmpty()) return
  val c = Desk.colors
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DeskSpace.x2)) {
    tiles.filter { it.primary }.chunked(2).forEach { line ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DeskSpace.x2)) {
        line.forEach { t ->
          val (name, _) = ir.vil3ntec.tohid.ui.v3.sales.checkout.tileLabel(t.kind)
          val on = enabled && t.enabled
          Row(
            Modifier
              .weight(1f)
              .height(42.dp)
              .clip(DeskRadius.cardShape)
              .background(c.surface)
              .border(DeskSize.hairline, c.hairline, DeskRadius.cardShape)
              .clickable(enabled = on, role = Role.Button) { onPick(t) }
              .alpha(if (t.enabled) 1f else 0.5f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(ir.vil3ntec.tohid.ui.v3.sales.checkout.tileIcon(t.kind), contentDescription = null, tint = tone.glyph, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(DeskSpace.x1))
            Text(name, style = DeskType.bodyStrong, color = c.ink, maxLines = 1)
          }
        }

      }
    }
    tiles.firstOrNull { it.kind == ir.vil3ntec.tohid.core.pay.TillMethods.Kind.HESABPAY }?.let { qr ->
      Row(Modifier.align(Alignment.CenterHorizontally).clip(DeskRadius.pillShape)
        .clickable(enabled = enabled && qr.enabled, role = Role.Button) { onPick(qr) }
        .padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ir.vil3ntec.tohid.ui.v3.sales.checkout.tileIcon(qr.kind), null, tint = c.inkSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(DeskSpace.x1))
        Text(ir.vil3ntec.tohid.core.i18n.StrTillPay.tileHesab, style = DeskType.label, color = c.ink)
      }
    }
    tiles.firstOrNull { it.until != null }?.until?.let { until ->
      Text(ir.vil3ntec.tohid.core.i18n.StrTillPay.hesabPending(ir.vil3ntec.tohid.ui.v3.sales.history.SaleTime.stamp(until)), style = DeskType.secondary, color = c.warning)
    }
  }
}

/**
 *  «ثبتِ فروش» (اصلی، ۵۲dp، تمام‌عرض، با میان‌بر) و «چاپِ آخر» کنارش — دکمهٔ ثبت در حینِ ثبت خاموش است (POS-14).
 *  [secondary] دکمهٔ دومِ اختیاری کنارِ ثبت (پنلِ پرداخت ⇒ «نقدِ دقیق»).
 */
@Composable
internal fun DeskPayActions(
  postLabel: String,
  postHint: String,
  printHint: String,
  canPost: Boolean,
  posting: Boolean,
  canPrint: Boolean,
  onPost: () -> Unit,
  onPrint: () -> Unit,
  secondary: (@Composable RowScope.() -> Unit)? = null,
) {
  val c = Desk.colors
  val enabled = canPost && !posting
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val stack = maxWidth < 510.dp || LocalDensity.current.fontScale > 1.2f
    val pay: @Composable (Modifier) -> Unit = { area ->
      Row(
        area
          .height(52.dp)
          .deskClickable(
            label = postLabel, shape = DeskRadius.cardShape, enabled = enabled, rest = if (enabled) c.primary else c.surfaceAlt,
            hover = androidx.compose.ui.graphics.lerp(c.primary, c.ink, if (c.isDark) 0.12f else 0.18f), onClick = onPost,
          )
          .padding(horizontal = DeskSpace.x4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Text(if (posting) StrSale.posting else postLabel, style = DeskType.sectionTitle, color = if (enabled) c.onPrimary else c.inkMuted, maxLines = 1)
        if (!posting) {
          Spacer(Modifier.width(DeskSpace.x3))
          DeskShortcut(postHint, onPrimary = enabled)
        }
      }
    }
    val extras: @Composable RowScope.() -> Unit = {
      secondary?.invoke(this)
      Row(
        Modifier
          .height(36.dp)
          .deskClickable(label = StrPos.printLastInvoice, shape = DeskRadius.pillShape, enabled = canPrint, rest = c.surface, onClick = onPrint)
          .padding(horizontal = DeskSpace.x3),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Filled.Print, contentDescription = null, tint = if (canPrint) c.icon else c.inkMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(DeskSpace.x2))
        Text(StrPos.printLastInvoice, style = DeskType.bodyStrong, color = if (canPrint) c.ink else c.inkMuted, maxLines = 1)
        Spacer(Modifier.width(DeskSpace.x2))
        DeskShortcut(printHint)
      }
    }
    if (stack) {
      Column(verticalArrangement = Arrangement.spacedBy(DeskSpace.x2)) {
        pay(Modifier.fillMaxWidth())
        DeskToolbar { extras() }
      }
    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DeskSpace.x2)) {
      pay(Modifier.weight(1f))
      extras()
    }
  }
}

/**
 *  کادرِ عددیِ کوچک در یک ردیفِ جمع‌ها («تخفیف ٪»، «دریافتیِ همین حالا ؋»): برچسبِ کم‌رنگ، [lead] (مثلاً «٪/؋») و کادرِ
 *  ۳۰dp با ترازِ پایان. خطا: لبهٔ سرخ و «عدد درست نیست» (متن + رنگ). نامِ دسترسیِ کادر همان برچسب است.
 */
@Composable
internal fun DeskInlineNumber(
  label: String,
  value: String,
  onValue: (String) -> Unit,
  isError: Boolean,
  suffix: String,
  focus: androidx.compose.ui.focus.FocusRequester? = null,
  lead: (@Composable RowScope.() -> Unit)? = null,
) {
  val c = Desk.colors
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f).padding(end = DeskSpace.x2), style = DeskType.secondary, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (lead != null) {
      lead()
      Spacer(Modifier.width(DeskSpace.x2))
    }
    ir.vil3ntec.tohid.ui.desk.DeskTextField(
      value = value, onValueChange = onValue, modifier = Modifier.width(132.dp), height = DeskSize.controlSmall,
      focusRequester = focus, isError = isError, textStyle = DeskType.table, textAlign = TextAlign.End, description = label, suffix = suffix,
    )
  }
  if (isError) Text(StrSale.badNumberShort, Modifier.fillMaxWidth(), style = DeskType.caption, color = c.negative, textAlign = TextAlign.End)
}

/** حالِ «درخواستِ تأییدِ» تخفیف زیرِ کادر: نوشتهٔ آرام با رنگِ معنا (نه قرص) و دکمهٔ «درخواستِ تأیید» */
@Composable
internal fun DeskGateLine(text: String, color: Color, action: (@Composable RowScope.() -> Unit)? = null) {
  Row(Modifier.fillMaxWidth().padding(top = DeskSpace.x1).heightIn(min = 26.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(text, Modifier.weight(1f), style = DeskType.label, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis)
    action?.invoke(this)
  }
}

/**
 *  نوارِ کلیدهای پایینِ کاتالوگ — فقط کلیدهایی که صندوق می‌گیرد (`PosKeys`، `KeyMap`)، کلیدِ تازه‌ای نیست. F12 فقط با پنلِ
 *  پرداخت جدا از F9 است (بی آن F12 همان «ثبت» است).
 */
internal fun deskSaleKeyHints(payV2: Boolean, receive: Boolean = false, priceCheck: Boolean = false): List<ir.vil3ntec.tohid.ui.desk.DeskKeyHint> {
  val k = ir.vil3ntec.tohid.core.keymap.KeyMap
  fun h(keys: String, label: String) = ir.vil3ntec.tohid.ui.desk.DeskKeyHint(keys, label)
  //  به ترتیبِ اهمیت (پنجرهٔ باریک انتهای نوار را با پیمایش نشان می‌دهد)
  return listOfNotNull(
    h(k.SALE_ADD.hint, StrDeskWork.keyAdd),
    h(k.SALE_PAY_PANEL.hint, if (payV2) StrDeskWork.keyPayPanel else StrDeskWork.keyPay),
    if (payV2) h(k.SALE_FINISH_EXACT.hint, StrDeskWork.exactCash) else null,
    h(k.SALE_CUSTOMER.hint, StrDeskWork.keyCustomer),
    h(k.SALE_EDIT_ROW.hint, StrDeskWork.keyEditRow),
    h(k.SALE_FREE_ITEM.hint, StrDeskWork.keyFreeItem),
    h(k.SALE_REPRINT.hint, StrDeskWork.keyReprint),
    h("↑↓", StrDeskWork.keyRows),
    h("+ −", StrDeskWork.keyQty),
    //  F7 و Ctrl+I فقط وقتی کلیدِ همین دستگاه روشن است (خاموش ⇒ کلید مالِ صندوق نیست)
    if (receive) h(k.SALE_RECEIVE.hint, StrDeskWork.keyReceive) else null,
    if (priceCheck) h(k.SALE_PRICE_CHECK.hint, StrDeskWork.keyPriceCheck) else null,
    h("Esc", StrDeskWork.keyClear),
    h("F1", StrDeskWork.keyAll),
  )
}
