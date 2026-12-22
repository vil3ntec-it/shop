package ir.vil3ntec.tohid.pay

import ir.vil3ntec.tohid.core.terminal.DeviceAttempt
import ir.vil3ntec.tohid.core.terminal.DevicePay
import ir.vil3ntec.tohid.core.terminal.DeviceReceipt
import ir.vil3ntec.tohid.core.terminal.ManualCardTerminal
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/** GP PAY REST API v1.2 CP. Only trusted TLS endpoints, including a shop's TLS bridge
 * to a wired terminal. Never follow a redirect or accept an unauthenticated LAN reply.
 * https://integrations.onepos.eu/gp-pay/GP-PAY-REST-API_v1.2.pdf */
@Serializable
internal data class GpTerminal(val host: String, val tid: String, val mid: String) {
  fun valid(): Boolean {
    val port = host.substringAfter(':', "20008").toIntOrNull() ?: return false
    val name = host.substringBefore(':')
    return port in 1..65535 && host.length <= 255 && host.matches(Regex("[A-Za-z0-9.-]+(:[0-9]{1,5})?")) &&
      name.split('.').all { it.length in 1..63 && !it.startsWith('-') && !it.endsWith('-') } &&
      listOf(tid, mid).all { it.matches(Regex("[A-Za-z0-9-]{1,32}")) }
  }

  fun exchange(payload: String): String {
    require(valid())
    val authority = if (':' in host) host else "$host:20008"
    val con = URL("https://$authority/api/v1/pos/transaction").openConnection() as HttpURLConnection
    try {
      con.instanceFollowRedirects = false
      con.connectTimeout = 5_000
      con.readTimeout = 90_000
      con.requestMethod = "POST"
      con.setRequestProperty("Content-Type", "application/json")
      con.setRequestProperty("Accept", "application/json")
      con.doOutput = true
      val bytes = payload.encodeToByteArray()
      con.setFixedLengthStreamingMode(bytes.size)
      // Failing before the first byte is written is different from losing the reply.
      val stream = try { con.outputStream } catch (_: Exception) { throw TerminalNotConnected() }
      stream.use { it.write(bytes) }
      require(con.responseCode == 200)
      val buffer = ByteArray(65537)
      var used = 0
      con.inputStream.use {
        while (used < buffer.size) {
          val count = it.read(buffer, used, buffer.size - used)
          if (count < 0) break
          require(count > 0)
          used += count
        }
      }
      require(used < buffer.size)
      return buffer.decodeToString(endIndex = used, throwOnInvalidSequence = true)
    } finally {
      con.disconnect()
    }
  }
}

internal class TerminalNotConnected : Exception()

@Serializable
internal data class GpOrder(
  val terminal: GpTerminal, val id: String, val sale: String, val minor: Long,
  val until: Long, val fingerprint: String, val reference: String? = null,
) {
  fun attempt() = DeviceAttempt(sale, minor, id, until)
  fun request(): String {
    require(terminal.valid() && minor in 1..ManualCardTerminal.MAX_AMOUNT && sale.isNotBlank())
    return buildJsonObject {
      put("operation", "CP")
      put("requestId", id)
      put("amount", minor)
      put("currencyCode", "971")
    }.toString()
  }

  // Discard raw terminal responses, cardholder details and receipt text after validating approval.
  fun decode(body: String, now: Long): DevicePay.Verdict {
    val r = Json.parseToJsonElement(body).jsonObject
    fun field(k: String) = (r[k] as? JsonPrimitive)?.contentOrNull
    require(now < until && field("requestId") == id && field("terminalId") == terminal.tid &&
      field("merchantId") == terminal.mid && field("currencyCode") == "971")
    require(field("operation") == null || field("operation") == "CP")
    val status = when (field("result")) {
      "0" -> DeviceReceipt.Status.APPROVED
      "1" -> DeviceReceipt.Status.DECLINED
      else -> return DevicePay.Verdict.Waiting
    }
    if (status == DeviceReceipt.Status.APPROVED) {
      require(field("signature") == "N" && field("hostRc") == "000")
      require(amount(field("amountAuthorized")) == minor)
      if ("amountUnauthorized" in r) require(amount(field("amountUnauthorized")) == 0L)
    }
    // Bind the echoed UUID to the journaled sale. Never take a sale ID from the current screen.
    return DevicePay.verdict(attempt(), DeviceReceipt(id, sale, minor, "AFN", status, field("approvalCode").orEmpty()))
  }

  private fun amount(text: String?): Long {
    require(text != null && text.matches(Regex("[0-9]{1,14}([.][0-9]{1,2})?")))
    return text.substringBefore('.').toLong() * 100 + text.substringAfter('.', "").padEnd(2, '0').toLong()
  }
}
