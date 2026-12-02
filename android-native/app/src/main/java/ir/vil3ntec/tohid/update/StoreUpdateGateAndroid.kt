package ir.vil3ntec.tohid.update

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.BuildConfig
import ir.vil3ntec.tohid.core.config.AppConfig
import ir.vil3ntec.tohid.core.i18n.StrHome
import ir.vil3ntec.tohid.core.i18n.StrTrust
import ir.vil3ntec.tohid.data.repo.Backend
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.*

private data class StoreMinimum(val version: String, val url: String)

private fun readRule(raw: String?, store: String, desktopListing: String?): StoreMinimum? {
  if (raw.isNullOrBlank()) return null
  val data = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
  val minimum = (data["minimum"] as? JsonPrimitive)?.content ?: return null
  if (!Regex("""\d{1,6}(\.\d{1,6}){1,3}""").matches(minimum)) return null
  val target = if (store == "direct") {
    (data["target"] as? JsonPrimitive)?.content?.takeIf { it == "play" || it == "bazaar" } ?: return null
  } else store
  val url = when (target) {
    "desktop" -> desktopListing ?: return null
    "play" -> "https://play.google.com/store/apps/details?id=" + BuildConfig.APPLICATION_ID
    "bazaar" -> "https://cafebazaar.ir/app/" + BuildConfig.APPLICATION_ID
    "appstore" -> {
      val id = (data["appleId"] as? JsonPrimitive)?.content ?: return null
      if (!Regex("""[1-9]\d{4,15}""").matches(id)) return null
      "https://apps.apple.com/app/id" + id
    }
    else -> return null
  }
  return StoreMinimum(minimum, url)
}

/** Store builds keep the last confirmed rule across disconnects. Updating or rolling it back unlocks the ledger. */
@Composable
internal fun StoreUpdateGate(context: Context, desktopListing: String? = null): Boolean {
  val store = AppConfig.releaseChannel
  if (store !in setOf("play", "bazaar", "appstore", "desktop", "direct")) return false
  val key = AppConfig.baseUrl(context) + "|" + store
  val prefs = remember(context) { context.getSharedPreferences("store-update", Context.MODE_PRIVATE) }
  var rule by remember(key) { mutableStateOf(readRule(prefs.getString(key, null), store, desktopListing)) }
  var attempt by remember { mutableStateOf(0) }
  ir.vil3ntec.tohid.ui.v3.V3LiveEffect(key, attempt) {
    while (true) {
      try {
        val reply = Backend.api(context).getPublic("/config/store-update")
        val entry = reply.getValue("storeUpdate")
        val updated = readRule(entry.toString(), store, desktopListing)
        if (entry == JsonNull || updated != null) {
          if (updated == null) prefs.edit().remove(key).apply()
          else prefs.edit().putString(key, entry.toString()).apply()
          rule = updated
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // A connection error leaves the last confirmed rule in effect.
      }
      delay(if (rule == null) 300_000L else 60_000L)
    }
  }
  val required = rule ?: return false
  if (!ReleaseFeed.belowMinimum(BuildConfig.VERSION_NAME, required.version)) return false
  val links = LocalUriHandler.current
  var linkFailed by remember(required) { mutableStateOf(false) }
  Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally) {
    Text(StrHome.updateRequired(required.version))
    Button(onClick = { linkFailed = runCatching { links.openUri(required.url) }.isFailure }) { Text(StrHome.update) }
    if (linkFailed) androidx.compose.foundation.text.selection.SelectionContainer { Text(required.url) }
    TextButton(onClick = { attempt++ }) { Text(StrTrust.retry) }
  }
  return true
}
