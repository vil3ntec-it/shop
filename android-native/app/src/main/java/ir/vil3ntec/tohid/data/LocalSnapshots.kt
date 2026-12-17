package ir.vil3ntec.tohid.data

import android.annotation.SuppressLint
import android.os.Build
import ir.vil3ntec.tohid.core.backup.BackupRetention
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

/**
 *  نسخه‌های خودکارِ دفتر روی خودِ دستگاه — کارِ فایل‌ها، جدا از زمان‌بندی
 *  (`AutoBackup`) تا بی WorkManager آزموده شود (`LocalSnapshotsTest`).
 *
 *  ── فقط اگر دفتر عوض شده (OPS-02: «هر ۱۵ تا ۳۰ دقیقه») ─────────────
 *  نسخهٔ تازه فقط وقتی ساخته می‌شود که دفتر با تازه‌ترین نسخه بایت‌به‌بایت
 *  فرق دارد. دکانِ بسته یا گوشیِ بی‌کار هر نیم ساعت فایلِ تکراری نمی‌سازد
 *  و نسخه‌های روزهای قبل را هم با نسخه‌های تکراری از فهرست بیرون نمی‌راند.
 *  ──────────────────────────────────────────────────────────────────
 *
 *  ── هرگز جلوی ثبتِ فروش را نمی‌گیرد ────────────────────────────────
 *  دفتر را `ShopStore` با «فایلِ کناری + جابه‌جاییِ اتمی» (`DiskWrite`)
 *  می‌نویسد. روی ویندوز اگر خوانندهٔ دیگری فایل را بی `FILE_SHARE_DELETE`
 *  باز کرده باشد، آن جابه‌جایی رد می‌شود — یعنی رونوشت‌گیریِ هم‌زمان
 *  می‌توانست ذخیرهٔ یک فروش را بشکند. پس این‌جا دفتر با `Files.newInputStream`
 *  خوانده می‌شود که روی ویندوز «حذف/جایگزینی» را هم اجازه می‌دهد؛ خواننده
 *  همان نسخهٔ قبلی را تا آخر می‌خواند و نویسنده منتظر نمی‌ماند. (اندرویدِ
 *  پیش از ۸ لینوکس است و این مشکل را اصلاً ندارد.) آزمونش روی ویندوزِ
 *  واقعی در `tohid-desktop.yml` ← `disk-windows` می‌دود.
 *  ──────────────────────────────────────────────────────────────────
 */
object LocalSnapshots {

  const val PREFIX = "auto-"
  const val SUFFIX = ".json"

  data class Snapshot(val file: File, val at: Long, val bytes: Long)

  private val lock = Any()

  // Two imports or a scheduled backup may land in the same second.
  private fun unusedTarget(dir: File, name: String): File {
    var file = File(dir, name)
    var n = 0
    while (file.exists()) file = File(dir, name.removeSuffix(SUFFIX) + "-" + (++n) + SUFFIX)
    return file
  }

  /** همهٔ نوشتن‌ها و هرس زیرِ یک قفل (رونوشتِ ساده، رمزدار، هرس) */
  private inline fun <T> guarded(block: () -> T): T = synchronized(lock) { block() }

  /** نسخه‌های موجود، تازه‌ترین اول (فایلِ نیمه‌کارهٔ `.tmp` نسخه نیست) */
  fun list(dir: File): List<Snapshot> =
    dir.listFiles().orEmpty()
      .filter { it.isFile && it.name.startsWith(PREFIX) && it.name.endsWith(SUFFIX) }
      .map { Snapshot(it, it.lastModified(), it.length()) }
      .sortedWith(compareByDescending<Snapshot> { it.at }.thenByDescending { it.file.name })

  /**
   *  رونوشتِ دفتر با نامِ `name`، اگر دفتر هست و با تازه‌ترین نسخه فرق دارد.
   *  نسخهٔ ساخته‌شده را برمی‌گرداند، یا null اگر کاری نبود.
   */
  fun takeIfChanged(ledger: File, dir: File, name: String, valid: (File) -> Boolean = { true }): File? = guarded {
    if (!ledger.exists() || ledger.length() == 0L) return null
    val newest = list(dir).firstOrNull()
    if (newest != null && same(ledger, newest.file)) return null
    //  ⛔ DATA-SAFETY: دفترِ خراب نسخهٔ خودکار نمی‌شود — نسخه‌های سالم را از «۶ آخر» بیرون نمی‌راند
    if (!valid(ledger)) return null
    val target = unusedTarget(dir, name)
    DiskWrite.stream(target) { out -> openShared(ledger).use { it.copyTo(out) } }
    if (!same(ledger, target)) {
      runCatching { target.delete() }
      throw IOException("snapshot did not verify")
    }
    target
  }

