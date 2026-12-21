package ir.vil3ntec.tohid.data

import android.content.Context
import ir.vil3ntec.tohid.core.backup.BackupStamp
import ir.vil3ntec.tohid.core.backup.ZipTail
import ir.vil3ntec.tohid.core.i18n.StrAppData
import ir.vil3ntec.tohid.core.i18n.StrBackupSafety
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 *  پشتیبانِ کامل — دفتر **به‌علاوهٔ عکس‌ها**.
 *
 *  ── چه اشکالی را می‌بندد ────────────────────────────────────────────
 *  عکسِ کالاها درست و حساب‌شده جدا از دفتر نگهداری می‌شود (`PhotoStore`)
 *  و روی خودِ کالا فقط پرچمِ `photo = true` می‌نشیند — تا دفترِ JSON با
 *  چند مگابایت عکس سنگین نشود.
 *
 *  ولی `exportBackup()` فقط همان دفتر را می‌نوشت. یعنی فایلِ پشتیبان
 *  **هیچ عکسی نداشت**. گوشی که عوض می‌شد یا خراب می‌شد، کاربر پشتیبانش
 *  را برمی‌گرداند، همه‌چیز سرِ جایش بود — و همهٔ عکس‌ها رفته بودند، در
 *  حالی که برنامه هنوز فکر می‌کرد عکس دارند و جای خالیِ عکس را نشان
 *  می‌داد.
 *  ──────────────────────────────────────────────────────────────────
 *
 *  ── شکلِ فایل ──────────────────────────────────────────────────────
 *  یک ZIP ساده:
 *
 *      shop-data.json      ← همان فایلی که تا امروز ساخته می‌شد، مو به مو
 *      photos/<شناسه>.jpg  ← عکسِ هر کالا
 *      settings.json       ← تنظیماتِ دکان (`ShopSettingsBundle`)
 *      bundle.json         ← OPS-02: نسخهٔ قالب و دکانِ صاحبِ دفتر (`BackupStamp`)؛ پشتیبانِ کهنه ندارد
 *      pending-ops.json    ← S44: صفِ نرفتهٔ همگام‌سازی با شناسهٔ همگام‌سازیِ دستگاه (`LostDevicePending`)؛ صفِ خالی ⇒ نیست
 *
 *  چون `shop-data.json`ِ داخلش دقیقاً همان قالبِ قبلی است، هرکس ZIP را
 *  باز کند همان فایلِ آشنا را دارد و می‌تواند در نسخهٔ وب هم بازش کند.
 *  و پشتیبانِ سادهٔ JSON هم سرِ جایش می‌ماند: `read` هر دو را می‌شناسد.
 *  ──────────────────────────────────────────────────────────────────
 */
object BackupBundle {

  /** Read back a newly created archive before publishing it. Never touch restore staging. */
  internal fun verifyExport(bytes: ByteArray, ledger: String, photos: Int) {
    val tap = BackupStampIo.Tap(bytes.inputStream())
    val names = hashSetOf<String>()
    var images = 0
    ZipInputStream(tap).use { zip ->
      while (true) {
        val entry = zip.nextEntry ?: break
        check(names.add(entry.name) && !entry.isDirectory) { StrBackupSafety.damaged }
        if (entry.name == LEDGER_ENTRY) {
          val buffer = ByteArray(8192)
          var offset = 0
          while (offset < ledger.length) {
            var end = minOf(offset + 4096, ledger.length)
            if (end < ledger.length && ledger[end - 1].isHighSurrogate()) end--
            val expected = ledger.substring(offset, end).encodeToByteArray()
            var pos = 0
            while (pos < expected.size) {
              val n = zip.read(buffer, 0, minOf(buffer.size, expected.size - pos))
              check(n > 0) { StrBackupSafety.damaged }
              for (i in 0 until n) check(buffer[i] == expected[pos++]) { StrBackupSafety.damaged }
            }
            offset = end
          }
          check(zip.read() == -1) { StrBackupSafety.damaged }
        } else if (entry.name.startsWith(PHOTO_DIR)) {
          check(zip.read() >= 0) { StrBackupSafety.damaged }
          images++
        }
        zip.closeEntry() // drain and validate CRC, including pending operations and settings
      }
      tap.drain()
    }
    check(LEDGER_ENTRY in names && BackupStamp.ENTRY in names && images == photos &&
      ZipTail.complete(tap.tail(), names.size)) { StrBackupSafety.damaged }
  }

