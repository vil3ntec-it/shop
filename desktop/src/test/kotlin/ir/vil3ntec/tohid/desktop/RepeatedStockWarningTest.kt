package ir.vil3ntec.tohid.desktop

import androidx.compose.material3.SnackbarHostState
import ir.vil3ntec.tohid.ui.v3.V3Toasts
import ir.vil3ntec.tohid.ui.theme.V3Tone
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepeatedStockWarningTest {
  @Test fun repeatedTapsShowOneWarningPerItemUntilDismissed() = runBlocking {
    val host = SnackbarHostState()
    val toasts = V3Toasts(host, this)
    repeat(10) { toasts.show("Milk", V3Tone.WARNING) }
    repeat(10) { toasts.show("Tea", V3Tone.WARNING) }
    yield()
    assertEquals("Milk", host.currentSnackbarData?.visuals?.message)
    host.currentSnackbarData!!.dismiss()
    yield()
    yield()
    assertEquals("Tea", host.currentSnackbarData?.visuals?.message)
    host.currentSnackbarData!!.dismiss()
    yield()
    assertNull(host.currentSnackbarData)
    toasts.show("Milk", V3Tone.WARNING)
    yield()
    assertEquals("Milk", host.currentSnackbarData?.visuals?.message)
    host.currentSnackbarData!!.dismiss()
  }
}
