package ir.vil3ntec.tohid.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.ui.theme.Shop
import ir.vil3ntec.tohid.core.report.ReportBoard
import ir.vil3ntec.tohid.core.report.ReportTables
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@Composable
internal fun ReportMenu(title: String, options: List<String>, pick: (Int) -> Unit) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    OutlinedButton({ expanded = true }) {
      Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
      Icon(Icons.Outlined.ExpandMore, null, Modifier.size(19.dp))
    }
    DropdownMenu(expanded, { expanded = false }) {
      options.forEachIndexed { i, name ->
        DropdownMenuItem(text = { Text(name, fontWeight = if (name == title) FontWeight.Bold else FontWeight.Normal) },
          onClick = { expanded = false; pick(i) })
      }
    }
  }
}

@Composable
internal fun ReportTiles(t: ReportTables.Table, modifier: Modifier, open: ((List<JsonPrimitive>) -> Unit)?) {
  var sort by remember(t.id) { mutableStateOf<Pair<Int, Boolean>?>(null) }
  val rows = remember(t, sort) { sort?.let { (c, desc) -> ReportBoard.sortRows(t.rows, c, desc) } ?: t.rows }
  val keys = remember(t.columns) {
    ReportFreshModel.cardKeys(t.id).mapNotNull { key -> t.columns.indexOfFirst { it.key == key }.takeIf { it > 0 } }
      .ifEmpty { t.columns.indices.drop(1).take(3) }
  }
  val c = Shop.colors
  Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    if (t.columns.isNotEmpty()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      val label = t.columns[sort?.first ?: 0].label
      Box(Modifier.weight(1f)) {
        ReportMenu(StrReportPages.sortBy(label) + when (sort?.second) { true -> " ↓"; false -> " ↑"; null -> "" },
          t.columns.map { it.label }) { i -> sort = i to if (sort?.first == i) sort?.second != true else t.columns[i].kind != "text" }
      }
      Text(StrReports.itemCount(rows.size), color = c.muted, style = MaterialTheme.typography.labelMedium)
    }
    if (rows.isEmpty()) Text(StrReports.tableEmpty, Modifier.padding(14.dp), color = c.muted)
    key(t.id, sort) {
      val all = remember(rows, t.total) { if (t.total == null) rows else rows + listOfNotNull(t.total) }
      LazyVerticalGrid(GridCells.Adaptive(244.dp), Modifier.weight(1f, fill = false).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(all) { index, row ->
          val total = index == rows.size
          fun display(i: Int): String {
            val value = row.getOrNull(i) ?: return "—"
            return if (value is JsonNull) "—" else ReportFreshModel.display(value, t.columns[i].kind, ::formatDate)
          }
          var expanded by remember(row) { mutableStateOf(false) }
          val shape = RoundedCornerShape(16.dp)
          val accent = MaterialTheme.colorScheme.primary
          val title = if (total) StrReports.total else display(0)
          Column(Modifier.fillMaxWidth().clip(shape).background(c.surfaceSolid).border(1.dp, c.border, shape)
            .reportDrillKey(if (open == null || total) null else ({ open(row) }))
            .clickable(role = Role.Button, onClickLabel = StrReportPages.detailOf(title)) {
              if (open != null && !total) open(row) else expanded = !expanded
            }) {
            Row(Modifier.fillMaxWidth().background(accent.copy(alpha = if (total) .17f else .08f))
              .padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
              ir.vil3ntec.tohid.ui.v3.InvoiceRefText(ir.vil3ntec.tohid.ui.v3.InvoiceRefs.split(title),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.text,
                maxLines = if (expanded) Int.MAX_VALUE else 2)
              IconButton({ expanded = !expanded }) {
                Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, StrMoney.details, tint = accent)
              }
            }
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              val cells = if (expanded || total) t.columns.indices.drop(if (total && t.columns.firstOrNull()?.kind != "text") 0 else 1) else keys
              for (pair in cells.chunked(2)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  for (i in pair) Column(Modifier.weight(1f)) {
                    val text = display(i)
                    Text(t.columns[i].label, color = c.muted, style = MaterialTheme.typography.labelMedium)
                    val negative = text.startsWith('-') || text.startsWith('−')
                    if (t.columns[i].kind == "text") {
                      ir.vil3ntec.tohid.ui.v3.InvoiceRefText(ir.vil3ntec.tohid.ui.v3.InvoiceRefs.split(text), style = MaterialTheme.typography.bodyMedium,
                        color = c.text, maxLines = if (expanded) Int.MAX_VALUE else 2)
                    } else Text(text, fontWeight = FontWeight.SemiBold, color = if (negative) MaterialTheme.colorScheme.error else c.text)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