  const val LEDGER_ENTRY = "shop-data.json"
  private const val PHOTO_DIR = "photos/"

  /** امضای هر فایلِ ZIP: `PK` */
  private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

  /** بیش از این اندازه، فایل عکس نیست و باز نمی‌شود */
  private const val MAX_PHOTO_BYTES = 4L * 1024 * 1024

  /** @param stamp مُهرِ `bundle.json` (پشتیبانِ کهنه ⇒ `BackupStamp.LEGACY`) — `BackupRestore.open` با صاحبِ دفتر می‌سنجد */
  data class Opened(
    val data: ShopData,
    val photos: Int,
    val stamp: BackupStamp.Stamp = BackupStamp.LEGACY,
    /** S44 (د۱۸): صفِ نرفتهٔ همگام‌سازیِ دستگاهِ صاحبِ پشتیبان (`LostDevicePending`)؛ پشتیبانِ کهنه ندارد */
    val pending: LostDevicePending.Pending? = null,
    val businessType: String? = null,
    val archive: LedgerArchive.Archive? = null,
    internal val destination: String? = null,
  )

  /* ------------------------------ نوشتن ------------------------------ */

  /**
   *  نوشتنِ پشتیبانِ کامل روی یک جریانِ خروجی.
   *
   *  @param ledgerJson همان چیزی که `ShopStore.exportBackup()` می‌سازد
   */
  fun write(context: Context, out: OutputStream, ledgerJson: String): Result<Int> =
    write(context, out, ledgerJson, includeArchive = false)

