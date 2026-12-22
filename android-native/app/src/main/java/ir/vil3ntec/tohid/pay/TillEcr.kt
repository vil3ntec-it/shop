package ir.vil3ntec.tohid.pay

import android.content.Context
import ir.vil3ntec.tohid.core.pay.Settlement
import ir.vil3ntec.tohid.core.terminal.*
import ir.vil3ntec.tohid.data.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Per shop and till. Never send an uncertain payment a second time after a timeout or restart. */
internal class TillEcr(private val app: Context, val sale: String) {
  private val prefs = app.getSharedPreferences("counter-ecr", Context.MODE_PRIVATE)
  private val shop = LedgerOwner.currentShop(app)
  private val profiles = "devices:$shop"
  private val slot = "charge:$shop:$sale"
  val available get() = !TrainingMode.on && shop.isNotBlank() && shop == LedgerOwner.currentShop(app) && sale.isNotBlank()
  val owner get() = available && ShopRole.current(app) == ShopRole.OWNER
  fun terminals(): List<GpTerminal> = if (!available) emptyList() else runCatching {
    Json.decodeFromString<List<GpTerminal>>(prefs.getString(profiles, null) ?: "[]").filter { it.valid() }
  }.getOrDefault(emptyList())
  fun open() = prefs.contains(slot)
  fun order(): GpOrder? = runCatching { Json.decodeFromString<GpOrder>(prefs.getString(slot, null) ?: return null) }.getOrNull()

  suspend fun configure(list: List<GpTerminal>): Boolean = withContext(Dispatchers.IO) {
    owner && list.size <= 12 && list.all { it.valid() } && list.distinctBy { it.tid }.size == list.size &&
      prefs.edit().putString(profiles, Json.encodeToString(list)).commit()
  }

  /** Only after a separate check of the device journal by the owner. No receipt is invented. */
  suspend fun clearUnpaid(id: String): Boolean = withContext(Dispatchers.IO) {
    if (!lock.tryLock()) return@withContext false
    try {
      val current = order()
      owner && current != null && current.id == id && current.reference == null &&
        prefs.edit().remove(slot).commit()
    } finally { lock.unlock() }
  }

  private fun write(order: GpOrder) = prefs.edit().putString(slot, Json.encodeToString(order)).commit()

  sealed interface Result {
    data class Paid(val settlement: Settlement) : Result
    data object Review : Result
    data object Declined : Result
    data object Offline : Result
    data object Busy : Result
  }

  suspend fun charge(
    terminal: GpTerminal, draft: PayFlow.Draft, cart: String, ledger: ShopData,
    send: (String) -> String = terminal::exchange,
  ): Result = withContext(Dispatchers.IO) {
    if (!lock.tryLock()) return@withContext Result.Busy
    try {
      if (!available || cart.isBlank() || terminal !in terminals() || !terminal.valid() ||
        "afpay_card" in PayMethodsPref.off(app) || ledger.sales.any { it.id == sale }) return@withContext Result.Review
      val due = (HesabPaySettle.due(draft.total, draft) as? HesabPaySettle.Due.Amount)?.minor ?: return@withContext Result.Review
      val fingerprint = ImageBank.sha256("$cart\n$draft".encodeToByteArray())
      val current = order()
      val order = current ?: GpOrder(terminal, UUID.randomUUID().toString(), sale, due, System.currentTimeMillis() + 120_000, fingerprint)
      if (order.fingerprint != fingerprint || order.sale != sale || order.minor != due || order.terminal != terminal)
        return@withContext Result.Review
      val verdict = if (current == null) {
        val request = order.request()
        if (open() || !write(order) || !available) return@withContext Result.Review
        val response = try { send(request) } catch (_: TerminalNotConnected) {
          return@withContext if (prefs.edit().remove(slot).commit()) Result.Offline else Result.Review
        }
        order.decode(response, System.currentTimeMillis())
      } else {
        val ref = current.reference ?: return@withContext Result.Review
        DevicePay.verdict(order.attempt(), DeviceReceipt(order.id, sale, due, "AFN", DeviceReceipt.Status.APPROVED, ref))
      }
      if (verdict is DevicePay.Verdict.None && verdict.status == DeviceReceipt.Status.DECLINED) {
        if (!prefs.edit().remove(slot).commit()) return@withContext Result.Review
        return@withContext Result.Declined
      }
      if (verdict !is DevicePay.Verdict.Confirmed || !available || order()?.id != order.id) return@withContext Result.Review
      if (!write(order.copy(reference = verdict.row.ref))) return@withContext Result.Review
      val settled = DevicePaySettle.settle(draft.total, draft, sale, order.attempt(), verdict).valueOrNull()
      if (settled == null) Result.Review else Result.Paid(settled)
    } catch (cancel: CancellationException) {
      throw cancel
    } catch (_: Exception) {
      Result.Review
    } finally { lock.unlock() }
  }

  fun accepts(posted: Sale): Boolean {
    if (!open()) return posted.payments.orEmpty().none { it.verification == DevicePay.DEVICE }
    val current = order() ?: return false
    val payment = posted.payments.orEmpty().singleOrNull { it.verification == DevicePay.DEVICE } ?: return false
    return available && current.sale == sale && posted.id == sale && current.reference != null &&
      payment.status == ir.vil3ntec.tohid.core.pay.PayStatus.CONFIRMED && payment.ref == current.reference && payment.method == "afpay_card" && payment.amountMinor == current.minor
  }

  fun posted() { if (open()) prefs.edit().remove(slot).apply() }

  companion object { private val lock = Mutex() }
}
