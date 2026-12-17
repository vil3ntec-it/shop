package ir.vil3ntec.tohid.pay

import ir.vil3ntec.tohid.BuildConfig
import ir.vil3ntec.tohid.pay.platform.HesabPayNotice
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

class HesabPayNoticeChannelTest {
  @Test fun previewDoesNotOfferNotificationAccess() {
    assertFalse(HesabPayNotice.SUPPORTED)
  }

  @Test fun directDistributionExcludesTheListenerImplementation() {
    if (BuildConfig.STORE != "direct") return
    try {
      Class.forName("ir.vil3ntec.tohid.pay.platform.HesabPayNoticeService", false, javaClass.classLoader)
      fail("Direct APK must not include the notification listener")
    } catch (_: ClassNotFoundException) {
      // The service belongs exclusively to the store source set.
    }
  }
}
