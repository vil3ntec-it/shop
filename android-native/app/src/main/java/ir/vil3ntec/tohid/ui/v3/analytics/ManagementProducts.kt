package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.ui.desk.DeskBrief
import androidx.compose.foundation.background
import ir.vil3ntec.tohid.ui.desk.deskClickable
import ir.vil3ntec.tohid.ui.desk.DeskRadius
import ir.vil3ntec.tohid.ui.desk.DeskType
import ir.vil3ntec.tohid.ui.desk.Desk
import ir.vil3ntec.tohid.ui.v3.inDesktopWorkspace
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.print.ReportPrint
import ir.vil3ntec.tohid.print.rememberReportImageSaver
import ir.vil3ntec.tohid.ui.theme.ManagementPalette
import ir.vil3ntec.tohid.ui.v3.*
import ir.vil3ntec.tohid.ui.v3.products.ProductsListModel.Filter
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths
import kotlinx.coroutines.*

private fun accent(group: StockGroup?, catalog: Filter?) = when (group) {
  StockGroup.LOW, StockGroup.EXPIRY -> ManagementPalette.red
  StockGroup.STOCK -> ManagementPalette.teal
  StockGroup.FAST -> ManagementPalette.green
  StockGroup.SLOW -> ManagementPalette.orange
  StockGroup.UNSOLD -> ManagementPalette.amber
  StockGroup.SOLD -> ManagementPalette.purple
  StockGroup.IDLE -> ManagementPalette.slate
  else -> when (catalog) {
    Filter.LOW -> ManagementPalette.amber
    Filter.OUT -> ManagementPalette.red
    else -> ManagementPalette.blue
  }
}

