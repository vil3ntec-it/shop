package ir.vil3ntec.tohid.ui.screens

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalDensity
import ir.vil3ntec.tohid.core.i18n.StrMoney
import ir.vil3ntec.tohid.ui.desk.DeskIconButton
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.RowScope
import ir.vil3ntec.tohid.ui.desk.DeskDelta
import ir.vil3ntec.tohid.ui.desk.DeskDisclosure
import ir.vil3ntec.tohid.ui.desk.DeskMenuRow
import ir.vil3ntec.tohid.ui.desk.DeskMenu
import androidx.compose.foundation.layout.Spacer
import ir.vil3ntec.tohid.ui.desk.DeskBrief
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrDesk
import ir.vil3ntec.tohid.core.i18n.StrDeskData
import ir.vil3ntec.tohid.core.i18n.StrLook
import ir.vil3ntec.tohid.core.i18n.StrReportPages
import ir.vil3ntec.tohid.core.i18n.StrReports
import ir.vil3ntec.tohid.core.keymap.KeyMap
import ir.vil3ntec.tohid.core.report.ReportBoard
import ir.vil3ntec.tohid.core.report.ReportCore
import ir.vil3ntec.tohid.core.report.ReportTables
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.ui.components.common.ViewMode
import ir.vil3ntec.tohid.ui.components.common.ViewModeState
import ir.vil3ntec.tohid.ui.desk.Desk
import ir.vil3ntec.tohid.ui.desk.DeskBarChart
import ir.vil3ntec.tohid.ui.desk.DeskCard
import ir.vil3ntec.tohid.ui.desk.DeskDivider
import ir.vil3ntec.tohid.ui.desk.DeskDropdown
import ir.vil3ntec.tohid.ui.desk.DeskHues
import ir.vil3ntec.tohid.ui.desk.DeskNote
import ir.vil3ntec.tohid.ui.desk.DeskOption
import ir.vil3ntec.tohid.ui.desk.DeskRadius
import ir.vil3ntec.tohid.ui.desk.DeskSegmented
import ir.vil3ntec.tohid.ui.desk.DeskShareBars
import ir.vil3ntec.tohid.ui.desk.DeskSize
import ir.vil3ntec.tohid.ui.desk.DeskSpace
import ir.vil3ntec.tohid.ui.desk.DeskToolbar
import ir.vil3ntec.tohid.ui.desk.DeskType
import ir.vil3ntec.tohid.ui.desk.deskCard
import ir.vil3ntec.tohid.ui.desk.deskClickable
import ir.vil3ntec.tohid.ui.v3.RowWhen
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/*
 *  تکه‌های «گزارش‌ها» ِ کامپیوتر (`claude/e-desk-d3b`): نوارِ ابزارِ یک‌خطی با کادرهای کشویی، نمودارِ روند و سهمِ روش‌ها، و
 *  جدولِ آرامِ برگه (`DeskFreshTable`) — همه فقط روی کامپیوتر؛ گوشی همان `FreshTable` ِ پیشین.
 */

/** نوارِ ابزارِ «گزارشِ تازه»: گزارش، روز، دوره و تفکیک (کادرِ کشویی) | کلیدِ «گزارشِ تازه»، نما، چاپ، PDF و اکسل */
@Composable
internal fun DeskReportExport(onPrint: () -> Unit, onExcel: () -> Unit, onPdf: (() -> Unit)? = null) {
  var export by remember { mutableStateOf(false) }
  Box {
    DeskDisclosure(StrDeskData.printExport, export) { export = it }
    DeskMenu(export, onDismiss = { export = false }) {
      DeskMenuRow(StrReports.printShort + "  " + KeyMap.GLOBAL_PRINT.hint, icon = Icons.Outlined.Print) { export = false; onPrint() }
      if (onPdf != null) DeskMenuRow("PDF", icon = Icons.Outlined.PictureAsPdf) { export = false; onPdf() }
      DeskMenuRow(StrReports.excel + "  " + KeyMap.GLOBAL_EXPORT.hint, icon = Icons.Outlined.TableChart) { export = false; onExcel() }
    }
  }
}

