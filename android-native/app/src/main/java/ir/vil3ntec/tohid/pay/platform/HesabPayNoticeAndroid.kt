package ir.vil3ntec.tohid.pay.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import ir.vil3ntec.tohid.BuildConfig
import ir.vil3ntec.tohid.pay.HesabPayHints

object HesabPayNotice {
  // Only the store release includes the optional listener and its manifest entry.
  val SUPPORTED = !BuildConfig.PREVIEW && !BuildConfig.DEBUG &&
    (BuildConfig.STORE == "play" || BuildConfig.STORE == "bazaar")
  private const val PREFS = "tohid-hesabpay"
  private const val KEY = "notice_hint"

  /** پیشنهاد از اعلان روشن است؟ تنظیمِ همین دستگاه، پیش‌فرض خاموش (دستهٔ B) */
  fun hintOn(context: Context): Boolean =
    SUPPORTED && runCatching { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false) }.getOrDefault(false)

  fun setHintOn(context: Context, on: Boolean) {
    if (!SUPPORTED) return
    runCatching { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply() }
    if (!on) HesabPayHints.consume()
  }

  /** TODO(hesabpay-sandbox): نامِ بستهٔ برنامهٔ حساب‌پی روی Play تأیید نشده */
  val PACKAGES: Set<String> = setOf("com.hesab.hesabpay", "com.hesabpay.app", "af.hesab.pay")

  /** اجازهٔ «دسترسی به اعلان» برای همین برنامه داده شده؟ */
  fun granted(context: Context): Boolean = SUPPORTED && runCatching {
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
    val me = ComponentName(context.packageName, "ir.vil3ntec.tohid.pay.platform.HesabPayNoticeService")
    flat.split(':').any { ComponentName.unflattenFromString(it) == me }
  }.getOrDefault(false)

  /** صفحهٔ «دسترسی به اعلان» ِ اندروید — صاحب خودش روشن می‌کند */
  fun openAccess(context: Context) {
    if (!SUPPORTED) return
    runCatching {
      context.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
  }
}
