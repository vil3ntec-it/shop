package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.sync.LicenseGuard
import ir.vil3ntec.tohid.sync.SyncStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineLicenseClockTest {
  @Test fun anObservedExpirySurvivesSmallAndLargeClockCorrections() {
    val ctx = DesktopContext
    val prefs = ctx.getSharedPreferences("tohid-sync", 0)
    val saved = prefs.getLong("clock_seen", 0)
    try {
      val afterExpiry = maxOf(saved, System.currentTimeMillis()) + 60_000
      val first = SyncStore(ctx)
      assertEquals(afterExpiry, first.advanceLicenseClock(afterExpiry))
      val reopened = SyncStore(ctx)
      assertEquals(afterExpiry, reopened.advanceLicenseClock(afterExpiry - 1))
      assertEquals(afterExpiry, reopened.advanceLicenseClock(afterExpiry - 86_400_001))
      assertTrue(LicenseGuard.trustedNow(reopened) >= afterExpiry)
      assertEquals(afterExpiry + 1, reopened.advanceLicenseClock(afterExpiry + 1))
    } finally {
      prefs.edit().putLong("clock_seen", saved).commit()
    }
  }
}
