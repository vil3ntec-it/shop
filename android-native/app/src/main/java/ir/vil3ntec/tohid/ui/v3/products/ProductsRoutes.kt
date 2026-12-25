package ir.vil3ntec.tohid.ui.v3.products

import ir.vil3ntec.tohid.ui.v3.branches.BranchCatalogGate
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.core.i18n.StrImageChanges
import ir.vil3ntec.tohid.core.i18n.StrProductGallery
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.core.i18n.StrReach
import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.core.nav.Place
import ir.vil3ntec.tohid.core.nav.RoutePaths
import ir.vil3ntec.tohid.data.ShopRole
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.ui.screens.DeskProductsScreen
import ir.vil3ntec.tohid.ui.v3.V3Hue
import ir.vil3ntec.tohid.ui.v3.V3MenuItem
import ir.vil3ntec.tohid.ui.v3.nav.AppModule
import ir.vil3ntec.tohid.ui.v3.nav.Chrome
import ir.vil3ntec.tohid.ui.v3.nav.LandOn
import ir.vil3ntec.tohid.ui.v3.nav.ModuleEntry
import ir.vil3ntec.tohid.ui.v3.nav.RouteKind
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import ir.vil3ntec.tohid.ui.v3.nav.V3Route
import ir.vil3ntec.tohid.ui.v3.online.storefront.ProductStorefrontSlot
import ir.vil3ntec.tohid.ui.v3.sales.SalesPaths
import ir.vil3ntec.tohid.ui.v3.stock.StockPaths

/** مسیرهای گروهِ کالاها (G2) — پیوندِ گروه‌های دیگر فقط از همین‌ها */
object ProductsPaths {
  const val LIST = "products"
  fun list(filter: String? = null, q: String? = null) = RoutePaths.withQuery(LIST, "filter" to filter, "q" to q)
  fun item(id: String) = "products/" + RoutePaths.encode(id)
  fun new(barcode: String? = null) = RoutePaths.withQuery("products/new", "barcode" to barcode)
  fun edit(id: String) = item(id) + "/edit"
  fun photo(id: String) = item(id) + "/photo"
  fun studio(id: String, source: String) = RoutePaths.withQuery(photo(id) + "/studio", "src" to source)
  fun photoBank(id: String) = photo(id) + "/bank"
  fun photoGuided(id: String) = photo(id) + "/guided"
  /** IMG-PRO-16: نسخهٔ کوچک و بزرگِ عکسِ بانک و سنجهٔ فشرده‌سازی — راهش فقط با بانکِ روشن (`rememberPhotoMore`) */
  fun photoVersions(id: String) = photo(id) + "/versions"
  /** PRD-17/27: عکس‌های تکمیلی و عکسِ جدای ویترین — راهش فقط با بانکِ روشن (`rememberPhotoMore`) */
  fun photoGallery(id: String) = photo(id) + "/gallery"
  /** برگهٔ دسته‌ها؛ `pick` ⇐ انتخاب برای نتیجه (`nav.openForResult`)، `selected` دستهٔ فعلی */
  fun categories(pick: Boolean = false, selected: String? = null) =
    RoutePaths.withQuery("products/categories", "pick" to if (pick) "1" else null, "selected" to selected?.takeIf { pick })
  /** دستهٔ گروهی برای `ids` (نتیجه «1» یعنی عوض شد) */
  fun bulkCategory(ids: Collection<String>) = RoutePaths.withQuery("products/bulk/category", "ids" to ids.joinToString(","))
}

/**
 *  گروهِ کالاها (G2، `products.md`): فهرست، صفحهٔ کالا، فرمِ چندردیفیِ «کالای تازه» و
 *  «ویرایش کالا»، برگهٔ عکس و استودیو، برگهٔ دسته‌ها و دستهٔ گروهی — همه روی کیتِ
 *  نسخهٔ ۳ (`ui/v3/products`). روی کامپیوتر فهرست هنوز `DeskProductsScreen` است.
 */
