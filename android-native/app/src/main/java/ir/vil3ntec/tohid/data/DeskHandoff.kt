package ir.vil3ntec.tohid.data

import android.content.Context
import ir.vil3ntec.tohid.core.server.DataPartition
import ir.vil3ntec.tohid.sync.SyncStore
import ir.vil3ntec.tohid.sync.v1.SyncStateV1
import ir.vil3ntec.tohid.sync.v1.SyncV1Engine

/** A local handoff is replayable until ledger bytes, preferences and owner all agree. */
internal object DeskHandoff {
  private const val PREFS = "daily-shop-desk-handoff"
  private fun state(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
  fun pending(context: Context) = state(context).contains("to")

  fun prepare(context: Context, store: ShopStore, user: String, from: String, to: String, fromShop: String, toShop: String) {
    check(!pending(context))
    CartStore.awaitWrites()
    if (!DataPartition.isAdditionalBusiness(fromShop)) CartStore.primaryDraft(context, from, restoring = false)
    store.snapshotBusiness(BranchDesk.vaultOf(context, from))
    AccountVault.businessPrefs(context, from, restoring = false)
    SyncStore(context).businessLicense(from, restoring = false)
    check(state(context).edit().putString("user", user).putString("from", from).putString("to", to)
      .putString("fromShop", fromShop).putString("toShop", toShop).commit())
  }

  fun resume(context: Context, store: ShopStore) {
    val p = state(context)
    val engine = SyncV1Engine.of(context)
    synchronized(engine) {
      val to = p.getString("to", null) ?: return
      val user = requireNotNull(p.getString("user", null))
      val from = requireNotNull(p.getString("from", null))
      val fromShop = requireNotNull(p.getString("fromShop", null))
      val toShop = requireNotNull(p.getString("toShop", null))
      store.installBusiness(to)
      if (!DataPartition.isAdditionalBusiness(toShop)) CartStore.primaryDraft(context, to, restoring = true)
      AccountVault.businessPrefs(context, to, restoring = true)
      if (!DataPartition.isAdditionalBusiness(fromShop)) PhotoStore.parkBusiness(context, from)
      if (!DataPartition.isAdditionalBusiness(toShop)) PhotoStore.restoreBusiness(context, to)
      ir.vil3ntec.tohid.sync.PhotoSync.forget(context)
      BranchDesk.reset(context)
      ShopRole.forget(context)
      val sync = SyncStore(context)
      if (LedgerOwner.currentUser(context) == user) sync.forgetSyncState() else sync.forgetAccountState()
      sync.businessLicense(to, restoring = true)
      sync.accountId = user
      LedgerOwner.remember(context, user, toShop)
      SyncStateV1.setCurrentAccount(context, user)
      engine.rebind(force = true)
      check(p.edit().clear().commit())
    }
  }
}
