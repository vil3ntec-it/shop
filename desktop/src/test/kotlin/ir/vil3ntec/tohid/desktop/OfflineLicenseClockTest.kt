package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.sync.LicenseTime
import ir.vil3ntec.tohid.sync.RunningTime
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineLicenseClockTest {
  @Test fun elapsedTimeWinsOverDateEditsAndOldGrants() {
    val anchor = LicenseTime(1_800_000_000_000L, 70_000, 14)
    val day = 86_400_000L
    for (skew in listOf(-365L, 0L, 365L)) {
      val tick = RunningTime(anchor.elapsed + 120 * day, 14, anchor.epoch + skew * day)
      val next = anchor.advance(tick, anchor.epoch - day)
      assertEquals(anchor.epoch + 120 * day, next.epoch)
      assertEquals(next, next.advance(tick, null))
    }
  }

  @Test fun rebootNeverRollsBackAndCountsNewBootOnlyOnce() {
    val previous = LicenseTime(1_800_000_000_000L, 80_000, 7)
    val next = previous.advance(RunningTime(100_000, 8), null)
    assertEquals(previous.epoch + 100_000, next.epoch)
    assertEquals(next.epoch + 500, next.advance(RunningTime(100_500, 8), null).epoch)
    assertEquals(next.epoch + 1000, next.advance(RunningTime(1000, 9, 1), null).epoch)
    assertEquals(next.epoch + 5000, next.advance(RunningTime(1, 9, next.epoch + 5000), null).epoch)
  }
}
