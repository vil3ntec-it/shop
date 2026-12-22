package ir.vil3ntec.tohid.data

import android.content.Context
import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.i18n.StrSimpleAsk
import ir.vil3ntec.tohid.core.model.SupportMessageDto
import ir.vil3ntec.tohid.core.net.ApiFailure
import ir.vil3ntec.tohid.core.net.ApiResult
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.sync.License
import ir.vil3ntec.tohid.sync.LicenseGuard
import ir.vil3ntec.tohid.sync.OfflineCode
import ir.vil3ntec.tohid.sync.SyncStore
import ir.vil3ntec.tohid.sync.Syncer
import ir.vil3ntec.tohid.sync.v1.HeartbeatCache
import ir.vil3ntec.tohid.ui.screens.SubscriptionPulse
import ir.vil3ntec.tohid.ui.v3.account.AccountSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

internal object ChatSubscription {
  private val lock = Mutex()
  private val spaces = Regex("\\s+")
  private val label = Regex(
    """(?i)^(?:(?:لطفا |این )?(?:کد (?:فعال سازی |فعالسازی )?(?:اشتراک|آفلاین|افلاین|ویژه|vip)|اشتراک|د ګډون کوډ|د ګډون کود|(?:your )?(?:subscription|offline|activation|vip)(?: code)?)(?: شما| من| شماست| is)?\s*[:：=ـ-]?\s*)""" // داده: واژگان تشخیص کد اشتراک در پیام
  )
  private val six = Regex("[0-9۰-۹٠-٩]{6}")
  private val offline = Regex("""(?i)(?:[a-z0-9۰-۹٠-٩]{5}[-\s]?){27}[a-z0-9۰-۹٠-٩]{3}""")

  fun extract(input: String): String? {
    if (input.length > 500) return null
    val value = input.trim().replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ')
      .replace("\u0650", "").replace(spaces, " ")
      .replaceFirst(label, "").trim().trimEnd('.', '!', '۔')
    if (!six.matches(value) && !offline.matches(value)) return null
    return OfflineCode.normalized(value)
  }

  fun offer(message: SupportMessageDto): String? =
    if (message.sender == "admin" && message.kind == "text" && message.id.isNotBlank()) extract(message.body) else null

  enum class Reply {
    ACTIVE, USED, EXPIRED, COVERED, PENDING, INVALID, SIGN_IN, BUSY, UNCONFIRMED;

    val text: String get() = when (this) {
      ACTIVE -> StrAccount.activated
      USED -> StrSimpleAsk.chatUsed
      EXPIRED -> StrSimpleAsk.chatExpired
      COVERED -> StrSimpleAsk.chatCovered
      PENDING -> StrSimpleAsk.chatPending
      INVALID -> StrSimpleAsk.chatInvalid
      SIGN_IN -> StrAccount.redeemSignIn
      BUSY -> StrSimpleAsk.chatChecking
      UNCONFIRMED -> StrSimpleAsk.chatUnconfirmed
    }
  }

  enum class Result { GRANTED, USED, EXPIRED, COVERED, UNKNOWN }

  fun outcome(ok: Boolean, status: String?): Result = if (!ok) Result.UNKNOWN else when (status) {
    "granted" -> Result.GRANTED
    "already" -> Result.USED
    "expired" -> Result.EXPIRED
    "covered" -> Result.COVERED
    else -> Result.UNKNOWN
  }

  suspend fun redeem(context: Context, store: ShopStore, state: SyncStore, input: String): Reply {
    val code = extract(input) ?: return Reply.UNCONFIRMED
    val account = state.accountId
    val shop = ShopRole.shopId(context)
    fun sameSession() = account.isNotBlank() && account == state.accountId &&
      shop.isNotBlank() && shop == ShopRole.shopId(context) &&
      ShopRole.current(context) == ShopRole.OWNER && !TrainingMode.active.value &&
      Backend.isReady(context) && Backend.tokens(context).signedIn

    if (!sameSession()) return Reply.SIGN_IN
    return execute(::sameSession, submit = {
      if (code.length == 6) {
        when (val response = Backend.support(context).redeemVip(code)) {
          is ApiResult.Failure -> throw response.error
          is ApiResult.Success -> {
            val sub = response.value.subscription
            if (response.value.ok && sub?.active == true && sub.status == "active") Result.GRANTED else Result.UNKNOWN
          }
        }
      } else {
        val reply = Backend.sync(context).redeemOffline(code, LicenseGuard.computerId(context), registeredOnly = true)
        val ok = reply["ok"] as? JsonPrimitive
        outcome(ok != null && !ok.isString && ok.booleanOrNull == true, (reply["status"] as? JsonPrimitive)?.content)
      }
    }, refresh = {
      HeartbeatCache(context).forget()
      val license = Syncer(store, state, context).refreshChatLicense(android.os.Build.MODEL ?: "KARMOD3")
      if (sameSession()) {
        SubscriptionPulse.refresh(context, force = true)
        AccountSession.changed()
      }
      license.state == License.State.ACTIVE
    })
  }

  suspend fun execute(sameSession: () -> Boolean, submit: suspend () -> Result, refresh: suspend () -> Boolean): Reply {
    if (!lock.tryLock()) return Reply.BUSY
    var accepted = false
    var used = false
    try {
      if (!sameSession()) return Reply.UNCONFIRMED
      val result = submit()
      if (!sameSession()) return Reply.UNCONFIRMED
      when (result) {
        Result.UNKNOWN -> return Reply.UNCONFIRMED
        Result.EXPIRED -> return Reply.EXPIRED
        Result.COVERED -> return Reply.COVERED
        Result.USED, Result.GRANTED -> {
          used = result == Result.USED
          accepted = result == Result.GRANTED
          val active = refresh()
          if (!sameSession()) return Reply.UNCONFIRMED
          if (!accepted) return Reply.USED
          return if (active) Reply.ACTIVE else Reply.PENDING
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!sameSession()) return Reply.UNCONFIRMED
      if (used) return Reply.USED
      if (accepted) return Reply.PENDING
      return when ((e as? ApiFailure)?.code) {
        "code_used", "code_used_elsewhere" -> Reply.USED
        "code_expired" -> Reply.EXPIRED
        "bad_code", "bad_offline_code", "code_inactive", "code_revoked", "computer_mismatch", "account_mismatch" -> Reply.INVALID
        else -> Reply.UNCONFIRMED
      }
    } finally {
      lock.unlock()
    }
  }
}
