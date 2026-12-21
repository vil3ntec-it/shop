package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.ui.v3.sales.cart.HeldSession
import ir.vil3ntec.tohid.ui.components.common.ShopAlertDialog
import ir.vil3ntec.tohid.ui.components.common.ShopTextButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.product.VisualSearch
import ir.vil3ntec.tohid.data.CartStore
import ir.vil3ntec.tohid.data.SalePost
import ir.vil3ntec.tohid.data.SalesEngine
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.data.WarehouseEngine
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.scan.ScanFeedback
import ir.vil3ntec.tohid.todayIso
import ir.vil3ntec.tohid.ui.theme.Radius
import ir.vil3ntec.tohid.ui.theme.Shop
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrCourier
import ir.vil3ntec.tohid.core.i18n.StrCustomerPrices
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.core.i18n.StrScanPages

/**
 *  فروش سریع — «انتخاب محصول» نسخهٔ وب، به‌صورت یک صفحهٔ کامل.
 *
 *  چرا صفحهٔ جدا و نه همان کادرِ قبلی: فروشندهٔ دکانی که بارکد ندارد —
 *  و بیشترشان ندارند — تمامِ فروشش از همین‌جاست. کادرِ وسطِ صفحه جا کم
 *  می‌آورد، عکسِ کالا در آن نمی‌گنجد، و هر بار باید بسته و باز شود.
 *
 *  هدف، کمترین تعدادِ لمس برای یک فروشِ معمولی است:
 *
 *      دسته یا جستجو → زدن روی کالا (هر زدن یک عدد) → ثبت فروش
 *
 *  سه لمس برای یک قلم. سبد پایینِ صفحه می‌ماند و با زدن روی نوارِ آن باز
 *  می‌شود تا تعداد را کم و زیاد کنی یا ردیفی را برداری.
 */
