package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.sync.v1.SyncStateV1
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OfflineSyncReminderTest {
  private val day = 86_400_000L
  private val start = 1_750_000_000_000L

  @Test fun reminderAtFourteenDaysAndNotBefore() {
    assertEquals(14 * day, SyncStateV1.reminderDelay(start, start - day))
    assertEquals(1L, SyncStateV1.reminderDelay(start, start + 14 * day - 1))
    assertEquals(0L, SyncStateV1.reminderDelay(start, start + 14 * day))
    assertEquals(0L, SyncStateV1.reminderDelay(start, start + 120 * day))
  }

  @Test fun firstUseAndDismissalSurviveReopeningUntilAnAcknowledgedSync() {
    val prefix = "reminder-" + java.util.UUID.randomUUID()
    fun state(id: String = "one") = SyncStateV1(DesktopContext, prefix + id)
    assertEquals(start, state().reminderSince(0, start))
    assertEquals(start, state().reminderSince(0, start + 14 * day))
    state().reminderShown(start)
    assertNull(state().reminderSince(0, start + 30 * day))
    assertEquals(start, state("two").reminderSince(start, start + 30 * day))
    val ok = start + 31 * day
    assertEquals(ok, state().reminderSince(ok, ok))
    state().reminderShown(ok)
    assertNull(state().reminderSince(ok, ok + 20 * day))
    assertEquals(ok + 21 * day, state().reminderSince(ok + 21 * day, ok + 21 * day))
  }
}
