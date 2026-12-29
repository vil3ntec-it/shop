package ir.vil3ntec.tohid.desktop

import android.content.SharedPreferences
import ir.vil3ntec.tohid.data.DiskWrite
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.util.concurrent.Executors

/**
 *  `SharedPreferences` روی دیسک — یک فایلِ JSON برای هر نام.
 *
 *  همان رفتارِ اندروید: خواندن از حافظه، `apply()` نوشتنِ پس‌زمینه و
 *  `commit()` نوشتنِ همان لحظه. نوشتن اتمی است (فایلِ موقت ⇒ جابه‌جایی)
 *  تا خاموش شدنِ ناگهانیِ کامپیوتر فایلِ نیمه‌نوشته جا نگذارد.
 *
 *  نوعِ هر مقدار کنارش نوشته می‌شود (`s`/`i`/`l`/`f`/`b`/`set`)، چون
 *  JSON میانِ Int و Long فرقی نمی‌گذارد و `getLong` روی مقدارِ Int در
 *  اندروید خطا می‌دهد — این‌جا هم همان قاعده.
 */
class DesktopPrefs(private val file: File) : SharedPreferences {

  private val map = LinkedHashMap<String, Any>()
  private val listeners = LinkedHashSet<SharedPreferences.OnSharedPreferenceChangeListener>()

  init { load() }

  @Synchronized override fun getString(key: String, defValue: String?) = map[key] as? String ?: defValue
  @Suppress("UNCHECKED_CAST")
  @Synchronized override fun getStringSet(key: String, defValues: Set<String>?) =
    (map[key] as? Set<String>)?.toSet() ?: defValues
  @Synchronized override fun getInt(key: String, defValue: Int) = map[key] as? Int ?: defValue
  @Synchronized override fun getLong(key: String, defValue: Long) = map[key] as? Long ?: defValue
  @Synchronized override fun getFloat(key: String, defValue: Float) = map[key] as? Float ?: defValue
  @Synchronized override fun getBoolean(key: String, defValue: Boolean) = map[key] as? Boolean ?: defValue
  @Synchronized override fun contains(key: String) = map.containsKey(key)
  override val all: Map<String, *> @Synchronized get() = LinkedHashMap(map)

  override fun edit(): SharedPreferences.Editor = Editor()

