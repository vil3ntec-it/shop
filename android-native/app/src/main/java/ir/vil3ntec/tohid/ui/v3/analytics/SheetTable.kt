package ir.vil3ntec.tohid.ui.v3.analytics

import ir.vil3ntec.tohid.ui.screens.ReportField
import ir.vil3ntec.tohid.ui.screens.DeskReportGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import ir.vil3ntec.tohid.core.i18n.StrReports
import ir.vil3ntec.tohid.data.ReportCsv
import ir.vil3ntec.tohid.money

/** گونهٔ ستون‌های یک برگهٔ `ReportCsv`: عددی، تاریخ، جمع‌پذیر و پهنا (۰ = بقیهٔ جا) */
data class SheetColumns(val numeric: List<Boolean>, val dates: List<Boolean>, val summable: List<Boolean>, val widths: List<Int>)

/** خالص، با آزمون (`SheetModelTest`): همان قاعده‌های جدولِ امروزِ کامپیوتر */
object SheetModel {
  private val ISO = Regex("""^\d{4}-\d{2}-\d{2}$""")
  /**
   *  جمع فقط برای ستونِ مبلغ — نه شماره، تعداد یا روز. LOC-06 (#۲۴): سرستونِ برگه به زبانِ برنامه است، پس همان ستون‌ها در
   *  انگلیسی و پشتوی `StrSheets` هم؛ `SheetLangTest` جمع‌پذیریِ هر برگه را در چهار زبان یکی می‌سنجد. فارسی همان فهرستِ پیشین.
   */
  private val NO_SUM = listOf("شماره", "تعداد", "روز", "موجودی", "حداقل", "ردیف", "مقدار", "فی", "قیمت") +
    listOf("No.", "no.", "Phone", "phone", "Count", " count", "Day", "day", "Stock", "stock", "Row", "Quantity", "quantity", "price", "Discount") +
    listOf("شمېر", "ورځ", "موجودي", "قطار", "بیه")

  fun columns(sheet: ReportCsv.Sheet): SheetColumns {
    val head = sheet.rows.firstOrNull().orEmpty()
    val body = sheet.rows.drop(1)
    fun cell(r: List<String>, c: Int) = r.getOrNull(c).orEmpty()
    val numeric = head.indices.map { c -> body.isNotEmpty() && body.all { cell(it, c).let { v -> v.isEmpty() || v.toDoubleOrNull() != null } } && body.any { cell(it, c).isNotEmpty() } }
    val dates = head.indices.map { c -> body.isNotEmpty() && body.all { cell(it, c).let { v -> v.isEmpty() || ISO.matches(v) } } }
    val summable = head.mapIndexed { c, t -> numeric[c] && NO_SUM.none { t.contains(it) } }
    val longest = head.indices.map { c -> maxOf(head[c].length, body.maxOfOrNull { cell(it, c).length } ?: 0) }
    val widths = head.indices.map { c ->
      when {
        dates[c] -> 110
        numeric[c] -> 120
        longest[c] <= 14 -> longest[c] * 9 + 30
        else -> 0
      }
    }.let { w -> if (w.isNotEmpty() && w.none { it == 0 }) w.mapIndexed { i, x -> if (i == numeric.indexOfFirst { !it }) 0 else x } else w }
    return SheetColumns(numeric, dates, summable, widths)
  }

  /** ردیفِ جمع وقتی ستونِ مبلغ هست و بیش از یک ردیف */
  fun footer(sheet: ReportCsv.Sheet, cols: SheetColumns, totalLabel: String): List<String>? {
    val body = sheet.rows.drop(1)
    if (cols.summable.none { it } || body.size <= 1) return null
    return cols.summable.indices.map { c ->
      when {
        cols.summable[c] -> money(body.sumOf { it.getOrNull(c)?.toDoubleOrNull() ?: 0.0 })
        c == 0 -> totalLabel
        else -> ""
      }
    }
  }
}

/**
 *  جدولِ برگهٔ گزارش روی کامپیوتر — همان فایلی که اکسل و چاپ می‌شود، با توکن‌های VILL3N. [onRow] (RPT-13) ⇒ هر ردیف دکمه است:
 *  کلیک، یا Tab تا ردیف و Enter (`KeyMap.REPORTS_DRILL`)، «ریز» ِ همان ردیف (شمارهٔ ردیفِ پس از سرستون) را باز می‌کند.
 */
@Composable
internal fun SheetTable(sheet: ReportCsv.Sheet, modifier: Modifier, onRow: ((Int) -> Unit)? = null) {
  val cols = remember(sheet) { SheetModel.columns(sheet) }
  val head = sheet.rows.firstOrNull().orEmpty()
  val body = sheet.rows.drop(1)
  val footer = SheetModel.footer(sheet, cols, StrReports.total)
  val fields = head.mapIndexed { i, title ->
    ReportField(title, when { cols.dates[i] -> "date"; cols.numeric[i] -> "money"; else -> "text" })
  }
  fun display(i: Int, v: String) = when {
    v.isEmpty() -> v
    cols.dates.getOrElse(i) { false } -> uiDate(v)
    cols.numeric.getOrElse(i) { false } -> money(v.toDouble())
    else -> v
  }
  androidx.compose.runtime.key(sheet) {
    DeskReportGrid(fields, body.size, modifier, hasTotal = footer != null, onRow = onRow) { row, col ->
      if (row == body.size) footer?.getOrNull(col).orEmpty()
      else display(col, body[row].getOrNull(col).orEmpty())
    }
  }
}
