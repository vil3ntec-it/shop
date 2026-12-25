package ir.vil3ntec.tohid.ui.v3.account.profile

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.vil3ntec.tohid.core.net.ApiEndpoints
import ir.vil3ntec.tohid.core.net.ApiJson
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.ui.v3.V3Section
import ir.vil3ntec.tohid.ui.theme.ProfileNetworkColors
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject

private class Network(val key: String, val name: String, val color: Color, path: String, val hosts: Set<String>) {
  val icon = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(PathParser().parsePathString(path).toNodes(), pathFillType = PathFillType.EvenOdd, fill = SolidColor(color))
    .build()
}

private val networks = listOf(
  Network("youtube", "YouTube", ProfileNetworkColors.youtube, "M22.8 6.4Q22.4 4.3 20.3 4Q12 3 3.7 4Q1.6 4.3 1.2 6.4Q0.3 12 1.2 17.6Q1.6 19.7 3.7 20Q12 21 20.3 20Q22.4 19.7 22.8 17.6Q23.7 12 22.8 6.4ZM10 8L17 12L10 16Z", setOf("youtube.com", "www.youtube.com", "m.youtube.com")),
  Network("instagram", "Instagram", ProfileNetworkColors.instagram, "M8 1H16Q23 1 23 8V16Q23 23 16 23H8Q1 23 1 16V8Q1 1 8 1ZM8 3H16Q21 3 21 8V16Q21 21 16 21H8Q3 21 3 16V8Q3 3 8 3ZM12 6.4A5.6 5.6 0 1 0 12 17.6A5.6 5.6 0 1 0 12 6.4ZM12 8.5A3.5 3.5 0 1 0 12 15.5A3.5 3.5 0 1 0 12 8.5ZM18 4.8A1.3 1.3 0 1 0 18 7.4A1.3 1.3 0 1 0 18 4.8Z", setOf("instagram.com", "www.instagram.com")),
  Network("telegram", "Telegram", ProfileNetworkColors.telegram, "M1 11L21 3Q23 2 22.5 4.5L19 20Q18.7 22 17 21L11 16L8 19L8.5 14L19 6L6 13.5L1 12Q0 11.5 1 11Z", setOf("t.me", "telegram.me")),
  Network("tiktok", "TikTok", ProfileNetworkColors.tiktok, "M13 1H17Q17.6 6 22 6V10Q19 10 17 8.5V16A7 7 0 1 1 10.5 9V13A3.1 3.1 0 1 0 13 16Z", setOf("www.tiktok.com", "tiktok.com")),
)

internal object ProfileLinks {
  private val urls = mutableStateOf<Map<String, String>>(emptyMap())
  val links get() = urls.value
  private var loading = false
  private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("public-profile-links", 0)
  private fun accept(network: Network, value: String) = value.startsWith("https://") &&
    value.substringAfter("https://").substringBefore('/') in network.hosts &&
    value.none { it.isWhitespace() || it == '\\' } && value.length <= 512
  fun load(context: Context) {
    val saved = prefs(context)
    urls.value = networks.mapNotNull { n ->
      saved.getString(n.key, null)?.takeIf { accept(n, it) }?.let { n.key to it }
    }.toMap()
  }

  suspend fun refresh(context: Context): Boolean {
    if (loading) return false
    loading = true
    try {
      val config = Backend.api(context).getPublic(ApiEndpoints.CONFIG, anonymous = true)
      val map = config["profileLinks"] as? JsonObject ?: return false
      val next = mutableMapOf<String, String>()
      for (n in networks) {
        if (n.key !in map) continue
        val value = ApiJson.text(map, n.key)
        if (!accept(n, value)) return false
        next[n.key] = value
      }
      if (next != links) {
        val editor = prefs(context).edit()
        for (n in networks) {
          val value = next[n.key]
          if (value == null) editor.remove(n.key) else editor.putString(n.key, value)
        }
        editor.apply()
        urls.value = next
      }
      return true
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (_: Exception) {
      return false
    } finally {
      loading = false
    }
  }

  suspend fun keepFresh(context: Context) {
    load(context)
    var online = Backend.isOnline(context)
    var waitTicks = 0
    while (true) {
      val connected = Backend.isOnline(context)
      // Retry after an offline launch, a network transition or a missed refresh.
      // Connectivity hints can be stale, so they never block a public fetch.
      if ((connected && !online) || waitTicks <= 0) {
        waitTicks = if (refresh(context)) 90 else 6
      }
      online = connected
      delay(10_000L)
      waitTicks--
    }
  }
}

@Composable
internal fun ProfileNetworks() {
  val context = LocalContext.current
  val opener = LocalUriHandler.current
  var failed by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(context) {
    ProfileLinks.load(context)
    ProfileLinks.refresh(context)
  }
  val links = ProfileLinks.links
  if (links.isEmpty()) return
  V3Section("KARMOD3") {
    Row(Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.Center) {
      for (n in networks) {
        val url = links[n.key] ?: continue
        Column(Modifier.weight(1f).clickable {
          failed = runCatching { opener.openUri(url) }.exceptionOrNull()?.let { url }
        }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(n.icon, null, Modifier.size(38.dp).background(ProfileNetworkColors.tile, RoundedCornerShape(11.dp)).padding(6.dp), tint = n.color)
          Text(n.name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
    failed?.takeIf { it in links.values }?.let { link -> SelectionContainer { Text(link) } }
  }
}
