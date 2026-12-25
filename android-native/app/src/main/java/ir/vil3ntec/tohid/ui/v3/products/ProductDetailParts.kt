package ir.vil3ntec.tohid.ui.v3.products

import ir.vil3ntec.tohid.ui.v3.InvoiceRefs
import ir.vil3ntec.tohid.ui.v3.InvoiceRefText
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MoveToInbox
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.data.AuditEntry
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.StockMovement
import ir.vil3ntec.tohid.displayDate
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.screens.ProductListModel.Status
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles
import ir.vil3ntec.tohid.ui.theme.V3Status
import ir.vil3ntec.tohid.ui.v3.V3Card
import androidx.compose.material.icons.outlined.Inventory2
import ir.vil3ntec.tohid.ui.v3.V3Divider
import ir.vil3ntec.tohid.ui.v3.V3EmptyState
import ir.vil3ntec.tohid.ui.v3.V3Hue
import ir.vil3ntec.tohid.ui.v3.V3ListRow
import ir.vil3ntec.tohid.ui.v3.V3Section
import ir.vil3ntec.tohid.ui.v3.V3StatusPill
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.products.ProductDetailModel.MoveKind
import ir.vil3ntec.tohid.ui.v3.rememberCountUp
import ir.vil3ntec.tohid.ui.v3.v3Pressable

private fun unitOf(p: Product) = if (p.unit.isNotBlank()) " ${p.unit}" else ""

private fun statusPill(s: Status): Pair<V3Status, String> = when (s) {
  Status.OUT -> V3Status.CANCELLED to StrProducts.statusOut
  Status.LOW -> V3Status.WARNING to StrProducts.statusLow
  Status.INACTIVE -> V3Status.INACTIVE to StrProducts.statusInactive
  Status.ACTIVE -> V3Status.DELIVERED to StrProducts.statusOk
}

@Composable
internal fun ProductHero(p: Product, onPhoto: () -> Unit) {
  val c = PhoneV3.colors
  val image = rememberProductImage(p.id, force = true)
  Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (image != null) Image(image.asImageBitmap(), contentDescription = StrProducts.productPhoto,
      contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp, max = 228.dp)
        .clip(RoundedCornerShape(18.dp)).v3Pressable(label = StrProducts.productPhoto, onClick = onPhoto))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      if (image == null) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(c.tile)
          .v3Pressable(label = StrProducts.productPhoto, onClick = onPhoto), contentAlignment = Alignment.Center) {
          Icon(Icons.Outlined.AddAPhoto, contentDescription = StrProducts.productPhoto, tint = PhoneV3Roles.brandText(c))
        }
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val category = listOf(p.category, p.subcategory).filter(String::isNotBlank).joinToString(" · ")
        if (category.isNotEmpty()) Text(category, style = V3Type.caption, color = PhoneV3Roles.brandText(c),
          modifier = Modifier.background(c.tile, RoundedCornerShape(10.dp)).padding(horizontal = 9.dp, vertical = 3.dp))
        Text(p.name, style = V3Type.headline, fontWeight = FontWeight.Bold, color = c.ink)
        p.barcodes.firstOrNull { it.isNotBlank() }?.let { code ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Outlined.QrCode, null, Modifier.size(16.dp), tint = c.inkMuted)
            Text(code, style = V3Type.footnote, color = c.inkMuted)
          }
        }
      }
    }
  }
}

