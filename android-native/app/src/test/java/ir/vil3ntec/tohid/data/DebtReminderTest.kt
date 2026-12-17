package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.formatDate
import ir.vil3ntec.tohid.money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** یادآوریِ بدهی با قالب و زمان‌بندی — CRM-06 */
class DebtReminderTest {
  @Test fun manualConfirmationRequired() {
    val draft = DebtReminder.Draft("a", "sms")
    assertEquals(DebtReminder.Status.PREPARED, draft.finish(true).status)
    assertEquals(DebtReminder.Status.FAILED, draft.launched(false).finish(true).status)
    val open = draft.launched(true)
    assertEquals(DebtReminder.Status.OPENED, open.status)
    assertEquals(DebtReminder.Status.CANCELLED, open.finish(false).finish(true).status)
    assertEquals(DebtReminder.Status.CONFIRMED, open.finish(true).status)
  }

  private var seq = 0
  private fun newId() = "r${seq++}"
  private val today = "2026-10-19"
  private fun ms(iso: String) = ir.vil3ntec.tohid.core.report.ReportDates.epochDay(iso)!! * 86_400_000L
  private val now = ms(today) + 12 * 3_600_000L

  private fun give(id: String, who: String, amount: Double, date: String, due: String? = null) =
    DebtTransaction(id = id, debtorId = who, type = "give", amount = amount, date = date, createdAt = ms(date), dueDate = due)

  @Test fun `قالبِ پیش‌فرض همان جملهٔ امروزِ دکمه‌های پیامک و واتس‌اپ است`() {
    //  عیناً `ReminderRow` در Debtors.kt
    val legacy = "سلام احمد عزیز، یادآوری می‌کنم که ${money(1500.0)} افغانی از حساب شما باقی مانده. ممنون."
    assertEquals(legacy, DebtReminder.message(DebtReminder.Vars("احمد", 1500.0)))
    assertEquals("سلام احمد عزیز،", DebtReminder.message(DebtReminder.Vars("احمد", 0.0)))
    assertEquals("سلام احمد عزیز،", DebtReminder.message(DebtReminder.Vars("احمد", -20.0)))
  }

  @Test fun `همهٔ جای‌نگهدارها؛ ناشناخته دست نمی‌خورد؛ اعتبارسنجی`() {
    val t = "{نام}، {مبلغ} افغانی، سررسید {سررسید}، {روز} روز — {دکان} {ناشناس}"
    val v = DebtReminder.Vars("محمود", 2500.0, "دکانِ توحید", "2026-10-01", 45)
    assertEquals("محمود، ${money(2500.0)} افغانی، سررسید ${formatDate("2026-10-01")}، 45 روز — دکانِ توحید {ناشناس}", DebtReminder.render(t, v))
    assertEquals("محمود، ${money(2500.0)} افغانی، سررسید ، 45 روز — دکانِ توحید {ناشناس}", DebtReminder.render(t, v.copy(dueDate = "")))
    assertNull(DebtReminder.validate(DebtReminder.DEFAULT_TEMPLATE))
    assertEquals("متنِ یادآوری خالی است", DebtReminder.validate("  "))
    assertEquals("جای‌نگهدارِ ناشناخته: {ناشناس}", DebtReminder.validate(t))
    assertEquals("متنِ یادآوری حداکثر 600 حرف", DebtReminder.validate("ا".repeat(601)))
    //  قالبِ خالی ⇒ پیش‌فرض
    assertEquals(DebtReminder.message(DebtReminder.Vars("احمد", 10.0)), DebtReminder.message(DebtReminder.Vars("احمد", 10.0), ""))
  }

