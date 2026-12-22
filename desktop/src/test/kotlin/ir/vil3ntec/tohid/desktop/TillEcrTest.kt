package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.core.terminal.DevicePay
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.pay.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class TillEcrTest {
  private val reader = GpTerminal("counter.local:8443", "T001", "M001")
  private val order = GpOrder(reader, UUID.randomUUID().toString(), "sale", 12345, 5000, "basket")
  private fun response(id: String, vararg overrides: Pair<String, String>) = buildJsonObject {
    (mapOf("requestId" to id, "result" to "0", "terminalId" to "T001", "merchantId" to "M001",
      "amountAuthorized" to "123.45", "currencyCode" to "971", "signature" to "N",
      "hostRc" to "000", "approvalCode" to "008134") + overrides).forEach { (k,v) -> put(k,v) }
  }.toString()

  @Test fun requestContainsOnlyPaymentFields() {
    assertTrue(reader.valid())
    for (bad in listOf("http://pos", "pos@other", "pos/path", "pos:0", "pos:70000", "pos#fragment", "pos?x")) {
      assertFalse(reader.copy(host = bad).valid())
    }
    val request = Json.parseToJsonElement(order.request()).jsonObject
    assertEquals(setOf("operation", "requestId", "amount", "currencyCode"), request.keys)
    assertEquals("CP", request.getValue("operation").jsonPrimitive.content)
    assertEquals(12345L, request.getValue("amount").jsonPrimitive.long)
    assertEquals(order.id, request.getValue("requestId").jsonPrimitive.content)
    assertEquals("971", request.getValue("currencyCode").jsonPrimitive.content)
  }

  @Test fun onlyMatchingFullApprovalCanComplete() {
    assertTrue(order.decode(response(order.id), 1) is DevicePay.Verdict.Confirmed)
    val invalid = listOf("requestId" to "other", "terminalId" to "T002", "merchantId" to "M002",
      "operation" to "CC", "amountAuthorized" to "123.44", "amountAuthorized" to "12345",
      "amountAuthorized" to "123.451", "amountUnauthorized" to "0.01", "currencyCode" to "978",
      "signature" to "Y", "hostRc" to "999", "approvalCode" to "", "result" to "5", "result" to "9")
    for (pair in invalid) {
      assertFalse(pair.first, runCatching { order.decode(response(order.id, pair), 10) }.getOrNull() is DevicePay.Verdict.Confirmed)
    }
    assertTrue(runCatching { order.decode(response(order.id), 5000) }.isFailure)
    assertTrue(runCatching { order.decode("{}", 1) }.isFailure)
  }

  private fun scoped(test: suspend (TillEcr) -> Unit) = runBlocking {
    val ctx = DesktopContext
    val prefs = ctx.getSharedPreferences("tohid-ledger", 0)
    val saved = listOf("shop_role", "owner_shop_id").associateWith { prefs.getString(it, null) }
    val shop = "ecr-${UUID.randomUUID()}"
    prefs.edit().putString("shop_role", ShopRole.OWNER).putString("owner_shop_id", shop).commit()
    try {
      val ecr = TillEcr(ctx, "sale")
      assertTrue(ecr.configure(listOf(reader)))
      test(ecr)
    } finally {
      ctx.getSharedPreferences("counter-ecr", 0).edit().remove("devices:$shop").remove("charge:$shop:sale").commit()
      prefs.edit().apply { saved.forEach { (k,v) -> if (v == null) remove(k) else putString(k, v) } }.commit()
    }
  }

  private val draft = PayFlow.Draft(143.45, cash = "20")
  private fun id(payload: String) = Json.parseToJsonElement(payload).jsonObject.getValue("requestId").jsonPrimitive.content

  @Test fun recoveryReusesApprovalOnlyForSameSaleAndBasket() = scoped { ecr ->
    var calls = 0
    val paid = ecr.charge(reader, draft, "items", ShopData()) { calls++; response(id(it)) }
    assertTrue(paid is TillEcr.Result.Paid)
    val st = (paid as TillEcr.Result.Paid).settlement
    assertEquals(listOf(2000L,12345L), st.payments.map { it.amount })
    assertEquals("device", st.payments.last().verification)
    assertEquals("008134", st.payments.last().ref)
    val resumed = TillEcr(DesktopContext, "sale")
    assertFalse(resumed.accepts(Sale("sale")))
    assertTrue(resumed.accepts(Sale("sale", payments = PayFlow.saleFields(st).payments)))
    assertFalse(resumed.clearUnpaid(resumed.order()!!.id))
    assertEquals(TillEcr.Result.Review, resumed.charge(reader, draft, "other", ShopData()) { calls++; "" })
    assertEquals(paid, resumed.charge(reader, draft, "items", ShopData()) { calls++; "" })
    assertEquals(1, calls)
    resumed.posted()
    assertFalse(resumed.open())
  }

  @Test fun uncertainResultNeverRetriesOrFallsBackToCash() = scoped { ecr ->
    var calls = 0
    assertEquals(TillEcr.Result.Review, ecr.charge(reader, draft, "items", ShopData()) { calls++; error("interrupted") })
    val recovered = TillEcr(DesktopContext, "sale")
    assertEquals(TillEcr.Result.Review, recovered.charge(reader, draft, "items", ShopData()) { calls++; "" })
    assertEquals(1, calls)
    assertFalse(recovered.accepts(Sale("sale")))
    assertFalse(recovered.clearUnpaid("stale"))
    assertTrue(recovered.clearUnpaid(recovered.order()!!.id))
    assertTrue(recovered.accepts(Sale("sale")))
  }

  @Test fun failedConnectIsSafeForCashAndDoesNotMarkApproval() = scoped { ecr ->
    assertEquals(TillEcr.Result.Offline, ecr.charge(reader, draft, "items", ShopData()) { throw TerminalNotConnected() })
    assertFalse(ecr.open())
    assertTrue(ecr.accepts(Sale("sale")))
  }

  @Test fun simultaneousTapCannotStartSecondPayment() = scoped { ecr ->
    val entered = CompletableDeferred<Unit>()
    val finish = CompletableDeferred<Unit>()
    coroutineScope {
      val first = async {
        ecr.charge(reader, draft, "items", ShopData()) {
          entered.complete(Unit)
          runBlocking { withTimeout(10000) { finish.await() } }
          response(id(it))
        }
      }
      withTimeout(10000) { entered.await() }
      try {
        assertEquals(TillEcr.Result.Busy, ecr.charge(reader, draft, "items", ShopData()) { fail("repeated"); "" })
      } finally { finish.complete(Unit) }
      assertTrue(first.await() is TillEcr.Result.Paid)
    }
  }

  @Test fun declineDoesNotSaveOrConfirm() = scoped { ecr ->
    assertEquals(TillEcr.Result.Declined, ecr.charge(reader, draft, "items", ShopData()) { response(id(it), "result" to "1") })
    assertFalse(ecr.open())
  }

  @Test fun switchesBetweenShopsCannotReuseConnections() = scoped { ecr ->
    DesktopContext.getSharedPreferences("tohid-ledger", 0).edit().putString("owner_shop_id", "other-shop").commit()
    assertTrue(ecr.terminals().isEmpty())
    assertTrue(TillEcr(DesktopContext, "sale").terminals().isEmpty())
    assertEquals(TillEcr.Result.Review, ecr.charge(reader, draft, "items", ShopData()) { fail("network called"); "" })
  }
}