  fun write(context: Context, out: OutputStream, ledgerJson: String, includeArchive: Boolean): Result<Int> = runCatching {
    var count = 0
    ZipOutputStream(out.buffered()).use { zip ->
      //  OPS-02: نسخهٔ قالب و دکانِ صاحبِ دفتر — بازیابیِ پشتیبانِ دکانِ دیگر رد می‌شود (`BackupStamp.judge`)
      zip.putNextEntry(ZipEntry(BackupStamp.ENTRY))
      zip.write(BackupStampIo.of(context).toByteArray(Charsets.UTF_8))
      zip.closeEntry()

      zip.putNextEntry(ZipEntry(LEDGER_ENTRY))
      zip.write(ledgerJson.toByteArray(Charsets.UTF_8))
      zip.closeEntry()

      //  DATA-SAFETY: تنظیماتِ دکان هم (`ShopSettingsBundle`) — با پشتیبانِ ابری به سرور می‌رسد
      run {
        val settings = ShopSettingsBundle.export(context)
        zip.putNextEntry(ZipEntry(ShopSettingsBundle.ENTRY))
        zip.write(settings.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
      }

      //  DATA-SAFETY §۸: پیش‌فاکتورهای همین دستگاه (`DeviceDocsBundle`) — نه در دفتر، نه در همگام‌سازی
      run {
        val quotes = DeviceDocsBundle.quotes(context) ?: return@run
        zip.putNextEntry(ZipEntry(DeviceDocsBundle.QUOTES_ENTRY))
        zip.write(quotes.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
      }

      //  DATA-SAFETY §۸: فاکتورهای نگه‌داشته و سبدِ جاری (`DeviceDocsBundle.held`) — بی آن‌ها هیچ قلمی، پشتیبان همان پیشین
      run {
        val held = DeviceDocsBundle.held(context) ?: return@run
        zip.putNextEntry(ZipEntry(DeviceDocsBundle.HELD_ENTRY))
        zip.write(held.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
      }

      //  S44 (د۱۸): صفِ نرفتهٔ همگام‌سازی (همان op_id و فیلدها) — بی آن کارِ آفلاینِ گوشیِ گم‌شده با هیچ بازیابی‌ای به دکان نمی‌رسید
      run {
        val pending = LostDevicePendingAndroid.of(context) ?: return@run
        zip.putNextEntry(ZipEntry(LostDevicePending.ENTRY))
        zip.write(pending.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
      }

      if (includeArchive) LedgerArchive.transfer(context)?.let { bytes ->
        zip.putNextEntry(ZipEntry(LedgerArchive.TRANSFER_ENTRY))
        zip.write(bytes)
        zip.closeEntry()
      }
      photoDir(context).listFiles().orEmpty()
        .filter { it.isFile && it.name.endsWith(".jpg") }
        .forEach { photo ->
          //  عکسِ خراب یا نیمه‌نوشته نباید کلِ پشتیبان را بشکند
          run {
            check(photo.length() in 1..MAX_PHOTO_BYTES) { StrBackupSafety.damaged }
            zip.putNextEntry(ZipEntry("$PHOTO_DIR${photo.name}"))
            photo.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            count++
          }
        }
    }
    count
  }

  /* ------------------------------ خواندن ------------------------------ */

  /**
   *  خواندنِ یک فایلِ پشتیبان — ZIP یا JSONِ ساده.
   *
   *  عکس‌ها **فوراً روی دیسک نمی‌نشینند**: بازیابی کاری است که برنمی‌گردد
   *  و کاربر باید اول ببیند داخلِ فایل چیست. عکس‌ها در پوشهٔ موقت
   *  می‌مانند و با `commitPhotos` سرِ جایشان می‌روند — یعنی فقط وقتی که
   *  کاربر بازیابی را تأیید کرده باشد.
   *
   *  @param parse همان `ShopStore.parseBackup` — تا قاعدهٔ «این فایل
   *    پشتیبانِ فروشگاه من هست یا نه» یک جا بماند
   */
  fun read(
    context: Context,
    input: InputStream,
    parse: (String) -> Result<ShopData>,
  ): Result<Opened> = runCatching {
    //  چند بایتِ اول می‌گوید ZIP است یا متن. `BufferedInputStream` لازم
    //  است چون بعد از نگاه کردن باید به عقب برگردیم.
    val head = input.buffered(DEFAULT_BUFFER_SIZE)
    head.mark(ZIP_MAGIC.size)
    val magic = ByteArray(ZIP_MAGIC.size)
    val got = head.read(magic)
    head.reset()

    if (got < ZIP_MAGIC.size || !magic.contentEquals(ZIP_MAGIC)) {
      //  پشتیبانِ سادهٔ JSON — همان راهِ همیشگی
      val text = head.reader(Charsets.UTF_8).readText()
      return@runCatching Opened(parse(text).getOrThrow(), 0)
    }

    val staging = staging(context)
    staging.deleteRecursively()
    staging.mkdirs()
    ShopSettingsBundle.dropStaged(context)
    DeviceDocsBundle.dropStaged(context)

    var ledger: String? = null
    var photos = 0
    var entries = 0
    val seenEntries = HashSet<String>()
    var businessType: String? = null
    var archive: LedgerArchive.Archive? = null
    var stamp = BackupStamp.LEGACY
    var pending: LostDevicePending.Pending? = null
    val tap = BackupStampIo.Tap(head)

    /*
     *  OPS-02 (`BackupRestoreDrillTest`): ZIP ِ بریده یا خراب هرگز «پشتیبانِ سالم» نیست. هر خطای خواندن (بریده وسطِ
     *  قلم، CRC، deflate ِ خراب) ⇒ پیامِ روشن، نه متنِ فنیِ جاوا؛ و بریده **سرِ مرزِ قلم** (که `ZipInputStream` «پایان»
     *  می‌بیند) با رکوردِ پایانیِ ZIP گرفته می‌شود (`ZipTail.complete`). پیش از این دفتر بی تنظیمات و بی بخشی از عکس‌ها
     *  بازیابی می‌شد. هنوز هیچ چیزی جز پوشهٔ موقت ننشسته؛ صدازننده با شکست آن را پاک می‌کند (`dropStaging`).
     */
    try {
      ZipInputStream(tap).use { zip ->
        var entry: ZipEntry? = zip.nextEntry
        while (entry != null) {
          entries++
          val name = entry.name
          if (!entry.isDirectory && !seenEntries.add(name)) error(StrBackupSafety.damaged)
          when {
            !entry.isDirectory && name == BackupStamp.ENTRY -> stamp = BackupStampIo.read(zip) { businessType = it }
            !entry.isDirectory && name == LedgerArchive.TRANSFER_ENTRY -> archive = LedgerArchive.decodeTransfer(zip)

            //  S44 (د۱۸): فقط خوانده می‌شود؛ بازیابیِ دفتر هرگز op نمی‌سازد — فرستادنش کارِ جدای صاحب است
            !entry.isDirectory && name == LostDevicePending.ENTRY ->
              pending = LostDevicePending.parse(zip.readBytes().toString(Charsets.UTF_8))

            !entry.isDirectory && name.endsWith(LEDGER_ENTRY) && !name.contains(PHOTO_DIR) -> {
              check(ledger == null)
              ledger = zip.readBytes().toString(Charsets.UTF_8)
            }

            //  DATA-SAFETY: تا تأییدِ بازیابی کنار می‌ماند، همان قاعدهٔ عکس‌ها (`ShopSettingsBundle.commit`)
            !entry.isDirectory && name == ShopSettingsBundle.ENTRY ->
              ShopSettingsBundle.stageFrom(context, zip)

            //  DATA-SAFETY §۸: پیش‌فاکتورهای همین دستگاه — تا تأییدِ بازیابی کنار می‌مانند (`DeviceDocsBundle`)
            !entry.isDirectory && name == DeviceDocsBundle.QUOTES_ENTRY ->
              DeviceDocsBundle.stageFrom(context, zip)

            //  DATA-SAFETY §۸: نگه‌داشته‌ها و سبدِ جاری — تا تأیید و نشستنِ دفتر کنار (`DeviceDocsBundle.commitHeld`)
            !entry.isDirectory && name == DeviceDocsBundle.HELD_ENTRY ->
              DeviceDocsBundle.stageHeldFrom(context, zip)

            !entry.isDirectory && name.startsWith(PHOTO_DIR) && name.endsWith(".jpg") -> {
              /*
               *  فقط نامِ خودِ فایل برداشته می‌شود، نه مسیرِ داخلِ ZIP.
               *  فایلِ دست‌ساز می‌تواند مسیری مثل `photos/../../x` داشته
               *  باشد و بیرونِ پوشه بنویسد؛ همین یک خط جلویش را می‌گیرد.
               */
              val leaf = File(name).name
              if (leaf.isNotBlank() && leaf.endsWith(".jpg")) {
                val target = File(staging, leaf)
                if (target.canonicalPath.startsWith(staging.canonicalPath + File.separator)) {
                  var written = 0L
                  target.outputStream().use { out ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                      val n = zip.read(buffer)
                      if (n <= 0) break
                      written += n
                      if (written > MAX_PHOTO_BYTES) break
                      out.write(buffer, 0, n)
                    }
                  }
                  if (written in 1..MAX_PHOTO_BYTES) photos++ else {
                    target.delete()
                    error(StrBackupSafety.damaged)
                  }
                }
              }
            }
          }
          zip.closeEntry()
          entry = zip.nextEntry
        }
        //  فهرستِ پایانیِ ZIP هم از همان تَپ بگذرد
        tap.drain()
      }
    } catch (e: Exception) {
      throw IllegalStateException(StrBackupSafety.damaged, e)
    }
    if (!ZipTail.complete(tap.tail(), entries)) error(StrBackupSafety.damaged)
    if (stamp.formatVersion > BackupStamp.FORMAT_VERSION) error(StrBackupSafety.newerApp)

    val text = ledger ?: error(StrAppData.notOurBackup)
    Opened(parse(text).getOrThrow(), photos, stamp, pending, businessType, archive)
  }

  /**
   *  عکس‌های خوانده‌شده سرِ جایشان می‌نشینند.
   *
   *  فقط پس از تأییدِ بازیابی صدا زده می‌شود. عکسِ کالاهایی که در دفترِ
   *  تازه نیستند هم می‌ماند و ضرری ندارد — با حذفِ همان کالا پاک می‌شود.
   */
  fun commitPhotos(context: Context, onlyMissing: Boolean = false): Int {
    val staging = staging(context)
    if (!staging.exists()) return 0
    val target = photoDir(context)
    var moved = 0
    staging.listFiles().orEmpty().forEach { photo ->
      runCatching {
        //  `onlyMissing` (بازیابیِ پس از ورود، `CloudSettingsRestore`): عکسِ تازه‌ترِ همین دستگاه هرگز رونویسی نمی‌شود
        if (onlyMissing && File(target, photo.name).exists()) return@runCatching
        photo.copyTo(File(target, photo.name), overwrite = true)
        moved++
      }
    }
    staging.deleteRecursively()
    //  DATA-SAFETY: تنظیماتِ دکانِ همان پشتیبان — فقط کلیدهایی که این دستگاه هنوز ندارد
    ShopSettingsBundle.commit(context)
    //  DATA-SAFETY §۸: پیش‌فاکتورها — فقط روی دستگاهی که هیچ پیش‌فاکتوری ندارد
    DeviceDocsBundle.commit(context)
    return moved
  }

  fun dropStaging(context: Context) {
    runCatching { staging(context).deleteRecursively() }
    ShopSettingsBundle.dropStaged(context)
    DeviceDocsBundle.dropStaged(context)
  }

  /**
   *  پرچمِ `photo` را با واقعیتِ دیسک یکی می‌کند.
   *
   *  پشتیبانِ قدیمی (JSONِ بدونِ عکس) که برگردانده شود، همهٔ کالاها
   *  `photo = true` دارند ولی هیچ فایلی نیست — و کاربر جای خالیِ عکس را
   *  می‌بیند و فکر می‌کند برنامه خراب است. این تابع پرچم را با آنچه
   *  واقعاً روی دیسک هست هماهنگ می‌کند.
   */
  fun reconcilePhotoFlags(context: Context, d: ShopData, staged: Boolean = false): ShopData {
    //  `staged` (`BackupRestore.confirm`): عکس‌های کنار گذاشته هم — همان‌ها که پس از نشستنِ دفتر سرِ جایشان می‌روند
    val dirs = if (staged) listOf(photoDir(context), staging(context)) else listOf(photoDir(context))
    val have = dirs.flatMap { it.listFiles().orEmpty().toList() }
      .filter { it.isFile }
      .mapTo(HashSet()) { it.name.removeSuffix(".jpg") }
    var changed = false
    val products = d.products.map { p ->
      val real = p.id in have
      if (p.photo == real) p else { changed = true; p.copy(photo = real) }
    }
    return if (changed) d.copy(products = products) else d
  }

  internal fun photoDir(context: Context): File =
    BusinessDesks.files(context, context.filesDir, "product-photos").apply { if (!exists()) mkdirs() }

  private fun staging(context: Context): File =
    BusinessDesks.files(context, context.cacheDir, "restore-photos")
}
