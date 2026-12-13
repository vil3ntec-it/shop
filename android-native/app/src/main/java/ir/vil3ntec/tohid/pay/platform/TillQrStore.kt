package ir.vil3ntec.tohid.pay.platform

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import ir.vil3ntec.tohid.data.ShopRole
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Device-only QR for a manually acknowledged payment. Never changes the online merchant account. */
@OptIn(ExperimentalEncodingApi::class)
class TillQrStore(private val app: Context) {
  data class Saved(val image: ImageBitmap, val payload: String, val name: String = "")

  private val prefs = app.getSharedPreferences("till-qr-images", Context.MODE_PRIVATE)
  private val revision = MutableStateFlow(0)
  fun shopKey(): String = "qr:" + ShopRole.shopId(app)
  fun canManage(): Boolean = ShopRole.current(app) == ShopRole.OWNER

  suspend fun save(shop: String, picture: ShopQrPicture.Prep.Ok?, name: String = ""): Boolean = withContext(Dispatchers.IO) {
    if (shop != shopKey() || !canManage()) return@withContext false
    val edit = prefs.edit()
    if (picture == null) edit.remove(shop).remove("name:$shop")
    else edit.putString(shop, picture.payload + "\n" + Base64.encode(picture.jpeg)).putString("name:$shop", name.trim().take(60))
    val ok = edit.commit()
    if (ok) revision.update { it + 1 }
    ok
  }

  suspend fun rename(shop: String, name: String): Boolean = withContext(Dispatchers.IO) {
    if (shop != shopKey() || !canManage() || !prefs.contains(shop)) return@withContext false
    val ok = prefs.edit().putString("name:$shop", name.trim().take(60)).commit()
    if (ok) revision.update { it + 1 }
    ok
  }

  fun configured(): Boolean = prefs.contains(shopKey())

  @Composable
  fun saved(): Saved? {
    val shop = shopKey()
    val version by revision.collectAsState()
    return key(shop, version) {
      produceState<Saved?>(null, shop, version) {
        value = withContext(Dispatchers.IO) {
          val record = prefs.getString(shop, null) ?: return@withContext null
          val split = record.lastIndexOf('\n')
          if (split < 1) return@withContext null
          runCatching {
            ShopQrPicture.bitmap(Base64.decode(record.substring(split + 1)))?.let { Saved(it, record.substring(0, split), prefs.getString("name:$shop", "").orEmpty()) }
          }.getOrNull()
        }
      }.value
    }
  }
}
