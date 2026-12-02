package ir.vil3ntec.tohid.update

import android.content.Context
import ir.vil3ntec.tohid.core.i18n.StrUpdate
import ir.vil3ntec.tohid.desktop.DesktopContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 *  به‌روزرسانیِ برنامهٔ کامپیوتر — همان API و همان رفتارِ `Updater`ِ
 *  اندروید، با نصابِ هر سیستم به‌جای APK.
 *
 *  | سیستم | فایل | نصب |
 *  |---|---|---|
 *  | ویندوز | `Tohid-Windows-Offline.exe` | نصابِ کاملِ Inno بی‌صدا (‎/SILENT‎) و بستنِ برنامه؛ نصاب برنامه را دوباره باز می‌کند |
 *  | مک | `Tohid-Mac-*.dmg` | بازکردنِ دیسک؛ کاربر برنامه را روی Applications می‌کشد |
 *  | لینوکس | `Tohid-Linux.deb` | نصب‌کنندهٔ بستهٔ سیستم |
 *
 *  نشانیِ ثابت زیرِ برچسبِ `tohid-desktop` است و `version.txt` آخر از همه
 *  منتشر می‌شود (`tohid-desktop.yml`)، پس هیچ‌وقت شماره‌ای اعلام نمی‌شود
 *  که فایلش نیامده.
 */
object Updater {

  private const val TAG = "tohid-desktop"
  const val stableListing = "https://github.com/vil3ntec-it/shop/releases/tag/$TAG"

  private val os = System.getProperty("os.name").orEmpty().lowercase()
  private val arch = System.getProperty("os.arch").orEmpty().lowercase()

  /** نامِ نصابِ همین کامپیوتر */
  val assetName: String = when {
    os.contains("win") -> "Tohid-Windows-Offline.exe"
    os.contains("mac") -> if (arch.contains("aarch64") || arch.contains("arm")) "Tohid-Mac-AppleSilicon.dmg" else "Tohid-Mac-Intel.dmg"
    else -> "Tohid-Linux.deb"
  }

  fun stableApkUrl(repo: String) = "https://github.com/$repo/releases/download/$TAG/$assetName"

  private fun versionUrl(repo: String) = "https://github.com/$repo/releases/download/$TAG/version.txt"

  var lastNote: String? = null
    private set

  data class Release(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val size: Long,
    val sumsUrl: String = "",
    /** §۳۸.۹: حداقل نسخهٔ پشتیبانی‌شده (فقط از سرورِ خودمان)؛ خالی ⇒ حداقلی نیست */
    val minVersion: String = "",
    /** `AppMove` (شناسهٔ نصبِ اندروید) — کامپیوتر شناسهٔ نصبش را عوض نکرد، پس همیشه خالی */
    val movedTo: String = "",
  )

  suspend fun check(
    repo: String,
    currentVersion: String,
    server: String = "",
    //  F0-27: شناسهٔ دکان و دستگاه — سرور با آن‌ها کانالِ آزمایشی را می‌شناسد
    shop: String = "",
    device: String = "",
  ): Result<Release?> =
    withContext(Dispatchers.IO) {
      runCatching {
        //  راهِ اصلی: سرورِ خودمان (`/api/releases/tohid-desktop`) — نه github.com.
        //  GitHub فقط وقتی که سرور هنوز این مسیر را ندارد.
        if (server.isNotBlank()) {
          val viaServer = runCatching { fromServer(server.trimEnd('/'), shop, device) }.getOrNull()
          if (viaServer != null) return@runCatching viaServer.takeIf { isNewer(it.version, currentVersion) }
        }
        val slug = repo.trim().trim('/')
        require(Regex("^[\\w.-]+/[\\w.-]+$").matches(slug)) { StrUpdate.badRepo }
        val text = get(versionUrl(slug)).trim().lineSequence().firstOrNull()?.trim().orEmpty()
        if (!Regex("^\\d+(\\.\\d+)+$").matches(text)) throw IllegalStateException(StrUpdate.noRelease)
        val url = stableApkUrl(slug)
        Release(
          version = text,
          notes = "",
          apkUrl = url,
          size = sizeOf(url),
          sumsUrl = "https://github.com/$slug/releases/download/$TAG/SHA256SUMS.txt",
        ).takeIf { isNewer(it.version, currentVersion) }
      }
    }

