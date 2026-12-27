package ir.vil3ntec.tohid.scan

/**
 * Per camera session, driven on the UI thread with monotonic milliseconds.
 * Never switch the torch off to sample the room. Its own light affects the
 * camera, so compare against the settled lit scene or independent lux readings.
 */
class LightPilot(private val torch: (Boolean) -> Unit) {
  enum class State { OFF, ON, COOLDOWN }

  var state = State.OFF
    private set
  val lit: Boolean get() = state == State.ON

  private var lastFrame: Long? = null
  private var decodedAt: Long? = null
  private var manualUntil = 0L
  private var changedAt = 0L
  private var darkLuma = 0
  private var litScene: Look? = null
  private val dark = Evidence()
  private val glare = Evidence()
  private val bright = Evidence()

  // A single frame or two frames separated by a camera stall are not a trend.
  private class Evidence {
    private var since = 0L
    private var count = 0
    fun reset() { count = 0 }
    fun sustained(matches: Boolean, now: Long, duration: Long): Boolean {
      if (!matches) { reset(); return false }
      if (count++ == 0) since = now
      return count >= 3 && now - since >= duration
    }
  }

  fun onFrame(look: Look, now: Long, lux: Float? = null) {
    val previous = lastFrame
    lastFrame = now
    if (!look.usable || (previous != null && now - previous !in 0L..750L)) resetEvidence()
    if (!look.usable || now < manualUntil) return
    val recentlyRead = decodedAt?.let { now - it in 0L..650L } == true
    val ambient = lux?.takeIf { it.isFinite() && it >= 0f }
    when (state) {
      State.OFF -> {
        // Low ambient light can justify helping a slightly brighter, flat frame.
        val low = look.roiLuma <= 62 || (ambient != null && ambient < 12f && look.roiLuma <= 78)
        val needsLight = !recentlyRead && low && look.roiSpread <= 45 &&
          (ambient == null || ambient < 100f)
        if (dark.sustained(needsLight, now, 320)) {
          darkLuma = look.roiLuma
          change(State.ON, now)
        }
      }
      State.ON -> {
        if (now - changedAt < 900) return
        val base = litScene ?: look.also { litScene = it }
        // A white label with crisp black bars is not glare.
        val washedOut = look.roiClipped >= .32f && look.roiLuma >= 185 && look.roiSpread < 55
        val roomLit = if (ambient != null) ambient >= 120f else
          look.luma >= 150 && look.luma >= base.luma + 40 && look.roiLuma >= base.roiLuma + 28
        val reflection = glare.sustained(!recentlyRead && washedOut, now, 1200)
        val daylight = bright.sustained(roomLit && look.roiLuma >= 100 && !washedOut, now, 1200)
        if (now - changedAt >= 2500) {
          if (reflection) change(State.COOLDOWN, now)
          else if (daylight) change(State.OFF, now)
        }
      }
      State.COOLDOWN -> {
        // Do not repeatedly illuminate the same reflective package.
        if (now - changedAt >= 2500 && (look.roiLuma >= 95 ||
            kotlin.math.abs(look.roiLuma - darkLuma) >= 18)) {
          state = State.OFF
        }
      }
    }
  }

  fun sawCode(now: Long) {
    decodedAt = now
    dark.reset()
    glare.reset()
  }

  fun byHand(on: Boolean, now: Long) {
    manualUntil = now + 20_000
    change(if (on) State.ON else State.OFF, now)
  }

  fun close() {
    manualUntil = 0
    decodedAt = null
    lastFrame = null
    change(State.OFF, 0)
  }

  private fun change(next: State, now: Long) {
    resetEvidence()
    state = next
    changedAt = now
    litScene = null
    torch(lit)
  }

  private fun resetEvidence() {
    dark.reset()
    glare.reset()
    bright.reset()
  }
}
