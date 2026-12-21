package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.core.i18n.StrBackupSafety
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.DigestOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Publish only after the encoder has returned successfully (even close() can follow a failed encode).
 * Compare the actual file with the outgoing bytes, including encryption headers and tags. */
internal object VerifiedExport {
  suspend fun <T> write(target: File, encode: suspend (() -> OutputStream) -> T): T = withContext(Dispatchers.IO) {
    val dest = target.absoluteFile.toPath()
    val staged = Files.createTempFile(dest.parent, ".karmod-", ".part")
    try {
      val digest = MessageDigest.getInstance("SHA-256")
      val result = FileOutputStream(staged.toFile()).use { file ->
        var opened = false
        val output = object : DigestOutputStream(file, digest) {
          private var closed = false
          override fun close() {
            if (!closed) {
              closed = true
              flush()
              file.fd.sync()
              super.close()
            }
          }
        }
        output.use {
          encode { check(!opened); opened = true; output }.also { check(opened) }
        }
      }
      val expected = digest.digest()
      Files.newInputStream(staged).buffered().use { input ->
        val buffer = ByteArray(65536)
        while (true) {
          currentCoroutineContext().ensureActive()
          val n = input.read(buffer)
          if (n < 0) break
          digest.update(buffer, 0, n)
        }
      }
      check(Files.size(staged) > 0 && expected.contentEquals(digest.digest())) { StrBackupSafety.damaged }
      currentCoroutineContext().ensureActive()
      // Never delete or truncate an existing good file on a filesystem without atomic replacement.
      try {
        Files.move(staged, dest, ATOMIC_MOVE, REPLACE_EXISTING)
      } catch (unsupported: java.nio.file.AtomicMoveNotSupportedException) {
        if (Files.exists(dest)) throw unsupported
        Files.move(staged, dest)
      }
      result
    } finally {
      Files.deleteIfExists(staged)
    }
  }
}