  /**
   *  سرورِ خودمان. F0-27: `tag`ِ پاسخ می‌گوید فایل‌ها زیرِ کدام برچسب‌اند
   *  (`tohid-desktop` یا `tohid-desktop-beta`)؛ سرورِ قدیمی `tag` نمی‌دهد ⇒
   *  همان `tohid-desktop`، مثلِ پیش. خواندنِ پاسخ: `ReleaseFeed`ِ مشترک.
   */
  private fun fromServer(server: String, shop: String, device: String): Release? {
    val latest = ReleaseFeed.parseLatest(get(ReleaseFeed.latestUrl(server, TAG, shop, device)), TAG) ?: return null
    val mine = latest.assets.firstOrNull { it.name == assetName } ?: return null
    return Release(
      version = latest.version,
      notes = latest.notes,
      apkUrl = ReleaseFeed.fileUrl(server, latest.tag, assetName),
      size = mine.size,
      sumsUrl = if (latest.hasSums) ReleaseFeed.fileUrl(server, latest.tag, ReleaseFeed.SUMS) else "",
      minVersion = latest.minVersion,
    )
  }

  /** همان قاعدهٔ اندروید و آیفون (`ReleaseVersion` ِ مشترک) */
  fun versionOf(assetName: String, tag: String): String = ReleaseVersion.of(assetName, tag)

  fun isNewer(remote: String, local: String): Boolean = ReleaseVersion.isNewer(remote, local)

  private fun target(context: Context, release: Release): File =
    File(File(context.cacheDir, "updates"), "${release.version}-$assetName")

