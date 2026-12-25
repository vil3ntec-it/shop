package ir.vil3ntec.tohid.sync

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings

internal object LicenseTimer {
  private var boot: Long? = null
  fun sample(context: Context, previousBoot: Long): RunningTime {
    val current = boot ?: runCatching {
      Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1).toLong()
    }.getOrDefault(-1L).also { boot = it }
    val network = if (Build.VERSION.SDK_INT >= 33 && previousBoot != current)
      runCatching { SystemClock.currentNetworkTimeClock().millis() }.getOrNull() else null
    return RunningTime(SystemClock.elapsedRealtime(), current, network)
  }
}
