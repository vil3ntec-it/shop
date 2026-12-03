package ir.vil3ntec.tohid.data

import android.content.Context

/**
 *  سیاست‌های دکان که دکان‌دار خودش انتخاب می‌کند — روی همین دستگاه.
 *
 *  `blockExpired`: کالای منقضی فروخته نشود. پیش‌فرض **خاموش** است، چون
 *  تاریخِ انقضای ثبت‌نشده یا اشتباه نباید فروشِ روزمره را ناگهان ببندد؛
 *  هشدارِ انقضا همیشه هست. همان `tohid-block-expired`ِ نسخهٔ وب.
 */
object ShopPolicy {
  private const val PREFS = "tohid-policy"
  private const val BLOCK_EXPIRED = "block_expired"
  private const val CRM_REPORTS = "crm_reports"

  internal fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  fun blockExpired(context: Context): Boolean = prefs(context).getBoolean(BLOCK_EXPIRED, false)

  fun setBlockExpired(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(BLOCK_EXPIRED, on).apply()
  }

  /*
   *  PAY (v3 A4) — «پرداختِ ترکیبی و صندوقِ شیفت» (`PayFlow`). فقط روی همین دستگاه.
   *  از ۱۴۰۵/۰۸/۲۵ (صاحب‌کار: «این‌ها همه باید بیایند»، `claude/e-paymethods`) پیش‌فرضِ دستگاهی که هرگز انتخاب نکرده
   *  **روشن** است — ولی نه با خواندنِ این کلید: شروعِ برنامه یک بار `PayV2Pref.adopt` را می‌زند و فقط وقتی هیچ صندوقِ
   *  سادهٔ بازی عددش در صندوقِ شیفت عوض نمی‌شود `true` می‌نویسد (`PayV2Default`). تا آن دم همان نقد/نسیه و `CashShift`.
   *  انتخابِ صریحِ کاربر (روشن یا خاموش) هرگز عوض نمی‌شود؛ تنظیم همان راهِ برگشت است.
   */
  /** کلید و پروندهٔ همین دستگاه — `PayV2Pref` (پیش‌فرضِ شروعِ برنامه) هم همین را می‌خواند */
  internal const val PAY_V2 = "pay_v2"

  fun payV2(context: Context): Boolean = prefs(context).getBoolean(PAY_V2, false)

  fun setPayV2(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(PAY_V2, on).apply()
  }


  /*
   *  PAY-13 — «شمارشِ کور» ِ صندوقِ شیفت، انتخابِ دکان‌دار (تنظیمات › فروش و پرداخت › پرداخت). پیش‌فرض **روشن** =
   *  همان رفتارِ پیشین: شاگرد در X، Z و بستن «مورد انتظار» و اختلاف را نمی‌بیند. خاموش ⇒ شاگرد هم می‌بیند. صاحب و
   *  مدیر همیشه می‌بینند (`ShiftSlip.blind`). مثلِ همهٔ سیاست‌های این فایل روی همین دستگاه؛ صفحهٔ تنظیم فقط با
   *  `settings.write` (شاگرد نمی‌تواند برای خودش خاموشش کند).
   */
  private const val BLIND_COUNT = "blind_count"

  fun blindCount(context: Context): Boolean = prefs(context).getBoolean(BLIND_COUNT, true)

  fun setBlindCount(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(BLIND_COUNT, on).apply()
  }

  /** نمای کورِ صندوق برای کاربرِ واردشده: کارمند **و** شمارشِ کورِ روشن */
  fun blindHere(context: Context): Boolean =
    ir.vil3ntec.tohid.core.pay.ShiftSlip.blind(ShopRole.isStaff(context), blindCount(context))

  /**
   *  گزارش‌های مشتری در «گزارش‌ها»ی کامپیوتر: سنِ بدهی، تحلیلِ خرید (RFM)، مشتریانِ
   *  تکراری و یادآوریِ امروز (CRM-04/06/10/14). پیش‌فرض **خاموش**: تا دکان‌دار خودش
   *  روشن نکند، صفحهٔ گزارش‌ها همان است که بود. خودِ گزارش‌ها فقط خواندنی‌اند.
   *  روشن ⇒ پس از هر همگام‌سازی و در شروع، ردیف‌های دیررسیدهٔ مشتریِ ادغام‌شده هم به ماندگار
   *  می‌روند (`ShopStore.sweepMerged`، CRM-10). تا ادغامی نباشد، این هیچ چیزی نمی‌نویسد.
   */
  fun crmReports(context: Context): Boolean = prefs(context).getBoolean(CRM_REPORTS, false)

  fun setCrmReports(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(CRM_REPORTS, on).apply()
  }

  /**
   *  «تحلیلِ موجودی» در گزارشِ کالاها: ارزش به بها و به قیمتِ فروش، سودِ بالقوه (INV-16) و تحلیلِ
   *  ABC (INV-15) — `ReportEngine.stockInsight` روی `core` (`StockAnalysis`). پیش‌فرض **روشن** (تنظیماتِ کم، ۱۴۰۵/۰۸/۱۱)؛ **خاموش**: تا
   *  دکان‌دار خودش روشن نکند، گزارش‌ها همان است که بود. فقط خواندنی؛ هیچ داده‌ای نمی‌نویسد. فقط همین دستگاه.
   */
  private const val STOCK_INSIGHT = "stock_insight"