@Composable
internal fun DeskReportToolbar(
  tabs: List<Pair<String, String>>, tab: String, onTab: (String) -> Unit,
  days: List<Pair<String, String>>?, day: String, onDay: (String) -> Unit,
  spans: List<Pair<String, String>>?, span: String, onSpan: (String) -> Unit,
  dims: List<Pair<String, String>>?, dim: String, onDim: (String) -> Unit,
  view: ViewModeState,
  onPrint: () -> Unit, onPdf: () -> Unit, onExcel: () -> Unit,
  /** کلیدِ «گزارشِ تازه» این‌جا (وقتی ردیفِ دوره‌ای نیست که جایش باشد) */
  charts: Boolean?, onCharts: (Boolean) -> Unit,
  period: @Composable () -> Unit,
) {
  var tools by remember(tab) { mutableStateOf(false) }
  DeskToolbar(
    end = {
      if (charts != null) DeskDisclosure(StrDeskData.reportCharts, charts, onCharts)
      DeskDisclosure(StrDeskData.reportTools, tools) { tools = it }
      DeskReportExport(onPrint, onExcel, onPdf)
    },
  ) {
    DeskDropdown(tab, tabs.map { DeskOption(it.first, it.second) }, onTab, label = StrReports.reportType)
    if (days != null) DeskDropdown(day, days.map { DeskOption(it.first, it.second) }, onDay, label = StrDeskData.dayLabel)
    if (spans != null) DeskDropdown(span, spans.map { DeskOption(it.first, it.second) }, onSpan, label = StrLook.period)
    if (dims != null) DeskDropdown(dim, dims.map { DeskOption(it.first, it.second) }, onDim, label = StrDeskData.breakdown)
  }
  if (tools) {
    Column(Modifier.fillMaxWidth().deskCard(Desk.colors).padding(DeskSpace.x2), verticalArrangement = Arrangement.spacedBy(DeskSpace.x1)) {
      DeskToolbar {
        if (view.toggleVisible) DeskSegmented(listOf(ViewMode.TABLE to ir.vil3ntec.tohid.core.i18n.Str.tableView, ViewMode.CARD to ir.vil3ntec.tohid.core.i18n.Str.cardView), view.mode, { view.set(it) })
        ReportFreshSwitch()
      }
      period()
    }
  }
}

/** روندِ فروشِ خالصِ بازه برای نمودار — یک روز ⇒ ساعت‌به‌ساعت، تا دو ماه ⇒ روزانه، بیشتر ⇒ ماهانه (کهنه‌ترین اول) */
internal object DeskReportTrend {
  /** برچسبِ نمودار برای روند */
  fun title(trend: List<Pair<String, Double>>, from: String, to: String): String = when {
    from == to -> StrDeskData.salesByHour
    days(from, to) > 62 -> StrDeskData.salesByMonth
    else -> StrDesk.salesChart
  }

  private fun days(from: String, to: String): Long {
    val a = ir.vil3ntec.tohid.core.calendar.CivilDays.jdnOfIso(from) ?: return 0
    val b = ir.vil3ntec.tohid.core.calendar.CivilDays.jdnOfIso(to) ?: return 0
    return (b - a).toLong()
  }

  fun of(d: ShopData, s: ReportCore.SalesReport, from: String, to: String, today: String): List<Pair<String, Double>> {
    if (from == to) return s.hour.sortedBy { it.key }.map { it.key to it.netSales / 100.0 }
    val live = d.sales.filter { it.status != "cancelled" && it.date in from..to }
    if (live.isEmpty()) return emptyList()
    val first = maxOf(from, live.minOf { it.date })
    val last = minOf(to, today)
    return if (days(first, last) > 62) {
      live.groupBy { it.date.take(7) }.toSortedMap().map { (m, l) -> ir.vil3ntec.tohid.formatMonth(m) to l.sumOf { it.finalTotal } }
    } else {
      val by = live.groupBy { it.date }.mapValues { (_, l) -> l.sumOf { it.finalTotal } }
      val out = ArrayList<Pair<String, Double>>()
      var day = first
      var guard = 0
      while (day <= last && guard++ < 100) {
        out += RowWhen.of(day, today) to (by[day] ?: 0.0)
        day = ir.vil3ntec.tohid.core.calendar.CivilDays.addDays(day, 1) ?: break
      }
      out
    }
  }
}