@Composable
fun QuickSaleScreen(
  store: ShopStore,
  cartStore: CartStore,
  d: ShopData,
  snackbar: SnackbarHostState,
  onBack: () -> Unit,
) {
  /*
   *  گوشی (نسخهٔ ۳): صندوقِ گوشی خودش همین کاتالوگ است (r3 + سبدِ r2) — همان صفحه با
   *  پیکانِ برگشتِ همین‌جا. دو کاتالوگِ جدا برای یک کار، همان «تکراری»ای بود که رد شد.
   */
  if (screenSize() == Screen.PHONE) {
    SaleScreen(
      store = store,
      cartStore = cartStore,
      d = d,
      snackbar = snackbar,
      onQuickSale = {},
      onBack = onBack,
      onRegisterBarcode = null,
    )
    return
  }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  /*
   *  دکمهٔ برگشتِ خودِ گوشی، به فروش برمی‌گردد.
   *
   *  پیشتر این کار را دکمهٔ «بازگشت به فروش» در بالای فهرست می‌کرد که
   *  برداشته شد (پیکانِ سربرگ همان است). ولی دکمهٔ سخت‌افزاریِ گوشی هم
   *  باید همان‌جا برساند، نه یک تبِ دیگر.
   */
  BackHandler(onBack = onBack)

  val cart by cartStore.lines.collectAsState()
  val cartDebtorId by cartStore.debtorId.collectAsState()
  //  PRM: تخفیف‌های خودکار — کلیدِ دکان خاموش ⇒ null و `priced` همان `cart` است
  val promo = ir.vil3ntec.tohid.ui.PromoLive.rememberOutcome(d, cart, cartDebtorId) // PRM-11: گروهِ مشتری
  val priced = ir.vil3ntec.tohid.data.PromoEngine.priced(cart, promo)
  //  PRM-13: امتیازِ وفاداری (قاعدهٔ در کار، پیش‌فرض خاموش ⇒ null و `loyal` همان `priced`)
  val loyalty = ir.vil3ntec.tohid.ui.components.pos.rememberLoyaltyTill(d, priced, cartDebtorId)
  val loyal = loyalty?.cart ?: priced

  var category by rememberSaveable { mutableStateOf<String?>(null) }
  var scanning by remember { mutableStateOf(false) }
  var search by rememberSaveable { mutableStateOf("") }
  var newCategory by rememberSaveable { mutableStateOf<String?>(null) }
  var confirmDeleteCategory by remember { mutableStateOf<String?>(null) }
  var cartOpen by rememberSaveable { mutableStateOf(false) }
  //  گوشی بالاتر به `SaleScreen` رفت؛ این‌جا فقط تبلت است
  val phone = false
  LaunchedEffect(cart.isEmpty()) { if (cart.isEmpty()) cartOpen = false }
  var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
  var pickDebtor by rememberSaveable { mutableStateOf(false) }
  var checkout by rememberSaveable { mutableStateOf(false) }
  var invoice by remember { mutableStateOf<Pair<ShopData, String>?>(null) }

  LaunchedEffect(d.products.size, d.debtors.size) { cartStore.prune(d) }

  fun toast(text: String) {
    scope.launch { snackbar.showSnackbar(text) }
  }

  fun applyResult(result: WarehouseEngine.Result, done: String, after: () -> Unit = {}) {
    when (result) {
      is WarehouseEngine.Result.Failed -> toast(result.message)
      is WarehouseEngine.Result.Ok -> {
        scope.launch { store.save(d, result.data) }
        toast(done)
        after()
      }
    }
  }

  //  PRD-02 (پشتِ `ProductInfoPrefs`، پیش‌فرض خاموش): نامِ پشتو/انگلیسی، مترادف و واژهٔ جست‌وجو هم
  val loaded by store.loaded.collectAsState()
  val held = ir.vil3ntec.tohid.ui.components.pos.rememberHeldInvoices(
    cartStore, d, snackbar, loaded,
    extras = { HeldSession.extras(cartStore) },
    onSwitched = {
      HeldSession.keep(cartStore, it)
      selectedId = null
      checkout = false
      cartOpen = false
      search = ""
    },
  )
  val heldQty = ir.vil3ntec.tohid.ui.components.pos.rememberSellableHeld(held.store.book.collectAsState().value, d)
  val infoSearch = ir.vil3ntec.tohid.ui.components.product.productInfoOn()
  val shown = remember(d, search, category, infoSearch) { QuickSaleSearch.shown(d, search, category, infoSearch) }

  Box(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = gridMinSize(phone = 112.dp, tablet = 140.dp)),
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, if (cart.isEmpty()) 24.dp else if (phone) 104.dp else 180.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        Column {
          ir.vil3ntec.tohid.ui.components.pos.HeldInvoiceBar(held)
          /*
           *  دکمهٔ «بازگشت به فروش» اینجا نیست — عمداً.
           *
           *  گزارشِ صاحب مخزن: «این یکی دو تا برگشت دارد، در حالی که آن
           *  بالا کنج وجود دارد». درست است: پیکانِ سربرگ همیشه سرِ جایش
           *  است و همان کار را می‌کند. دو دکمه برای یک کار، فقط بالای
           *  فهرست را شلوغ می‌کند و کاربر را به شک می‌اندازد که این دو
           *  فرقی دارند یا نه.
           */
          Text(
            ir.vil3ntec.tohid.core.i18n.StrSalePages.tapToAddOne,
            style = MaterialTheme.typography.bodySmall,
            color = Shop.colors.muted,
          )
          Spacer(Modifier.height(12.dp))

          /*
           *  جستجو با صدا و با دوربین.
           *
           *  صفحهٔ فروشِ سریع تا امروز فقط تایپ داشت — در حالی که صفحهٔ
           *  فروشِ کامل دوربین داشت. فروشنده‌ای که عجله دارد، همان‌جا
           *  که عجله دارد به بارکدخوان نیاز دارد.
           */
          VoiceSearchField(
            value = search,
            onValueChange = { search = it },
            label = ir.vil3ntec.tohid.core.i18n.StrSalePages.searchNameOrBarcode,
          )
          Spacer(Modifier.height(8.dp))
          //  AI-11: «جست‌وجو با عکس» فقط با پرچمِ روشنِ سرور؛ «مشابه» ِ زده‌شده فقط در کادرِ جست‌وجو می‌نشیند، نه در سبد
          VisualSearchEntry(rememberVisualSearchApi(), d.products, VisualSearch.Place.TILL, Modifier.fillMaxWidth().padding(bottom = 8.dp)) { t ->
            if (t is VisualSearch.Tap.Search) { category = null; search = t.query }
          }
          TohidSecondaryButton(
            text = StrScanPages.scanBarcode,
            icon = Icons.Filled.QrCodeScanner,
            onClick = { scanning = true },
            modifier = Modifier.fillMaxWidth(),
          )

          Spacer(Modifier.height(10.dp))
          Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = category == null,
              onClick = { category = null },
              label = { Text(ir.vil3ntec.tohid.core.i18n.StrSalePages.allCategories) },
            )
            d.productCategories.forEach { c ->
              FilterChip(
                selected = category == c,
                onClick = { category = if (category == c) null else c },
                label = { Text(c) },
              )
            }
            // ساخت و حذف دسته‌بندی از همین‌جا — مثل دو دکمهٔ کنارِ کشویی وب
            AssistChip(
              onClick = { newCategory = "" },
              label = { Text(ir.vil3ntec.tohid.core.i18n.StrSalePages.addCategoryChip) },
            )
            if (category != null) {
              AssistChip(
                onClick = { confirmDeleteCategory = category },
                label = { Text(ir.vil3ntec.tohid.core.i18n.StrSalePages.deleteThisCategory) },
                leadingIcon = {
                  Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = Shop.colors.danger,
                    modifier = Modifier.size(15.dp),
                  )
                },
              )
            }
          }

          newCategory?.let { value ->
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedTextField(
                value = value,
                onValueChange = { newCategory = it },
                placeholder = { Text(ir.vil3ntec.tohid.core.i18n.StrSalePages.categoryNameHint) },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              Button(onClick = {
                applyResult(WarehouseEngine.addCategory(d, value), StrProducts.categoryAdded) {
                  category = value.trim()
                  newCategory = null
                }
              }) { Text(StrCourier.add) }
            }
          }

          Spacer(Modifier.height(12.dp))
        }
      }

      if (shown.isEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
          Panel {
            EmptyNote(
              if (d.products.isEmpty()) StrSale.noProductsYet
              else StrSale.emptyCategory
            )
          }
        }
      } else {
        itemsIndexed(shown, key = { _, p -> p.id }) { index, p ->
          val inCart = cart.find { it.productId == p.id }?.quantity ?: 0.0
          StaggeredItem(index) {
            QuickTile(
              name = p.name,
              price = p.salePrice,
              unit = p.unit,
              stock = ir.vil3ntec.tohid.data.HeldStock.sellable(ShopStore.stock(d, p.id), p.id, heldQty),
              hasPhoto = p.photo,
              productId = p.id,
              inCart = inCart,
              onClick = {
                // سبد از موجودی جلو نمی‌زند؛ خطا سرِ پیشخوان درنمی‌آید
                val added = SalesEngine.addToCartCapped(
                  cart, p.id, SalesEngine.cartStep(p.unit), ir.vil3ntec.tohid.data.ProductInfoMap.sellable(d, p.id),
                )
                if (added.capped) {
                  scope.launch {
                    snackbar.showSnackbar(
                      StrSale.onlyLeftOf(p.name, "${qty(added.available)}${if (p.unit.isNotBlank()) " ${p.unit}" else ""}") +
                        ir.vil3ntec.tohid.data.ProductInfoMap.insteadSuffix(d, p, infoSearch)
                    )
                  }
                } else {
                  ScanFeedback.ok(context)
                }
                cartStore.set(added.cart)
                selectedId = p.id
              },
            )
          }
        }
      }
    }

    /* --------------------------- سبد پایین --------------------------- */
    if (!phone) AnimatedVisibility(
      visible = cart.isNotEmpty(),
      enter = slideInVertically(tween(220)) { it } + fadeIn(tween(220)),
      exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(180)),
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      Column {
        // فهرستِ سبد فقط وقتی باز می‌شود که کاربر بخواهد؛ وگرنه نصفِ صفحه
        // را می‌گیرد و جای کالاها را تنگ می‌کند
        AnimatedVisibility(visible = cartOpen) {
          Surface(color = Shop.colors.bg, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
              Modifier
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
              cart.forEach { line ->
                val product = d.products.find { it.id == line.productId } ?: return@forEach
                CartRow(
                  name = product.name,
                  unit = product.unit,
                  quantity = line.quantity,
                  lineTotal = SalesEngine.lineTotal(product.salePrice, line.quantity),
                  unitPrice = product.salePrice,
                  selected = selectedId == line.productId,
                  onClick = { selectedId = if (selectedId == line.productId) null else line.productId },
                  onPlus = {
                    cartStore.set(
                      SalesEngine.setCartQty(cart, line.productId, line.quantity + SalesEngine.cartStep(product.unit))
                    )
                  },
                  onMinus = {
                    cartStore.set(
                      SalesEngine.setCartQty(cart, line.productId, line.quantity - SalesEngine.cartStep(product.unit))
                    )
                  },
                  onRemove = {
                    cartStore.set(SalesEngine.setCartQty(cart, line.productId, 0.0))
                    if (selectedId == line.productId) selectedId = null
                  },
                )
                Spacer(Modifier.height(8.dp))
              }
              //  PRM-18: هر تخفیفِ اعمال‌شده یک ردیف با نامش
              promo?.let { ir.vil3ntec.tohid.ui.components.pos.PromoLines(it.applied) }
              ir.vil3ntec.tohid.ui.components.pos.InvoiceNoteButton(cartStore.note.collectAsState().value, cart.isNotEmpty()) { cartStore.setNote(it) } // POS-11
              ir.vil3ntec.tohid.ui.components.pos.LoyaltyBar(loyalty, Modifier.padding(top = 6.dp)) // PRM-13
            }
          }
        }

        Box(Modifier.clickable { cartOpen = !cartOpen }) {
          CartBar(
            total = SalesEngine.cartTotal(d, loyal),
            debtorName = cartDebtorId?.let { id -> d.debtors.find { it.id == id }?.name },
            debtorNote = cartDebtorId?.let { id -> debtStateText(d, id) },
            onPickDebtor = { pickDebtor = true },
            onClearDebtor = { cartStore.setDebtor(null) },
            onFinalize = { checkout = true },
          )
        }
      }
    }

  }

  /* ---------------------------- پنجره‌ها ---------------------------- */

  confirmDeleteCategory?.let { name ->
    ShopAlertDialog(
      danger = true,
      onDismissRequest = { confirmDeleteCategory = null },
      containerColor = Shop.colors.surfaceSolid,
      title = { Text(StrProducts.deleteCategoryTitle, color = Shop.colors.text) },
      text = {
        Text(
          StrProducts.deleteCategoryBody(name),
          style = MaterialTheme.typography.bodySmall,
          color = Shop.colors.muted,
        )
      },
      confirmButton = {
        ShopTextButton(onClick = {
          applyResult(WarehouseEngine.removeCategory(d, name), StrProducts.categoryDeleted) {
            if (category == name) category = null
          }
          confirmDeleteCategory = null
        }) { Text(StrCustomerPrices.remove, color = Shop.colors.danger) }
      },
      dismissButton = {
        ShopTextButton(onClick = { confirmDeleteCategory = null }) { Text(Str.cancel) }
      },
    )
  }

  /*
   *  بارکدِ خوانده‌شده.
   *
   *  کالای شناخته‌شده یک‌راست به سبد می‌رود — همان کاری که زدن روی
   *  کارتش می‌کند. بارکدِ ناشناس گم نمی‌شود: در کادرِ جستجو می‌نشیند تا
   *  کاربر ببیند چه خوانده شده.
   */
  if (scanning) {
    BarcodeScanSheet(
      onDismiss = { scanning = false },
      onCode = { code ->
        scanning = false
        val found = d.products.firstOrNull { p -> p.active && p.barcodes.any { it == code } }
        if (found == null) {
          search = code
          scope.launch { snackbar.showSnackbar(StrSale.unknownBarcode) }
        } else {
          val added = SalesEngine.addToCartCapped(
            cart, found.id, SalesEngine.cartStep(found.unit), ir.vil3ntec.tohid.data.ProductInfoMap.sellable(d, found.id),
          )
          if (added.capped) {
            scope.launch {
              snackbar.showSnackbar(
                StrSale.onlyLeftOf(found.name, "${qty(added.available)}${if (found.unit.isNotBlank()) " ${found.unit}" else ""}") +
                  ir.vil3ntec.tohid.data.ProductInfoMap.insteadSuffix(d, found, infoSearch)
              )
            }
          } else {
            ScanFeedback.ok(context)
          }
          cartStore.set(added.cart)
          selectedId = found.id
        }
      },
    )
  }

  if (pickDebtor) {
    DebtorPicker(
      d = d,
      selected = cartDebtorId,
      onClose = { pickDebtor = false },
      onPick = { id -> cartStore.setDebtor(id); pickDebtor = false },
    )
  }

  //  CRM-03 / S07 — سقفِ اعتبار در صندوق (`ShopPolicy.creditGate`، پیش‌فرض خاموش)
  val creditGateOn = remember { ir.vil3ntec.tohid.data.ShopPolicy.creditGate(context) }
  /** فاکتوری که از سقفِ مشتری می‌گذرد و منتظرِ تأیید است (گزینه‌های پنجرهٔ پرداخت + مقدارِ بیش از سقف) */
  var creditAsk by remember { mutableStateOf<Pair<SalesEngine.Checkout, ir.vil3ntec.tohid.core.credit.CreditGate.Over>?>(null) }

  /**
   *  ثبتِ همین سبد با گزینه‌های پنجرهٔ پرداخت — مستقیم، یا پس از تأییدِ سقفِ اعتبار.
   *  POS-14: یک ثبت در هر لحظه با کلیدِ فاکتور؛ سبد فقط پس از نوشتنِ دفتر پاک می‌شود.
   *  S2: با تخفیفِ خودکار، نشانِ قیمتِ فهرست و سهمِ هر قاعده روی فاکتور (خاموش ⇒ همان).
   */
  fun postSale(options: SalesEngine.Checkout) {
    scope.launch { when (val posted = cartStore.post(store, d, gate = { key -> ir.vil3ntec.tohid.ui.PromoLive.redeemGate(context, key, promo) }) { key -> ir.vil3ntec.tohid.ui.components.pos.LoyaltyAtTill.post(context, ir.vil3ntec.tohid.data.PromoEngine.stamp(
      SalesEngine.record(
      d, loyal, options.copy(note = cartStore.note.value),
      today = todayIso(),
      now = System.currentTimeMillis(),
      newId = ::newId,
      //  F0-03: «سری سند»ِ این دستگاه — `{سری}-{شماره}`
      series = ir.vil3ntec.tohid.sync.DocSeries.current(context),
      saleId = key,
      //  فاکتورِ نسخهٔ ۲: توکنِ QR فقط با پرچمِ `shop.receipt_v2`
      receiptToken = ir.vil3ntec.tohid.print.Receipts.newToken(context),
    ), promo), loyalty, options.seller) }) {
      SalePost.Outcome.Busy -> Unit
      SalePost.Outcome.NotSaved -> toast(SalePost.NOT_SAVED)
      is SalePost.Outcome.Refused -> toast(posted.message)
      is SalePost.Outcome.Done -> {
        val result = posted.ok
        selectedId = null
        checkout = false
        cartOpen = false
        Haptics.success(context)
        val sold = result.data.sales.last()
        toast(StrSale.saleRecorded(money(sold.finalTotal)))
        //  بقیهٔ اعضای دکان همان لحظه خبردار می‌شوند — صاحب دکانی
        //  که خانه است نباید تا همگام‌سازیِ بعدی بی‌خبر بماند
        ir.vil3ntec.tohid.sync.ShopNews.sale(
          context, sold.finalTotal, cart.size,
        )
        invoice = result.data to result.saleId
      }
    } }
  }

  if (checkout) {
    CheckoutDialog(
      d = d,
      //  جمع و ثبت با قیمتِ پس از تخفیف‌های خودکار و امتیاز (خاموش ⇒ همان سبد)؛ سنجشِ تخفیفِ ردیف بی امتیاز
      cart = loyal, gateCart = priced, pointsOff = loyalty?.off ?: 0.0,
      promo = promo,
      presetDebtorId = cartDebtorId,
      onDismiss = { checkout = false },
      busy = cartStore.posting.collectAsState().value,
      //  برگهٔ تأییدِ تخفیف (S08) به شناسهٔ همین فاکتور بسته است
      saleKey = remember(cart) { cartStore.saleKey() },
      onConfirm = { options ->
        if (!checkout) return@CheckoutDialog
        //  CRM-03 / S07 (پشتِ `ShopPolicy.creditGate`): نسیهٔ بیش از سقف ⇒ «درخواستِ تأیید»؛ بی تأیید
        //  هیچ چیز ثبت نمی‌شود (`SalesEngine.record` هم دوباره می‌سنجد)
        val sale = options.copy(creditGate = creditGateOn)
        val over = SalesEngine.creditOver(d, loyal, sale)
        if (over != null) { creditAsk = sale to over; return@CheckoutDialog }
        postSale(sale)
      },
    )
  }

  creditAsk?.let { (pending, over) ->
    val debtorId = pending.debtorId
    if (debtorId != null) ir.vil3ntec.tohid.ui.components.staff.CreditApprovalDialog(
      summary = (d.debtors.find { it.id == debtorId }?.name?.let { "«$it» — " } ?: "") + SalesEngine.creditOverText(over),
      debtorId = debtorId,
      addMinor = over.addMinor,
      selfRole = remember { ir.vil3ntec.tohid.data.ShopRole.current(context) },
      selfName = pending.seller,
      requesterUserId = remember { runCatching { ir.vil3ntec.tohid.sync.SyncStore(context).accountId }.getOrDefault("") },
      //  با تأیید همان فاکتور با همان گزینه‌ها ثبت می‌شود؛ PINِ غلط یا انصراف ⇒ هیچ چیز
      onApproved = { ok -> creditAsk = null; postSale(pending.copy(creditApproval = ok)) },
      onDismiss = { creditAsk = null },
    )
  }

  invoice?.let { (snapshot, id) ->
    val sale = snapshot.sales.find { it.id == id }
    if (sale == null) invoice = null
    else InvoiceDialog(d = snapshot, sale = sale, onDismiss = { invoice = null }, onMessage = ::toast, autoAdvance = true)
  }
}

