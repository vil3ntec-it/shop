package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.i18n.StrSheets
import ir.vil3ntec.tohid.core.i18n.StrLedger
import ir.vil3ntec.tohid.core.report.ReportDates
import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.money

/**
 *  یادآوریِ بدهی با قالب و زمان‌بندی (CRM-06).
 *
 *  ── قالب ─────────────────────────────────────────────────────────────
 *  متنِ پیشینِ دکمه‌های «پیامک/واتس‌اپ» قالبِ پیش‌فرض است و `render` با آن **همان** جمله را می‌سازد
 *  (آزمونِ مرجعِ `DebtReminderTest`). دکمه‌های حسابِ مشتریِ نسخهٔ ۳ متن را از [forDebtor] با قالبِ همین
 *  دستگاه می‌گیرند و «فرستاده شد» را با [sent] ثبت می‌کنند.
 *  جای‌نگهدارها: {نام} {مبلغ} {دکان} {سررسید} {روز}. جای‌نگهدارِ ناشناخته دست نمی‌خورد.
 *
 *  ── زمان‌بندی ─────────────────────────────────────────────────────────
 *  «امروز به چه کسی یادآوری شود»: مانده ≥ `minBalance` و (بدهیِ کهنه‌تر از `minDebtDays`
 *  یا بردی با سررسیدِ گذشته) و از آخرین یادآوری دست‌کم `everyDays` روز گذشته. «آخرین
 *  یادآوری» از دفترچهٔ ثبت (`debt_reminder`) خوانده می‌شود، پس فیلدِ تازه‌ای لازم نیست و
 *  با همگام‌سازی به دستگاه‌های دیگر هم می‌رسد.
 *
 *  ⛔ ارسالِ خودکار نیست: پیامک/واتس‌اپِ بیرونی به حساب و بودجه (D-09) بسته است.
 *  این‌جا فقط فهرست و متن ساخته می‌شود؛ فرستادن همان دکمهٔ دستیِ کاربر است.
 */
object DebtReminder {

  const val DEFAULT_TEMPLATE = "سلام {نام} عزیز، یادآوری می‌کنم که {مبلغ} افغانی از حساب شما باقی مانده. ممنون."  // داده: متنِ پیش‌فرضِ ذخیره‌شدهٔ یادآوری با کلیدِ {…}
  /** همان متنِ امروز وقتی مانده‌ای نیست */
  const val NO_BALANCE_TEMPLATE = "سلام {نام} عزیز،"  // داده: متنِ پیش‌فرضِ ذخیره‌شدهٔ یادآوری با کلیدِ {…}
  const val MAX_TEMPLATE_LENGTH = 600

  val PLACEHOLDERS: List<String> = listOf("نام", "مبلغ", "دکان", "سررسید", "روز")  // داده: کلیدِ جای‌نگهدارِ متنِ ذخیره‌شده
  val CHANNELS: Map<String, String> = linkedMapOf("sms" to "پیامک", "whatsapp" to "واتس‌اپ", "call" to "زنگ")  // داده: نامِ راه درونِ یادداشتِ سابقه و سنجشِ «امروز»

  private val SLOT = Regex("""\{([^{}\s]{1,20})\}""")

  data class Vars(
    val name: String,
    val balance: Double,
    val store: String = "",
    /** yyyy-MM-dd؛ خالی یعنی سررسید ندارد */
    val dueDate: String = "",
    val debtDays: Long? = null,
  )

  /** متنِ نهایی. مبلغ با همان `money()` ِ برنامه؛ سررسید به خورشیدی */
  fun render(template: String, v: Vars): String = SLOT.replace(template) { m ->
    when (m.groupValues[1]) {
      "نام" -> v.name  // داده: کلیدِ جای‌نگهدار
      "مبلغ" -> money(v.balance)  // داده: کلیدِ جای‌نگهدار
      "دکان" -> v.store  // داده: کلیدِ جای‌نگهدار
      "سررسید" -> if (v.dueDate.isBlank()) "" else formatDate(v.dueDate)  // داده: کلیدِ جای‌نگهدار
      "روز" -> v.debtDays?.toString().orEmpty()  // داده: کلیدِ جای‌نگهدار
      else -> m.value
    }
  }

  /** متنِ امروزِ دکمه‌ها: مانده > ۰ ⇒ قالب؛ وگرنه فقط سلام */
  fun message(v: Vars, template: String = DEFAULT_TEMPLATE): String =
    render(if (v.balance > 0) template.ifBlank { DEFAULT_TEMPLATE } else NO_BALANCE_TEMPLATE, v)

