package ir.vil3ntec.tohid.sync.v1

import ir.vil3ntec.tohid.data.LedgerTables
import ir.vil3ntec.tohid.data.ShopData
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * A locally seated shadow was encoded directly from an immutable ShopData.
 * Match rows by ID and only omit identical instances. Pass the remaining
 * rows in original order to LedgerDiff, including deletes and model defaults.
 * Never trust positions alone or infer the baseline from the current disk.
 */
internal class LedgerChanges private constructor(
  val previous: JsonObject,
  val current: JsonObject,
  val positions: Map<String, IntArray>,
) {
  companion object {
    fun between(old: ShopData, data: ShopData, before: JsonObject, after: JsonObject): LedgerChanges? {
      val left = LinkedHashMap(before)
      val right = LinkedHashMap(after)
      val positions = HashMap<String, IntArray>()
      for (table in LedgerTables.ALL) {
        val a = before[table.key] as? JsonArray ?: return null
        val b = after[table.key] as? JsonArray ?: return null
        if (a.size != table.rows(old).size || b.size != table.rows(data).size) return null
        val kept = IntArray(b.size) { -1 }
        val removed = BooleanArray(a.size)
        if (!match(table, old, data, kept, removed)) return null
        positions[table.key] = kept
        left[table.key] = JsonArray(a.indices.mapNotNull { if (removed[it]) null else a[it] })
        right[table.key] = JsonArray(b.indices.mapNotNull { if (kept[it] >= 0) null else b[it] })
      }
      return LedgerChanges(JsonObject(left), JsonObject(right), positions)
    }

    // Duplicate identifiers need LedgerDiff's original last-wins treatment.
    private fun <T> match(table: LedgerTables.Table<T>, old: ShopData, data: ShopData,
                          kept: IntArray, removed: BooleanArray): Boolean {
      val a = table.rows(old)
      val b = table.rows(data)
      val ids = HashMap<String, Int>(a.size)
      for (i in a.indices) if (ids.put(table.id(a[i]), i) != null) return false
      for (i in b.indices) {
        val row = b[i]
        val j = ids.put(table.id(row), -1) ?: continue
        if (j < 0) return false
        if (a[j] === row) {
          removed[j] = true
          kept[i] = j
        }
      }
      return true
    }
  }
}
