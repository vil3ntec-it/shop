package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.core.i18n.StrBackupSafety
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Verify the bytes actually stored by the file provider, including the encrypted envelope.
 * The archive's own validation and shop checks still run before any restore. */
internal object TransferFile {
  suspend fun <T> checked(open: () -> OutputStream, read: () -> InputStream, encode: suspend (() -> OutputStream) -> T): T {
    val expected = CRC32()
    var length = 0L
    val result = encode {
      val target = open()
      object : OutputStream() {
        private var closed = false
        override fun write(b: Int) {
          target.write(b)
          expected.update(b)
          length++
        }
        override fun write(b: ByteArray, off: Int, len: Int) {
          target.write(b, off, len)
          expected.update(b, off, len)
          length += len
        }
        override fun flush() = target.flush()
        override fun close() {
          if (closed) return
          closed = true
          target.close()
        }
      }
    }
    withContext(Dispatchers.IO) {
      val actual = CRC32()
      var count = 0L
      read().use { input ->
        val buffer = ByteArray(32768)
        while (true) {
          val n = input.read(buffer)
          if (n < 0) break
          check(n > 0 && count + n <= length) { StrBackupSafety.damaged }
          actual.update(buffer, 0, n)
          count += n
        }
      }
      check(length > 0 && length == count && actual.value == expected.value) { StrBackupSafety.damaged }
    }
    return result
  }
}
