package ir.vil3ntec.tohid.data

import android.content.Context
import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.net.ApiFailure
import ir.vil3ntec.tohid.core.net.TokenStore
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.sync.LicenseGuard
import ir.vil3ntec.tohid.sync.SyncStore
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*

internal object TrialCredit {
  fun documents(base: ShopData, next: ShopData): List<JsonObject> = buildList {
    if (base.sales !== next.sales) {
      val prior = base.sales.associateBy { it.id }
      for (sale in next.sales) {
        if (sale.debtGiven <= 0) continue
        val old = prior[sale.id]
        if (old?.debtGiven == sale.debtGiven && old.debtorId == sale.debtorId) continue
        add(buildJsonObject {
          put("table", "sales"); put("id", sale.id)
          put("debtorId", sale.debtorId.orEmpty()); put("debtGiven", sale.debtGiven)
        })
      }
    }
    if (base.transactions !== next.transactions) {
      val prior = base.transactions.associateBy { it.id }
      for (row in next.transactions) {
        if (row.type != "give" || row.amount <= 0) continue
        val old = prior[row.id]
        if (old?.type == row.type && old.amount == row.amount && old.debtorId == row.debtorId &&
          old.refId == row.refId && old.kind == row.kind) continue
        add(buildJsonObject {
          put("table", "transactions"); put("id", row.id); put("type", row.type)
          put("debtorId", row.debtorId); put("amount", row.amount)
          row.kind?.let { put("kind", it) }
          row.refId?.let { put("refId", it) }
        })
      }
    }
  }

  suspend fun authorize(context: Context, docs: List<JsonObject>): String? {
    // Anonymous stores are inaccessible behind the account gate; no network in demo/test ledgers.
    if (!TokenStore(context).signedIn) return null
    val license = LicenseGuard.status(context, SyncStore(context))
    if (license.payload?.plan != "trial" && "debtors" in license.features) return null
    return try {
      val result = Backend.api(context).post("/license/trial-credit", buildJsonObject { put("documents", JsonArray(docs)) })
      if (result["approved"]?.jsonPrimitive?.booleanOrNull == true) null else StrAccount.trialCreditOnline
    } catch (e: CancellationException) {
      throw e
    } catch (e: ApiFailure) {
      e.userMessage
    } catch (_: Exception) {
      StrAccount.trialCreditOnline
    }
  }
}