/** ستونِ کنارِ جدولِ «فروش»/«سود»: نمودارِ روند و سهمِ روش‌های پرداخت — یک رنگِ «گزارش‌ها»، بی انیمیشن */
@Composable
internal fun DeskReportCharts(trend: List<Pair<String, Double>>, sales: ReportCore.SalesReport, modifier: Modifier) {
  val tone = DeskHues.tone("reports")
  Column(modifier, verticalArrangement = Arrangement.spacedBy(DeskSpace.gap)) {
    DeskCard(Modifier.fillMaxWidth().weight(1f), title = DeskReportTrend.title(trend, sales.from, sales.to), icon = Icons.AutoMirrored.Outlined.TrendingUp, tone = tone) {
      if (trend.none { it.second > 0 }) DeskNote(StrReports.tableEmpty)
      else DeskBarChart(
        trend.map { it.second }, trend.map { it.first }, tone.solid, Modifier.fillMaxWidth().weight(1f).heightIn(min = 80.dp),
        format = ir.vil3ntec.tohid.ui.v3.money.MoneyText::afn, description = trend.joinToString("، ") { "${it.first}: ${ir.vil3ntec.tohid.ui.v3.money.MoneyText.afn(it.second)}" },
      )
    }
    DeskCard(Modifier.fillMaxWidth().weight(1f), title = ReportBoard.DIM_LABELS.getValue("payment"), icon = Icons.Outlined.Payments, tone = tone) {
      //  نامِ روش به زبانِ برنامه («نقد»، «نسیه»…)، نه کلیدِ دفتر
      val rows = sales.payment.sortedByDescending { it.netSales }.take(6).map { ir.vil3ntec.tohid.data.PayFlow.methodName(it.name.ifBlank { it.key }) to it.netSales / 100.0 }
      if (rows.isEmpty()) DeskNote(StrReports.tableEmpty)
      else DeskShareBars(rows, tone.solid, Modifier.fillMaxWidth(), format = ir.vil3ntec.tohid.ui.v3.money.MoneyText::afn)
    }
  }
}

internal data class ReportField(val title: String, val kind: String, val key: String = "") {
  val width: Int get() = when {
    kind == "text" -> 154
    kind == "date" -> 112
    kind == "count" && title.length <= 7 -> 74
    kind == "qty" -> 84
    title.length > 14 -> 136
    title.length > 10 -> 114
    else -> 100
  }
}

// Keep the row identity and key financial figures. Other fields stay available inline.
internal fun reportColumns(fields: List<ReportField>, available: Int): List<Int> {
  if (fields.sumOf { it.width } <= available) return fields.indices.toList()
  if (fields.isEmpty()) return emptyList()
  val priority = listOf("netSales", "grossProfit", "date", "invoices", "qty", "returns", "sales")
  val chosen = mutableListOf(0)
  var left = available - fields.first().width - 64
  for (i in fields.indices.drop(1).sortedBy { priority.indexOf(fields[it].key).takeIf { n -> n >= 0 } ?: Int.MAX_VALUE }) {
    if (chosen.size == 7) break
    if (fields[i].width <= left) {
      chosen.add(i)
      left -= fields[i].width
    }
  }
  return chosen.sorted()
}

@Composable
internal fun DeskFreshTable(t: ReportTables.Table, modifier: Modifier, onRow: ((List<JsonPrimitive>) -> Unit)? = null) {
  var sort by remember(t.id) { mutableStateOf<Pair<Int, Boolean>?>(null) }
  val rows = remember(t, sort) { sort?.let { (col, desc) -> ReportBoard.sortRows(t.rows, col, desc) } ?: t.rows }
  val fields = remember(t.columns) { t.columns.map { ReportField(it.label, it.kind, it.key) } }
  androidx.compose.runtime.key(t.id, sort, t.rows.size) {
    DeskReportGrid(
      fields, rows.size, modifier, hasTotal = t.total != null, sort = sort,
      onSort = { i -> sort = i to if (sort?.first == i) sort?.second != true else fields[i].kind != "text" },
      onRow = onRow?.let { open -> { r -> open(rows[r]) } }, invoiceLinks = true,
    ) { row, i ->
      val v = (if (row == rows.size) t.total else rows[row])?.getOrNull(i)
      if (v == null || v is JsonNull) "" else ReportFreshModel.display(v, fields[i].kind, ::formatDate)
    }
  }
}

