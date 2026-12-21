package ir.vil3ntec.tohid.desktop

import org.junit.Assert.*
import org.junit.Test

class TillMathTest {
  @Test fun exactDecimalInputAndPrecedence() {
    fun result(s: String) = TillMath.evaluate(s)?.toPlainString()
    assertEquals("0.3", result("0.1+0.2"))
    assertEquals("3", result("۱٫۲۵ + ١٫٧٥"))
    assertEquals("395", result("۳ × ۱۳۵ - ۲۰ / ۲"))
    assertEquals("-3", result("-7+2*2"))
    assertEquals("0.5", result("1÷2"))
    for (bad in listOf("", " ", "1/0", "2*", "2.5.1", "1 2", "1,500", "1e8", "3+abc", "3".repeat(80))) {
      assertNull(bad, result(bad))
    }
    assertNull(TillMath.positive(TillMath.evaluate("0.0001"), 3))
    assertNull(TillMath.positive(TillMath.evaluate("-1"), 3))
    assertNull(TillMath.positive(TillMath.evaluate("2.1"), 0))
  }
}
