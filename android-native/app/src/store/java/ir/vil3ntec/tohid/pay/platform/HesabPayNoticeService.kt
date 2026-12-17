package ir.vil3ntec.tohid.pay.platform

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import ir.vil3ntec.tohid.pay.HesabPayHints

/**
 *  اعلانِ برنامهٔ حساب‌پی ⇐ پیشنهادِ «پول رسید» در صندوق (حالتِ سادهٔ «حساب‌پیِ دکان»؛ فقط اندروید).
 *
 *  - فقط با اجازهٔ «دسترسی به اعلان» که صاحب خودش در تنظیماتِ اندروید می‌دهد ([HesabPayNotice.openAccess]) و
 *    کلیدِ روشنِ همین دستگاه ([HesabPayNotice.hintOn])؛ وگرنه هیچ اعلانی خوانده نمی‌شود.
 *  - فقط اعلانِ بستهٔ برنامهٔ حساب‌پی ([HesabPayNotice.PACKAGES])؛ متن فقط در حافظه و فقط مبلغش به کار می‌رود.
 *  - ⛔ فقط پیشنهاد؛ هرگز فاکتور را نمی‌بندد. ⛔ پیامک نه (READ_SMS نه — سیاستِ Play).
 *  کامپیوتر: `desktop/…/pay/platform/HesabPayNoticeDesk.kt` (ندارد).
 */
class HesabPayNoticeService : NotificationListenerService() {
  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    val n = sbn ?: return
    if (n.packageName !in HesabPayNotice.PACKAGES) return
    if (!HesabPayNotice.hintOn(applicationContext)) return
    val extras = n.notification?.extras ?: return
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
    HesabPayHints.offer("$title $body", System.currentTimeMillis())
  }
}