  private val d0 = ShopData(
    debtors = listOf(
      Debtor(id = "old", name = "کهنه", phone = "+93700000001"),       // بدهیِ ۴۵ روزه
      Debtor(id = "fresh", name = "تازه", phone = "+93700000002"),     // بدهیِ ۵ روزه، بی سررسید
      Debtor(id = "late", name = "سررسیدگذشته", phone = "0700000003"), // ۱۰ روزه ولی سررسیدش گذشته
      Debtor(id = "nophone", name = "بی‌شماره"),                        // کهنه ولی شماره ندارد
      Debtor(id = "paid", name = "تسویه", phone = "+93700000005"),      // کهنه ولی صفر
      Debtor(id = "gone", name = "ادغامی", phone = "+93700000006", mergedInto = "old"),
    ),
    transactions = listOf(
      give("t1", "old", 1000.0, "2026-09-04"),
      give("t2", "fresh", 5000.0, "2026-10-14"),
      give("t3", "late", 300.0, "2026-10-09", due = "2026-10-15"),
      give("t4", "nophone", 800.0, "2026-08-01"),
      give("t5", "paid", 400.0, "2026-08-01"),
      DebtTransaction(id = "t6", debtorId = "paid", type = "receive", amount = 400.0, date = "2026-09-01", createdAt = ms("2026-09-01")),
      give("t7", "gone", 70.0, "2026-08-01"),
    ),
  )

  @Test fun `فهرستِ امروز — سررسیدگذشته اول، بدهیِ کهنه، بی‌شماره و تسویه و ادغامی بیرون`() {
    val due = DebtReminder.due(d0, today, now = now)
    assertEquals(listOf("late", "old"), due.map { it.debtor.id })
    assertEquals("2026-10-15", due[0].overdueSince)
    assertEquals(10L, due[0].debtDays)
    //  CRM-10: «ادغامی» خودش در فهرست نیست، ولی بردِ ماندهٔ رویش (۷۰، از ۲۰۲۶-۰۸-۰۱) زیرِ ماندگارش «کهنه» است (`CustomerAlias`)
    assertEquals(79L, due[1].debtDays)
    assertEquals("", due[1].overdueSince)
    assertEquals(DebtReminder.message(DebtReminder.Vars("کهنه", 1070.0)), due[1].message)

    //  مرزِ روز و مبلغ قابلِ تنظیم است
    assertEquals(listOf("late", "fresh", "old"), DebtReminder.due(d0, today, DebtReminder.Rule(minDebtDays = 5), now = now).map { it.debtor.id })
    assertEquals(listOf("old"), DebtReminder.due(d0, today, DebtReminder.Rule(minBalance = 1001.0), now = now).map { it.debtor.id })
    assertEquals(emptyList<String>(), DebtReminder.due(d0, today, DebtReminder.Rule(minBalance = 1071.0), now = now).map { it.debtor.id })
    assertEquals(listOf("fresh", "old"), DebtReminder.due(d0, today, DebtReminder.Rule(minBalance = 1001.0, minDebtDays = 5), now = now).map { it.debtor.id })
  }

  @Test fun `یادآوریِ ثبت‌شده تا «هر چند روز» دوباره در فهرست نمی‌آید`() {
    val r = DebtReminder.record(d0, "old", "whatsapp", "2026-10-16", 5, ::newId) as DebtorEngine.Result.Ok
    val a = r.data.auditLog.single()
    assertEquals(DebtReminder.TYPE, a.type)
    assertEquals("old", a.refId)
    assertEquals("یادآوریِ بدهی به «کهنه» با واتس‌اپ — مانده ${money(1070.0)} افغانی", a.notes)
    assertEquals("2026-10-16", DebtReminder.lastReminded(r.data, "old"))

    //  سه روز پیش ⇒ نه؛ با «هر ۳ روز» ⇒ بله
    assertEquals(listOf("late"), DebtReminder.due(r.data, today, now = now).map { it.debtor.id })
    val again = DebtReminder.due(r.data, today, DebtReminder.Rule(everyDays = 3), now = now)
    assertEquals(listOf("late", "old"), again.map { it.debtor.id })
    assertEquals("2026-10-16", again[1].lastReminded)

    assertEquals("راهِ یادآوریِ ناشناخته", (DebtReminder.record(d0, "old", "fax") as DebtorEngine.Result.Failed).message)
    assertEquals("مشتری پیدا نشد", (DebtReminder.record(d0, "x", "sms") as DebtorEngine.Result.Failed).message)
  }

