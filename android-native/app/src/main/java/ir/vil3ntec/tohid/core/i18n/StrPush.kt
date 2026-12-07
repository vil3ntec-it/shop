package ir.vil3ntec.tohid.core.i18n

/**
 *  پوشِ گوشی (Firebase، تصمیمِ O-01) — «تنظیمات» ← «سفارشِ آنلاین» و اعلان‌هایی که خودِ برنامه از پیامِ سرور می‌سازد
 *  (`data/push/FcmPushAndroid.kt`). جدا از `StrOrderFlow` تا آن زیرِ سقفِ اندازه بماند.
 */
@Suppress("unused")
object StrPush {

  // ── یک خط برای هر حالِ `PushPolicy.State` (نگاشت در `OnlineOrdersSettingsAndroid.pushLine`) ──
  val active: String get() = t(
    "اعلانِ گوشی روشن است: برنامه بسته هم باشد، سفارشِ تازه، پرداخت و لغوِ مشتری خبر داده می‌شود.",
    "Phone notifications are on: even with the app closed, new orders, payments and customer cancellations ring on this phone.",
    "د تلیفون خبرتیا فعاله ده: که برنامه تړلې هم وي، نوی فرمایش، تادیه او د پېرودونکي لغوه پر تلیفون خبر ورکول کېږي.",
  )
  val notBundled: String get() = t(
    "برای دیدن سفارش‌های تازه در این نسخه، بخش سفارش‌ها را باز کنید.",
    "Open Orders to check for new orders in this version.",
    "په دې نسخه کې د نویو فرمایشونو د لیدلو لپاره د فرمایشونو برخه پرانیزئ.",
  )
  val flagOff: String get() = t(
    "برای دیدن سفارش‌های تازهٔ این دکان، بخش سفارش‌ها را باز کنید.",
    "Open Orders to check for new orders for this shop.",
    "د دې دوکان د نویو فرمایشونو د لیدلو لپاره د فرمایشونو برخه پرانیزئ.",
  )
  val serverOff: String get() = t(
    "اعلان‌ها فعلاً در دسترس نیستند. سفارش‌های تازه را در بخش سفارش‌ها ببینید.",
    "Notifications are temporarily unavailable. Check Orders for new orders.",
    "خبرتیاوې اوس نه رسېږي. نوي فرمایشونه د فرمایشونو په برخه کې وګورئ.",
  )
  val noToken: String get() = t(
    "این گوشی برای اعلان ثبت نشد؛ «خدماتِ Google Play» روشن و به‌روز باشد و اینترنت وصل.",
    "This phone couldn't register for notifications; make sure Google Play services are on and up to date, and you're online.",
    "دا تلیفون د خبرتیا لپاره ثبت نه شو؛ «Google Play خدمتونه» دې فعال او تازه وي او انټرنېټ دې وصل وي.",
  )

  val allowNotifications: String get() = t("اجازهٔ اعلان", "Allow notifications", "د خبرتیا اجازه")
  val allowNotificationsHelp: String get() = t(
    "بی این اجازه، سفارشِ تازه زنگ نمی‌زند — نه با برنامهٔ باز، نه بسته.",
    "Without this permission new orders don't ring — whether the app is open or closed.",
    "بې دې اجازې نوی فرمایش زنګ نه وهي — نه پرانیستې برنامه، نه تړلې.",
  )

  // ── نامِ کانال‌های اعلانِ اندروید (تنظیماتِ گوشی ← اعلان‌های این برنامه؛ شناسه‌ها همان `message.channel` ِ سرور) ──
  val channelOrders: String get() = t("سفارش‌های آنلاین", "Online orders", "آنلاین فرمایشونه")
  val channelEvents: String get() = t("خبرهای دکان", "Shop alerts", "د دوکان خبرونه")
  val channelNotice: String get() = t("خبرهای سامانه", "Announcements", "د سامانې خبرونه")
  val channelAlerts: String get() = t("هشدارهای مهم", "Important alerts", "مهم خبرداری")
  val channelSupport: String get() = t("پشتیبانی", "Support", "ملاتړ")
}