  /**
   *  دانلودِ ادامه‌دار — همان `ResumableDownload`ِ مشترک با اندروید: قطع ⇒
   *  خودش از همان بایت ادامه می‌دهد، بی‌اینترنت صبر می‌کند، نیمه با بستنِ
   *  برنامه می‌ماند. سنجشِ جمعِ کنترلی و امضا (`verify`) همان است که بود.
   */
  suspend fun download(
    context: Context,
    release: Release,
    onStatus: (String?) -> Unit = {},
    onProgress: (Int) -> Unit,
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      val out = target(context, release)
      out.parentFile.mkdirs()
      out.parentFile.listFiles()?.forEach { if (!ResumableDownload.belongsTo(it, out)) it.delete() }

      if (release.size > 0 && out.length() == release.size) {
        onProgress(100)
        return@runCatching out
      }
      ResumableDownload.adoptLegacyPartial(out, release.size)

      var last = -1
      ResumableDownload.fetch(
        url = release.apkUrl,
        out = out,
        expected = release.size,
        online = { ir.vil3ntec.tohid.data.repo.Backend.isOnline(context) },
        reason = ::reason,
        userAgent = "tohid-desktop",
      ) { event ->
        if (event is ResumableDownload.Event.Progress) {
          val pct = ResumableDownload.percent(event.done, event.total)
          if (pct >= 0 && pct != last) { last = pct; onProgress(pct) }
        }
        onStatus(ResumableDownload.statusText(event))
      }

      if (out.length() < 1_000_000) {
        out.delete()
        throw IllegalStateException(StrUpdate.notApk)
      }
      if (release.size > 0 && out.length() != release.size) {
        out.delete()
        throw IllegalStateException(StrUpdate.apkSizeMismatch)
      }
      val bad = verify(out, release)
      if (bad != null) {
        //  روی کامپیوتر هیچ لایهٔ دیگری امضا را نمی‌سنجد (برخلافِ اندروید)،
        //  پس فایلِ ناجور نصب نمی‌شود
        out.delete()
        throw IllegalStateException(bad)
      }
      lastNote = null
      out
    }
  }

  /**
   *  همان سه قاعدهٔ `Updater.verify`ِ اندروید: جمعِ کنترلیِ نادرست ⇒ رد؛
   *  با کلیدِ سنجاق‌شده، فهرستِ بی امضا یا گرفته‌نشده ⇒ رد؛ بی کلید و بی
   *  فهرست ⇒ مثلِ قبل. پیش‌تر اگر فهرست گرفته نمی‌شد، نصبیِ بی‌امضای MSI
   *  بی هیچ سنجشی اجرا می‌شد.
   *
   *  @return دلیلِ رد، یا null
   */
  private fun verify(file: File, release: Release): String? {
    val pinnedKey = ir.vil3ntec.tohid.BuildConfig.UPDATE_PUBLIC_KEY
    val strict = ReleaseSignature.pinned(pinnedKey)
    if (release.sumsUrl.isBlank()) return if (strict) StrUpdate.noSignedList else null
    val text = runCatching { get(release.sumsUrl) }.getOrNull()
      ?: return if (strict) StrUpdate.noChecksums else null
    if (strict) {
      val signature = runCatching { get(release.sumsUrl + ".sig") }.getOrNull().orEmpty()
      if (!ReleaseSignature.verify(text, signature, pinnedKey)) return StrUpdate.badSignature
    }
    val lines = text.lines().mapNotNull { line ->
      val parts = line.trim().split(Regex("\\s+"))
      if (parts.size >= 2) parts[0].lowercase() to parts[1].removePrefix("*") else null
    }
    val expected = lines.firstOrNull { (_, n) -> n.equals(assetName, true) }?.first
      ?: return if (strict) StrUpdate.notInSignedList else null
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
      val buffer = ByteArray(64 * 1024)
      while (true) {
        val n = input.read(buffer)
        if (n <= 0) break
        digest.update(buffer, 0, n)
      }
    }
    val actual = digest.digest().joinToString("") { "%02x".format(it) }
    return if (actual.equals(expected, ignoreCase = true)) null
    else StrUpdate.checksumMismatch
  }

  /** `AppMove`: فقط اندروید شناسهٔ نصبِ دیگری دارد؛ نصبیِ کامپیوتر همیشه همین برنامه است */
  @Suppress("UNUSED_PARAMETER")
  fun foreignPackage(context: Context, apk: File): String? = null

  fun readyFile(context: Context, release: Release): File? =
    target(context, release).takeIf { it.isFile && release.size > 0 && it.length() == release.size }

  /** روی کامپیوتر اجازهٔ جدایی برای نصب نیست */
  fun canInstall(context: Context): Boolean = true

  fun openInstallSettings(context: Context): Result<Unit> = Result.success(Unit)

  fun openInBrowser(context: Context, url: String): Result<Unit> = runCatching {
    check(DesktopContext.openExternal(url)) { StrUpdate.browserFailed }
  }

  /**
   *  نصب. روی ویندوز برنامه باید بسته شود تا نصاب فایل‌هایش را عوض کند —
   *  پس نصاب اجرا می‌شود و برنامه چند ثانیه بعد بسته می‌شود (دفتر همان
   *  لحظه روی دیسک است؛ هیچ چیزی گم نمی‌شود).
   */
  fun install(context: Context, apk: File): Result<Unit> = runCatching {
    when {
      os.contains("win") -> {
        //  فقط نوارِ پیشرفت، بی پرسش؛ پایانِ نصب فروشگاه من را دوباره باز می‌کند (‎installer/Tohid.iss‎)
        ProcessBuilder(apk.absolutePath, "/SILENT", "/SUPPRESSMSGBOXES", "/NORESTART").start()
        Thread { Thread.sleep(1500); Runtime.getRuntime().halt(0) }.start()
      }
      os.contains("mac") -> ProcessBuilder("open", apk.absolutePath).start()
      else -> check(DesktopContext.openExternal(apk.toURI().toString())) { StrUpdate.installerFailedDesk }
    }
    Unit
  }

  private fun sizeOf(url: String): Long = runCatching {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
      requestMethod = "HEAD"
      instanceFollowRedirects = true
      connectTimeout = 15000
      readTimeout = 15000
    }
    try { conn.contentLengthLong.takeIf { conn.responseCode in 200..299 } ?: 0L } finally { conn.disconnect() }
  }.getOrDefault(0L)

  private fun get(url: String): String {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
      instanceFollowRedirects = true
      setRequestProperty("User-Agent", "tohid-desktop")
      connectTimeout = 15000
      readTimeout = 20000
    }
    return try {
      val code = conn.responseCode
      if (code !in 200..299) throw IllegalStateException(reason(code))
      conn.inputStream.bufferedReader().readText()
    } finally {
      conn.disconnect()
    }
  }

  private fun reason(code: Int): String = when (code) {
    403, 429 -> StrUpdate.githubBusy
    404 -> StrUpdate.githubNoFile
    in 500..599 -> StrUpdate.updateServerError
    else -> StrUpdate.updateServerNoAnswer
  }
}