  override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
    synchronized(listeners) { listeners.add(listener) }
  }

  override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
    synchronized(listeners) { listeners.remove(listener) }
  }

  private inner class Editor : SharedPreferences.Editor {
    private val puts = LinkedHashMap<String, Any?>()
    private var wipe = false

    override fun putString(key: String, value: String?) = apply { puts[key] = value }
    override fun putStringSet(key: String, values: Set<String>?) = apply { puts[key] = values?.toSet() }
    override fun putInt(key: String, value: Int) = apply { puts[key] = value }
    override fun putLong(key: String, value: Long) = apply { puts[key] = value }
    override fun putFloat(key: String, value: Float) = apply { puts[key] = value }
    override fun putBoolean(key: String, value: Boolean) = apply { puts[key] = value }
    override fun remove(key: String) = apply { puts[key] = null }
    override fun clear() = apply { wipe = true }

    /**
     *  یکی کردن با نقشه و **در صف گذاشتنِ نوشتن، زیرِ همان قفل**.
     *
     *  ⚠️ F0-05: پیش‌تر `commit()` خودش همان‌جا می‌نوشت و `apply()`ِ قبلی‌ای
     *  که هنوز در صف بود **بعد از آن** متنِ کهنه‌تر را روی فایل می‌نشاند —
     *  سایهٔ همگام‌سازی پس از `commit` دوباره عقب می‌رفت. حالا هر دو از
     *  همان یک رشته و به همان ترتیبِ یکی‌شدن می‌نویسند.
     */
    private fun mergeAndQueue(): Pair<java.util.concurrent.Future<Boolean>, Set<String>> =
      synchronized(this@DesktopPrefs) {
        if (wipe) map.clear()
        for ((k, v) in puts) if (v == null) map.remove(k) else map[k] = v
        val text = encode()
        val done = try {
          writer.submit<Boolean> { write(text) }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
          //  برنامه در حالِ بسته شدن است و رشتهٔ نوشتن دیگر کار نمی‌گیرد
          java.util.concurrent.CompletableFuture.completedFuture(write(text))
        }
        done to puts.keys.toSet()
      }

    override fun commit(): Boolean {
      val (done, keys) = mergeAndQueue()
      val ok = runCatching { done.get() }.getOrDefault(false)
      notify(keys)
      return ok
    }

    override fun apply() {
      val (_, keys) = mergeAndQueue()
      notify(keys)
    }
  }

  private fun notify(keys: Set<String>) {
    val ls = synchronized(listeners) { listeners.toList() }
    if (ls.isEmpty()) return
    for (k in keys) for (l in ls) runCatching { l.onSharedPreferenceChanged(this, k) }
  }

  //  PERF-LEDGER: همان `toString()` ِ kotlinx نویسه‌به‌نویسه (`LedgerDiff.text`)، بی رونوشت‌های تودرتو — سایهٔ همگام‌سازی
  //  (کلِ دفتر) در همین فایل است و هر `apply`/`commit` همه را از نو می‌نویسد (`docs/PERF-LEDGER-fa.md`)
  private fun encode(): JsonObject = buildJsonObject {
    for ((k, v) in map) {
      put(k, buildJsonObject {
        when (v) {
          is String -> { put("t", "s"); put("v", v) }
          is Int -> { put("t", "i"); put("v", v) }
          is Long -> { put("t", "l"); put("v", v) }
          is Float -> { put("t", "f"); put("v", v) }
          is Boolean -> { put("t", "b"); put("v", v) }
          is Set<*> -> { put("t", "set"); put("v", JsonArray(v.map { JsonPrimitive(it.toString()) })) }
        }
      })
    }
  }

  private val lock = Any()

  /**
   *  ⛔ DATA-SAFETY: فایلِ کناری **`fsync`** می‌شود و نسخهٔ پیشین (`.bak`) پیش از جابه‌جایی می‌ماند. پیش‌تر
   *  کناری بی `fsync` جابه‌جا می‌شد: قطعِ برق پس از جابه‌جایی فایلِ صفربایتی یا نیمه جا می‌گذاشت، [load]
   *  آن را بی‌صدا «هیچ تنظیمی» می‌خواند و نخستین `apply` رویش می‌نوشت — سایه و cursor ِ همگام‌سازی، حساب و
   *  همهٔ تنظیم‌های دکان با هم می‌رفتند.
   *
   *  ⛔ همان `DiskWrite` ِ دفتر (F0-01)، نه جابه‌جاییِ جدا: روی ویندوز قفلِ لحظه‌ایِ ضدویروس با چند دورِ درنگ،
   *  دیسکِ بی پیوندِ سخت با رونوشتِ `.bak`، و `fsync` ِ پوشه که ویندوز نمی‌دهد بی خطا (`WindowsDiskFaultsTest`).
   */
  // Snapshot the typed values before queuing, then escape large strings in
  // bounded pieces on the writer thread. Keep fsync, backup and atomic rename.
  private fun write(tree: JsonObject): Boolean = synchronized(lock) {
    if (tree.values.any { ((it.jsonObject["v"] as? JsonPrimitive)?.content?.length ?: 0) > 65536 }) {
      return@synchronized runCatching {
        DiskWrite.streamKeeping(file, backup) { stream ->
          val out = stream.bufferedWriter(Charsets.UTF_8)
          out.write("{")
          for ((i, entry) in tree.entries.withIndex()) {
            if (i > 0) out.write(",")
            out.write(JsonPrimitive(entry.key).toString())
            out.write(":")
            val obj = entry.value.jsonObject
            val value = obj["v"] as? JsonPrimitive
            if (value == null || !value.isString || value.content.length <= 65536) {
              out.write(obj.toString())
              continue
            }
            out.write("{\"t\":\"s\",\"v\":\"")
            val text = value.content
            var from = 0
            while (from < text.length) {
              var end = minOf(text.length - from, 32768) + from
              if (end < text.length && text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()) end--
              val quoted = JsonPrimitive(text.substring(from, end)).toString()
              out.write(quoted, 1, quoted.length - 2)
              from = end
            }
            out.write("\"}")
          }
          out.write("}")
          out.flush()
        }
      }.isSuccess
    }
    val bytes = ir.vil3ntec.tohid.sync.v1.LedgerDiff.text(tree).toByteArray(Charsets.UTF_8)
    // A repeated small commit can reuse both durable copies. Check the actual files on
    // the serialized writer so a failed write, missing backup, or external change is repaired.
    if (bytes.size <= 32 * 1024 && listOf(file, backup).all { copy ->
        copy.isFile && copy.length() == bytes.size.toLong() &&
          runCatching { copy.readBytes().contentEquals(bytes) }.getOrDefault(false)
      }) return@synchronized true
    runCatching { DiskWrite.bytesKeeping(file, bytes, backup) }.isSuccess
  }

  /** نسخهٔ پیشینِ همین فایل — [write] می‌گذارد، [load] اگر اصل خراب بود می‌خواند */
  private val backup: File get() = File(file.parentFile, file.name + ".bak")

  /**
   *  ⛔ DATA-SAFETY: فایلِ خراب دیگر «هیچ تنظیمی» نیست: کنار گذاشته می‌شود (`.corrupt-<زمان>`، پاک نه) و
   *  نسخهٔ پیشین ([backup]) یا فایلِ کناریِ کامل (`.tmp`) جایش خوانده می‌شود.
   */
  private fun load() {
    val root = parse(file) ?: run {
      if (!file.isFile && !backup.isFile) return
      val alt = parse(File(file.parentFile, file.name + ".tmp")) ?: parse(backup)
      if (file.isFile) runCatching { file.copyTo(File(file.parentFile, "${file.name}.corrupt-${System.currentTimeMillis()}")) }
      alt ?: return
    }
    for ((k, e) in root) {
      val o = e as? JsonObject ?: continue
      val t = o["t"]?.jsonPrimitive?.contentOrNull
      val v = o["v"] ?: continue
      val value: Any? = runCatching {
        when (t) {
          "s" -> v.jsonPrimitive.content
          "i" -> v.jsonPrimitive.content.toInt()
          "l" -> v.jsonPrimitive.content.toLong()
          "f" -> v.jsonPrimitive.content.toFloat()
          "b" -> v.jsonPrimitive.booleanOrNull
          "set" -> (v as JsonArray).map { it.jsonPrimitive.content }.toSet()
          else -> null
        }
      }.getOrNull()
      if (value != null) map[k] = value
    }
  }

  @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
  private fun parse(f: File): JsonObject? =
    if (!f.isFile || f.length() == 0L) null
    else try {
      if (f.length() < 1024L * 1024) Json.parseToJsonElement(f.readText(Charsets.UTF_8)).jsonObject
      else readShadow(f) ?: f.inputStream().buffered(65536).use { Json.decodeFromStream(JsonObject.serializer(), it) }
    } catch (_: Exception) {
      // Resource exhaustion is not evidence of corruption. Never silently
      // replace valid preferences with the previous cursor on a VM error.
      null
    }

  // The stream decoder can double a very large quoted string in memory.
  // For the compact sync envelope, decode complete JSON string fragments
  // into one pre-sized builder. Keep the normal parser for other layouts.
  private fun readShadow(f: File): JsonObject? {
    val size = f.length()
    if (size > Int.MAX_VALUE || !f.name.startsWith("tohid-sync-v1.json")) return null
    f.bufferedReader(Charsets.UTF_8, 65536).use { reader ->
      val buf = CharArray(65536)
      var n = reader.read(buf)
      if (n <= 0) return null
      val start = String(buf, 0, n)
      val field = Regex("\"([a-f0-9]{32}\\.shadow)\":\\{\"t\":\"s\",\"v\":\"").find(start) ?: return null
      val key = field.groupValues[1]
      var from = field.range.last + 1
      val prefix = start.substring(0, from)
      val value = StringBuilder(size.toInt())
      while (true) {
        var i = from
        while (i < n && buf[i] != '"') {
          if (buf[i] == '\\') {
            if (i + 1 == n) break
            val length = if (buf[i + 1] == 'u') 6 else 2
            if (i + length > n) break
            i += length
          } else i++
        }
        if (i > from) {
          val fragment = "\"" + String(buf, from, i - from) + "\""
          value.append(Json.parseToJsonElement(fragment).jsonPrimitive.content)
        }
        if (i < n && buf[i] == '"') {
          val rest = n - i
          buf.copyInto(buf, 0, i, n)
          var count = rest
          while (count < buf.size) {
            val read = reader.read(buf, count, buf.size - count)
            if (read < 0) break
            count += read
          }
          if (count == buf.size || count < 2 || buf[1] != '}') return null
          val suffix = String(buf, 0, count)
          if (key in suffix) return null
          val root = Json.parseToJsonElement(prefix + suffix).jsonObject
          val envelope = root[key] as? JsonObject ?: return null
          if (envelope["v"] != JsonPrimitive("") || envelope["t"] != JsonPrimitive("s")) return null
          val full = JsonObject(envelope + ("v" to JsonPrimitive(value.toString())))
          return JsonObject(root + (key to full))
        }
        buf.copyInto(buf, 0, i, n)
        n -= i
        val read = reader.read(buf, n, buf.size - n)
        if (read < 0) return null
        n += read
        from = 0
      }
    }
  }

  private companion object {
    /** یک رشته برای همهٔ نوشتن‌ها — ترتیبِ `apply`ها حفظ می‌شود */
    val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "prefs-writer").apply { isDaemon = true } }

    init {
      //  بستنِ برنامه نباید `apply()`ِ در صف را گم کند
      Runtime.getRuntime().addShutdownHook(Thread {
        writer.shutdown()
        runCatching { writer.awaitTermination(3, java.util.concurrent.TimeUnit.SECONDS) }
      })
    }
  }
}
