package ir.vil3ntec.tohid.ui.v3.nav

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.ui.v3.V3LiveEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class SectionAvailability(val states: Map<String, String> = emptyMap()) {
  private fun state(path: String): String? {
    val route = V3Modules.table.canonical(path).substringBefore('?')
    val section = route.substringBefore('/')
    if (route == "reports/branches" && states["branches"] == "hidden") return "hidden"
    val value = states[section]
    return if (value == "disabled" && section in setOf("orders", "storefront")) "hidden" else value
  }

  fun visible(path: String): Boolean = state(path) != "hidden"
  fun enabled(path: String): Boolean = state(path).let { it != "hidden" && it != "disabled" }
}

val LocalSectionAvailability = staticCompositionLocalOf { SectionAvailability() }

private fun sections(raw: JsonObject): SectionAvailability = SectionAvailability(
  raw.mapNotNull { (key, value) ->
    (value as? JsonPrimitive)?.takeIf { it.isString && it.content in setOf("available", "disabled", "hidden") }
      ?.let { key to it.content }
  }.toMap()
)

@Composable
internal fun rememberSectionAvailability(context: Context, signedIn: Boolean, account: String, shop: String, active: Boolean): SectionAvailability {
  val scope = Backend.shopNavigationCacheKey(context, account, shop)
  val prefs = remember(context) { context.getSharedPreferences("shop-navigation", Context.MODE_PRIVATE) }
  var current by remember(scope, signedIn) {
    val saved = if (signedIn) prefs.getString("state:$scope", null) else null
    val cached = saved?.let { runCatching { kotlinx.serialization.json.Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
    mutableStateOf(cached?.let(::sections) ?: SectionAvailability())
  }
  V3LiveEffect(scope, signedIn, active) {
    if (!signedIn || !active) return@V3LiveEffect
    var version = ""
    while (true) {
      try {
        val path = if (version.isEmpty()) "/shop/navigation" else "/shop/navigation?after=$version"
        val result = Backend.api(context).get(path)
        val raw = result["sections"] as? JsonObject
        if (raw != null) {
          val next = sections(raw)
          if (next != current) {
            current = next
            prefs.edit().putString("state:$scope", raw.toString()).apply()
          }
        }
        version = (result["version"] as? JsonPrimitive)?.content
          ?.takeIf { it.matches(Regex("""[0-9]{1,16}\.[0-9]{1,16}""")) }.orEmpty()
        if (version.isEmpty()) delay(60_000) else delay(250)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        // Keep the last policy and request a fresh snapshot when the connection returns.
        version = ""
        delay(5_000)
      }
    }
  }
  return remember(current) { current.forApplication() }
}

internal fun SectionAvailability.forApplication(): SectionAvailability =
  if (ir.vil3ntec.tohid.data.BranchDesk.featureEnabled) this
  else copy(states = states + ("branches" to "hidden"))
