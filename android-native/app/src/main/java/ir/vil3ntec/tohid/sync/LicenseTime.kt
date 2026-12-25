package ir.vil3ntec.tohid.sync

// Only an authenticated response may set the epoch. The user's clock is
// consulted once for legacy installs which have never received an anchor.
internal data class RunningTime(val elapsed: Long, val boot: Long = -1, val network: Long? = null)
internal data class LicenseTime(val epoch: Long, val elapsed: Long, val boot: Long) {
  fun advance(sample: RunningTime, issued: Long?): LicenseTime {
    val restarted = sample.elapsed < elapsed ||
      (boot >= 0 && sample.boot >= 0 && sample.boot != boot)
    val delta = if (restarted) sample.elapsed else sample.elapsed - elapsed
    // A reboot can hide the powered-off interval. Prefer a system network
    // time estimate if already cached, without making a network request.
    val next = maxOf(epoch + delta, issued ?: 0L, if (restarted) sample.network ?: 0L else 0L)
    return LicenseTime(next, sample.elapsed, sample.boot)
  }
}
