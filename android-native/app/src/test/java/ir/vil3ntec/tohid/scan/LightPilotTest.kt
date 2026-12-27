package ir.vil3ntec.tohid.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 *  چراغِ خودکار، روی ساعتِ ساختگی.
 *
 *  اینجا همان جایی است که «حلقهٔ روشن‑خاموش» یا «چراغی که روشن ماند»
 *  گرفته می‌شود — دو چیزی که روی گوشیِ فروشنده پیدا کردنشان سخت است و
 *  اینجا در چند خط دیده می‌شوند.
 */
class LightPilotTest {

  private val flips = mutableListOf<Boolean>()
  private val pilot = LightPilot { on -> flips += on }
  private val lit: Boolean get() = flips.lastOrNull() == true

  private fun dark(spread: Int = 20, clipped: Float = 0f) =
    Look(luma = 30, roiLuma = 30, roiSpread = spread, roiClipped = clipped, samples = 4096)

  private fun bright(spread: Int = 120) =
    Look(luma = 140, roiLuma = 150, roiSpread = spread, roiClipped = 0f, samples = 4096)

  /** ناحیه‌ای که چراغ سوزانده — همان بازتاب روی پلاستیک */
  private fun burnt() =
    Look(luma = 200, roiLuma = 230, roiSpread = 12, roiClipped = 0.55f, samples = 4096)

  /** چراغ کار کرد: هم روشن‌تر شد هم کنتراست گرفت */
  private fun helped() =
    Look(luma = 110, roiLuma = 120, roiSpread = 90, roiClipped = 0.01f, samples = 4096)

  private fun start() {
    pilot.onFrame(dark(), 0)
    pilot.onFrame(dark(), 180)
    assertFalse(lit)
    pilot.onFrame(dark(), 360)
    assertTrue(lit)
  }

  private fun frames(from: Long, until: Long, scene: Look, lux: Float? = null) {
    for (ms in from..until step 100L) pilot.onFrame(scene, ms, lux)
  }

  @Test fun brightScenesAndDarkReadableLabelsNeedNoLight() {
    frames(0, 2000, bright())
    frames(2100, 4000, dark(spread = 140))
    assertTrue(flips.isEmpty())
  }

  @Test fun recentSuccessfulReadsSuppressTorch() {
    for (ms in 0L..4000L step 100L) {
      if (ms % 500L == 0L) pilot.sawCode(ms)
      pilot.onFrame(dark(), ms)
    }
    assertTrue(flips.isEmpty())
    frames(4100, 5300, dark())
    assertTrue(lit)
  }

  @Test fun aShadowAStallAndMissingFramesDoNotCountAsDarkness() {
    pilot.onFrame(dark(), 0)
    pilot.onFrame(bright(), 100)
    pilot.onFrame(dark(), 200)
    pilot.onFrame(Look.NOTHING, 300)
    pilot.onFrame(dark(), 600)
    pilot.onFrame(dark(), 1700)
    pilot.onFrame(dark(), 1800)
    assertTrue(flips.isEmpty())
  }

  @Test fun persistentDarknessTurnsItOnOnce() {
    start()
    frames(400, 18000, dark())
    assertEquals(listOf(true), flips)
  }

  @Test fun slowExposureAndOneBurntFrameDoNotSwitchItOff() {
    start()
    frames(400, 1400, burnt())
    frames(1500, 3000, helped())
    pilot.onFrame(burnt(), 3100)
    frames(3200, 5000, helped())
    assertEquals(listOf(true), flips)
  }

  @Test fun litFrameNeverCausesPeriodicBlinking() {
    start()
    frames(400, 24000, helped())
    assertEquals(listOf(true), flips)
  }

  @Test fun persistentGlareStopsAndTheSamePackageDoesNotFlicker() {
    start()
    frames(400, 4000, burnt())
    assertEquals(LightPilot.State.COOLDOWN, pilot.state)
    frames(4100, 36000, dark())
    assertEquals(listOf(true, false), flips)
    frames(36100, 37000, bright())
    frames(37100, 38000, dark())
    assertTrue(lit)
  }

  @Test fun lateGlareRequiresSustainedEvidence() {
    start()
    frames(400, 4000, helped())
    frames(4100, 5000, burnt())
    assertTrue(lit)
    frames(5100, 5500, burnt())
    assertFalse(lit)
  }

  @Test fun whitePackagingWithSharpBarsIsNotGlare() {
    start()
    frames(400, 9000, burnt().copy(roiSpread = 175))
    assertEquals(listOf(true), flips)
  }

  @Test fun successfulScansKeepTheLampOnForTheNextItem() {
    start()
    frames(400, 4000, helped())
    pilot.sawCode(4100)
    frames(4100, 5400, burnt())
    assertTrue(lit)
  }

  @Test fun movingAnItemCloserDoesNotTurnOffTheLight() {
    start()
    frames(400, 3000, helped())
    frames(3100, 6500, Look(150, 165, 70, .12f, 4096), 6f)
    assertTrue(lit)
  }

  @Test fun briefAmbientSpikeIsIgnoredButSustainedDaylightTurnsOff() {
    start()
    frames(400, 4000, helped(), 5f)
    frames(4100, 4600, helped(), 200f)
    frames(4700, 5000, helped(), 5f)
    assertTrue(lit)
    frames(5100, 6600, helped(), 200f)
    assertFalse(lit)
    frames(6700, 7600, dark(), 4f)
    assertTrue(lit)
  }

  @Test fun withoutSensorRequireSustainedRiseBeyondTorchBaseline() {
    start()
    frames(400, 4500, helped(), Float.NaN)
    frames(4600, 6500, bright().copy(luma = 185, roiLuma = 180))
    assertFalse(lit)
  }

  @Test fun sensorAloneDoesNotLightABrightBarcode() {
    frames(0, 2000, bright(), 0f)
    frames(2100, 3200, dark(), 250f)
    assertFalse(lit)
    frames(3300, 4300, dark().copy(roiLuma = 72), 6f)
    assertTrue(lit)
  }

  @Test fun closeAlwaysTurnsOffAndResetsEvidence() {
    start()
    pilot.close()
    assertFalse(lit)
    pilot.onFrame(dark(), 1000)
    assertFalse(lit)
    pilot.close()
    assertEquals(listOf(true, false, false), flips)
  }

  @Test fun manualOffWinsInDarkness() {
    start()
    pilot.byHand(false, 500)
    frames(600, 20000, dark())
    assertFalse(lit)
    frames(20500, 22000, dark())
    assertTrue(lit)
  }

  @Test fun manualOnWinsUntilOverrideExpires() {
    pilot.byHand(true, 0)
    frames(100, 19000, burnt())
    assertTrue(lit)
    frames(20000, 22000, burnt())
    assertFalse(lit)
  }
}
