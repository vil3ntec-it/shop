package ir.vil3ntec.tohid.sync

import android.content.Context
import platform.Foundation.NSProcessInfo

internal object LicenseTimer {
  fun sample(context: Context, previousBoot: Long) =
    RunningTime((NSProcessInfo.processInfo.systemUptime * 1000).toLong())
}
