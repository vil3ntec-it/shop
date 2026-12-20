package ir.vil3ntec.tohid.print

import android.app.DesktopNotify
import android.content.Context
import ir.vil3ntec.tohid.core.i18n.StrPrint
import ir.vil3ntec.tohid.data.ReportCsv
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.LineBreakMeasurer
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.awt.print.PageFormat
import java.awt.print.Printable
import java.awt.print.PrinterJob
import java.text.AttributedString

/**
 *  «چاپ گزارش» روی کامپیوتر — بومی، با `PrinterJob`ِ جاوا.
 *
 *  پیش‌تر یک فایلِ HTML در مرورگرِ پیش‌فرض باز می‌شد تا مرورگر چاپش کند؛
 *  قاعدهٔ صاحب مخزن: برنامهٔ کامپیوتر «حتی یک درصد» سایت نباشد. حالا
 *  پنجرهٔ چاپِ خودِ سیستم‌عامل باز می‌شود (چاپگر یا «ذخیره به PDF»ِ
 *  سیستم) و جدول با قلمِ Vazirmatn و چیدمانِ راست‌به‌چپ رسم می‌شود — همان
 *  چیدمانِ `ReportPrint`ِ اندروید.
 */
object ReportPrint {

  /** سقفِ صفحه‌های PDF ِ مستقیم؛ گزارشِ بلندتر PDF ِ ناقص نمی‌سازد ([TooManyPages]) */
  private const val MAX_PDF_PAGES = 500

  /** گزارش از سقفِ صفحه بلندتر است — پیامش همان متنِ سه‌زبانه‌ای است که صفحه نشان می‌دهد */
  internal class TooManyPages(max: Int) : IllegalStateException(ir.vil3ntec.tohid.core.i18n.StrShell.pdfTooManyPages(ir.vil3ntec.tohid.plain(max)))

  fun print(@Suppress("UNUSED_PARAMETER") context: Context, sheet: ReportCsv.Sheet, title: String) {
    //  پنجرهٔ چاپ نخِ صفحه را نگه نمی‌دارد
    //  اول پیش‌نمایش (همان صفحه‌هایی که به چاپگر می‌روند)، بعد پنجرهٔ چاپِ سیستم
    javax.swing.SwingUtilities.invokeLater {
      runCatching { preview(sheet, title) }
        .onFailure { DesktopNotify.show(StrPrint.printTitle, StrPrint.previewNotMade(it.message ?: StrPrint.unknownReason)) }
    }
  }

  /**
   *  RPT-11 — فایلِ PDF ِ مستقیم (بی پنجرهٔ چاپ): همان صفحه‌های `TablePrintable` روی کاغذِ A4 در ۱۵۰ نقطه،
   *  سیاه‌وسفید، با `core/pdf/ImagePdf` (آزمون: `ImagePdfTest`). دری/پشتو با همان قلمِ چاپ کشیده می‌شود.
   */
  fun pdf(@Suppress("UNUSED_PARAMETER") context: Context, sheet: ReportCsv.Sheet, title: String): ByteArray =
    render(sheet, title, MAX_PDF_PAGES)