  fun stockInsight(context: Context): Boolean = prefs(context).getBoolean(STOCK_INSIGHT, true)

  fun setStockInsight(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(STOCK_INSIGHT, on).apply()
  }

  /**
   *  «نقطهٔ سفارش و بیشینه» (INV-12): دو کادرِ تازه در فرمِ کالا، ویرایشِ گروهیِ «حدِ موجودی» در فهرستِ
   *  کالاهای کامپیوتر و فهرستِ «نیاز به سفارش» با پیشنهادِ «تا بیشینه» در گزارش‌ها. پیش‌فرض **روشن** (تنظیماتِ کم، ۱۴۰۵/۰۸/۱۱)؛ **خاموش**:
   *  فرم و فهرست همان امروزند. روشن ⇒ فقط دو فیلدِ افزودنیِ کالا (`reorderPoint`، `maxStock`) نوشته
   *  می‌شوند و همگام می‌شوند؛ دستگاهی که خاموش است آن‌ها را نمی‌بیند ولی پاکشان هم نمی‌کند. فقط همین دستگاه.
   */
  private const val STOCK_LEVELS = "stock_levels"

  fun stockLevels(context: Context): Boolean = prefs(context).getBoolean(STOCK_LEVELS, true)

  fun setStockLevels(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(STOCK_LEVELS, on).apply()
  }

  /*
   *  ابزارهای تازهٔ کالا (PRD-19، PRD-04، PRD-14، PRD-21، PRD-06، PRD-20): هشدارِ «نامِ مشابه» در فرمِ کالا و پیش‌نمایشِ
   *  ورود از فایل (ثبت را نمی‌بندد؛ نامِ عیناً یکسان همیشه رد می‌شود)، کادرِ «بارکدها» برای چند بارکد، برند و برچسب،
   *  نام و دلیل در سابقهٔ تغییرِ قیمت، و «قیمتِ گروهی» با پیش‌نمایشِ رنگی و تأیید.
   *  PRD-04: بسته‌ها با بارکدِ هر واحد (`Product.packs`)؛ اسکنِ بارکدِ کارتن «اندازهٔ بسته» به سبد می‌برد. اسکنِ بسته
   *  به داده بسته است، نه به پرچم: کالای بی بسته (همهٔ دکان‌ها تا امروز) همان رفتار را دارد.
   *  PRD-20: ورود از فایل با xlsx یا CSV، پیش‌نمایشِ تازه/بی تغییر/در دکان/رد، به‌روزرسانیِ کالای موجود فقط با تیکِ
   *  خودِ صاحب/مدیر و بی پاک کردن، فایلِ ردیف‌های رد و سابقهٔ واردسازی (`ProductImportDialog`).
   *  پیش‌فرض **خاموش**: فرم همان تک‌بارکدیِ امروز و ورود همان CSV ِ امروز. فقط روی همین دستگاه.
   */
  private const val PRODUCT_TOOLS = "product_tools"

  fun productTools(context: Context): Boolean = prefs(context).getBoolean(PRODUCT_TOOLS, false)

  fun setProductTools(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(PRODUCT_TOOLS, on).apply()
  }

  /**
   *  CRM-03 / S07 — سقفِ اعتبار در صندوق: فروشِ نسیه‌ای که ماندهٔ مشتری را از سقفش می‌گذراند بی تأییدِ
   *  مدیر/صاحب ثبت نمی‌شود (`SalesEngine.Checkout.creditGate`، `CreditGate`). پیش‌فرض **خاموش**: صندوق
   *  همان است که بود؛ سقف فقط در دفترِ قرض سنجیده می‌شود. فقط روی همین دستگاه.
   */
  private const val CREDIT_GATE = "credit_gate"

  fun creditGate(context: Context): Boolean = prefs(context).let { if (it.contains(CREDIT_GATE)) it.getBoolean(CREDIT_GATE, false) else BusinessDesks.defaultPolicy(context, CREDIT_GATE) }

  fun setCreditGate(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(CREDIT_GATE, on).apply()
  }

  /**
   *  CHAT-05 / CHAT-07 — چتِ دکان: نوارِ پیشرفتِ فرستادنِ عکس و صدا، و پیش از ضبط، پخش یا آماده
   *  کردنِ عکس سنجشِ جای دستگاه با پیامِ روشن (`ChatSpace`، `ChatProgress` در `core`). پیش‌فرض
   *  **روشن** (تنظیماتِ کم، ۱۴۰۵/۰۸/۱۱)؛ **خاموش**: چت همان است که بود (بدنهٔ رسانه یک‌جا نوشته می‌شود، بی سنجشِ جا). فقط روی همین دستگاه.
   */
  private const val CHAT_MEDIA_GUARD = "chat_media_guard"

  fun chatMediaGuard(context: Context): Boolean = prefs(context).getBoolean(CHAT_MEDIA_GUARD, true)

  fun setChatMediaGuard(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(CHAT_MEDIA_GUARD, on).apply()
  }
}
