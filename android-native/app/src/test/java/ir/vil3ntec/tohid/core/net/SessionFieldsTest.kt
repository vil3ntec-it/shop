package ir.vil3ntec.tohid.core.net

import ir.vil3ntec.tohid.core.net.SessionUpgrade.ACCESS
import ir.vil3ntec.tohid.core.net.SessionUpgrade.REFRESH
import ir.vil3ntec.tohid.core.net.SessionUpgrade.STAFF_KEY
import org.junit.Assert.*
import org.junit.Test

class SessionFieldsTest {
  @Test fun keyUnavailableNeverPersistsSecrets() {
    var invalidations = 0
    val ram = SessionFields(invalidateOnRestart = { invalidations++ })
    assertNull(ram.getString(ACCESS, null))
    assertEquals(0, invalidations)
    ram.edit().putString(ACCESS, "a").putString(REFRESH, "b").putLong("until", 55L).apply()
    assertEquals("a", ram.getString(ACCESS, null))
    assertEquals(55L, ram.getLong("until", 0L))
    ram.edit().remove(ACCESS).remove(REFRESH).commit()
    assertFalse(ram.contains(ACCESS))
    assertEquals(1, invalidations)
    assertFalse(SessionFields().contains(REFRESH))
  }

  @Test fun noMixingAccountsOrServerScopes() {
    val old = mapOf(ACCESS to "old", REFRESH to "other", STAFF_KEY to "device",
      "$ACCESS@srv:test" to "separate", "random" to "ignored")
    val plan = SessionUpgrade.plan(mapOf(ACCESS to "new"), old, mapOf(ACCESS to "legacy"))
    assertEquals(mapOf(STAFF_KEY to "device", "$ACCESS@srv:test" to "separate"), plan)
    assertEquals(mapOf(ACCESS to "legacy"), SessionUpgrade.plan(emptyMap<String, Any>(),
      emptyMap<String, Any>(), mapOf(ACCESS to "legacy", "shop" to "ignored")))
  }

  @Test fun recoveryAfterVolatileLogoutCannotReviveAccess() {
    val old = mapOf(ACCESS to "stale", REFRESH to "other", "$ACCESS@srv:second" to "saved", STAFF_KEY to "device")
    val changes = SessionUpgrade.plan(old, mapOf(SessionUpgrade.INVALIDATE to true), old)
    val next = (old + changes).filterValues { it != null }
    assertEquals(mapOf(STAFF_KEY to "device"), next)
  }

  @Test fun failedWriteDoesNotBecomeReadableAsSaved() {
    val storage = SessionFields(read = { null }, persist = { _, _ -> false })
    assertFalse(storage.edit().putString(ACCESS, "a").commit())
    assertFalse(storage.contains(ACCESS))
  }
}
