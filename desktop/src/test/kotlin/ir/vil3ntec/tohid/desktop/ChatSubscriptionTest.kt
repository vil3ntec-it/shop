package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.i18n.StrSimpleAsk
import ir.vil3ntec.tohid.core.model.SupportMessageDto
import ir.vil3ntec.tohid.core.report.SimpleAsk
import ir.vil3ntec.tohid.core.report.SimpleAsk.Template
import ir.vil3ntec.tohid.data.ChatSubscription
import ir.vil3ntec.tohid.data.ChatSubscription.Result
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ChatSubscriptionTest {
  private val chat = ChatSubscription
  @Test fun onlyDeliberateCodes() {
    for (value in listOf("۰۰۱۲۳۴", "کد اشتراک شما: ۰۰۱۲۳۴", "subscription code 001234", "د ګډون کوډ: ٠٠١٢٣٤")) {
      assertEquals("001234", chat.extract(value))
    }
    val offline = "A1234-".repeat(27) + "XYZ"
    assertEquals(offline.replace("-", ""), chat.extract("کد آفلاین\n$offline"))
    for (s in listOf("12", "1234567", "login code 123456", "کد تایید ۱۲۳۴۵۶", "123456 432101", "فروش ۱۲۳۴۵۶ افغانی", "order: 123456", "123-456")) {
      assertNull(chat.extract(s))
    }
  }
  @Test fun offersFromHumanSupportOnly() {
    val message = SupportMessageDto(id = "m", sender = "admin", body = "123456")
    assertEquals("123456", chat.offer(message))
    for (m in listOf(message.copy(sender = "user"), message.copy(sender = "system"), message.copy(kind = "image"), message.copy(id = ""))) {
      assertNull(chat.offer(m))
    }
  }
  @Test fun explicitServerApprovalAndNewLicenseAreBothRequired() = runBlocking {
    assertEquals(Result.UNKNOWN, chat.outcome(false, "granted"))
    assertEquals(Result.UNKNOWN, chat.outcome(true, "ok"))
    assertEquals(Result.UNKNOWN, chat.outcome(true, null))
    assertEquals(Result.GRANTED, chat.outcome(true, "granted"))
    for (r in Result.entries) {
      val reply = chat.execute({ true }, { r }, { true })
      assertEquals(r == Result.GRANTED, reply == StrAccount.activated)
    }
    assertEquals(StrSimpleAsk.chatUsed, chat.execute({ true }, { Result.USED }, { error("offline") }))
    assertEquals(StrSimpleAsk.chatUnconfirmed, chat.execute({ true }, { error("offline") }, { true }))
    assertEquals(StrSimpleAsk.chatPending, chat.execute({ true }, { Result.GRANTED }, { false }))
    var valid = true
    assertEquals(StrSimpleAsk.chatUnconfirmed, chat.execute({ valid }, { valid = false; Result.GRANTED }, { true }))
  }
  @Test fun noSuccessBeforeServerAndNoDoubleSubmit() = runBlocking {
    val wait = CompletableDeferred<Result>()
    var sends = 0
    val first = async(start = CoroutineStart.UNDISPATCHED) { chat.execute({ true }, { sends++; wait.await() }, { true }) }
    assertFalse(first.isCompleted)
    assertEquals(StrSimpleAsk.chatChecking, chat.execute({ true }, { sends++; Result.GRANTED }, { true }))
    assertEquals(1, sends)
    wait.complete(Result.GRANTED)
    assertEquals(StrAccount.activated, first.await())
  }
  @Test fun naturalReadOnlyQueries() {
    fun match(text: String) = SimpleAsk.chat(text, SimpleAsk.Catalog(), 1405, 3, null).parsed.query
    assertEquals(Template.PROFIT, match("لطفاً بگو امروز مفدا چقدر بود؟")?.template)
    assertEquals(Template.SALES, match("میشه فروش امروز رو بهم بگی؟")?.template)
    assertEquals(Template.PROFIT, match("please show me porfit today")?.template)
    assertEquals(Template.EXPENSES, match("لګښټ نن")?.template)
    assertNull(match("sale 123456"))
    assertNull(match("فروش دیروز"))
  }
  @Test fun oneTypoInReportPhrasesOnly() {
    assertTrue(SimpleAsk.mentions(SimpleAsk.tokens("کدام کالا بیشترین فروض را دارد"), "بیشترین فروش"))
    assertTrue(SimpleAsk.mentions(SimpleAsk.tokens("کدام کالا بیشرتین فروش را دارد"), "بیشترین فروش"))
    assertTrue(SimpleAsk.mentions(SimpleAsk.tokens("show overude customers"), "overdue"))
    assertFalse(SimpleAsk.mentions(SimpleAsk.tokens("show overude customres"), "overdue customers"))
    assertFalse(SimpleAsk.mentions(SimpleAsk.tokens("cash 12000"), "cash 13000"))
  }
  @Test fun suggestButDoNotSilentlyChooseNames() {
    val catalog = SimpleAsk.Catalog(products = listOf(SimpleAsk.Named("1", "شکلات"), SimpleAsk.Named("2", "شکلاتی")))
    val result = SimpleAsk.chat("موجودی شلکات", catalog, 1405, 3, null)
    assertNull(result.parsed.query)
    assertEquals(listOf("موجودی شکلات"), result.suggestions)
  }
}