  /**
   *  OPS-02 — نسخهٔ **رمزدار** (`SnapshotSeal`): متنِ بازِ دفتر ([plain]) با متنِ بازِ تازه‌ترین نسخه ([open]) سنجیده
   *  می‌شود — بایت‌های رمزدار هر بار فرق دارند (nonce ِ تازه)، پس سنجشِ [same] این‌جا هر نیم ساعت نسخهٔ تکراری
   *  می‌ساخت و «۶ آخر» را از نسخه‌های سالم خالی می‌کرد. تازه‌ترین نسخه باز نشد (کلیدِ دیگر) ⇒ «عوض شده» (سوی امن:
   *  یک نسخهٔ بیشتر، نه کمتر).
   *
   *  نسخهٔ نوشته‌شده همان‌جا از روی دیسک باز و با [plain] سنجیده می‌شود؛ نخورد ⇒ پاک و پرتاب (صدازننده همان رونوشتِ
   *  خام را می‌گیرد). @return نسخهٔ تازه، یا `null` اگر دفتر عوض نشده
   */
  fun takeSealedIfChanged(
    plain: ByteArray,
    dir: File,
    name: String,
    seal: (ByteArray) -> ByteArray,
    open: (File) -> ByteArray,
  ): File? = guarded {
    if (plain.isEmpty()) return null
    val newest = list(dir).firstOrNull()
    if (newest != null && runCatching { open(newest.file) }.getOrNull()?.contentEquals(plain) == true) return null
    val target = unusedTarget(dir, name)
    DiskWrite.bytes(target, seal(plain))
    val back = runCatching { open(target) }.getOrNull()
    if (back == null || !back.contentEquals(plain)) {
      runCatching { target.delete() }
      throw IOException("sealed snapshot did not verify")
    }
    target
  }

  /** پاک کردنِ نسخه‌هایی که قاعدهٔ «۶ آخر + ۷ روزانه + ۴ هفتگی» نگه نمی‌دارد */
  fun prune(
    dir: File,
    utcOffsetMinutes: (Long) -> Int,
    policy: BackupRetention.Policy = BackupRetention.Policy(),
  ): Int = guarded {
    val all = list(dir)
    val keep = BackupRetention.keep(all.map { BackupRetention.Snap(it.file.name, it.at) }, utcOffsetMinutes, policy)
    all.count { it.file.name !in keep && runCatching { it.file.delete() }.getOrDefault(false) }
  }

  /** دو فایل بایت‌به‌بایت یکی‌اند؟ اول اندازه، بعد محتوا (بی خواندنِ همه در حافظه) */
  fun same(a: File, b: File): Boolean {
    if (a.length() != b.length()) return false
    return try {
      openShared(a).use { x -> openShared(b).use { y -> equal(x, y) } }
    } catch (e: IOException) {
      false
    }
  }

  private fun equal(x: InputStream, y: InputStream): Boolean {
    val bx = ByteArray(64 * 1024)
    val by = ByteArray(64 * 1024)
    while (true) {
      val n = fill(x, bx)
      val m = fill(y, by)
      if (n != m) return false
      if (n == 0) return true
      for (i in 0 until n) if (bx[i] != by[i]) return false
    }
  }

  /** پر کردنِ بافر تا جای ممکن (‎`readNBytes`‎ در اندرویدِ پیش از ۱۳ نیست) */
  private fun fill(s: InputStream, buf: ByteArray): Int {
    var total = 0
    while (total < buf.size) {
      val r = s.read(buf, total, buf.size - total)
      if (r < 0) break
      total += r
    }
    return total
  }

  /** خواندنی که جایگزین شدنِ فایل را روی ویندوز نمی‌بندد */
  internal fun openShared(f: File): InputStream =
    if (Build.VERSION.SDK_INT >= 26 || File.separatorChar == '\\') Api26.open(f) else FileInputStream(f)

  @SuppressLint("NewApi")
  private object Api26 {
    fun open(f: File): InputStream = Files.newInputStream(f.toPath())
  }
}
