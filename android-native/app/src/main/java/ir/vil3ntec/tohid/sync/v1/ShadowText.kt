package ir.vil3ntec.tohid.sync.v1

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import ir.vil3ntec.tohid.platform.identityMap

/**
 *  PERF-LEDGER — متنِ سایه (همان `JsonObject.toString()`) که هر ذخیره در prefs می‌نشاند، با رونوشتِ تکه‌های متنِ سایهٔ
 *  پیشین برای ردیف‌هایی که **همان شیء**‌اند (`docs/PERF-LEDGER-fa.md`).
 *
 *  ── چرا ──────────────────────────────────────────────────────────────
 *  سایه کلِ دفتر است و `toString` ِ تودرتوی kotlinx برای هر ردیف و هر فیلد رشتهٔ میانی می‌ساخت: دفترِ ۵۰هزار فاکتوری
 *  ۳ ثانیه روی JVM فقط برای همین، در هر فروش. ردیفِ دست‌نخورده همان شیءِ درختِ پیشین است (`LedgerTrees`)، پس متنش
 *  همان تکهٔ متنِ پیشین است — رونوشتِ نویسه‌ها، نه نوشتنِ دوباره.
 *
 *  ── چرا همان متن ─────────────────────────────────────────────────────
 *  نویسنده ([LedgerDiff.text]) وابسته به جا نیست: متنِ یک شاخه فقط تابعِ خودِ شاخه است. [spans] جای متنِ هر عنصرِ هر
 *  فهرستِ بالایی را در همان [text] نگه می‌دارد؛ عنصری که `===` ِ عنصرِ پیشین است همان تکه را می‌گیرد. هر ناهمخوانی ⇒
 *  نوشتنِ تازهٔ همان عنصر. `LedgerPerfEquivalenceTest` متن را نویسه‌به‌نویسه با `toString` برابر کرده است.
 */
internal class ShadowText private constructor(val text: String, val spans: Map<String, IntArray>) {

  companion object {
    private const val POSITIONAL_MISSES = 64

    // Reuse a loaded ledger only if every character of the seated shadow
    // matches its canonical encoding. No parse tree or duplicate large string.
    fun verify(text: String, tree: JsonObject): ShadowText? {
      val scratch = StringBuilder(1024)
      val keys = HashMap<String, String>()
      val spans = HashMap<String, IntArray>()
      var offset = 0
      fun accept(c: Char): Boolean = offset < text.length && text[offset++] == c
      fun consume(value: JsonElement): Boolean {
        scratch.clear()
        LedgerDiff.write(scratch, value, keys)
        if (scratch.length > text.length - offset) return false
        for (c in scratch) if (text[offset++] != c) return false
        return true
      }
      if (!accept('{')) return null
      for ((i, entry) in tree.entries.withIndex()) {
        if (i > 0 && !accept(',')) return null
        if (!consume(JsonPrimitive(entry.key)) || !accept(':')) return null
        val array = entry.value
        if (array is JsonArray) {
          if (!accept('[')) return null
          val indexes = IntArray(array.size * 2)
          for (j in array.indices) {
            if (j > 0 && !accept(',')) return null
            indexes[2 * j] = offset
            if (!consume(array[j])) return null
            indexes[2 * j + 1] = offset
          }
          if (!accept(']')) return null
          spans[entry.key] = indexes
        } else if (!consume(array)) return null
      }
      if (!accept('}') || offset != text.length) return null
      return ShadowText(text, spans)
    }

    /**
     *  @param prev متنِ سایهٔ پیشین با جای تکه‌هایش؛ [prevTree] همان درختی که [prev] از آن نوشته شد — هر دو یا هیچ
     */
    fun of(tree: JsonObject, prev: ShadowText? = null, prevTree: JsonObject? = null): ShadowText =
      of(tree, prev, prevTree, null)

    fun of(tree: JsonObject, prev: ShadowText?, prevTree: JsonObject?, reuse: Map<String, IntArray>?): ShadowText {
      val sb = StringBuilder((prev?.text?.length ?: 0) + 4096)
      val keys = HashMap<String, String>()
      val spans = HashMap<String, IntArray>()
      sb.append('{')
      var first = true
      for ((k, v) in tree) {
        if (!first) sb.append(',')
        first = false
        sb.append(keys.getOrPut(k) { JsonPrimitive(k).toString() })
        sb.append(':')
        if (v is JsonArray) {
          val old = if (prev != null) prevTree?.get(k) as? JsonArray else null
          spans[k] = array(sb, v, prev?.text, old, prev?.spans?.get(k), keys, reuse?.get(k))
        } else {
          LedgerDiff.write(sb, v, keys)
        }
      }
      sb.append('}')
      return ShadowText(sb.toString(), spans)
    }

    /** `[`، عنصرها با `,`، `]`؛ جای هر عنصر: `[شروع₀، پایان₀، شروع₁، …]` */
    private fun array(
      sb: StringBuilder,
      arr: JsonArray,
      oldText: String?,
      old: JsonArray?,
      oldSpan: IntArray?,
      keys: HashMap<String, String>,
      reuse: IntArray?,
    ): IntArray {
      val span = IntArray(arr.size * 2)
      val usable = oldText != null && old != null && oldSpan != null && oldSpan.size == old.size * 2
      var byElement: MutableMap<JsonElement, Int>? = null
      var misses = 0
      sb.append('[')
      for (i in arr.indices) {
        if (i > 0) sb.append(',')
        val start = sb.length
        var j = if (usable && reuse != null) reuse[i] else -1
        if (usable && reuse == null) {
          val e = arr[i]
          if (i < old!!.size && old[i] === e) {
            j = i
          } else {
            if (byElement == null && ++misses > POSITIONAL_MISSES) {
              byElement = identityMap<JsonElement, Int>(old.size).also { m -> for (k in old.indices) m[old[k]] = k }
            }
            j = byElement?.get(e) ?: -1
          }
        }
        if (j >= 0) sb.appendRange(oldText!!, oldSpan!![2 * j], oldSpan[2 * j + 1]) else LedgerDiff.write(sb, arr[i], keys)
        span[2 * i] = start
        span[2 * i + 1] = sb.length
      }
      sb.append(']')
      return span
    }
  }
}