@Composable
internal fun ManagementProducts(
  title: String, today: String, rows: List<ManagementItem>?, pad: PaddingValues, open: (String) -> Unit,
  group: StockGroup? = null, catalog: Filter? = null,
  source: String? = group?.name ?: catalog?.let { "CATALOG_" + it.name },
) {
  val tint = accent(group, catalog)
  var list by rememberSaveable(group, catalog) { mutableStateOf(false) }
  val content = Modifier.fillMaxSize().padding(pad)
  if (rows.isNullOrEmpty()) {
    Box(content.padding(20.dp), contentAlignment = Alignment.TopCenter) {
      Text(if (rows == null) StrReports.loading else if (group == StockGroup.BUY) StrPurchasePages.noActiveItems
        else StrStockDecisions.noMatches, color = managementMuted, style = V3Type.callout)
    }
    return
  }
  Box(content, contentAlignment = Alignment.TopCenter) {
    val desktop = inDesktopWorkspace
    Column(Modifier.widthIn(max = if (desktop) 1680.dp else 920.dp).fillMaxSize().padding(horizontal = 14.dp)) {
      if (source != null && ir.vil3ntec.tohid.ui.v3.money.canShopLists()) {
        TextButton(onClick = { open(ir.vil3ntec.tohid.ui.v3.money.MoneyPaths.lists(source)) }) {
          Text(StrShoppingLists.create)
        }
      }
      ProductListTools(title, rows.size, list, { list = !list }) { managementSheet(rows, today) }
      val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
      LazyVerticalGrid(
        columns = if (list) GridCells.Fixed(1) else GridCells.Adaptive((if (desktop) 246.dp else 138.dp) * scale),
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalArrangement = Arrangement.spacedBy(if (list) 5.dp else 9.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
      ) {
        itemsIndexed(rows, key = { _, row -> row.product.id }) { index, row ->
          val click = { open(ProductsPaths.item(row.product.id)) }
          if (list) ProductLine(index, row, click) else ProductTile(row, tint, click)
        }
      }
    }
  }
}

@Composable
internal fun ProductListTools(
  title: String, count: Int, list: Boolean, toggle: () -> Unit, sheetForExport: () -> ir.vil3ntec.tohid.data.ReportCsv.Sheet,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val toasts = LocalV3Toasts.current
  val save = rememberReportImageSaver { message -> toasts?.show(message) }
  var preparing by remember { mutableStateOf(false) }
  @Suppress("DEPRECATION")
  val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
  fun export(image: Boolean, copy: Boolean = false) {
    if (preparing) return
    preparing = true
    scope.launch {
      try {
        val sheet = withContext(Dispatchers.Default) { sheetForExport() }
        if (copy) {
          val text = withContext(Dispatchers.Default) { listText(title, sheet) }
          clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
          toasts?.show(StrMoney.copied)
        } else if (image) save(sheet, title) else ReportPrint.print(context, sheet, title)
      } catch (cancel: CancellationException) {
        throw cancel
      } catch (_: Exception) {
        toasts?.show(if (image) StrStockDecisions.saveFailed else StrPrint.notPrinted)
      } finally { preparing = false }
    }
  }
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(StrReports.itemCount(count), Modifier.weight(1f), style = V3Type.subhead, color = managementMuted)
    if (list) TextButton(onClick = { export(false, copy = true) }, enabled = !preparing) { Text(Str.copy) }
    TextButton(onClick = { toggle() }) {
      Icon(if (list) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.List, null, Modifier.size(20.dp))
      Spacer(Modifier.width(6.dp))
      Text(if (list) StrProducts.viewGrid else StrStockDecisions.fullList)
    }
  }
  if (list) Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(onClick = { export(false) }, enabled = !preparing, modifier = Modifier.weight(1f)) {
      Icon(Icons.Outlined.Print, null, Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(StrSale.print)
    }
    OutlinedButton(onClick = { export(true) }, enabled = !preparing, modifier = Modifier.weight(1f)) {
      Icon(Icons.Outlined.Image, null, Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(StrSale.saveImage)
    }
  }
}

@Composable
internal fun ProductTile(
  row: ManagementItem, tint: Color, open: () -> Unit, modifier: Modifier = Modifier,
  leading: (@Composable () -> Unit)? = null, action: (@Composable () -> Unit)? = null,
) {
  val paper = managementPaper
  val stock = leading != null || action != null
  val edge = if (stock) androidx.compose.foundation.BorderStroke(1.4.dp,
    androidx.compose.ui.graphics.lerp(tint, managementInk, .20f)) else null
  var details by remember { mutableStateOf(false) }
  // The swipe container already clips its corners. A second round clip exposes the action underneath.
  if (inDesktopWorkspace) {
    val c = Desk.colors
    Surface(modifier, shape = DeskRadius.cardShape, color = c.surface,
      shadowElevation = 2.dp, border = edge ?: androidx.compose.foundation.BorderStroke(1.dp, c.panelEdge)) {
      Column(Modifier.fillMaxWidth().deskClickable(label = row.product.name, shape = DeskRadius.cardShape, onClick = open)
        .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        leading?.invoke()
        DeskBrief(row.product.name, style = DeskType.bodyStrong, color = c.ink)
        if (row.detail.isNotBlank()) DeskBrief(row.detail, style = DeskType.caption, color = c.inkSecondary)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Column(Modifier.weight(1f)) {
            if (row.metric.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
              Box(Modifier.size(7.dp).background(tint, DeskRadius.pillShape))
              Spacer(Modifier.width(5.dp))
              DeskBrief(row.metric, style = DeskType.caption, color = c.inkSecondary)
            }
            Text(row.value, style = DeskType.number, color = c.ink)
          }
          action?.invoke()
        }
        if (row.extra.isNotEmpty()) ir.vil3ntec.tohid.ui.desk.DeskButton(StrMoney.details, { details = true })
      }
    }
  } else Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), shadowElevation = 1.dp, border = edge,
    color = if (stock) paper else tint.copy(alpha = if (paper == Color.White) .075f else .15f).compositeOver(paper)) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = row.product.name, onClick = open)
      .heightIn(min = 104.dp).padding(horizontal = 9.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
      leading?.invoke()
      Text(row.product.name, style = V3Type.body, color = managementInk, textAlign = TextAlign.Center,
        minLines = if (leading != null) 2 else 1, maxLines = 2, overflow = TextOverflow.Ellipsis)
      Spacer(Modifier.height(6.dp))
      if (row.metric.isNotBlank()) Text(row.metric, style = V3Type.footnote, color = managementMuted, textAlign = TextAlign.Center)
      Text(row.value, style = V3Type.headline, color = managementInk, textAlign = TextAlign.Center)
      if (row.detail.isNotBlank()) {
        Spacer(Modifier.height(7.dp))
        HorizontalDivider(color = tint.copy(alpha = if (stock) .4f else .18f))
        Spacer(Modifier.height(6.dp))
        Text(row.detail, style = V3Type.footnote, color = managementMuted, textAlign = TextAlign.Center,
          minLines = if (leading != null) 2 else 1)
      }
      action?.invoke()
      if (row.extra.isNotEmpty()) TextButton(onClick = { details = true }) { Text(StrMoney.details) }
    }
  }
  if (details) V3Sheet(onDismiss = { details = false }, title = row.product.name) {
    Text(listOf(row.metric, row.value, row.detail).filter { it.isNotBlank() }.joinToString(" · "), style = V3Type.body)
    row.extra.forEach { Text(it, Modifier.padding(vertical = 6.dp), style = V3Type.callout) }
  }
}

@Composable
private fun ProductLine(index: Int, row: ManagementItem, open: () -> Unit) {
  Surface(shape = RoundedCornerShape(12.dp), color = managementPaper) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open).padding(12.dp)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text((index + 1).toString(), color = managementMuted, style = V3Type.footnote)
        Text(row.product.name, Modifier.weight(1f), style = V3Type.body, color = managementInk)
        Text(row.value, Modifier.weight(1f), textAlign = TextAlign.End, style = V3Type.headline, color = managementInk)
      }
      Text(listOf(row.metric, row.detail).filter { it.isNotBlank() }.joinToString(" · "), style = V3Type.footnote, color = managementMuted)
      row.extra.forEach { Text(it, style = V3Type.footnote, color = managementMuted) }
    }
  }
}
