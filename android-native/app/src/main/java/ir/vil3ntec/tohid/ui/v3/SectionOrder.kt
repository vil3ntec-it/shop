package ir.vil3ntec.tohid.ui.v3

internal object SectionOrder {
  fun visible(saved: List<String>, available: List<String>): List<String> =
    (saved.filter { it in available } + available).distinct()

  /** Keep the positions of temporarily hidden routes when editing the visible list. */
  fun move(saved: List<String>, available: List<String>, id: String, target: Int): List<String> {
    val ordered = visible(saved, available).toMutableList()
    if (target !in ordered.indices || !ordered.remove(id)) return saved
    ordered.add(target, id)
    val replacements = ordered.iterator()
    return (saved + available).distinct().map { if (it in available) replacements.next() else it }
  }
}