val ProductsModule = AppModule(
  id = "products",
  title = { Str.products },
  icon = Icons.Outlined.Sell,
  entries = listOf(
    ModuleEntry("products", { Str.products }, ProductsPaths.LIST, Icons.Outlined.Sell, setOf(Place.NAV, Place.HOME, Place.MORE), ir.vil3ntec.tohid.core.nav.MoreGroup.STOCK, hue = V3Hue.BRAND, order = 30),
  ),
  routes = listOf(
    V3Route(ProductsPaths.LIST, RouteKind.TAB, { StrProducts.listTitle }, chrome = Chrome.OWN) {
      val menu = catalogImportActions()
      val soldOut: (() -> Unit)? = if (ir.vil3ntec.tohid.ui.v3.money.canShopLists()) {
        { nav.open(ir.vil3ntec.tohid.ui.v3.money.MoneyPaths.lists("CATALOG_OUT")) }
      } else null
      if (desk) DeskProductsScreen(
        onSoldOut = soldOut,
        store = store, d = data, snackbar = snackbar,
        onOpenWarehouse = { id -> nav.open(if (id == null) StockPaths.LIST else StockPaths.item(id)) },
        onOpenProduct = { id -> nav.open(ProductsPaths.item(id)) },
        onNewProduct = { barcode -> nav.open(ProductsPaths.new(barcode)) },
        catalogActions = menu,
      ) else ProductsListScreen(
        onSoldOut = soldOut,
        store = store, data = data, toasts = toasts,
        initial = ProductsListModel.fromArgs(args.query("q"), args.query("category"), args.query("filter"), args.query("sort")),
        nav = listNav(),
        catalogActions = menu,
        initialLayout = args.query("view")?.let(ProductsListModel.Layout::parse),
      )
    },
    V3Route("products/{id}", RouteKind.PAGE, { StrProducts.listTitle }, parent = ProductsPaths.LIST, aliases = listOf("product"), chrome = Chrome.OWN) {
      val id = args["id"].orEmpty()
      ProductDetailScreen(
        store = store, data = data, toasts = toasts, productId = id,
        nav = ProductDetailNav(
          back = { back() },
          edit = { nav.open(ProductsPaths.edit(id)) },
          photo = { nav.open(ProductsPaths.photo(id)) },
          entry = { nav.open(StockPaths.entry(product = id)) },
          stock = { nav.open(StockPaths.item(id)) },
          movements = { nav.open(StockPaths.movements(id)) },
        ),
        photoExtra = { BankPhotoSlot(id) },
        storefront = { ProductStorefrontSlot(id) },
      )
    },
    V3Route("products/new", RouteKind.PAGE, { StrProducts.newProduct }, parent = ProductsPaths.LIST, chrome = Chrome.OWN) {
      val barcode = args.query("barcode")?.takeIf { it.isNotBlank() }
      BranchCatalogGate {
        NewProductsScreen(store, data, toasts, barcode, formNav()) { back() }
      }
    },
    V3Route("products/{id}/edit", RouteKind.PAGE, { StrProducts.editTitle }, parent = "products/{id}", chrome = Chrome.OWN) {
      BranchCatalogGate { EditProductScreen(store, data, toasts, args["id"].orEmpty(), formNav()) { back() } }
    },
    V3Route("products/{id}/photo", RouteKind.SHEET, { StrProducts.photoTitle }, parent = "products/{id}", chrome = Chrome.OWN) {
      val id = args["id"].orEmpty()
      //  `onPicked` پیش از `onDismiss` می‌آید: عکس رسید ⇐ استودیو جای برگه، وگرنه برگشت
      var picked by remember { mutableStateOf<Uri?>(null) }
      DraftPhotoSourceSheet(
        open = true,
        title = StrProducts.photoTitle,
        more = rememberPhotoMore(id),
        onDismiss = { picked?.let { nav.replace(ProductsPaths.studio(id, it.toString())) } ?: back() },
        onPicked = { picked = it },
      )
    },
    //  بانکِ تصاویر (۳۶.۶) و دوربینِ راهنما (۳۷.۵) — همان پنجره‌های صفحهٔ کالای پیشین (`ProductPhotoExtrasAndroid.kt`)
    V3Route("products/{id}/photo/bank", RouteKind.SHEET, { StrProducts.photoTitle }, parent = "products/{id}", chrome = Chrome.OWN) { PhotoBankRoute(args["id"].orEmpty()) },
    V3Route("products/{id}/photo/guided", RouteKind.SHEET, { StrProducts.photoTitle }, parent = "products/{id}", chrome = Chrome.OWN) { PhotoGuidedRoute(args["id"].orEmpty()) },
    V3Route("products/{id}/photo/versions", RouteKind.PAGE, { StrImageChanges.versionsTitle }, parent = "products/{id}", chrome = Chrome.OWN) { PhotoVersionsPage(args["id"].orEmpty()) },
    V3Route("products/{id}/photo/gallery", RouteKind.PAGE, { StrProductGallery.title }, parent = "products/{id}", chrome = Chrome.OWN) { ProductGalleryPage(args["id"].orEmpty()) },
    V3Route("products/{id}/photo/studio", RouteKind.PAGE, { StrProducts.studioTitle }, parent = "products/{id}", chrome = Chrome.OWN) {
      val id = args["id"].orEmpty()
      val src = args.query("src")
      if (src.isNullOrBlank()) LandOn(ProductsPaths.item(id))
      else {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        PhotoStudioScreen(Uri.parse(src), onBack = { back() }) { bitmap ->
          ProductPhotos.save(context, store, scope, toasts, id, bitmap)
          back()
        }
      }
    },
    //  مشترک با فروشِ سریع (G5، از راهِ همین مسیر): `?pick=1` ⇐ نامِ دسته با `nav.finish`
    V3Route("products/categories", RouteKind.SHEET, { StrProducts.categoriesTitle }, parent = ProductsPaths.LIST, chrome = Chrome.OWN) {
      var picked by remember { mutableStateOf<String?>(null) }
      val use = if (args.flag("pick")) CategoryUse.Pick(args.query("selected")) { picked = it } else CategoryUse.Manage
      //  شعبه، فازِ ۳: «برگزیدن» آزاد، مدیریتِ دسته فقط از شعبهٔ اصلی
      if (use is CategoryUse.Manage) BranchCatalogGate { CategorySheet(store, data, toasts, use, onDismiss = { back() }) }
      else CategorySheet(store, data, toasts, use, onDismiss = { picked?.let { nav.finish(it) } ?: back() })
    },
    V3Route("products/bulk/category", RouteKind.SHEET, { StrProducts.bulkCategory }, parent = ProductsPaths.LIST, chrome = Chrome.OWN) {
      val ids = args.query("ids").orEmpty().split(',').filter { it.isNotBlank() }.toSet()
      if (ids.isEmpty()) LandOn(ProductsPaths.LIST)
      else {
        var done by remember { mutableStateOf(false) }
        BranchCatalogGate { CategorySheet(store, data, toasts, CategoryUse.Bulk(ids) { done = true }, onDismiss = { if (done) nav.finish(BULK_DONE) else back() }) }
      }
    },
  ),
)

