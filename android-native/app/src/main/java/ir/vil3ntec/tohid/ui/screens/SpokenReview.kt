package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.core.i18n.StrSimpleAsk
import ir.vil3ntec.tohid.core.purchase.InvoiceOcr
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.ui.v3.money.MoneyPaths
import ir.vil3ntec.tohid.ui.v3.sales.SalesPaths
import ir.vil3ntec.tohid.ui.v3.shell.ShellTargets
import ir.vil3ntec.tohid.unitMoney

/** A transcript can only produce a review card. The regular editor remains the sole posting path. */
internal data class SpokenReview(val summary: String, val destination: String? = null) {
  companion object {
    private val numbers = mapOf("یک" to "1", "دو" to "2", "سه" to "3", "چهار" to "4", "پنج" to "5", // داده: واژگان تشخیص پرسش یا فرمان کاربر
      "one" to "1", "two" to "2", "three" to "3", "four" to "4", "five" to "5",
      "یو" to "1", "دوه" to "2", "درې" to "3", "څلور" to "4", "پنځه" to "5") // داده: واژگان تشخیص پرسش یا فرمان کاربر
    private val number = Regex("""\d+(?:\.\d+)?""")
    private fun clarify() = SpokenReview(StrSimpleAsk.clarifyDraft)

    fun parse(d: ShopData, raw: String): SpokenReview? {
      val words = InvoiceOcr.latinDigits(raw.lowercase()).replace('٫','.').trim().trimEnd('.','،','؟','?').split(Regex("""\s+"""))
      val q = words.joinToString(" ") { numbers[it] ?: it }
      fun begins(vararg terms: String) = terms.any { q.startsWith("$it ") }
      val credit = q.endsWith("قرض برد") || q.endsWith("on credit") || q.endsWith("په پور") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val sale = credit || begins("فروش","sell","sale","پلور") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val purchase = begins("خرید","buy","purchase","پېر") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val receive = begins("دریافت","receive","repayment","ترلاسه") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val give = begins("قرض بده","lend","پور ورکړه") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val expense = begins("مصرف","expense","لګښت") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val stock = begins("ورود کالا","stock in","ورود جنس","زېرمه") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val search = begins("جستجو","جستجوی","find","search","ولټوه") // داده: واژگان تشخیص پرسش یا فرمان کاربر
      if (search) return SpokenReview(raw, ShellTargets.search(words.drop(1).joinToString(" ")))
      if (listOf(sale, purchase, receive, give, expense, stock).count { it } != 1) return null
      if (listOf("-", "−", "،", ",", "٬", "دالر","دلار","usd","pkr","هزار","هزارونه","thousand","میلیون","درصد","%", "٪").any { it in q }) return clarify() // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val values = number.findAll(q).map { it.value }.toList()
      if (values.size != (if ((sale || purchase) && !stock) 2 else 1)) return clarify()
      if (values.any { it.substringAfter('.', "").length > 3 } || Regex("""(?:^|\s)\.\d|\d\.(?!\d)|\d\.\d+\.""").containsMatchIn(q)) return clarify()
      val last = values.last().toDoubleOrNull() ?: return clarify()
      if (last <= 0 || last > 100000000 || (!stock && values.last().substringAfter('.', "").length > 2)) return clarify()
      val person = if (credit || receive || give) {
        d.debtors.singleOrNull { it.mergedInto.isNullOrBlank() && it.name.isNotBlank() && (" " + it.name.lowercase() + " ") in " $q " }
          ?: return clarify()
      } else null
      if (receive || give) return SpokenReview("$raw\n" + unitMoney(last) + " ؋", MoneyPaths.tx(person!!.id, if (receive) "receive" else "give"))
      if (expense) return if (words.size >= 3) SpokenReview("$raw\n" + unitMoney(last) + " ؋", MoneyPaths.NEW_EXPENSE) else clarify()
      val product = d.products.singleOrNull { it.active && it.name.isNotBlank() && " " + it.name.lowercase() + " " in " $q " } ?: return clarify()
      val quantity = values.first().toDoubleOrNull() ?: return clarify()
      val unit = (listOf(product.unit, product.saleUnit) + product.purchaseUnits.orEmpty().map { it.name })
        .filter { it.isNotBlank() && it.lowercase() in words }.distinct().singleOrNull() ?: return clarify()
      if (quantity <= 0 || quantity > 100000 || !q.contains(values.first() + " " + unit.lowercase())) return clarify()
      if (stock) return SpokenReview(raw, ShellTargets.STOCK_ENTRY)
      if (listOf("هر ", "each ", "at ", "فی ", "په ").none { it in q }) return clarify() // داده: واژگان تشخیص پرسش یا فرمان کاربر
      val total = PurchaseOrderBook.milli(quantity) * PayFlow.minor(last)
      val rounded = total / 1000 + if (total % 1000 >= 500) 1 else 0
      val line = listOfNotNull(person?.name, product.name, values.first() + " " + unit + " × " + unitMoney(last),
        unitMoney(PayFlow.major(rounded)) + " ؋", if (credit) StrSimpleAsk.creditDraft else null).joinToString(" · ")
      return SpokenReview("$raw\n$line", if (purchase) MoneyPaths.newPurchase() else SalesPaths.keypad(product.id))
    }
  }
}