  @Test fun `برگهٔ یادآوری`() {
    val s = DebtReminder.dueSheet(d0, today)
    assertEquals("یادآوری-بدهی-2026-10-19", s.name)
    assertEquals(listOf("نام", "شماره تماس", "مانده", "روزهای بدهی", "سررسیدِ گذشته", "آخرین یادآوری", "متنِ پیام"), s.rows[0])
    //  این برگه با ساعتِ دستگاه حساب می‌شود؛ فقط «سررسیدگذشته» مستقل از ساعت است
    assertEquals("سررسیدگذشته", s.rows[1][0])
    assertEquals("2026-10-15", s.rows[1][4])
  }

  /** CRM-06 — خطای نوع‌دار برای فرمِ سه‌زبانه؛ `validate` همان متن‌های پیشین را از همین می‌سازد */
  @Test fun `سنجشِ نوع‌دارِ قالب`() {
    assertNull(DebtReminder.check(DebtReminder.DEFAULT_TEMPLATE))
    assertEquals(DebtReminder.Problem.Empty, DebtReminder.check(" \n "))
    assertEquals(DebtReminder.Problem.TooLong, DebtReminder.check("ا".repeat(DebtReminder.MAX_TEMPLATE_LENGTH + 1)))
    assertNull(DebtReminder.check("ا".repeat(DebtReminder.MAX_TEMPLATE_LENGTH)))
    assertEquals(DebtReminder.Problem.Unknown(listOf("ناشناس", "x")), DebtReminder.check("{نام} {ناشناس} {x} {ناشناس}"))
    assertEquals("جای‌نگهدارِ ناشناخته: {ناشناس}، {x}", DebtReminder.validate("{نام} {ناشناس} {x} {ناشناس}"))
  }

  /** CRM-06 — دکمه‌های «پیامک/واتس‌اپ» ِ حسابِ مشتری: قالبِ همین دستگاه با همهٔ جای‌نگهدارها، همان متنِ «یادآوریِ امروز» */
  @Test fun `متنِ دکمه‌های حسابِ مشتری با قالبِ دکان و همان جای‌نگهدارهای فهرستِ امروز`() {
    val tpl = "{نام} جان، {مبلغ} افغانی، سررسید {سررسید}، {روز} روز — {دکان}"
    val late = DebtReminder.forDebtor(d0, "late", today, tpl, "دکانِ توحید", now)
    assertEquals("سررسیدگذشته جان، ${money(300.0)} افغانی، سررسید ${formatDate("2026-10-15")}، 10 روز — دکانِ توحید", late)
    //  همان متنِ فهرستِ «یادآوریِ امروز» برای همان مشتری
    assertEquals(DebtReminder.due(d0, today, template = tpl, store = "دکانِ توحید", now = now).single { it.debtor.id == "late" }.message, late)
    //  بی قالب ⇒ همان جملهٔ امروزِ دکمه‌ها، بیت‌به‌بیت
    assertEquals(DebtReminder.message(DebtReminder.Vars("کهنه", 1070.0)), DebtReminder.forDebtor(d0, "old", today, now = now))
    //  تسویه ⇒ فقط سلام؛ ناشناخته ⇒ خالی
    assertEquals("سلام تسویه عزیز،", DebtReminder.forDebtor(d0, "paid", today, tpl, now = now))
    assertEquals("", DebtReminder.forDebtor(d0, "x", today, tpl, now = now))
  }

  /** CRM-06 — «فرستاده شد» ِ دکمه‌ها: یک رد در روز برای هر راه؛ زدنِ دوباره همان روز چیزی نمی‌نویسد */
  @Test fun `ردِ «فرستاده شد» یک بار در روز برای هر راه`() {
    val a = DebtReminder.sent(d0, "old", "sms", today, now, ::newId)!!
    assertEquals(1, a.auditLog.size)
    assertEquals(today, DebtReminder.lastReminded(a, "old"))
    assertEquals(listOf("late"), DebtReminder.due(a, today, now = now).map { it.debtor.id })
    assertNull("زدنِ دوباره همان روز", DebtReminder.sent(a, "old", "sms", today, now + 1, ::newId))
    val b = DebtReminder.sent(a, "old", "whatsapp", today, now, ::newId)!!
    assertEquals(2, b.auditLog.size)
    assertNull(DebtReminder.sent(b, "old", "whatsapp", today, now, ::newId))
    assertEquals(3, DebtReminder.sent(b, "old", "sms", "2026-10-20", now, ::newId)!!.auditLog.size)
    //  مشتریِ دیگر جدا؛ راه یا مشتریِ ناشناخته هیچ
    assertEquals(3, DebtReminder.sent(b, "late", "sms", today, now, ::newId)!!.auditLog.size)
    assertNull(DebtReminder.sent(d0, "old", "fax", today, now, ::newId))
    assertNull(DebtReminder.sent(d0, "x", "sms", today, now, ::newId))
    //  نامی که خودش ‹» با پیامک —› دارد راهِ ردِ دیگر را عوض نمی‌کند
    val trick = ShopData(debtors = listOf(Debtor(id = "t", name = "علی» با پیامک — مانده", phone = "0700000009")))
    val w = DebtReminder.sent(trick, "t", "whatsapp", today, now, ::newId)!!
    assertEquals(2, DebtReminder.sent(w, "t", "sms", today, now, ::newId)!!.auditLog.size)
  }