@Composable
internal fun FiguresCard(p: Product, f: ProductDetailModel.Figures, onStock: () -> Unit) {
  val c = PhoneV3.colors
  val (status, label) = statusPill(f.status)
  val tone = PhoneV3Roles.status(c, status)
  val stock = rememberCountUp(f.stock)
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    V3Card(Modifier.v3Pressable(label = Str.warehouse, onClick = onStock), padding = PaddingValues(14.dp)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(40.dp).background(tone.bg, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
          Icon(Icons.Outlined.Inventory2, Str.warehouse, tint = tone.fg)
        }
        Column(Modifier.weight(1f)) {
          Text(StrProducts.stockNow, style = V3Type.footnote, color = c.inkMuted)
          Text(qty(stock) + unitOf(p), style = V3Type.headline, color = tone.fg)
        }
        V3StatusPill(status, label)
      }
    }
    V3Card(padding = PaddingValues(10.dp)) {
      Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        MoneyCell(StrProducts.salePrice, money(rememberCountUp(p.salePrice)), Modifier.weight(1f))
        Spacer(Modifier.width(1.dp).fillMaxHeight().background(c.hairline))
        MoneyCell(StrProducts.purchasePrice, money(rememberCountUp(p.purchasePrice)), Modifier.weight(1f))
      }
      f.avgCost?.let { a ->
        var expanded by remember(p.id) { mutableStateOf(false) }
        V3Divider(start = 0.dp)
        V3ListRow(if (a.approximate) StrProducts.avgCostApprox else StrProducts.avgCost, tile = false, minHeight = 44.dp,
          onClick = { expanded = !expanded },
          trailing = { Text(a.unitCostMinor?.let { "${money(it / 100.0)} ؋" } ?: "—", style = V3Type.callout, color = c.ink) })
        if (expanded) Text(StrProducts.avgCostNote, style = V3Type.footnote, color = c.inkMuted, modifier = Modifier.padding(horizontal = 10.dp))
      }
    }
  }
}

@Composable
private fun MoneyCell(label: String, value: String, modifier: Modifier) {
  val c = PhoneV3.colors
  Column(modifier.padding(horizontal = 6.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, style = V3Type.footnote, color = c.inkMuted, textAlign = TextAlign.Center)
    Text("$value ؋", style = V3Type.headline, color = c.ink, textAlign = TextAlign.Center)
  }
}

@Composable
internal fun ProfitCard(p: Product, f: ProductDetailModel.Figures) {
  val c = PhoneV3.colors
  fun tone(v: Double) = if (v < 0) PhoneV3Roles.errorText(c) else PhoneV3Roles.status(c, V3Status.DELIVERED).fg
  V3Section(null) {
    Line(StrProducts.unitProfit(p.unit.ifBlank { StrProducts.unitWord }), "${money(f.unitProfit)} ؋", tone(f.unitProfit))
    V3Divider(start = 16.dp)
    Line(StrProducts.stockProfit, "${money(f.stockProfit)} ؋", tone(f.stockProfit))
    V3Divider(start = 16.dp)
    Line(StrProducts.minStock, qty(p.minStock) + unitOf(p), null)
    V3Divider(start = 16.dp)
    Line(StrProducts.sold, qty(f.sold) + unitOf(p), null, StrProducts.soldCaption)
    V3Divider(start = 16.dp)
    Line(StrProducts.earned, "${money(f.earned)} ؋", tone(f.earned), StrProducts.earnedCaption)
  }
}

@Composable
private fun Line(title: String, value: String, color: androidx.compose.ui.graphics.Color?, caption: String? = null) {
  val c = PhoneV3.colors
  V3ListRow(
    title = title,
    subtitle = caption,
    tile = false,
    chevron = false,
    minHeight = 48.dp,
    trailing = { Text(value, style = V3Type.callout.copy(fontWeight = FontWeight.Bold), color = color ?: c.ink, maxLines = 1) },
  )
}

private fun moveLabel(k: MoveKind, raw: String): String = when (k) {
  MoveKind.PURCHASE_IN -> StrProducts.moveIn
  MoveKind.SALE -> StrProducts.moveSale
  MoveKind.CUSTOMER_RETURN -> StrProducts.moveReturn
  MoveKind.SALE_CANCEL -> StrProducts.moveCancel
  MoveKind.SUPPLIER_RETURN -> StrProducts.moveSupplierReturn
  MoveKind.ADJUSTMENT -> StrProducts.moveAdjust
  MoveKind.OTHER -> raw
}