  /** همان [pdf] با سقفِ صفحهٔ دلخواه (آزمون: `ReportPdfPagesDeskTest`)؛ بلندتر ⇒ [TooManyPages] */
  internal fun render(sheet: ReportCsv.Sheet, title: String, maxPages: Int): ByteArray {
    val dpi = 150
    val pf = PageFormat().apply {
      paper = java.awt.print.Paper().apply {
        setSize(595.2756, 841.8898)                 // A4 به پوینت
        setImageableArea(28.0, 28.0, 595.2756 - 56, 841.8898 - 56)
      }
    }
    val printable = TablePrintable(sheet, title)
    val w = Math.round(pf.width * dpi / 72).toInt()
    val h = Math.round(pf.height * dpi / 72).toInt()
    val pages = ArrayList<ir.vil3ntec.tohid.core.hw.MonoImage>()
    var i = 0
    while (true) {
      val img = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_BYTE_GRAY)
      val g = img.createGraphics()
      g.color = Color.WHITE
      g.fillRect(0, 0, w, h)
      g.scale(dpi / 72.0, dpi / 72.0)
      val r = printable.print(g, pf, i)
      g.dispose()
      if (r != Printable.PAGE_EXISTS) break
      //  صفحهٔ ۵۰۱ هم هست ⇒ پیش‌تر بی‌صدا بریده می‌شد و PDF ِ ناقص «ذخیره شد» می‌گفت؛ حالا خطای روشن
      if (i >= maxPages) throw TooManyPages(maxPages)
      val mono = ir.vil3ntec.tohid.core.hw.MonoImage(w, h)
      val px = (img.raster.dataBuffer as java.awt.image.DataBufferByte).data
      for (y in 0 until h) for (x in 0 until w) if ((px[y * w + x].toInt() and 0xFF) < 160) mono[x, y] = true
      pages += mono
      i++
    }
    return ir.vil3ntec.tohid.core.pdf.ImagePdf.write(pages, dpi, title)
  }

  /** PDF ⇐ پنجرهٔ «ذخیره» (`Platform.saveFile`)؛ پیام برای صفحه */
  fun savePdf(context: Context, sheet: ReportCsv.Sheet, title: String): String = runCatching {
    ir.vil3ntec.tohid.ui.Platform.saveFile("${sheet.name}.pdf", pdf(context, sheet, title))?.let { StrPrint.savedAt(it) } ?: StrPrint.notSaved
  }.getOrElse { if (it is TooManyPages) it.message.orEmpty() else StrPrint.pdfFailed(it.message ?: StrPrint.unknownReason) }

  internal fun images(sheet: ReportCsv.Sheet, title: String, emit: (Int, ByteArray) -> Unit) {
    val pf = PageFormat().apply {
      paper = java.awt.print.Paper().apply {
        setSize(595.0, 842.0)
        setImageableArea(28.0, 28.0, 539.0, 786.0)
      }
    }
    val printable = TablePrintable(sheet, title)
    val image = java.awt.image.BufferedImage(1190, 1684, java.awt.image.BufferedImage.TYPE_INT_RGB)
    var index = 0
    while (true) {
      val g = image.createGraphics()
      try {
        g.color = Color.WHITE
        g.fillRect(0, 0, image.width, image.height)
        g.scale(2.0, 2.0)
        if (printable.print(g, pf, index) == Printable.NO_SUCH_PAGE) return
      } finally { g.dispose() }
      val bytes = java.io.ByteArrayOutputStream()
      check(javax.imageio.ImageIO.write(image, "png", bytes))
      emit(++index, bytes.toByteArray())
    }
  }

  private fun send(sheet: ReportCsv.Sheet, title: String) {
    //  پنجرهٔ چاپ نخِ صفحه را نگه نمی‌دارد
    Thread({
      runCatching {
        val job = PrinterJob.getPrinterJob()
        job.jobName = sheet.name
        job.setPrintable(TablePrintable(sheet, title))
        if (job.printDialog()) job.print()
      }.onFailure { DesktopNotify.show(StrPrint.printTitle, StrPrint.printNotDone(it.message ?: StrPrint.unknownReason)) }
    }, "tohid-print").apply { isDaemon = true }.start()
  }

  /**
   *  پیش‌نمایشِ چاپ — هر صفحه با همان `TablePrintable` روی تصویر رسم می‌شود،
   *  پس آنچه دیده می‌شود همان است که چاپ می‌شود. بومی (Swing)، نه مرورگر.
   */
  private fun preview(sheet: ReportCsv.Sheet, title: String) {
    val pf = PrinterJob.getPrinterJob().defaultPage()
    val printable = TablePrintable(sheet, title)
    val scale = 1.4
    val pages = ArrayList<java.awt.image.BufferedImage>()
    var i = 0
    while (i < 200) {
      val img = java.awt.image.BufferedImage(
        (pf.width * scale).toInt(), (pf.height * scale).toInt(), java.awt.image.BufferedImage.TYPE_INT_RGB,
      )
      val g = img.createGraphics()
      g.color = Color.WHITE
      g.fillRect(0, 0, img.width, img.height)
      g.scale(scale, scale)
      val r = printable.print(g, pf, i)
      g.dispose()
      if (r != Printable.PAGE_EXISTS) break
      pages += img
      i++
    }
    val panel = javax.swing.JPanel().apply {
      layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS)
      background = Color(0xE8, 0xEC, 0xF2)
      pages.forEachIndexed { n, img ->
        add(javax.swing.JLabel(javax.swing.ImageIcon(img)).apply {
          alignmentX = java.awt.Component.CENTER_ALIGNMENT
          border = javax.swing.BorderFactory.createEmptyBorder(10, 10, 10, 10)
          toolTipText = StrPrint.pageOf(n + 1, pages.size)
        })
      }
    }
    val dialog = javax.swing.JDialog(null as java.awt.Frame?, StrPrint.previewTitle(title), true)
    val printBtn = javax.swing.JButton(StrPrint.printDots).apply {
      addActionListener { dialog.dispose(); send(sheet, title) }
    }
    val closeBtn = javax.swing.JButton(StrPrint.close).apply { addActionListener { dialog.dispose() } }
    val bar = javax.swing.JPanel(java.awt.FlowLayout(java.awt.FlowLayout.LEFT)).apply {
      componentOrientation = java.awt.ComponentOrientation.RIGHT_TO_LEFT
      add(javax.swing.JLabel(StrPrint.pagesN(pages.size)))
      add(printBtn); add(closeBtn)
    }
    dialog.contentPane.layout = java.awt.BorderLayout()
    dialog.contentPane.add(javax.swing.JScrollPane(panel).apply { verticalScrollBar.unitIncrement = 24 }, java.awt.BorderLayout.CENTER)
    dialog.contentPane.add(bar, java.awt.BorderLayout.SOUTH)
    dialog.setSize((pf.width * scale).toInt() + 60, 820)
    dialog.setLocationRelativeTo(null)
    dialog.rootPane.defaultButton = printBtn
    dialog.isVisible = true
  }

  private class TablePrintable(private val sheet: ReportCsv.Sheet, private val title: String) : Printable {

    private val base: Font = runCatching<Font> {
      val path = ir.vil3ntec.tohid.R.path(ir.vil3ntec.tohid.R.font.vazirmatn_regular)
      val stream = ReportPrint::class.java.classLoader.getResourceAsStream(path) ?: error("قلم پیدا نشد")  // داده: خطای برنامه‌نویس (قلمِ جاافتادهٔ بسته، نه کاربر)
      stream.use { Font.createFont(Font.TRUETYPE_FONT, it) }
    }.getOrDefault(Font(Font.SANS_SERIF, Font.PLAIN, 10))

    private val header = sheet.rows.firstOrNull().orEmpty()
    private val body = sheet.rows.drop(1)
    private val cols = header.size.coerceAtLeast(1)
    private val frc = FontRenderContext(null, true, true)

    /** شروعِ ردیف‌های هر صفحه — یک بار، سرِ اولین صدا زدن، حساب می‌شود */
    private var pageStarts: List<Int>? = null

    private fun lines(text: String, font: Font, width: Float): List<TextLayout> {
      if (text.isEmpty()) return emptyList()
      val attr = AttributedString(text).apply {
        addAttribute(TextAttribute.FONT, font)
        addAttribute(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_RTL)
      }
      val m = LineBreakMeasurer(attr.iterator, frc)
      val out = ArrayList<TextLayout>()
      while (m.position < text.length) out += m.nextLayout(width.coerceAtLeast(10f))
      return out
    }

    private fun height(ls: List<TextLayout>, font: Font): Float =
      if (ls.isEmpty()) font.size2D * 1.3f else ls.sumOf { (it.ascent + it.descent + it.leading).toDouble() }.toFloat()

    private fun rowHeight(cells: List<String>, font: Font, colW: Float): Float =
      (0 until cols).maxOf { height(lines(cells.getOrElse(it) { "" }, font, colW - 6), font) } + 6f

    private fun paginate(pf: PageFormat): List<Int> {
      val text = base.deriveFont(8.5f)
      val head = base.deriveFont(Font.BOLD, 8.5f)
      val colW = pf.imageableWidth.toFloat() / cols
      val starts = mutableListOf(0)
      var y = 46f + rowHeight(header, head, colW)
      body.forEachIndexed { i, r ->
        val h = rowHeight(r, text, colW)
        if (y + h > pf.imageableHeight && i > starts.last()) {
          starts += i
          y = rowHeight(header, head, colW)
        }
        y += h
      }
      return starts
    }

    override fun print(g: Graphics, pf: PageFormat, pageIndex: Int): Int {
      val starts = pageStarts ?: paginate(pf).also { pageStarts = it }
      if (pageIndex >= starts.size) return Printable.NO_SUCH_PAGE
      val g2 = g as Graphics2D
      g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
      g2.translate(pf.imageableX, pf.imageableY)
      val width = pf.imageableWidth.toFloat()
      val colW = width / cols
      val text = base.deriveFont(8.5f)
      val head = base.deriveFont(Font.BOLD, 8.5f)
      var y = 0f

      fun draw(ls: List<TextLayout>, right: Float, top: Float) {
        var yy = top
        ls.forEach { l ->
          yy += l.ascent
          l.draw(g2, right - l.advance, yy)   // راست‌چین
          yy += l.descent + l.leading
        }
      }

      fun row(cells: List<String>, font: Font, shaded: Boolean) {
        val ls = (0 until cols).map { lines(cells.getOrElse(it) { "" }, font, colW - 6) }
        val h = ls.maxOf { height(it, font) } + 6f
        if (shaded) { g2.color = Color(240, 240, 240); g2.fill(java.awt.geom.Rectangle2D.Float(0f, y, width, h)) }
        g2.color = Color.GRAY
        g2.stroke = BasicStroke(0.5f)
        ls.forEachIndexed { i, l ->
          val x = width - (i + 1) * colW
          g2.draw(java.awt.geom.Rectangle2D.Float(x, y, colW, h))
          g2.color = Color.BLACK
          draw(l, x + colW - 3, y + 3)
          g2.color = Color.GRAY
        }
        y += h
      }

      g2.color = Color.BLACK
      if (pageIndex == 0) {
        draw(lines(title, base.deriveFont(Font.BOLD, 13f), width), width, y); y += 20f
        g2.color = Color.DARK_GRAY
        draw(lines(sheet.name, base.deriveFont(7.5f), width), width, y); y += 26f
        g2.color = Color.BLACK
      }
      if (body.isEmpty()) {
        draw(lines(StrPrint.nothingToPrint, text, width), width, y)
        return Printable.PAGE_EXISTS
      }
      row(header, head, true)
      val end = if (pageIndex + 1 < starts.size) starts[pageIndex + 1] else body.size
      for (i in starts[pageIndex] until end) row(body[i], text, false)
      return Printable.PAGE_EXISTS
    }
  }
}
