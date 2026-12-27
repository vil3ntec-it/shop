package ir.vil3ntec.tohid.ui.v3.stock

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoveToInbox
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ir.vil3ntec.tohid.ui.screens.PhotoPrefs
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.StockActions
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.desk.DeskButton
import ir.vil3ntec.tohid.ui.desk.DeskButtonKind
import ir.vil3ntec.tohid.ui.theme.ManagementPalette
import ir.vil3ntec.tohid.ui.theme.V3ButtonKind
import ir.vil3ntec.tohid.ui.v3.*
import ir.vil3ntec.tohid.ui.v3.analytics.ManagementItem
import ir.vil3ntec.tohid.ui.v3.analytics.ProductListTools
import ir.vil3ntec.tohid.ui.v3.analytics.ProductTile
import ir.vil3ntec.tohid.ui.v3.analytics.managementSheet

internal fun stockCard(row: StockRowUi) = ManagementItem(
  row.product, stockPill(row)?.text ?: StrStockDecisions.stock,
  listOf(qty(row.stock), row.product.unit).filter { it.isNotBlank() }.joinToString(" "),
  stockRowSubtitle(row),
)

@Composable
internal fun StockListTools(
  rows: List<StockRowUi>, today: String, filter: StockFilter, category: String?, place: String?,
  list: Boolean, toggle: () -> Unit,
) {
  val title = listOfNotNull(Str.warehouse, filterLabel(filter), category, place?.let { StockActions.locationLabel(it) }).joinToString(" · ")
  Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    // Use the exact filtered and sorted snapshot. Format the full inventory only on export.
    ProductListTools(title, rows.size, list, toggle) { managementSheet(rows.map(::stockCard), today) }
  }
}

@Composable
internal fun StockGrid(
  rows: List<StockRowUi>, selectedId: String?, actions: StockListActions, padding: PaddingValues,
  desktop: Boolean, footer: (@Composable () -> Unit)? = null,
) {
  PhotoPrefs.load(androidx.compose.ui.platform.LocalContext.current)
  val photos = PhotoPrefs.cardPhotos && remember(rows) { rows.any { it.product.photo } }
  val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
  LazyVerticalGrid(
    columns = GridCells.Adaptive((when {
      desktop -> if (photos) 218.dp else 190.dp
      photos -> 138.dp
      else -> 116.dp
    }) * scale),
    modifier = (if (desktop) Modifier.widthIn(max = 340.dp * rows.size.coerceIn(1, 8)) else Modifier).fillMaxSize().testTag(StockListSpec.LIST_TAG),
    contentPadding = padding, verticalArrangement = Arrangement.spacedBy(9.dp),
    horizontalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    if (!desktop) item(span = { GridItemSpan(maxLineSpan) }) { actions.header() }
    items(rows, key = { it.product.id }) { row ->
      val id = row.product.id
      val tint = when (stockPill(row)?.tone) {
        V3RowTone.DANGER -> ManagementPalette.red
        V3RowTone.ATTENTION -> ManagementPalette.amber
        else -> ManagementPalette.teal
      }
      val shape = if (desktop) ir.vil3ntec.tohid.ui.desk.DeskRadius.cardShape else RoundedCornerShape(16.dp)
      val tile = Modifier.testTag(StockListSpec.TILE_TAG)
      val open = { actions.open(id) }
      val entry = { actions.entry(id) }
      val thumbnail: @Composable () -> Unit = {
        if (photos) {
          V3ProductThumb(id, row.product.name, size = 36.dp)
          Spacer(Modifier.height(5.dp))
        }
      }
      if (desktop) {
        val on = id == selectedId
        val highlight = if (on) Modifier.border(2.dp, ManagementPalette.blue, shape) else Modifier
        ProductTile(stockCard(row), tint, open, tile.then(highlight).semantics { selected = on },
          leading = if (photos) thumbnail else null,
          action = { DeskButton(StrStock.swipeEntry, entry, kind = DeskButtonKind.SECONDARY) })
      } else {
        V3Swipeable(
          listOf(V3SwipeAction(Icons.Outlined.MoveToInbox, StrStock.swipeEntry, V3ButtonKind.PRIMARY, entry)),
          listOf(V3SwipeAction(Icons.Outlined.Tune, StrStock.swipeAdjust, V3ButtonKind.NEUTRAL) { actions.adjust(id) }),
          tile.clip(shape),
        ) {
          ProductTile(stockCard(row), tint, open, leading = thumbnail)
        }
      }
    }
    if (footer != null) item(span = { GridItemSpan(maxLineSpan) }) { footer() }
  }
}
