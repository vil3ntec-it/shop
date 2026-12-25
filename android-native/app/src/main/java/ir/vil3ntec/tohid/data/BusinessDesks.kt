package ir.vil3ntec.tohid.data

import android.content.Context
import ir.vil3ntec.tohid.core.net.ApiFailure
import ir.vil3ntec.tohid.core.net.ApiJson
import ir.vil3ntec.tohid.core.server.DataPartition
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.platform.ServerSwitchAndroid
import ir.vil3ntec.tohid.sync.v1.SyncV1Engine
import ir.vil3ntec.tohid.sync.v3.SyncV3Runner
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class BusinessDesk(val id: String, val name: String, val role: String, val businessType: String)

@Serializable
data class BusinessBook(val enabled: Boolean = false, val workspaces: List<BusinessDesk> = emptyList(),
  val canCreate: Boolean? = null, val visibleTypes: List<String>? = null, val unavailableIds: List<String> = emptyList(),
  val typeTitles: Map<String, String> = emptyMap()) {
  fun labels(): Map<String, String> {
    val labels = BusinessProfile.entries.associateTo(linkedMapOf()) { it.key to it.title }
    for (key in visibleTypes.orEmpty()) {
      if (key in labels || BusinessProfile.supported(key) == null) continue
      val title = typeTitles[key]?.trim() ?: continue
      if (title.length in 1..80 && title.none { it.isISOControl() }) labels[key] = title
    }
    return labels
  }
}

object BusinessDesks {
  private val changes = Mutex()
  /** Do not switch shops between taking a ledger snapshot and reading its photos or documents. */
  internal suspend fun <T> inCurrentDesk(block: suspend () -> T): T = changes.withLock { block() }
  private val profileLookup = Mutex()
  private val catalogLock = Mutex()
  private val catalogChanges = kotlinx.coroutines.flow.MutableStateFlow(0L)
  val catalogRevision: kotlinx.coroutines.flow.StateFlow<Long> get() = catalogChanges
  private val channel get() = if (ir.vil3ntec.tohid.BuildConfig.PREVIEW || ir.vil3ntec.tohid.BuildConfig.WORKSPACE_BETA) "preview" else "standard"
  private val currentRevision = kotlinx.coroutines.flow.MutableStateFlow(0L)
  val revision: kotlinx.coroutines.flow.StateFlow<Long> get() = currentRevision
  private val codec = Json { ignoreUnknownKeys = true }
  private fun prefs(c: Context) = c.getSharedPreferences("daily-shop-business-desks", Context.MODE_PRIVATE)
  private fun owner(c: Context): String {
    val user = LedgerOwner.currentUser(c)
    return if (user.isBlank()) "" else DataPartition.keyIn(ServerSwitchAndroid.scope(c), user, "")
  }

  fun files(c: Context, root: java.io.File, name: String): java.io.File =
    java.io.File(directory(c, root), name)

  internal fun directory(c: Context, root: java.io.File): java.io.File {
    val id = LedgerOwner.currentShop(c)
    if (!DataPartition.isAdditionalBusiness(id)) return root
    val key = DataPartition.keyIn(ServerSwitchAndroid.scope(c), LedgerOwner.currentUser(c), id)
    return java.io.File(root, "business-" + key)
  }

  fun defaultPolicy(c: Context, key: String): Boolean = when (type(c)) {
    "wholesale" -> key == "quotes" || key == "price_lists" || key == "special_orders" || key == "credit_gate"
    "mobile" -> key == "layaway" || key == "gift_cards"
    else -> false
  }

  fun type(c: Context): String = BusinessProfile.of(catalogKey(c)).key
  fun catalogKey(c: Context): String {
    val id = LedgerOwner.currentShop(c)
    if (!DataPartition.isAdditionalBusiness(id)) return "retail"
    return cached(c).workspaces.firstOrNull { it.id == id }?.businessType
      ?: prefs(c).getString("type:" + owner(c) + ":" + id, null) ?: "retail"
  }

  private data class CachedBook(val owner: String, val raw: String, val book: BusinessBook)
  @Volatile private var lastBook: CachedBook? = null

  fun cached(c: Context): BusinessBook {
    val key = owner(c)
    if (key.isEmpty()) return BusinessBook()
    val raw = prefs(c).getString("book:" + key, null) ?: return BusinessBook()
    lastBook?.let { if (it.owner == key && it.raw == raw) return it.book }
    return runCatching { codec.decodeFromString(BusinessBook.serializer(), raw) }.getOrDefault(BusinessBook()).also { lastBook = CachedBook(key, raw, it) }
  }

