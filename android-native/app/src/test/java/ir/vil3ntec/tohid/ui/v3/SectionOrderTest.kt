package ir.vil3ntec.tohid.ui.v3

import org.junit.Assert.assertEquals
import org.junit.Test

class SectionOrderTest {
  private val defaults = listOf("buy", "expiry", "sold", "idle")

  @Test fun moveFirstLastAndOnePosition() {
    val first = SectionOrder.move(emptyList(), defaults, "sold", 0)
    assertEquals(listOf("sold", "buy", "expiry", "idle"), first)
    val last = SectionOrder.move(first, defaults, "sold", 3)
    assertEquals(listOf("buy", "expiry", "idle", "sold"), last)
    assertEquals(defaults, SectionOrder.move(last, defaults, "sold", 2))
  }

  @Test fun hiddenRoutesKeepTheirSlotAndNewRoutesAppearOnce() {
    val available = listOf("buy", "sold", "idle", "new")
    val saved = SectionOrder.move(defaults, available, "new", 0)
    assertEquals(listOf("new", "buy", "sold", "idle"), SectionOrder.visible(saved, available))
    assertEquals(listOf("new", "expiry", "buy", "sold", "idle"), SectionOrder.visible(saved, defaults + "new"))
    assertEquals(available, SectionOrder.visible(listOf("stale", "buy", "buy"), available))
  }

  @Test fun ignoresInvalidMoves() {
    assertEquals(defaults, SectionOrder.move(defaults, defaults, "no-such-section", 0))
    assertEquals(defaults, SectionOrder.move(defaults, defaults, "sold", 5))
  }
}
