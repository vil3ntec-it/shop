package ir.vil3ntec.tohid.ui.v3.sales.quick

import ir.vil3ntec.tohid.ui.v3.sales.cart.HeldSession
import ir.vil3ntec.tohid.ui.v3.sales.cart.HeldSheets
import ir.vil3ntec.tohid.ui.v3.sales.cart.HeldStrip
import ir.vil3ntec.tohid.ui.components.pos.rememberHeldInvoices
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import ir.vil3ntec.tohid.core.product.VisualSearch
import ir.vil3ntec.tohid.data.PromoEngine
import ir.vil3ntec.tohid.data.SalesEngine
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.ui.PromoLive
import ir.vil3ntec.tohid.ui.screens.rememberVisualSearch
import ir.vil3ntec.tohid.ui.screens.rememberVisualSearchApi
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths
import ir.vil3ntec.tohid.ui.v3.sales.SalesPaths
import ir.vil3ntec.tohid.ui.v3.sales.checkout.CheckoutSession
import ir.vil3ntec.tohid.ui.v3.sales.cart.CartFeedback

/**
 *  چسبِ مسیرِ `sale/quick`: سبدِ زنده، جمع با قیمتِ پس از تخفیف‌های خودکار (`PromoLive` +
 *  `PromoEngine.priced`، خاموش ⇒ همان سبد) و هر کار به مسیرِ خودش — صفحه‌کلید، اسکن،
 *  دسته‌ها (`products/categories`)، کالای تازه، پرداخت و سبدِ کامل.
 */
@Composable
fun RouteScope.QuickSaleRoute() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val lines by cart.lines.collectAsState()
  val promo = PromoLive.rememberOutcome(data, lines)
  val total = SalesEngine.cartTotal(data, PromoEngine.priced(lines, promo))
  //  کالای حذف‌شده در سبد نمی‌ماند (همان پاک‌سازیِ صندوق)
  LaunchedEffect(data.products.size, data.debtors.size) { cart.prune(data) }
  val index = remember(data.products) { ShopStore.barcodeIndex(data) }
  val feedback = remember(cart, toasts, snackbar, scope) {
    CartFeedback(context, cart, toasts, snackbar, scope) { path -> nav.open(path) }
  }
  val loaded by store.loaded.collectAsState()
  val held = rememberHeldInvoices(
    cart, data, snackbar, loaded,
    extras = { HeldSession.extras(cart) },
    onSwitched = { HeldSession.keep(cart, it); CheckoutSession.reset() },
  )
  val book by held.store.book.collectAsState()
  val heldQty = ir.vil3ntec.tohid.ui.components.pos.rememberSellableHeld(book, data)
  QuickSaleScreen(
    held = heldQty,
    heldStrip = if (held.visible && (lines.isNotEmpty() || book.items.isNotEmpty())) ({ HeldStrip(held, data) }) else null,
    d = data,
    cart = lines,
    total = total,
    onBack = backOrNull,
    //  AI-11: «جست‌وجو با عکس» در سربرگ فقط با پاسخِ «روشن» ِ سرور (پرچمِ `shop.visual_search`)
    visual = rememberVisualSearch(rememberVisualSearchApi(), data.products, VisualSearch.Place.TILL),
    actions = QuickSaleActions(
      tap = { id, weighed -> if (weighed) nav.open(SalesPaths.keypad(id)) else feedback.addOne(data, id) },
      minus = { id -> feedback.minusOne(data, id) },
      hold = { id -> nav.open(SalesPaths.keypad(id)) },
      scan = { nav.openForResult(SalesPaths.scan(SalesPaths.SCAN_QUICK)) { code -> code?.let { feedback.scan(data, index, it)?.let(feedback::show) } } },
      categories = { nav.open(ProductsPaths.categories()) },
      newProduct = { nav.open(ProductsPaths.new()) },
      pay = { CheckoutSession.reset(); nav.open(SalesPaths.checkout(quick = true)) },
      openCart = { nav.switchTab(SalesPaths.SALE) },
      tapCount = { id, n -> feedback.addCount(data, id, n) },
    ),
  )
  HeldSheets(held, data)
}
