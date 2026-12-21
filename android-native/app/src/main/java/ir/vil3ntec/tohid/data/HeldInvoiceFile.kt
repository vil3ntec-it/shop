package ir.vil3ntec.tohid.data

import android.content.Context
import java.io.File

/**
 *  فایلِ نگه‌داشته‌ها روی دستگاه (POS-12) — کنارِ `sale-draft.json`ِ `CartStore`.
 *  نوشتن با `DiskWrite`: فایلِ کناری + `fsync` + جابه‌جاییِ اتمی.
 */
class FileHeldDisk(private val file: File) : HeldDisk {
  override fun read(): String? = if (file.isFile) file.readText(Charsets.UTF_8) else null
  override fun write(text: String) = DiskWrite.text(file, text)
  /** فایلِ خراب پاک نمی‌شود؛ با نامِ دیگری می‌ماند تا بشود دستی بازش کرد */
  override fun quarantine() {
    if (file.isFile) file.renameTo(File(file.parentFile, "${file.name}.bad-${System.currentTimeMillis()}"))
  }
}

/** The primary ledger keeps its existing file. Each additional workspace owns a distinct book. */
object HeldInvoices {
  private val stores = mutableMapOf<String, HeldInvoiceStore>()

  internal fun file(context: Context): File {
    val app = context.applicationContext ?: context
    return BusinessDesks.files(app, app.filesDir, HeldInvoiceStore.FILE)
  }

  /** OPS-07: فاکتورهای نگه‌داشتهٔ حالتِ آموزشی — پروندهٔ جدا در `files/training`، بی سریِ سندِ دستگاه */
  @Volatile private var training: HeldInvoiceStore? = null

  /** ساختن چیزی نمی‌خواند؛ فایل و سریِ دستگاه با نخستین کار روی `Dispatchers.IO` خوانده می‌شوند */
  fun of(context: Context): HeldInvoiceStore {
    val inTraining = TrainingMode.on
    if (inTraining) training?.let { return it }
    return synchronized(this) {
      val app = context.applicationContext ?: context
      if (inTraining) training ?: HeldInvoiceStore(FileHeldDisk(File(TrainingLedger.filesDir(app), HeldInvoiceStore.FILE)), device = { "" })
        .also { training = it }
      else {
        val disk = file(app)
        stores.getOrPut(disk.absolutePath) {
          HeldInvoiceStore(
            FileHeldDisk(disk),
            device = { ir.vil3ntec.tohid.sync.DocSeries.current(app) },
          ).also { HeldSync.attach(app, it) }
        }
      }
    }
  }

  /** خروج از آموزش (`TrainingLedger.exit`): ورودِ بعدی پرونده را از نو می‌خواند (شاید پاک شده باشد) */
  fun forgetTraining() { training = null }

  /** آزمون (`BackupRestoreDrillTest`): «برنامه از نو باز شد» — نمونهٔ بعدی پرونده را از نو می‌خواند */
  internal fun reset() = synchronized(this) { stores.clear(); training = null }
}
