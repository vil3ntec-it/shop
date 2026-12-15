package ir.vil3ntec.tohid.ui.v3.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.calendar.CivilDays
import ir.vil3ntec.tohid.core.i18n.StrReports
import ir.vil3ntec.tohid.core.i18n.StrStockDecisions
import ir.vil3ntec.tohid.data.Sale
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.displayDate
import ir.vil3ntec.tohid.ui.screens.rememberOffMain
import ir.vil3ntec.tohid.ui.theme.ManagementPalette
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.V3Type

internal data class ManagementDay(val date: String, val amount: Double, val hasSales: Boolean)

internal fun managementWeek(sales: List<Sale>, today: String): List<ManagementDay> {
  val dates = (6 downTo 0).map { CivilDays.addDays(today, -it) ?: return emptyList() }
  val totals = mutableMapOf<String, Double>()
  for (sale in sales) {
    if (sale.status != "cancelled" && sale.date in dates) {
      totals[sale.date] = (totals[sale.date] ?: 0.0) + sale.finalTotal
    }
  }
  return dates.map { ManagementDay(it, totals[it] ?: 0.0, it in totals) }
}

@Composable
internal fun ManagementWeek(data: ShopData, today: String) {
  val days = rememberOffMain(data, today) { managementWeek(data.sales, today) }
  val c = PhoneV3.colors
  Surface(shape = RoundedCornerShape(18.dp), color = managementPaper, shadowElevation = 1.dp) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(StrStockDecisions.weeklySales, Modifier.semantics { heading() }, style = V3Type.headline, color = c.ink)
      when {
        days == null -> Text(StrReports.loading, color = c.inkMuted)
        days.none { it.hasSales } -> Text(StrReports.noSalesInRange, color = c.inkMuted)
        else -> WeekPlot(days)
      }
    }
  }
}

@Composable
private fun WeekPlot(days: List<ManagementDay>) {
  var selected by rememberSaveable(days.first().date) { mutableIntStateOf(days.lastIndex) }
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val blue = ManagementPalette.blue
  val labels = days.map { displayDate(it.date) + " · " + afn(it.amount) }
  Text(labels[selected], style = V3Type.callout, color = PhoneV3.colors.inkMuted)
  Box(Modifier.fillMaxWidth().height(88.dp)) {
    Canvas(Modifier.fillMaxSize()) {
      val top = 6.dp.toPx()
      val bottom = size.height - top
      val lo = minOf(0.0, days.minOf { it.amount })
      val hi = maxOf(0.0, days.maxOf { it.amount })
      val scale = (hi - lo).takeIf { it > 0.0 } ?: 1.0
      val step = size.width / days.size
      val points = days.mapIndexed { index, day ->
        val x = (index + .5f) * step
        Offset(x, bottom - ((day.amount - lo) / scale).toFloat() * (bottom - top))
      }
      val curve = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
          val a = points[i - 1]
          val b = points[i]
          val mid = (a.x + b.x) / 2f
          cubicTo(mid, a.y, mid, b.y, b.x, b.y)
        }
      }
      val area = Path().apply { addPath(curve); lineTo(points.last().x, bottom); lineTo(points.first().x, bottom); close() }
      drawPath(area, Brush.verticalGradient(listOf(blue.copy(alpha = .18f), Color.Transparent)))
      drawPath(curve, blue, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
      drawCircle(blue, 4.dp.toPx(), points[selected])
    }
    Row(Modifier.fillMaxSize()) {
      // The plot always reads chronologically from left to right.
      for (index in if (rtl) days.indices.reversed() else days.indices) {
        Box(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = labels[index] }
          .clickable(role = Role.Button) { selected = index })
      }
    }
  }
}
