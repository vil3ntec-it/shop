package ir.vil3ntec.tohid.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidFeedVersionTest {
  @Test fun oldAndNewInstallationsReceiveTheCorrectRelease() {
    val installed = ReleaseVersion.androidFeedVersion("3.2.191")
    val next = ReleaseVersion.androidFeedVersion("3.2.192")
    assertEquals("3.2.10191", installed)
    assertTrue(ReleaseVersion.isNewer(installed, "3.2.2412"))
    assertFalse(ReleaseVersion.isNewer("3.2.2412", installed))
    assertFalse(ReleaseVersion.isNewer(installed, installed))
    assertTrue(ReleaseVersion.isNewer(next, installed))
    assertEquals("3.2.192", ReleaseVersion.androidPublicVersion(next))
  }

  @Test fun previewKeepsItsChannelAndFutureLinesKeepTheirNumbers() {
    val preview = ReleaseVersion.androidFeedVersion("3.2.191-preview")
    assertEquals("3.2.10191-preview", preview)
    assertEquals("3.2.191-preview", ReleaseVersion.androidPublicVersion(preview))
    assertEquals("3.3.0", ReleaseVersion.androidFeedVersion("3.3.0"))
    assertTrue(ReleaseVersion.isNewer("3.3.0", "3.2.10191"))
  }
}
