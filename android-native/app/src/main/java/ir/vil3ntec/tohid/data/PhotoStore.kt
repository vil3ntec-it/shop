package ir.vil3ntec.tohid.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import ir.vil3ntec.tohid.core.i18n.StrGoods
import ir.vil3ntec.tohid.core.image.ImagePrep
import ir.vil3ntec.tohid.core.image.PhotoThumb
import ir.vil3ntec.tohid.core.shopper.ShopperPhoto
import java.io.ByteArrayOutputStream
import java.io.File

/**
 *  عکسِ محصول‌ها.
 *
 *  عکس داخلِ دفترِ دکان ذخیره نمی‌شود. دفتر یک فایل JSON است که با هر
 *  تغییر کامل بازنویسی می‌شود؛ چند عکسِ base64 داخلش یعنی هر بار چند
 *  مگابایت نوشتن و برنامه‌ای که کند می‌شود. نسخهٔ وب هم به همین دلیل
 *  عکس‌ها را در IndexedDB جدا نگه می‌داشت و روی خودِ محصول فقط یک نشانه
 *  می‌گذاشت (`photo`). اینجا همان کار با فایل انجام می‌شود.
 *
 *  هر عکس پیش از ذخیره تا ۴۰۰ پیکسل کوچک و فشرده می‌شود — همان اندازه‌ای
 *  که وب می‌گرفت. یک عکسِ ۸۰۰×۶۰۰ حدود چند کیلوبایت درمی‌آید.
 */
object PhotoStore {

  /*
   *  ۸۰۰ پیکسل (پیش‌تر ۴۰۰): عکسِ ساخته‌شده در استودیو مربعِ ۸۰۰ است و
   *  روی کامپیوتر بزرگ دیده می‌شود. با زمینهٔ سفید، JPEGِ ۸۰٪ حدود ۴۰ تا
   *  ۸۰ کیلوبایت است — برای همگام‌سازی میانِ دستگاه‌ها هم سبک است.
   */
  private const val MAX_EDGE = 800
  private const val QUALITY = 80
  /** خواندنِ فایلِ خودِ دستگاه: عکسِ ۸۰۰ پیکسلی همان‌طور (s=1)؛ فایلِ ناجورِ رسیده از سرور نمونه‌گیری می‌شود */
  private const val LOAD_SIDE = 1600

  private fun dir(context: Context): File =
    BusinessDesks.files(context, context.filesDir, "product-photos").apply { if (!exists()) mkdirs() }

  fun file(context: Context, productId: String): File =
    File(dir(context), "$productId.jpg")

  /** شناسهٔ همهٔ کالاهایی که روی این دستگاه عکس دارند */
  fun localIds(context: Context): Set<String> =
    dir(context).listFiles()?.filter { it.name.endsWith(".jpg") }?.map { it.name.removeSuffix(".jpg") }?.toSet().orEmpty()

  fun exists(context: Context, productId: String): Boolean =
    file(context, productId).exists()

  /** عکسِ انتخاب‌شده را کوچک و فشرده می‌کند و کنار شناسهٔ محصول می‌گذارد */
  fun save(context: Context, productId: String, source: Uri): Result<Unit> = runCatching {
    val bitmap = requireNotNull(decode(context, source, MAX_EDGE)) { StrGoods.photoUnread }
    val scaled = shrink(bitmap)
    file(context, productId).outputStream().use { out ->
      scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
    }
    if (scaled !== bitmap) scaled.recycle()
    bitmap.recycle()
  }

  /** عکسِ آماده (مثلاً خروجیِ استودیو) را ذخیره می‌کند */
  fun saveBitmap(context: Context, productId: String, bitmap: Bitmap): Result<Unit> = runCatching {
    val scaled = shrink(bitmap)
    file(context, productId).outputStream().use { out ->
      scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
    }
    if (scaled !== bitmap) scaled.recycle()
  }

  /** بایت‌های JPEGِ عکسِ کالا — برای فرستادن به سرور */
  fun bytes(context: Context, productId: String): ByteArray? =
    file(context, productId).takeIf { it.exists() }?.readBytes()

