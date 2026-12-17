package ir.vil3ntec.tohid.core.net

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import ir.vil3ntec.tohid.core.net.SessionUpgrade.ACCESS
import ir.vil3ntec.tohid.core.net.SessionUpgrade.EXPIRES
import ir.vil3ntec.tohid.core.net.SessionUpgrade.REFRESH
import ir.vil3ntec.tohid.core.net.SessionUpgrade.STAFF_KEY

/** Encrypted on disk. If the device key is unavailable, use a process-only session. */
class TokenStore(context: Context) : TokenStorage {
  private val prefs = open(context.applicationContext)

  override var accessToken: String?
    get() = prefs.getString(ACCESS, null)?.takeIf { it.isNotBlank() }
    set(value) {
      prefs.edit().putString(ACCESS, value).apply()
      SessionChanges.notifyChanged()
    }

  override var refreshToken: String?
    get() = prefs.getString(REFRESH, null)?.takeIf { it.isNotBlank() }
    set(value) = prefs.edit().putString(REFRESH, value).apply()

  /** ساعتی که توکنِ دسترسی می‌میرد — برای تازه کردنِ پیش‌دستانه */
  override var accessExpiresAt: Long
    get() = prefs.getLong(EXPIRES, 0)
    set(value) = prefs.edit().putLong(EXPIRES, value).apply()

  override val signedIn: Boolean get() = accessToken != null

  /** رازِ دستگاهِ شاگرد — همین پروندهٔ رمزشده (Keystore)، بیرون از پشتیبان (`backup_rules`)؛ `clear()` نگهش می‌دارد */
  override var staffDeviceKey: String?
    get() = prefs.getString(STAFF_KEY, null)?.takeIf { it.isNotBlank() }
    set(value) {
      val e = prefs.edit()
      if (value.isNullOrBlank()) e.remove(STAFF_KEY) else e.putString(STAFF_KEY, value)
      e.apply()
    }

  override fun save(access: String?, refresh: String?, expiresAt: Long) {
    val editor = prefs.edit()
    editor.putString(ACCESS, access)
    //  سرور در پاسخِ تازه‌سازی، توکنِ تازه‌سازی را دوباره نمی‌فرستد؛
    //  نبودنش یعنی «عوض نشده»، نه «پاک کن»
    if (refresh != null) editor.putString(REFRESH, refresh)
    if (expiresAt > 0) editor.putLong(EXPIRES, expiresAt)
    editor.apply()
    SessionChanges.notifyChanged()
  }

  override fun clear() {
    prefs.edit().remove(ACCESS).remove(REFRESH).remove(EXPIRES).apply()
    SessionChanges.notifyChanged()
  }

  /**
   *  نشستِ هر سرور جداست (پرچمِ `app.multi_server`): هنگامِ رفتن به سرورِ دیگر نشستِ این سرور زیرِ نامِ
   *  دامنه‌اش (`DataPartition.scope`؛ خالی = سرورِ پیش‌فرض) در همین حافظهٔ رمزشده بایگانی می‌شود و نشستِ
   *  آن سرور سرِ جایش می‌نشیند. توکنِ یک سرور هرگز به سرورِ دیگر فرستاده نمی‌شود.
   */
  fun stashTo(scope: String) {
    val tag = "@srv:" + scope.ifEmpty { "default" }
    val e = prefs.edit()
    for (k in listOf(ACCESS, REFRESH, STAFF_KEY)) {
      val v = prefs.getString(k, null)
      if (v != null) e.putString(k + tag, v) else e.remove(k + tag)
    }
    if (prefs.contains(EXPIRES)) e.putLong(EXPIRES + tag, prefs.getLong(EXPIRES, 0)) else e.remove(EXPIRES + tag)
    e.remove(ACCESS).remove(REFRESH).remove(EXPIRES).remove(STAFF_KEY).commit()
    SessionChanges.notifyChanged()
  }

  /** نشستِ بایگانی‌شدهٔ یک سرور — نبود ⇒ بی نشست (ورودِ تازه) */
  fun openFrom(scope: String) {
    val tag = "@srv:" + scope.ifEmpty { "default" }
    val e = prefs.edit().remove(ACCESS).remove(REFRESH).remove(EXPIRES).remove(STAFF_KEY)
    for (k in listOf(ACCESS, REFRESH, STAFF_KEY)) prefs.getString(k + tag, null)?.let { e.putString(k, it) }
    if (prefs.contains(EXPIRES + tag)) e.putLong(EXPIRES, prefs.getLong(EXPIRES + tag, 0))
    e.remove(ACCESS + tag).remove(REFRESH + tag).remove(EXPIRES + tag).remove(STAFF_KEY + tag).commit()
    SessionChanges.notifyChanged()
  }

  private companion object {
    private const val SECURE_FILE = "tohid-session-secure"
    private const val OLD_FALLBACK = "tohid-session"
    private const val LEGACY_FILE = "tohid-sync"
    private class OpenFile(val application: Context, val fields: SessionFields)
    @Volatile private var opened: OpenFile? = null

    fun open(app: Context): SessionFields {
      opened?.takeIf { it.application === app }?.let { return it.fields }
      return synchronized(this) {
        opened?.takeIf { it.application === app }?.fields ?: run {
          val fields = try {
            encryptedFields(app)
          } catch (_: Exception) {
            SessionFields(invalidateOnRestart = {
              // A flag only, never an access token, refresh token or device secret.
              check(app.getSharedPreferences(OLD_FALLBACK, Context.MODE_PRIVATE)
                .edit().putBoolean(SessionUpgrade.INVALIDATE, true).commit())
            })
          }
          opened = OpenFile(app, fields)
          fields
        }
      }
    }

    private fun encryptedFields(app: Context): SessionFields {
      val secure = EncryptedSharedPreferences.create(
        SECURE_FILE, MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC), app,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
      )
      upgrade(app, secure)
      return SessionFields(
        read = { k ->
          if (SessionUpgrade.field(k) == EXPIRES) {
            if (secure.contains(k)) secure.getLong(k, 0L) else null
          } else secure.getString(k, null)
        },
        persist = { values, sync ->
          val edit = write(secure, values)
          if (sync) edit.commit() else { edit.apply(); true }
        },
      )
    }

    private fun write(secure: SharedPreferences, values: Map<String, Any?>): SharedPreferences.Editor {
      val edit = secure.edit()
      for ((k, v) in values) when (v) {
        null -> edit.remove(k)
        is String -> edit.putString(k, v)
        is Long -> edit.putLong(k, v)
        else -> error("Unsupported session field")
      }
      return edit
    }

    private fun upgrade(app: Context, secure: SharedPreferences) {
      val plain = app.getSharedPreferences(OLD_FALLBACK, Context.MODE_PRIVATE)
      val legacy = app.getSharedPreferences(LEGACY_FILE, Context.MODE_PRIVATE)
      val done = secure.getBoolean(SessionUpgrade.DONE, false)
      val reset = plain.getBoolean(SessionUpgrade.INVALIDATE, false)
      if (!done || reset) {
        val changes = SessionUpgrade.plan(secure.all, plain.all, legacy.all)
        // A failed commit must leave the old files intact for a later retry.
        check(write(secure, changes).putBoolean(SessionUpgrade.DONE, true).commit())
      }
      // Retrying cleanup is safe even if the process stopped after the encrypted commit.
      if (plain.all.isNotEmpty()) plain.edit().clear().commit()
      if (legacy.contains(ACCESS) || legacy.contains(REFRESH)) {
        legacy.edit().remove(ACCESS).remove(REFRESH).commit()
      }
    }
  }
}
