package ir.vil3ntec.tohid.data.repo

import ir.vil3ntec.tohid.core.net.ApiJson
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionResponseTest {
  private fun read(json: String) = subscriptionFromResponse(ApiJson.format.parseToJsonElement(json).jsonObject)

  @Test fun activeTrialUsesItsOwnEndAndRemainingDays() {
    val plan = read("""{"status":"none","source":"trial","endsAt":0,"daysLeft":0,"trial":{"active":true,"endsAt":1900000000000,"daysLeft":14}}""")
    assertTrue(plan.trial)
    assertEquals(14, plan.daysLeft)
    assertEquals(1900000000000L, plan.endsAt)
  }

  @Test fun paidAndFreeAccountsIgnoreTrialHistory() {
    val paid = read("""{"source":"subscription","status":"active","daysLeft":30,"trial":{"active":true,"daysLeft":12}}""")
    assertFalse(paid.trial)
    assertEquals(30, paid.daysLeft)
    assertFalse(read("""{"source":"free","trial":{"active":false,"daysLeft":0}}""").trial)
  }

  @Test fun olderBooleanAndMissingTrialsStillDecode() {
    assertTrue(read("""{"trial":true,"daysLeft":7}""").trial)
    assertFalse(read("""{"status":"none","shop":null}""").trial)
  }
}