/**
 *  کاشیِ یک کالا — همان `.quick-select-tile` نسخهٔ وب.
 *
 *  وقتی چیزی از این کالا در سبد باشد، کاشی رنگ می‌گیرد و مقدارش را زیرِ
 *  خودش می‌نویسد؛ فروشنده بدون باز کردنِ سبد می‌بیند چه زده است.
 */
@Composable
private fun QuickTile(
  name: String,
  price: Double,
  unit: String,
  stock: Double,
  hasPhoto: Boolean,
  productId: String,
  inCart: Double,
  onClick: () -> Unit,
) {
  val active = inCart > 0
  val out = stock <= 0

  Column(
    Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(Radius.md))
      .background(if (active) Shop.colors.primaryTint else Shop.colors.surface)
      .border(
        1.dp,
        if (active) Shop.colors.primary else Shop.colors.border,
        RoundedCornerShape(Radius.md),
      )
      .clickable(onClick = onClick)
      .padding(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (hasPhoto) {
      ProductPhoto(productId = productId, size = 54.dp)
      Spacer(Modifier.height(8.dp))
    }
    Text(
      name,
      style = MaterialTheme.typography.bodyMedium,
      color = Shop.colors.text,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(4.dp))
    Text(
      "${money(price)} ؋",
      style = MaterialTheme.typography.labelMedium,
      color = Shop.colors.primary,
      maxLines = 1,
    )
    Spacer(Modifier.height(2.dp))
    Text(
      if (out) StrSale.outOfStock else StrSale.leftQty("${qty(stock)}${if (unit.isNotBlank()) " $unit" else ""}"),
      style = MaterialTheme.typography.labelSmall,
      color = if (out) Shop.colors.danger else Shop.colors.muted2,
      maxLines = 1,
    )
    if (active) {
      Spacer(Modifier.height(6.dp))
      Box(
        Modifier
          .clip(RoundedCornerShape(8.dp))
          .background(Shop.colors.button.primary.bg)
          .padding(horizontal = 8.dp, vertical = 3.dp),
      ) {
        Text(
          StrSale.inCartQty("${qty(inCart)}${if (unit.isNotBlank()) " $unit" else ""}"),
          style = MaterialTheme.typography.labelSmall,
          color = Shop.colors.button.primary.text,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}
