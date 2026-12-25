package ir.vil3ntec.tohid.sync

import android.content.Context
import com.sun.jna.NativeLibrary
import com.sun.jna.Platform
import java.io.File

internal object LicenseTimer {
  private val ticks by lazy {
    if (Platform.isWindows()) NativeLibrary.getInstance("kernel32").getFunction("GetTickCount64") else null
  }
  private val boot by lazy {
    runCatching { File("/proc/sys/kernel/random/boot_id").readText().hashCode().toLong() and 0xffffffffL }.getOrDefault(-1L)
  }
  fun sample(context: Context, previousBoot: Long): RunningTime {
    val ms = runCatching {
      when {
        Platform.isWindows() -> ticks!!.invokeLong(emptyArray())
        Platform.isLinux() -> (File("/proc/uptime").readText().substringBefore(' ').toDouble() * 1000).toLong()
        else -> System.nanoTime() / 1_000_000
      }
    }.getOrElse { System.nanoTime() / 1_000_000 }
    return RunningTime(ms, boot)
  }
}
