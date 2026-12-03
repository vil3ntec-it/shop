package ir.vil3ntec.tohid.desktop

import android.content.Context
import ir.vil3ntec.tohid.platform.ServerSwitchAndroid
import ir.vil3ntec.tohid.core.i18n.*
import ir.vil3ntec.tohid.core.server.DataPartition
import ir.vil3ntec.tohid.data.*
import ir.vil3ntec.tohid.desktop.shots.ScreenRender
import ir.vil3ntec.tohid.desktop.shots.V3RoutePreview
import ir.vil3ntec.tohid.ui.v3.products.ProductsListModel
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class WorkspacePresentationTest {
  @Test fun specialtyKeysAreSearchableOnlyInTheSpecialtyCatalog() {
    val part = Product(id = "fixture", name = "Filter", sku = "AX-14", keywords = listOf("Corolla"), shelf = "C-12")
    for (term in listOf("AX-14", "Corolla", "C-12")) {
      val q = ProductsListModel.Query(text = term)
      assertEquals(listOf(part), ProductsListModel.rows(listOf(part), { 0.0 }, q, specialty = true))
      assertTrue(ProductsListModel.rows(listOf(part), { 0.0 }, q).isEmpty())
    }
  }

  @Test fun numericSuffixKeepsPartialAndCaseInsensitiveMatches() {
    val part = Product(id = "part", name = "Filter B1234Z", sku = "aX-12345")
    for (term in listOf("b123", "X-۱۲۳", "۱۲۳۴")) {
      val rows = ProductsListModel.rows(listOf(part), { 0.0 }, ProductsListModel.Query(term), specialty = true)
      assertEquals(listOf(part), rows)
    }
  }

  @Test fun millionPartNumbersInOneLocalCatalog() {
    org.junit.Assume.assumeTrue(System.getenv("TOHID_WORKSPACE_BENCH") == "1")
    val products = List(1_000_000) { i -> Product(id = i.toString(), name = "Filter " + i, sku = "AX-" + i) }
    val timings = ArrayList<Long>()
    repeat(12) { trial ->
      val id = (999_999 - trial).toString()
      val start = System.nanoTime()
      val result = ProductsListModel.rows(products, { error("No stock lookup for a text search") },
        ProductsListModel.Query(text = "AX-" + id), specialty = true)
      timings += (System.nanoTime() - start) / 1_000_000
      assertEquals(id, result.single().id)
    }
    println("million_distinct_skus_local_search_ms=" + timings)
  }

  @Test fun formsAreSpecificAcrossWindowSizes() {
    val ctx = DesktopContext
    val user = "presentation-owner"
    val prevUser = LedgerOwner.currentUser(ctx)
    val prevShop = LedgerOwner.currentShop(ctx)
    val types = BusinessProfile.entries
    val desks = types.map { BusinessDesk("shp_w_preview_" + it.key, it.key, "owner", it.key) }
    val prefs = ctx.getSharedPreferences("daily-shop-business-desks", Context.MODE_PRIVATE)
    val key = "book:" + DataPartition.keyIn(ServerSwitchAndroid.scope(ctx), user, "")
    val previous = prefs.getString(key, null)
    val store = RouteUiHarness.memoryStore(ShopData())
    TestBackend().use { backend ->
      backend.online = false
      try {
        prefs.edit().putString(key, Json.encodeToString(BusinessBook.serializer(), BusinessBook(true, desks))).commit()
        for (profile in types) {
          LedgerOwner.remember(ctx, user, "shp_w_preview_" + profile.key)
          val homeTitle = when (profile.key) {
            "mobile" -> StrBusiness.mobile
            "wholesale" -> StrBusiness.wholesale
            "auto_parts" -> StrBusiness.autoParts
            else -> StrHome.myShop
          }
          for ((width, height) in listOf(360 to 740, 820 to 1180)) {
            val home = ScreenRender.render("home-title-" + profile.key + "-" + width, width, height, false, density = 1f, frames = 4) {
              V3RoutePreview("home", store, dark = false)
            }
            assertTrue(home.texts.toString(), homeTitle in home.texts)
            if (profile.key != "retail") assertFalse(StrHome.myShop in home.texts)
          }
          for ((width, height) in listOf(320 to 640, 390 to 844, 600 to 960, 820 to 1180, 1280 to 800)) {
            val shot = ScreenRender.render("workspace-" + profile.key + "-" + width, width, height, false, density = 1f, frames = 4) {
              V3RoutePreview("products/new", store, dark = false)
            }
            assertTrue(profile.key + " " + shot.texts, shot.texts.contains(profile.newItem))
            if (!profile.datedStock) assertFalse(shot.texts.contains(StrStock.expiry))
            println("workspace_render " + profile.key + " " + width + " first_ms=" + shot.firstFrameMs)
          }
        }
      } finally {
        LedgerOwner.remember(ctx, prevUser, prevShop)
        prefs.edit().putString(key, previous).commit()
      }
    }
  }
}