  /**
   *  WEB-15: نسخهٔ کارتِ ویترین (≤ ۳۲۰px، JPEG ِ ۷۰، جهتِ EXIF روی پیکسل‌ها، بی فراداده) از بایت‌های همین عکس —
   *  قاعده‌ها در `core/image/PhotoThumb`. نشد ⇒ null: عکس بی کارت می‌رود و ویترین همان عکسِ کامل را نشان می‌دهد.
   *  روی نخِ پس‌زمینه صدا زده می‌شود (`PhotoSync`)؛ حافظه: عکسِ ۸۰۰ پیکسلی با `inSampleSize` ِ ۲ (۴۰۰px) خوانده می‌شود.
   */
  fun thumb(data: ByteArray): ByteArray? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || ImagePrep.tooManyPixels(bounds.outWidth, bounds.outHeight)) return@runCatching null
    val opts = BitmapFactory.Options().apply { inSampleSize = ImagePrep.sampleSize(bounds.outWidth, bounds.outHeight, PhotoThumb.EDGE) }
    val bmp = BitmapFactory.decodeByteArray(data, 0, data.size, opts) ?: return@runCatching null
    val w = bmp.width
    val h = bmp.height
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    bmp.recycle()
    PhotoThumb.make(px, w, h, ShopperPhoto.orientationOf(data)) { p, ow, oh, q ->
      val b = Bitmap.createBitmap(p, ow, oh, Bitmap.Config.ARGB_8888)
      val out = ByteArrayOutputStream()
      b.compress(Bitmap.CompressFormat.JPEG, q, out)
      b.recycle()
      out.toByteArray()
    }?.bytes
  }.getOrNull()

  /** عکسی که از سرور رسید، همان‌طور که هست (از قبل کوچک و فشرده شده) */
  fun saveBytes(context: Context, productId: String, data: ByteArray): Result<Unit> = runCatching {
    require(data.size in 100..2_000_000) { StrGoods.photoBad }
    val tmp = File(dir(context), "$productId.part")
    tmp.writeBytes(data)
    val target = file(context, productId)
    if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
  }

  /**
   *  خواندنِ عکسِ انتخاب‌شده — اول فقط ابعاد، بعد با `inSampleSize` تا حدودِ `side`
   *  (استودیو ۲۴۰۰، عکسِ کالا و نشانِ حساب ۸۰۰). عکسِ ۱۲ مگاپیکسلیِ دوربین ۴۸ مگابایت
   *  حافظه نمی‌گیرد و «بمبِ فشرده» (فایلِ کوچک با ابعادِ ده‌ها هزار پیکسلی) هرگز تمام‌اندازه
   *  رمزگشایی نمی‌شود (IMG-PRO-09). فایلِ بی ابعاد ⇒ null.
   */
  fun decode(context: Context, source: Uri, side: Int = 2400): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(source).use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    val opts = BitmapFactory.Options().apply { inSampleSize = ImagePrep.sampleSize(bounds.outWidth, bounds.outHeight, side) }
    context.contentResolver.openInputStream(source).use { BitmapFactory.decodeStream(it, null, opts) }
  }.getOrNull()

  /** همان، برای فایلِ روی دستگاه (عکسی که از سرور رسیده هم از این‌جا می‌گذرد) */
  private fun decodeFile(f: File, side: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    val opts = BitmapFactory.Options().apply { inSampleSize = ImagePrep.sampleSize(bounds.outWidth, bounds.outHeight, side) }
    BitmapFactory.decodeFile(f.absolutePath, opts)
  }.getOrNull()

  fun toStudio(bitmap: Bitmap): PhotoStudio.Image {
    val w = bitmap.width; val h = bitmap.height
    val px = IntArray(w * h)
    bitmap.getPixels(px, 0, w, 0, 0, w, h)
    return PhotoStudio.Image(w, h, px)
  }

  fun fromStudio(image: PhotoStudio.Image): Bitmap =
    Bitmap.createBitmap(image.px, image.width, image.height, Bitmap.Config.ARGB_8888)

  fun load(context: Context, productId: String): Bitmap? {
    val f = file(context, productId)
    if (!f.exists()) return null
    return decodeFile(f, LOAD_SIDE)
  }

  fun delete(context: Context, productId: String) {
    runCatching { file(context, productId).delete() }
  }

  /* ------------------------ عکس‌ها، به نامِ حساب ------------------------ */

  /*
   *  عکس‌ها باید با دفتر جابه‌جا شوند.
   *
   *  اگر می‌ماندند، دو چیز پیش می‌آمد: پوشه با هر حسابِ تازه بزرگ‌تر
   *  می‌شد و هیچ‌وقت خالی نمی‌شد، و — چون شناسه‌ی محصول از دفتر می‌آید —
   *  عکسِ حسابِ قبلی روی گوشی می‌ماند بی‌آنکه چیزی به آن اشاره کند.
   *
   *  حالا دقیقاً مثل خودِ دفتر: پوشه‌ی حسابِ قبلی زیرِ نامِ او بایگانی
   *  می‌شود و پوشه‌ی حسابِ تازه سرِ جایش. احمد که برگردد، عکس‌هایش هم
   *  با دفترش برمی‌گردند.
   */

  private fun vault(context: Context, key: String): File =
    File(context.filesDir, "product-photos-${safeKey(key)}")

  internal fun parkBusiness(context: Context, key: String) {
    val live = File(context.filesDir, "product-photos")
    if (!live.exists()) return
    val saved = vault(context, key)
    if (saved.exists()) {
      // Opening an archived legacy shop consumes its photo directory. Keep both if that invariant ever fails.
      if (live.listFiles()?.isEmpty() == true) return
      throw java.io.IOException("Both active and archived product photos exist")
    }
    check(live.renameTo(saved))
  }

  internal fun restoreBusiness(context: Context, key: String) {
    val saved = vault(context, key)
    if (!saved.exists()) return
    val live = File(context.filesDir, "product-photos")
    if (live.exists()) check(live.isDirectory && live.listFiles()?.isEmpty() == true && live.delete())
    check(saved.renameTo(live))
  }

  fun stashTo(context: Context, key: String) {
    runCatching {
      val live = File(context.filesDir, "product-photos")
      val saved = vault(context, key)
      saved.deleteRecursively()
      live.renameTo(saved)
      live.mkdirs()
    }
  }

  fun openFrom(context: Context, key: String) {
    runCatching {
      val live = File(context.filesDir, "product-photos")
      live.deleteRecursively()
      val saved = vault(context, key)
      if (saved.exists()) saved.renameTo(live) else live.mkdirs()
    }
    //  حسابِ دیگر ⇒ همگام‌سازیِ عکس از اول (عکس‌های همین حساب یک بار فرستاده می‌شوند)
    ir.vil3ntec.tohid.sync.PhotoSync.forget(context)
  }

  /* ------------------------ عکسِ خودِ کاربر ------------------------ */

  /*
   *  عکسِ حساب، به نامِ همان حساب.
   *
   *  نامِ فایل شناسهٔ حساب را دارد و برای همین — برعکسِ عکسِ کالاها —
   *  به بایگانی و جابه‌جایی نیازی نیست: روی یک گوشیِ مشترک، هر حساب
   *  فایلِ خودش را می‌بیند و عکسِ نفرِ قبلی جای عکسِ نفرِ بعدی نمی‌نشیند.
   *
   *  فقط روی گوشی می‌ماند و هیچ‌جا آپلود نمی‌شود؛ پس بدونِ اینترنت هم
   *  همان‌قدر کار می‌کند.
   */
  private fun avatar(context: Context, accountId: String): File =
    File(context.filesDir, "account-avatar-${safeKey(accountId)}.jpg")

  fun saveAvatar(context: Context, accountId: String, source: Uri): Result<Unit> = runCatching {
    val bitmap = requireNotNull(decode(context, source, MAX_EDGE)) { StrGoods.photoUnread }
    val scaled = shrink(bitmap)
    avatar(context, accountId).outputStream().use { out ->
      scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
    }
    if (scaled !== bitmap) scaled.recycle()
    bitmap.recycle()
  }

  fun loadAvatar(context: Context, accountId: String): Bitmap? {
    val f = avatar(context, accountId)
    if (!f.exists()) return null
    return decodeFile(f, LOAD_SIDE)
  }

  fun deleteAvatar(context: Context, accountId: String) {
    runCatching { avatar(context, accountId).delete() }
  }

  private fun safeKey(key: String): String =
    key.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("").take(48).ifBlank { "anon" }

  /** بلندترین ضلع به MAX_EDGE می‌رسد و نسبت‌ها دست‌نخورده می‌ماند */
  private fun shrink(source: Bitmap): Bitmap {
    val longest = maxOf(source.width, source.height)
    if (longest <= MAX_EDGE) return source
    val ratio = MAX_EDGE.toFloat() / longest
    return Bitmap.createScaledBitmap(
      source,
      (source.width * ratio).toInt().coerceAtLeast(1),
      (source.height * ratio).toInt().coerceAtLeast(1),
      true,
    )
  }
}