  suspend fun refresh(c: Context): BusinessBook = catalogLock.withLock {
    val key = owner(c)
    if (key.isEmpty()) return BusinessBook()
    val book = codec.decodeFromJsonElement(BusinessBook.serializer(), Backend.api(c).get("/shop/workspaces?channel=" + channel))
    check(key == owner(c))
    val before = cached(c)
    if (book != before) {
      val edit = prefs(c).edit().putString("book:" + key, codec.encodeToString(book))
      before.workspaces.filter { it.id in book.unavailableIds }.forEach { edit.putString("type:" + key + ":" + it.id, it.businessType) }
      check(edit.commit())
      catalogChanges.value++
      val active = LedgerOwner.currentShop(c)
      if (before.workspaces.find { it.id == active }?.businessType != book.workspaces.find { it.id == active }?.businessType) currentRevision.value++
    }
    book
  }

  /** A first sign-in as staff may have a desk ID before its local catalog has arrived. */
  suspend fun loadMissingProfile(c: Context, id: String) {
    if (id in cached(c).unavailableIds || !DataPartition.isAdditionalBusiness(id) || cached(c).workspaces.any { it.id == id }) return
    if (!Backend.isReady(c) || !Backend.isOnline(c)) return
    profileLookup.withLock {
      if (LedgerOwner.currentShop(c) != id || cached(c).workspaces.any { it.id == id }) return
      val book = try { refresh(c) } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { return }
      if (LedgerOwner.currentShop(c) == id && book.workspaces.any { it.id == id }) currentRevision.value++
    }
  }

  fun headers(c: Context): Map<String, String> {
    if (DeskHandoff.pending(c)) return mapOf("X-Workspace-Id" to "switch-in-progress")
    val id = LedgerOwner.currentShop(c)
    if (id.isEmpty()) return emptyMap()
    if (!DataPartition.isAdditionalBusiness(id) && !prefs(c).contains("selected:" + owner(c))) return emptyMap()
    return mapOf("X-Workspace-Id" to id)
  }

  suspend fun create(c: Context, name: String, type: String, requestId: String): BusinessDesk {
    val reply = Backend.api(c).post("/shop/workspaces", buildJsonObject {
      put("channel", channel); put("name", name); put("businessType", type); put("requestId", requestId)
    })
    val desk = codec.decodeFromJsonElement(BusinessDesk.serializer(), reply.getValue("workspace"))
    refresh(c)
    return desk
  }

  private suspend fun selectOnServer(c: Context, id: String) {
    val body = Backend.api(c).post("/shop/active", buildJsonObject { put("shopId", id); put("channel", channel) })
    check(ApiJson.text(body, "activeShopId") == id)
  }

  suspend fun open(c: Context, store: ShopStore, id: String) = changes.withLock {
    val key = owner(c)
    check(key.isNotEmpty() && !store.training && !TrainingMode.on)
    val connected = Backend.isReady(c) && Backend.isOnline(c)
    val book = if (connected) try { refresh(c) } catch (failure: ApiFailure) {
      if (!failure.retryable) throw failure
      cached(c)
    } else cached(c)
    check(book.workspaces.any { it.id == id && it.role == "owner" })
    val settings = prefs(c)
    var confirmed = false
    SyncV3Runner.of(c).exclusive {
      SyncV1Engine.of(c).exclusiveWorkspace {
        // Persist the selection intent before changing any server or ledger state.
        check(settings.edit().putString("selected:" + key, id).putBoolean("pending:" + key, true).commit())
        if (connected) try {
          selectOnServer(c, id)
          confirmed = true
        } catch (failure: ApiFailure) {
          if (!failure.retryable) throw failure
        }
        ShopSettingsSync.switching { LedgerOwner.shopChanged(c, store, id) }
        SyncV1Engine.of(c).restoreSealedFor(LedgerOwner.currentUser(c))
      }
    }
    try {
      if (confirmed) check(settings.edit().remove("pending:" + key).commit())
    } finally {
      currentRevision.value++
    }
  }

  private suspend fun reconcileLocked(c: Context) {
    val key = owner(c)
    val settings = prefs(c)
    if (key.isEmpty() || !settings.getBoolean("pending:" + key, false)) return
    check(!DeskHandoff.pending(c))
    // On restart the actual ledger wins over an interrupted selection.
    val current = LedgerOwner.currentShop(c)
    check(current.isNotEmpty())
    selectOnServer(c, current)
    check(settings.edit().putString("selected:" + key, current).remove("pending:" + key).commit())
  }

  suspend fun reconcile(c: Context) {
    if (!prefs(c).getBoolean("pending:" + owner(c), false)) {
      loadMissingProfile(c, LedgerOwner.currentShop(c))
      return
    }
    changes.withLock { reconcileLocked(c) }
  }
}