private fun moveIcon(k: MoveKind): Pair<ImageVector, V3Hue> = when (k) {
  MoveKind.PURCHASE_IN -> Icons.Outlined.MoveToInbox to V3Hue.BRAND
  MoveKind.SALE -> Icons.Outlined.ShoppingBag to V3Hue.BLUE
  MoveKind.CUSTOMER_RETURN -> Icons.Outlined.Replay to V3Hue.TEAL
  MoveKind.SALE_CANCEL -> Icons.Outlined.Block to V3Hue.ORANGE
  MoveKind.SUPPLIER_RETURN -> Icons.Outlined.LocalShipping to V3Hue.PURPLE
  MoveKind.ADJUSTMENT -> Icons.Outlined.Tune to V3Hue.ORANGE
  MoveKind.OTHER -> Icons.Outlined.SyncAlt to V3Hue.TEAL
}

/** «حرکت‌های اخیر»: پنج ردیف (گونه، تاریخ، مقدارِ علامت‌دار با واحد) و «همه» ⇐ گردشِ انبار */
@Composable
internal fun MovesSection(p: Product, moves: List<StockMovement>, total: Int, onAll: () -> Unit) {
  val c = PhoneV3.colors
  V3Section(StrProducts.recentMoves, action = if (total > 0) Str.all else null, onAction = onAll) {
    if (moves.isEmpty()) {
      V3EmptyState(Icons.Outlined.SwapVert, StrProducts.movesEmpty, body = StrProducts.movesEmptyBody)
    } else moves.forEachIndexed { i, m ->
      if (i > 0) V3Divider(start = 64.dp)
      val kind = ProductDetailModel.kindOf(m.type)
      val (icon, hue) = moveIcon(kind)
      val sign = if (m.qty > 0) "+" else if (m.qty < 0) "−" else ""
      //  سادهٔ e-rows-63q: روزِ کوتاه («دیروز»، «۲۸ میزان»)؛ «فاکتور #n» ِ یادداشت زدنی ⇒ همان فاکتور (`InvoiceRef`)
      val line = remember(m.date, m.notes, ir.vil3ntec.tohid.core.i18n.I18n.lang) {
        val day = ir.vil3ntec.tohid.ui.v3.RowWhen.of(m.date, ir.vil3ntec.tohid.todayIso())
        if (m.notes.isBlank()) listOf(InvoiceRefs.plain(day)) else listOf(InvoiceRefs.plain("$day — ")) + InvoiceRefs.split(m.notes)
      }
      V3ListRow(
        title = moveLabel(kind, m.type),
        below = { InvoiceRefText(line, maxLines = 1) },
        icon = icon,
        hue = hue,
        chevron = false,
        trailing = {
          Text(
            sign + qty(kotlin.math.abs(m.qty)) + unitOf(p),
            style = V3Type.callout.copy(fontWeight = FontWeight.Bold),
            color = if (m.qty > 0) PhoneV3Roles.brandText(c) else c.ink,
            maxLines = 1,
          )
        },
      )
    }
  }
}

/** «تاریخچهٔ تغییرات» — ویرایش‌ها و تغییرِ قیمتِ خرید (`WarehouseEngine.productHistory`) */
@Composable
internal fun HistorySection(history: List<AuditEntry>) {
  V3Section(StrProducts.history) {
    history.forEachIndexed { i, a ->
      if (i > 0) V3Divider(start = 16.dp)
      //  سادهٔ e-rows-63q: روزِ کوتاه (`RowWhen`)، نه تاریخِ کامل با سالِ جاری
      V3ListRow(title = ir.vil3ntec.tohid.ui.v3.RowWhen.of(a.date, ir.vil3ntec.tohid.todayIso()), subtitle = a.notes, subtitleLines = 3, tile = false, chevron = false)
    }
  }
}