  /** خطای قالب، نوع‌دار — برای فرمِ سه‌زبانهٔ «متنِ یادآوری» (`DebtReminderTemplateEditor`) */
  sealed class Problem {
    object Empty : Problem()
    object TooLong : Problem()
    /** جای‌نگهدارهای ناشناخته، بی تکرار و به ترتیبِ متن */
    data class Unknown(val slots: List<String>) : Problem()
  }

  /** همان سنجشِ [validate]؛ `null` یعنی درست */
  fun check(template: String): Problem? {
    val t = template.trim()
    if (t.isEmpty()) return Problem.Empty
    if (t.length > MAX_TEMPLATE_LENGTH) return Problem.TooLong
    val unknown = SLOT.findAll(t).map { it.groupValues[1] }.filter { it !in PLACEHOLDERS }.distinct().toList()
    if (unknown.isNotEmpty()) return Problem.Unknown(unknown)
    return null
  }

  /** خطای قالب برای فرم — `null` یعنی درست */
  fun validate(template: String): String? = when (val p = check(template)) {
    null -> null
    Problem.Empty -> StrLedger.reminderEmpty
    Problem.TooLong -> StrLedger.reminderTooLong(MAX_TEMPLATE_LENGTH)
    is Problem.Unknown -> StrLedger.unknownSlots(p.slots.joinToString("، ") { "{$it}" })
  }

  /* ------------------------------ زمان‌بندی ------------------------------ */

  data class Rule(
    val minBalance: Double = 1.0,
    val minDebtDays: Long = 30,
    val everyDays: Int = 7,
  )

  data class Due(
    val debtor: Debtor,
    val balance: Double,
    val debtDays: Long?,
    /** کهنه‌ترین سررسیدِ گذشتهٔ بردهای باز — خالی اگر نیست */
    val overdueSince: String,
    val lastReminded: String?,
    val message: String,
  )

  /** تاریخِ آخرین یادآوریِ ثبت‌شده (yyyy-MM-dd) — یادآوریِ مشتریِ ادغام‌شده در همین یکی هم حساب است */
  fun lastReminded(d: ShopData, debtorId: String): String? {
    val ids = CustomerAlias.of(d, debtorId)
    return d.auditLog.filter { it.type == TYPE && it.refId in ids && it.date.isNotBlank() }.maxOfOrNull { it.date }
  }

  private fun daysBetween(from: String, to: String): Long? {
    val a = ReportDates.epochDay(from) ?: return null
    val b = ReportDates.epochDay(to) ?: return null
    return b - a
  }

  /**
   *  فهرستِ امروز: سررسیدگذشته‌ها اول، سپس بدهکارترین. مشتریِ ادغام‌شده و مشتریِ بی شماره
   *  بیرون‌اند (یادآوری بی شماره فرستادنی نیست).
   */
  fun due(
    d: ShopData,
    today: String,
    rule: Rule = Rule(),
    template: String = DEFAULT_TEMPLATE,
    store: String = "",
    now: Long = System.currentTimeMillis(),
  ): List<Due> = CustomerCrm.active(d).mapNotNull { c ->
    if (CustomerCrm.phones(c).none { CustomerCrm.phoneKey(it) != null }) return@mapNotNull null
    val aging = DebtBook.aging(d, today)[c.id] ?: return@mapNotNull null
    val balance = if (aging.overdue > 0) aging.overdue else aging.undated
    if (balance < rule.minBalance || balance <= 0) return@mapNotNull null
    val days = DebtorEngine.debtDays(d, c.id, now)
    val overdue = aging.oldest?.takeIf { it < today }.orEmpty()
    val due = overdue
    if (overdue.isEmpty() && (days == null || days < rule.minDebtDays)) return@mapNotNull null
    val last = lastReminded(d, c.id)
    if (last != null) {
      val since = daysBetween(last, today)
      if (since != null && since < rule.everyDays) return@mapNotNull null
    }
    Due(c, balance, days, overdue, last, message(Vars(c.name, balance, store, due, days), template))
  }.sortedWith(
    compareBy<Due> { it.overdueSince.isEmpty() }.thenByDescending { it.balance }.thenBy { it.debtor.id },
  )

  /** کهنه‌ترین سررسیدِ گذشتهٔ بردهای باز (خالی اگر نیست) و سررسیدی که در متن می‌آید: همان، یا سررسیدِ بعدی */

