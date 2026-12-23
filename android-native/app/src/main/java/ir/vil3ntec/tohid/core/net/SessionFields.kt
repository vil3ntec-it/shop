package ir.vil3ntec.tohid.core.net

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Only encrypted storage may persist session values. The in-memory fallback
 * is shared by the process, including callers that recreate TokenStore.
 */
internal class SessionFields(
  private val read: ((String) -> Any?)? = null,
  private val persist: ((Map<String, Any?>, Boolean) -> Boolean)? = null,
  private val invalidateOnRestart: () -> Unit = {},
) {
  // On iOS synchronized() maps to the same global lock used during ledger writes.
  // Compose reads the session while rendering a change from that writer.
  private val lock = ReentrantLock()
  private val memory = mutableMapOf<String, Any>()
  private var invalidated = false

  private fun value(k: String): Any? = lock.withLock {
    if (read == null) memory[k] else read.invoke(k)
  }

  fun getString(k: String, fallback: String?) = value(k) as? String ?: fallback
  fun getLong(k: String, fallback: Long) = value(k) as? Long ?: fallback
  fun contains(k: String) = value(k) != null
  fun edit() = Change()

  inner class Change {
    private val changes = mutableMapOf<String, Any?>()
    fun putString(k: String, v: String?) = apply { changes[k] = v }
    fun putLong(k: String, v: Long) = apply { changes[k] = v }
    fun remove(k: String) = putString(k, null)
    fun apply() { save(false) }
    fun commit() = save(true)

    private fun save(sync: Boolean): Boolean = lock.withLock {
      if (persist != null) persist.invoke(changes, sync) else {
        // Do not resume a different account after a login/logout during a key outage.
        if (!invalidated) {
          invalidateOnRestart()
          invalidated = true
        }
        for ((k, v) in changes) if (v == null) memory.remove(k) else memory[k] = v
        true
      }
    }
  }
}

internal object SessionUpgrade {
  const val ACCESS = "access_token"
  const val REFRESH = "refresh_token"
  const val EXPIRES = "access_expires_at"
  const val STAFF_KEY = "staff_device_key"
  const val DONE = "encrypted_migration_v2"
  const val INVALIDATE = "invalidate_session_on_recovery"
  private val login = listOf(ACCESS, REFRESH, EXPIRES)
  private val keys = login + STAFF_KEY
  fun field(k: String) = k.substringBefore("@srv:")

  /** Never mix a refresh token from one login with the access token of another. */
  fun plan(secure: Map<String, *>, plain: Map<String, *>, legacy: Map<String, *>): Map<String, Any?> {
    val changes = mutableMapOf<String, Any?>()
    val scopes = (plain.keys + secure.keys).filter { field(it) in keys && "@srv:" in it }
      .map { it.substring(field(it).length) }.toSet() + ""
    for (suffix in scopes) {
      val from = when {
        plain[INVALIDATE] == true -> null
        login.any { secure.containsKey(it + suffix) } -> secure
        login.any { plain.containsKey(it + suffix) } -> plain
        suffix.isEmpty() && secure["legacy_migrated"] != true && plain["legacy_migrated"] != true -> legacy
        else -> null
      }
      if (from == null) {
        if (plain[INVALIDATE] == true) login.forEach { changes[it + suffix] = null }
      } else if (from !== secure) {
        for (key in login) {
          val value = from[key + suffix]
          if (if (key == EXPIRES) value is Long else value is String) changes[key + suffix] = value
        }
      }
      val staff = STAFF_KEY + suffix
      if (secure[staff] == null && plain[staff] is String) changes[staff] = plain[staff]
    }
    return changes
  }
}
