package ir.vil3ntec.tohid.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidFeedVersionTest {
  @Test fun oldAndNewInstallationsReceiveTheCorrectRelease() {
    val installed = ReleaseVersion.androidFeedVersion("3.2.192")
    val next = ReleaseVersion.androidFeedVersion("3.2.193")
    assertEquals("3.2.10192", installed)
    assertTrue(ReleaseVersion.isNewer(installed, "3.2.191"))
    assertTrue(ReleaseVersion.isNewer(installed, "3.2.2412"))
    assertFalse(ReleaseVersion.isNewer("3.2.2412", installed))
    assertFalse(ReleaseVersion.isNewer(installed, installed))
    assertTrue(ReleaseVersion.isNewer(next, installed))
    assertEquals("3.2.192", ReleaseVersion.androidPublicVersion(installed))
    assertEquals("3.2.193", ReleaseVersion.androidPublicVersion(next))
  }

  @Test fun previewComparesFullVersionsWithOrWithoutAnInstalledChannelSuffix() {
    for (installed in listOf("3.2.193", "3.2.193-preview")) {
      val local = ReleaseVersion.androidFeedVersion(installed)
      assertFalse(ReleaseVersion.isNewer("3.2.10193-preview", local))
      assertFalse(ReleaseVersion.isNewer("3.2.10192-preview", local))
      assertTrue(ReleaseVersion.isNewer("3.2.10194-preview", local))
      assertTrue(ReleaseVersion.isNewer("3.3.1-preview", local))
    }
  }

  @Test fun previewKeepsItsChannelAndFutureLinesKeepTheirNumbers() {
    val preview = ReleaseVersion.androidFeedVersion("3.2.192-preview")
    assertEquals("3.2.10192-preview", preview)
    assertEquals("3.2.192-preview", ReleaseVersion.androidPublicVersion(preview))
    assertEquals("3.3.0", ReleaseVersion.androidFeedVersion("3.3.0"))
    assertTrue(ReleaseVersion.isNewer("3.3.0", "3.2.10191"))
  }
}