  /** CRM-06 — حسابِ مشتریِ نسخهٔ ۳ (گوشی و کامپیوتر): متنِ دکان، و «فرستاده شد» فقط وقتی برنامهٔ پیام باز شد */
  @Test fun `سیم‌کشیِ دکمه‌های پیامک و واتس‌اپ ِ حسابِ مشتری`() {
    fun src(rel: String): String =
      listOf("src/main/java", "../android-native/app/src/main/java", "android-native/app/src/main/java")
        .map { java.io.File(it, "ir/vil3ntec/tohid/$rel") }.firstOrNull { it.isFile }?.readText()
        ?: error("$rel پیدا نشد")
    val parts = src("ui/v3/money/DebtorLedgerParts.kt")
    assertTrue(parts.contains("DebtReminderSend.message(context, data, debtor.id, storeName(context))"))
    assertTrue(parts.contains("composeReminder(\"sms\", \"smsto:"))
    assertTrue(parts.contains("composeReminder(\"whatsapp\", \"https://wa.me/"))
    assertTrue(parts.contains("draft.status == DebtReminder.Status.CONFIRMED"))
    assertFalse(parts.contains("acts.onReminded("))
    assertFalse("جملهٔ ثابتِ پیشین", parts.contains("DebtorLedgerModel.reminder("))
    assertTrue(src("ui/v3/money/MoneyRoutes.kt").contains("onReminded = { channel -> remindScope.launch { DebtReminderSend.sent(store, id, channel) } }"))
    //  روز و ساعتِ همین دستگاه فقط در لایهٔ پلتفرم؛ نوشتن فقط از راهِ `ShopStore.update`
    val send = src("data/DebtReminderAndroid.kt")
    assertTrue(send.contains("DebtReminder.forDebtor(d, debtorId, ir.vil3ntec.tohid.todayIso(), DebtReminderPref.template(context), shopName, System.currentTimeMillis())"))
    assertTrue(send.contains("store.update { d -> DebtReminder.sent(d, debtorId, channel, ir.vil3ntec.tohid.todayIso(), System.currentTimeMillis()) }"))
    //  متنی که دکمه‌های گوشی می‌فرستند روی خودِ گوشی هم نوشتنی است (همان کلیدِ «گزارش‌های مشتری»)
    assertTrue(src("ui/v3/settings/sections/SalesToggleScreens.kt").contains("if (on) item(key = \"reminder\")"))
  }

  /** CRM-06 — برگهٔ «یادآوریِ امروز» (چاپ و اکسلِ کامپیوتر) با متنِ همین دستگاه؛ بی متن همان جملهٔ امروز */
  @Test fun `برگهٔ یادآوری با متنِ دکان`() {
    val tpl = "{نام} جان، {مبلغ} افغانی، سررسید {سررسید}"
    val custom = ReportCsv.of("reminders", d0, "", "", today, tpl)
    val late = custom.rows.single { it[0] == "سررسیدگذشته" }
    assertEquals("سررسیدگذشته جان، ${money(300.0)} افغانی، سررسید ${formatDate("2026-10-15")}", late[6])
    val plain = ReportCsv.of("reminders", d0, "", "", today)
    assertEquals(DebtReminder.message(DebtReminder.Vars("سررسیدگذشته", 300.0)), plain.rows.single { it[0] == "سررسیدگذشته" }[6])
  }
}