  /**
   *  متنِ دکمه‌های «پیامک/واتس‌اپ» ِ حسابِ یک مشتری (`DebtorLedgerParts`، گوشی و کامپیوترِ نسخهٔ ۳): همان `Vars` ِ
   *  فهرستِ «یادآوریِ امروز» ([due]) — مانده، سررسیدِ گذشته یا بعدی، روزهای بدهی و نامِ دکان — با قالبِ همین دستگاه
   *  (`DebtReminderPref`؛ بی قالب همان جملهٔ امروز). مشتریِ ناشناخته ⇒ «». روز و ساعت از صدازننده (`DebtReminderSend`).
   */
  fun forDebtor(
    d: ShopData,
    debtorId: String,
    today: String,
    template: String = DEFAULT_TEMPLATE,
    store: String = "",
    now: Long,
  ): String {
    val c = d.debtors.find { it.id == debtorId } ?: return ""
    val age = DebtBook.aging(d, today)[c.id]
    val due = age?.oldest.orEmpty()
    val amount = age?.overdue?.takeIf { it > 0 } ?: ShopStore.debt(d, c.id)
    return message(Vars(c.name, amount, store, due, DebtorEngine.debtDays(d, c.id, now)), template)
  }

  // A manual hand-off has no delivery receipt. Only confirmation can enter the audit log.
  enum class Status { PREPARED, OPENED, CONFIRMED, CANCELLED, FAILED }
  data class Draft(val debtorId: String, val channel: String, val status: Status = Status.PREPARED) {
    fun launched(ok: Boolean) = if (status == Status.PREPARED)
      copy(status = if (ok) Status.OPENED else Status.FAILED) else this
    fun finish(sent: Boolean) = if (status == Status.OPENED)
      copy(status = if (sent) Status.CONFIRMED else Status.CANCELLED) else this
  }

  const val TYPE = "debt_reminder"

  /** «یادآوری فرستاده شد» — ردی در دفترچهٔ ثبت؛ همان که `due` برای فاصله می‌خواند */
  fun record(
    d: ShopData,
    debtorId: String,
    channel: String,
    today: String = ir.vil3ntec.tohid.todayIso(),
    now: Long = System.currentTimeMillis(),
    newId: () -> String = ::auditId,
  ): DebtorEngine.Result {
    val c = d.debtors.find { it.id == debtorId } ?: return DebtorEngine.Result.Failed(StrLedger.customerNotFound)
    val via = CHANNELS[channel] ?: return DebtorEngine.Result.Failed(StrLedger.unknownChannel)
    val trace = AuditEntry(
      id = newId(), type = TYPE, date = today, refId = debtorId, createdAt = now,
      notes = "یادآوریِ بدهی به «${c.name}» با $via — مانده ${money(ShopStore.debt(d, debtorId))} افغانی",  // داده: یادداشتِ سابقهٔ دفتر (ذخیره و همگام می‌شود)
    )
    return DebtorEngine.Result.Ok(d.copy(auditLog = d.auditLog + trace), debtorId)
  }

  /**
   *  «یادآوری فرستاده شد» از دکمهٔ «پیامک/واتس‌اپ» ِ حسابِ مشتری — همان ردِ [record]، ولی **یک بار در روز برای هر
   *  راه** روی همین دفتر: زدنِ دوباره همان روز ردِ دوم نمی‌سازد ⇒ `null` (چیزی برای نوشتن نیست؛ برای `ShopStore.update`).
   *  راه یا مشتریِ ناشناخته هم `null`. راهِ ردِ پیشین از پایانِ متنِ همان [record] خوانده می‌شود (پس از نام).
   */
  fun sent(
    d: ShopData,
    debtorId: String,
    channel: String,
    today: String,
    now: Long,
    newId: () -> String = ::auditId,
  ): ShopData? {
    val via = CHANNELS[channel] ?: return null
    val own = CustomerAlias.of(d, debtorId)
    val again = d.auditLog.any {
      it.type == TYPE && it.refId in own && it.date == today && it.notes.substringAfterLast("» با ").startsWith("$via — ")  // داده: کلید یا سنجشِ منطق
    }
    if (again) return null
    return (record(d, debtorId, channel, today, now, newId) as? DebtorEngine.Result.Ok)?.data
  }

  fun dueSheet(
    d: ShopData, today: String, rule: Rule = Rule(), template: String = DEFAULT_TEMPLATE, store: String = "",
    now: Long = System.currentTimeMillis(),
  ): ReportCsv.Sheet {
    val rows = mutableListOf(listOf(StrSheets.name, StrSheets.phone, StrSheets.balance, StrSheets.debtDays, StrSheets.overdueSince, StrSheets.lastReminder, StrSheets.messageText))
    due(d, today, rule, template, store, now).forEach { x ->
      rows += listOf(
        x.debtor.name, x.debtor.phone.ifBlank { x.debtor.phone2.orEmpty() }, Math.round(x.balance).toString(),
        x.debtDays?.toString().orEmpty(), x.overdueSince, x.lastReminded.orEmpty(), x.message,
      )
    }
    return ReportCsv.Sheet("یادآوری-بدهی-$today", rows)  // داده: نامِ پروندهٔ خروجی
  }
}
