package ir.vil3ntec.tohid.ios

import ir.vil3ntec.tohid.core.net.SessionFields
import ir.vil3ntec.tohid.ios.jvm.synchronized as ledgerLock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionLockIosTest {
  @Test
  fun sessionAccessDoesNotWaitForLedgerNotification() = runBlocking {
    val fields = SessionFields()
    fields.edit().putLong("until", 1L).commit()
    val start = CompletableDeferred<Unit>()
    val result = CompletableDeferred<Long>()
    val reader = launch(Dispatchers.Default) {
      start.await()
      val old = fields.getLong("until", 0L)
      fields.edit().putLong("until", old + 1).commit()
      result.complete(fields.getLong("until", 0L))
    }
    // The backing ledger lock must be released even when reproducing the old deadlock.
    val observed = ledgerLock(Unit) {
      start.complete(Unit)
      runBlocking { withTimeoutOrNull(5_000) { result.await() } }
    }
    reader.join()
    assertEquals(2L, observed)
  }
}
