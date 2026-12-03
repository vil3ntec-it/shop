package ir.vil3ntec.tohid.ui.v3.art

import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalCharacterRoute = staticCompositionLocalOf { "" }

internal enum class CharacterScene(val asset: String, val introFrames: Int) {
  HOME("home", 50),
  SEARCH("search", 53),
  NOTIFICATIONS("notifications", 47),
  OFFLINE("offline", 52),
  ERROR("error", 57),
  SYNC("sync", 51),
  SETTINGS("settings", 52),
  WHATSNEW("whatsnew", 53),
  PRODUCTS("products", 51),
  POS("pos", 50),
  SALES("sales", 56),
  INVENTORY("inventory", 56),
  PURCHASES("purchases", 57),
  SUPPLIERS("suppliers", 53),
  RECEIPTS("receipts", 58),
  RETURNS("returns", 56),
  DEBTORS("debtors", 46),
  EXPENSES("expenses", 48),
  REPORTS("reports", 50),
  TRANSACTIONS("transactions", 50),
  TEAM("team", 51),
  ADMIN("admin", 48),
  PROMOS("promos", 53),
  SUBSCRIPTION("subscription", 52),
  ORDERS("orders", 46),
  STOREFRONT("storefront", 52),
  DELIVERY("delivery", 51),
  CHAT("chat", 50),
  SUPPORT("support", 46),
  DEVICES("devices", 48),
  BRANCHES("branches", 57),
  MEDIA("media", 48);

  companion object {
    fun forState(kind: V3ArtKind, route: String): CharacterScene {
      when (kind) {
        V3ArtKind.SEARCH -> return SEARCH
        V3ArtKind.ERROR_CABLE -> return OFFLINE
        V3ArtKind.ERROR_MARK, V3ArtKind.ERROR_CLOUD -> return ERROR
        else -> Unit
      }
      val parts = route.substringBefore('?').split('/')
      val sub = parts.getOrNull(1)
      return when (val section = parts.first()) {
        "products" -> if ("photo" in parts) MEDIA else PRODUCTS
        "sale" -> POS
        "sales" -> when {
          sub == "drawer" -> TRANSACTIONS
          parts.any { it == "return" || it == "returns" } -> RETURNS
          else -> SALES
        }
        "warehouse", "stock" -> when {
          sub == "images" -> MEDIA
          "movements" in parts -> TRANSACTIONS
          else -> INVENTORY
        }
        "purchasing" -> if (sub == "suppliers") SUPPLIERS else PURCHASES
        "storefront" -> when (sub) {
          "media" -> MEDIA
          "campaigns" -> PROMOS
          else -> STOREFRONT
        }
        "settings" -> if ("sync" in parts) SYNC else SETTINGS
        "profile" -> SETTINGS
        "dashboard" -> HOME
        "palette" -> SEARCH
        "stats" -> REPORTS
        "audit" -> ADMIN
        "approvals", "conflicts", "sync-conflicts" -> NOTIFICATIONS
        "app" -> if (sub == "updates") WHATSNEW else HOME
        "whats-new" -> WHATSNEW
        "courier" -> DELIVERY
        else -> entries.firstOrNull { it.asset == section } ?: when (kind) {
          V3ArtKind.PRODUCTS -> PRODUCTS
          V3ArtKind.SALES -> SALES
          V3ArtKind.PEOPLE -> DEBTORS
          V3ArtKind.ORDERS -> ORDERS
          V3ArtKind.STOCK -> INVENTORY
          else -> HOME
        }
      }
    }
  }
}
