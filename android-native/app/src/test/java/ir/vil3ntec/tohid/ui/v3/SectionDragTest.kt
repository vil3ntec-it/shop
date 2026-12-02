package ir.vil3ntec.tohid.ui.v3

import org.junit.Assert.assertEquals
import org.junit.Test

class SectionDragTest {
  private val slots = listOf(SectionSlot("a", 0, 60), SectionSlot("b", 68, 80), SectionSlot("c", 156, 40))
  private val drag = SectionDrag(slots, 1, fingerStart = 260f, scrollStart = 100)

  @Test fun crossingHalfThePreviousCardOpensItsSlot() {
    assertEquals(1, drag.copy(finger = 225f).target(100))
    val above = drag.copy(finger = 220f)
    assertEquals(0, above.target(100))
    assertEquals(88f, above.translation(0, 8, 100), 0f)
    assertEquals(-40f, above.translation(1, 8, 100), 0f)
    assertEquals(0f, above.translation(2, 8, 100), 0f)
  }

  @Test fun edgeScrollMovesTheDropTargetUnderAStationaryFinger() {
    assertEquals(2, drag.target(134))
    assertEquals(-88f, drag.translation(2, 8, 134), 0f)
    assertEquals(48f, drag.distance(999), 0f)
    assertEquals(-68f, drag.distance(0), 0f)
  }

  @Test fun returningToTheStartingSlotClearsTheGap() {
    assertEquals(1, drag.target(100))
    for (i in slots.indices) assertEquals(0f, drag.translation(i, 8, 100), 0f)
  }
}
