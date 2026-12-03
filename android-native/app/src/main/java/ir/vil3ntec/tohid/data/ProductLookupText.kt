package ir.vil3ntec.tohid.data

/** An ASCII digit run is invariant under case folding. Reject a missing run before comparing
 * long serials, SKUs, IMEIs or descriptions character by character. */
internal class ProductLookupText(val term: String) {
  private val digits = term.takeLastWhile { it in '0'..'9' }.takeIf { it.length >= 3 }

  fun inText(value: String?): Boolean {
    if (value == null || value.length < term.length) return false
    if (digits != null) {
      if (!value.contains(digits)) return false
      if (digits.length == term.length) return true
    }
    return value.contains(term, ignoreCase = true)
  }

  fun inAttributes(p: Product): Boolean = inText(p.sku) || inText(p.brand) ||
    p.keywords.orEmpty().any(::inText) || inText(p.shelf)
}
