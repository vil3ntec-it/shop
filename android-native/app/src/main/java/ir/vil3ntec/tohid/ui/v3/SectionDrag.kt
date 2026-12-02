package ir.vil3ntec.tohid.ui.v3

/** Snapshot of measured sibling rows. Coordinates are local to their column. */
internal data class SectionSlot(val id: String, val top: Int, val height: Int) {
  val bottom get() = top + height
  val middle get() = top + height / 2f
}

internal data class SectionDrag(
  val slots: List<SectionSlot>,
  val from: Int,
  val fingerStart: Float,
  val scrollStart: Int,
  val finger: Float = fingerStart,
) {
  val item get() = slots[from]
  fun distance(scroll: Int): Float = (finger - fingerStart + scroll - scrollStart)
    .coerceIn((slots.first().top - item.top).toFloat(), (slots.last().bottom - item.bottom).toFloat())

  fun target(scroll: Int): Int {
    val delta = distance(scroll)
    return when {
      delta > 0 -> (from + 1..slots.lastIndex).lastOrNull { item.bottom + delta >= slots[it].middle } ?: from
      delta < 0 -> (0 until from).firstOrNull { item.top + delta <= slots[it].middle } ?: from
      else -> from
    }
  }

  fun translation(index: Int, gap: Int, scroll: Int): Float {
    val to = target(scroll)
    return when {
      index == from -> distance(scroll)
      index in (from + 1)..to -> -(item.height + gap).toFloat()
      index in to until from -> (item.height + gap).toFloat()
      else -> 0f
    }
  }
}