private const val BULK_DONE = "1"

private fun RouteScope.listNav() = ProductsListNav(
  open = { nav.open(ProductsPaths.item(it)) },
  edit = { nav.open(ProductsPaths.edit(it)) },
  entry = { nav.open(StockPaths.entry(product = it)) },
  new = { nav.open(ProductsPaths.new()) },
  scan = {
    nav.openForResult(SalesPaths.scan("product")) { code ->
      code?.let { nav.open(ProductsListModel.scanTarget(ShopStore.barcodeIndex(store.data.value), it)) }
    }
  },
  bulkCategory = { ids, done -> nav.openForResult(ProductsPaths.bulkCategory(ids)) { r -> if (r != null) done() } },
)

private fun RouteScope.formNav() = ProductFormNav(
  back = { back() },
  scan = { onCode -> nav.openForResult(SalesPaths.scan("product")) { code -> code?.let(onCode) } },
)


@Composable
private fun RouteScope.catalogImportActions(): List<V3MenuItem> {
  val staff = ShopRole.isStaff(LocalContext.current)
  return buildList {
    add(V3MenuItem(Icons.Outlined.UploadFile, StrStock.menuImport) { nav.open(StockPaths.IMPORT) })
    if (!staff) add(V3MenuItem(Icons.Outlined.AddPhotoAlternate, StrReach.imageImport) { nav.open(StockPaths.IMAGES) })
  }
}