/** Header, rows and totals share the same column plan. The last index represents totals. */
@Composable
internal fun DeskReportGrid(
  fields: List<ReportField>, count: Int, modifier: Modifier, hasTotal: Boolean,
  sort: Pair<Int, Boolean>? = null, onSort: ((Int) -> Unit)? = null,
  onRow: ((Int) -> Unit)? = null, invoiceLinks: Boolean = false, value: (Int, Int) -> String,
) {
  val c = Desk.colors
  val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
  var allOpen by remember { mutableStateOf(false) }
  var single by remember { mutableStateOf<Int?>(null) }
  BoxWithConstraints(modifier.deskCard(c).padding(DeskSpace.x2)) {
    val main = remember(fields, maxWidth, scale) { reportColumns(fields, (maxWidth.value / scale).toInt()) }
    val extra = remember(fields, main) { fields.indices.filterNot(main::contains) }
    val perLine = (maxWidth.value / (174f * scale)).toInt().coerceIn(1, 5)
    val groups = remember(extra, perLine) { extra.chunked(perLine) }

    @Composable fun heading(i: Int, m: Modifier, dark: Boolean) {
      val label = fields[i].title
      val mark = when { sort?.first != i -> ""; sort?.second == true -> " ▼"; else -> " ▲" }
      Box(
        m.then(if (onSort == null) Modifier else Modifier.deskClickable(
          label = StrReportPages.sortBy(label), role = Role.Button,
          hover = if (dark) lerp(c.action, c.actionText, .16f) else c.hover,
        ) { onSort(i) }).padding(horizontal = 4.dp, vertical = 5.dp), contentAlignment = Alignment.Center,
      ) {
        Text(label + mark, style = DeskType.tableHead, textAlign = TextAlign.Center,
          color = if (dark) c.actionText else c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
    }
    @Composable fun cell(row: Int, i: Int, m: Modifier, detail: Boolean = false) {
      val text = value(row, i)
      val kind = fields[i].kind
      val number = kind == "money" || kind == "count" || kind == "qty" || kind == "bp"
      val ink = when {
        number && (text.startsWith('-') || text.startsWith('−')) -> c.negative
        fields[i].key == "grossProfit" -> c.positive
        row == count || fields[i].key == "netSales" -> c.brandInk
        else -> c.ink
      }
      val style = (if (row == count || i == 0) DeskType.bodyStrong else DeskType.table)
        .let { if (number) it.copy(textDirection = TextDirection.Ltr) else it }
      Box(m.padding(horizontal = 5.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        if (invoiceLinks && kind == "text" && text.contains('#') && row < count) {
          ir.vil3ntec.tohid.ui.v3.InvoiceRefText(ir.vil3ntec.tohid.ui.v3.InvoiceRefs.split(text), style = style, color = ink, maxLines = if (detail) 4 else 2)
        } else if (detail) Text(text.ifBlank { "—" }, style = style, color = ink, textAlign = TextAlign.Center)
        else DeskBrief(text, style = style, color = ink, textAlign = TextAlign.Center)
      }
    }
    @Composable fun line(row: Int) {
      val total = row == count
      val open = extra.isNotEmpty() && (if (allOpen) single != row else single == row)
      val title = if (total || fields.isEmpty()) StrReports.total else value(row, 0)
      val click = onRow?.takeUnless { total }
      val surface = when { total -> c.selected; open -> c.mist; else -> c.surface }
      Column(Modifier.fillMaxWidth().background(surface)) {
        Row(
          Modifier.fillMaxWidth().heightIn(min = DeskSize.tableRow)
            .then(if (click == null) Modifier else Modifier
              .onPreviewKeyEvent { e -> if (e.matches(KeyMap.REPORTS_DRILL)) { click(row); true } else false }
              .deskClickable(label = StrReportPages.detailOf(title)) { click(row) }),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          main.forEach { i -> cell(row, i, Modifier.weight(fields[i].width.toFloat())) }
          if (extra.isNotEmpty()) Box(Modifier.width(64.dp), contentAlignment = Alignment.Center) {
            DeskIconButton(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
              StrMoney.details + " · " + title, { single = if (single == row) null else row }, tint = c.brandInk)
          }
        }
        if (open) {
          groups.forEach { group ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              group.forEach { i ->
                Column(Modifier.weight(1f).clip(DeskRadius.controlShape).background(c.surface), horizontalAlignment = Alignment.CenterHorizontally) {
                  heading(i, Modifier.fillMaxWidth(), false)
                  cell(row, i, Modifier.fillMaxWidth(), true)
                }
              }
              repeat(perLine - group.size) { Spacer(Modifier.weight(1f)) }
            }
          }
        }
        DeskDivider()
      }
    }
    Column(Modifier.fillMaxWidth()) {
      Row(Modifier.fillMaxWidth().clip(DeskRadius.controlShape).background(c.action).heightIn(min = DeskSize.tableHead),
        verticalAlignment = Alignment.CenterVertically) {
        main.forEachIndexed { index, i ->
          if (index != 0) Box(Modifier.size(1.dp, 16.dp).background(c.actionText.copy(alpha = .25f)))
          heading(i, Modifier.weight(fields[i].width.toFloat()), true)
        }
        if (extra.isNotEmpty()) {
          HeadingToggle(allOpen, { allOpen = !allOpen; single = null })
        }
      }
      LazyColumn(Modifier.weight(1f, fill = false)) {
        if (count == 0) item { DeskNote(StrReports.tableEmpty, Modifier.padding(DeskSpace.x6)) }
        items(count) { row -> line(row) }
      }
      if (hasTotal) Box(Modifier.heightIn(max = (this@BoxWithConstraints.maxHeight * .38f).coerceAtLeast(44.dp)).verticalScroll(rememberScrollState())) { line(count) }
    }
  }
}

@Composable
private fun HeadingToggle(open: Boolean, toggle: () -> Unit) {
  val c = Desk.colors
  Box(Modifier.width(64.dp).heightIn(min = DeskSize.tableHead)
    .deskClickable(label = StrMoney.details, hover = lerp(c.action, c.actionText, .16f), onClick = toggle),
    contentAlignment = Alignment.Center) {
    Text(StrMoney.details + if (open) " −" else " +", style = DeskType.caption, color = c.actionText, textAlign = TextAlign.Center)
  }
}

/**
 *  زبانهٔ «امروز» ِ گزارشِ کامپیوتر: همان تابلوی هسته (`ReportBoard.build`، بیرون از رشتهٔ صفحه) به شکلِ کارت‌های KPI ِ کامپیوتر —
 *  پنج عددِ نخست در یک ردیف و بقیه در ردیفِ دوم، تغییر نسبت به دیروز با پیکان؛ زدنِ کارت همان زبانه/بازه را باز می‌کند (`ReportFresh.open`).
 *  نشان‌های زیر (سودِ تقریبی، قرضِ دیرکرده…) پیوندِ آرام‌اند، نه قرصِ رنگی.
 */
@Composable
internal fun DeskReportStrip(content: @Composable RowScope.() -> Unit) {
  Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
internal fun DeskReportMetric(
  title: String, value: String, ink: Color, modifier: Modifier, onClick: (() -> Unit)? = null,
  note: (@Composable () -> Unit)? = null,
) {
  val c = Desk.colors
  Column(
    modifier.fillMaxHeight().deskCard(c)
      .then(if (onClick == null) Modifier else Modifier.deskClickable(label = title, onClick = onClick))
      .padding(horizontal = 5.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
      Box(Modifier.size(7.dp).background(ink, DeskRadius.pillShape))
      Text(title, Modifier.weight(1f, fill = false), style = DeskType.label, color = c.inkSecondary, textAlign = TextAlign.Center)
    }
    DeskBrief(value, style = DeskType.kpiSmall.copy(textDirection = TextDirection.Ltr), color = ink, textAlign = TextAlign.Center)
    note?.invoke()
  }
}

@Composable
internal fun DeskTodayKpis(d: ShopData, showMoney: Boolean) {
  val today = ir.vil3ntec.tohid.todayIso()
  val cost = ReportFresh.cost.value
  val home = ir.vil3ntec.tohid.ui.desk.rememberDeskLoad(d, today, showMoney, cost) {
    ReportBoard.build(ir.vil3ntec.tohid.data.ReportBridge.ledgerOf(d), today, ir.vil3ntec.tohid.data.ReportBridge.deviceClock(), ReportFreshModel.costingOf(cost), ir.vil3ntec.tohid.core.cost.CostPolicy.approved(cost), money = showMoney)
  } ?: return
  val hues = listOf(ir.vil3ntec.tohid.ui.v3.V3Hue.BRAND, ir.vil3ntec.tohid.ui.v3.V3Hue.SKY, ir.vil3ntec.tohid.ui.v3.V3Hue.MINT, ir.vil3ntec.tohid.ui.v3.V3Hue.AMBER, ir.vil3ntec.tohid.ui.v3.V3Hue.VIOLET)
  Column(verticalArrangement = Arrangement.spacedBy(DeskSpace.gap)) {
    home.kpis.chunked(5).forEachIndexed { r, row ->
      DeskReportStrip {
        row.forEachIndexed { i, k ->
          val pct = k.delta?.bp?.let { (it / 100).toInt() }
          val up = k.trend == "up"
          DeskReportMetric(
            k.title, if (k.kind == "money") "${money(k.value / 100.0)} ؋" else ir.vil3ntec.tohid.plain(k.value.toInt()),
            DeskHues.tone(hues[(r * 5 + i) % hues.size]).ink, Modifier.weight(1f),
            onClick = { ReportFresh.open(k.target) {} },
          ) {
            DeskDelta(pct, StrDesk.versusYesterday, fallback = k.period,
              higherIsBetter = if (k.good == null || k.trend == null || k.trend == "flat") true else up == k.good)
          }
        }
        repeat(5 - row.size) { Box(Modifier.weight(1f)) }
      }
    }
    if (home.pills.isNotEmpty()) DeskToolbar {
      home.pills.forEach { p -> ir.vil3ntec.tohid.ui.desk.DeskLink(p.text, { ReportFresh.open(p.target) {} }) }
    }
  }
}
