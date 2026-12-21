package ir.vil3ntec.tohid.desktop

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class VerifiedExportTest {
  @Test fun fileProviderCannotReportSuccessForAnInvalidCopy() {
    for (bytes in listOf(byteArrayOf(), byteArrayOf(1), byteArrayOf(2, 1), byteArrayOf(1, 2, 3))) {
      val attempt = runCatching {
        runBlocking {
          ir.vil3ntec.tohid.data.TransferFile.checked({ java.io.ByteArrayOutputStream() }, { bytes.inputStream() }) {
            it().use { out -> out.write(byteArrayOf(1, 2)) }
          }
        }
      }
      assertTrue(attempt.isFailure)
    }
  }

  @Test fun interruptedOrDamagedCopyNeverReplacesTheGoodBackup() {
    val dir = Files.createTempDirectory("transfer").toFile()
    try {
      val target = File(dir, "پشتیبان دکان.zip")
      target.writeText("good")
      runBlocking {
        for (failure in 0..2) {
          val write = runCatching {
            VerifiedExport.write(target) { open ->
              open().use { if (failure != 0) it.write(42) }
              if (failure == 1) error("interrupted after close")
              if (failure == 2) dir.listFiles()!!.single { it.extension == "part" }.writeBytes(byteArrayOf(12))
            }
          }
          assertTrue(write.isFailure)
          assertEquals("good", target.readText())
          assertEquals(1, dir.listFiles()!!.size)
        }
        val bytes = ByteArray(300000) { it.toByte() }
        assertEquals(7, VerifiedExport.write(target) { open -> open().use { it.write(bytes) }; 7 })
        assertArrayEquals(bytes, target.readBytes())
      }
    } finally {
      dir.deleteRecursively()
    }
  }
}
