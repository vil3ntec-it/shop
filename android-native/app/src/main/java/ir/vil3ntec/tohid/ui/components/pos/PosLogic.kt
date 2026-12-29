package ir.vil3ntec.tohid.ui.components.pos

import ir.vil3ntec.tohid.core.keymap.KeyMap
import ir.vil3ntec.tohid.core.keymap.KeyName
import ir.vil3ntec.tohid.data.BarcodeMatch
import ir.vil3ntec.tohid.data.CartQuery
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.SalesEngine
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrSale

/*
 *  منطقِ خالصِ صندوقِ کامپیوتر (VISUAL-DIRECTION §۲) — بی Compose و بی اندروید،
 *  تا آزمونِ JVM همان راهی را بسنجد که صفحه می‌رود. هر قاعده‌ای این‌جاست
 *  پیش‌تر درونِ `DeskSaleScreen` بود و فقط جابه‌جا شده است؛ رفتار همان است.
 */

/** کاشیِ ستونِ دسته‌ها. `name == null` یعنی «همه». */
data class PosCategory(val name: String?, val label: String, val count: Int)

object PosCatalog {
  val ALL_LABEL: String get() = Str.all

  /**
   *  «همه» و دسته‌های واقعیِ دکان با شمارِ کالای **فعال**. ترتیب همان
   *  `productCategories`ِ دفتر است و دسته‌ای که فقط روی کالا نوشته شده پس
   *  از آن می‌آید. دسته‌ای که کالای فعال ندارد کاشی نمی‌گیرد (کاشیِ بی‌کالا
   *  فقط شبکهٔ خالی نشان می‌داد).
   */
  fun categories(d: ShopData): List<PosCategory> {
    val active = d.products.filter { it.active }
    val counts = active.groupingBy { it.category.trim() }.eachCount()
    val names = (d.productCategories.map { it.trim() } + active.map { it.category.trim() })
      .filter { it.isNotEmpty() }
      .distinct()
      .filter { (counts[it] ?: 0) > 0 }
    return listOf(PosCategory(null, ALL_LABEL, active.size)) + names.map { PosCategory(it, it, counts.getValue(it)) }
  }

  /**
   *  همان پیشنهادهای کادرِ صندوق: فقط کالای فعال (PRD-18)، نام یا آغازِ
   *  بارکد (رقمِ فارسی و لاتین یکی)، نامِ آغازشونده با عبارت اول. پیش‌تر
   *  فقط ۹ تای اول در فهرستِ کشویی می‌آمد؛ حالا همه در شبکه دیده می‌شوند و
   *  نخستینِ فهرست همان نخستینِ پیشین است.
   *
   *  `extra` (PRD-02، پشتِ `ProductInfoPrefs`، پیش‌فرض خاموش): نامِ پشتو/انگلیسی، مترادف و واژهٔ
   *  جست‌وجو هم (`ProductInfoMap.matches`)؛ ترتیب همان: آغازِ نامِ دری، سپس نام.
   */
  fun matches(products: List<Product>, term: String, extra: Boolean = false): List<Product> {
    if (term.isEmpty()) return emptyList()
    // Stable partition of the shared name order rather than sorting per keystroke.
    // Digits and Arabic-script queries have no case variants. Let the runtime
    // use its fast substring search instead of regionMatches at every position.
    val fold = term.any { it !in '0'..'9' && it !in '\u0600'..'\u06ff' && it != ' ' }
    val prefix = ArrayList<Product>()
    val rest = ArrayList<Product>()
    for (p in ir.vil3ntec.tohid.data.ProductIndexes.byName(products)) {
      if (!p.active) continue
      val at = p.name.indexOf(term, ignoreCase = fold)
      if (at == 0) prefix.add(p)
      else if (at > 0 || CartQuery.barcodeStarts(p.barcodes, term) ||
        (extra && ir.vil3ntec.tohid.data.ProductInfoMap.matches(p, term))) rest.add(p)
    }
    prefix.addAll(rest)
    return prefix
  }

  /**
   *  POS-04 — نمایهٔ جست‌وجوی مقاوم (`CatalogMatch`، هستهٔ `TextNormalizer`) از کالاهای فعال؛
   *  یک بار با هر تغییرِ کالاها، نه با هر حرف. `extra` (PRD-02): نام‌های دیگر و واژه‌های جست‌وجو هم.
   */
  fun searchIndex(products: List<Product>, extra: Boolean = false): ir.vil3ntec.tohid.core.text.CatalogMatch.Index =
    ir.vil3ntec.tohid.core.text.CatalogMatch.index(
      products.filter { it.active }.map { ir.vil3ntec.tohid.data.ProductInfoMap.searchItem(it, extra) },
    )

  /**
   *  POS-04 (پشتِ `PosSearchPrefs`، پیش‌فرض خاموش): همان کارِ [matches] با حروفِ هم‌ارز («ي/ی»،
   *  «ك/ک»)، نیم‌فاصله، رقمِ فارسی در نام و بارکد، کلمه‌ها به هر ترتیب و غلطِ تایپی وقتی جورِ دقیق
   *  کم است. ترتیب: بارکدِ کامل، آغازِ نام، کلمه‌ها، آغازِ بارکد، غلطِ تایپی — هر گروه به ترتیبِ نام.
   */
  fun smartMatches(index: ir.vil3ntec.tohid.core.text.CatalogMatch.Index, byId: Map<String, Product>, term: String): List<Product> =
    if (term.isEmpty()) emptyList()
    else ir.vil3ntec.tohid.core.text.CatalogMatch.search(index, term).mapNotNull { id -> byId[id]?.takeIf { it.active } }

  /** شبکهٔ بی جست‌وجو: کالاهای فعالِ دستهٔ انتخابی (`null` = همه) به ترتیبِ نام */
  fun byCategory(products: List<Product>, category: String?): List<Product> =
    products.filter { it.active && (category == null || it.category.trim() == category) }.sortedBy { it.name }

  /**
   *  آن‌چه شبکه نشان می‌دهد. با عبارت ⇒ نتیجهٔ جست‌وجو در **همهٔ** دسته‌ها،
   *  تا Enter همان کالایی را بردارد که پیش از این برمی‌داشت (دستهٔ انتخابی
   *  جست‌وجو را تنگ نمی‌کند).
   */
  fun shown(products: List<Product>, category: String?, term: String, extra: Boolean = false): List<Product> =
    if (term.isNotEmpty()) matches(products, term, extra) else byCategory(products, category)
}

/** نتیجهٔ Enter در کادرِ صندوق */
sealed interface PosHit {
  data class Add(val product: Product, val count: Double) : PosHit
  /** بارکدِ کالای غیرفعال — پیام، نه افزودن */
  data class Inactive(val product: Product) : PosHit
  /** نه بارکد و نه پیشنهاد — «پیدا نشد» با راهِ ثبتِ کالا */
  data class Unknown(val code: String) : PosHit
  /** PRD-04: کد هم بارکدِ بسته است هم بارکدِ کالا (تعارضِ آفلاین) — هیچ‌کدام افزوده نمی‌شود */
  data class Ambiguous(val code: String) : PosHit
  /** کادرِ خالی، یا بارکدی که کالایش در دفتر نیست — کاری نمی‌شود */
  data object None : PosHit
}

object PosSearch {
  /**
   *  Enter در کادر: بارکدِ کامل ⇐ همان کالا؛ وگرنه پیشنهادِ برجسته
   *  (`matches[hint]`)؛ وگرنه «پیدا نشد». «۳*» پیش از بارکد یا نام ⇐ سه تا
   *  (`CartQuery`، رقمِ فارسی هم — F0-06)، مگر خودِ متن بارکدِ کامل باشد («12x34» ⇐ همان کالا، [parse]).
   */
  fun resolve(
    query: String,
    index: Map<String, String>,
    products: List<Product>,
    matches: List<Product>,
    hint: Int,
    packs: ir.vil3ntec.tohid.core.product.PackBarcodes.Index? = null,
  ): PosHit {
    val parsed = parse(query, index, packs)
    val code = parsed.term.trim()
    if (code.isEmpty()) return PosHit.None
    //  PRD-04: بارکدِ بسته (فقط کامل) ⇒ «۳*کارتن» = ۳ × ۲۴ دانه؛ همان کد بارکدِ کالا هم ⇒ مبهم
    when (val l = packs?.lookup(code) { isItemCode(it, index) }) {
      ir.vil3ntec.tohid.core.product.PackBarcodes.Lookup.Ambiguous -> return PosHit.Ambiguous(code)
      is ir.vil3ntec.tohid.core.product.PackBarcodes.Lookup.Pack -> products.firstOrNull { it.id == l.hit.productId }?.let { p ->
        return if (!p.active) PosHit.Inactive(p) else PosHit.Add(p, parsed.count * l.hit.pack.sizeMilli / 1000.0)
      }
      else -> Unit
    }
    val hit = BarcodeMatch.find(code, index)
    if (hit is BarcodeMatch.Hit.Product) {
      val p = products.firstOrNull { it.id == hit.id } ?: return PosHit.None
      return if (!p.active) PosHit.Inactive(p) else PosHit.Add(p, parsed.count)
    }
    val pick = matches.getOrNull(hint)
    return if (pick != null) PosHit.Add(pick, parsed.count) else PosHit.Unknown(code)
  }

  /** کد **کاملاً** بارکدِ کالاست (رقمِ فارسی هم)، نه نیمه — همان «کاملِ» `BarcodeMatch` */
  fun isItemCode(code: String, index: Map<String, String>): Boolean =
    (BarcodeMatch.find(code, index) as? BarcodeMatch.Hit.Product)?.exact == true

  /** کد کاملاً بارکدِ کالا یا بسته است (بسته‌ای که دو کالا دارند هم — همان «مبهم» ِ `PackBarcodes`) */
  fun isFullCode(code: String, index: Map<String, String>, packs: ir.vil3ntec.tohid.core.product.PackBarcodes.Index? = null): Boolean =
    isItemCode(code, index) || (packs != null && (packs.find(code) != null || packs.ambiguous(code)))

  /**
   *  POS-03 — «۳*کد» ⇐ (۳، «کد»)، مگر خودِ متن بارکدِ کامل باشد («12x34» ⇐ همان کالا، یکی): بارکدِ کامل بر پیشوند پیش
   *  است، همان `decide` ِ صندوقِ وب. Enter ([resolve])، بسته (`DeskSale.addPack`) و شبکهٔ پیشنهادها همین را می‌خوانند.
   */
  fun parse(query: String, index: Map<String, String>, packs: ir.vil3ntec.tohid.core.product.PackBarcodes.Index? = null): CartQuery.Parsed =
    CartQuery.parse(query) { isFullCode(it, index, packs) }
}

/** − / تعداد / + روی کاشی، ردیفِ جدول و ردیفِ سبد */
object PosCartOps {
  fun qtyOf(cart: List<SalesEngine.CartLine>, productId: String): Double =
    cart.firstOrNull { it.productId == productId }?.quantity ?: 0.0

  /**
   *  یک پله بالا یا پایین (`cartStep`: دانه ۱، کیلو ۰٫۱، گرم ۱۰) — همان
   *  `step`ِ پیشینِ سبد و کلیدهای + و −. صفر یا کمتر ⇒ ردیف برداشته می‌شود؛
   *  کالای بیرونِ سبد دست نمی‌خورد.
   */
  fun step(cart: List<SalesEngine.CartLine>, productId: String, unit: String, sign: Int): List<SalesEngine.CartLine> {
    val line = cart.find { it.productId == productId } ?: return cart
    return SalesEngine.setCartQty(cart, productId, line.quantity + sign * SalesEngine.cartStep(unit))
  }

  /** + روی کاشیِ کالا = افزودنِ یک پله با سقفِ موجودی، مثلِ اسکن (`addToCartCapped`) */
  fun addStep(cart: List<SalesEngine.CartLine>, product: Product, available: Double): SalesEngine.Added =
    SalesEngine.addToCartCapped(cart, product.id, SalesEngine.cartStep(product.unit), available)
}

/** روشِ پرداختِ شبکهٔ پنلِ سفارش */
data class PosPayMethod(val payment: SalesEngine.Payment, val label: String, val needsCustomer: Boolean)

object PosPayments {
  /**
   *  **فقط** روش‌هایی که موتورِ فروش واقعاً ثبت می‌کند (VISUAL-DIRECTION §۲،
   *  PAY-06). امروز نقد و نسیه؛ روشِ تازه که به `SalesEngine.Payment` بیاید
   *  بی برچسب کامپایل نمی‌شود (`when`ِ کامل). کارت، حواله، کیف‌پول و … تا
   *  ثبتشان ساخته نشده دکمه نمی‌گیرند.
   */
  fun configured(): List<PosPayMethod> = SalesEngine.Payment.entries.map {
    when (it) {
      SalesEngine.Payment.CASH -> PosPayMethod(it, Str.cashSale, needsCustomer = false)
      SalesEngine.Payment.CREDIT -> PosPayMethod(it, Str.credit, needsCustomer = true)
    }
  }
}

/** ردیفِ خلاصهٔ پرداخت */
data class PosSummaryRow(val label: String, val amount: Double, val negative: Boolean = false)

object PosSummary {
  /**
   *  فقط آن‌چه موتورِ فروش حساب می‌کند: جمع، (اگر هست) تخفیف و مالیاتِ فاکتور (POS-37، فقط با تنظیمِ روشن).
   *  گردکردنِ نقدی (PAY-09) را صفحهٔ صندوق خودش زیرِ همین ردیف‌ها می‌گذارد.
   *  «مبلغِ قابلِ پرداخت» جدا و درشت نشان داده می‌شود (`Totals.finalTotal`).
   */
  fun rows(t: SalesEngine.Totals): List<PosSummaryRow> = buildList {
    add(PosSummaryRow(StrSale.subtotal, t.subtotal))
    if (t.discount > 0) add(PosSummaryRow(Str.discount, t.discount, negative = true))
    if (t.tax > 0) add(PosSummaryRow(ir.vil3ntec.tohid.core.i18n.StrSaleTax.line, t.tax))
  }
}

object PosLayout {
  /*
   *  نسخهٔ ۲: ستونِ دسته‌ها برداشته شد (دسته‌ها تراشهٔ افقیِ بالای کاتالوگ‌اند).
   *  آن‌چه با پهنا عوض می‌شود جای سبد است: از ۷۶۰dp به بالا کنارِ کاتالوگ با
   *  پهنای پله‌ای، کمتر (تبلتِ ایستاده، پنجرهٔ باریک) زیرِ کاتالوگ.
   */
  /** پهنای ناحیهٔ صندوق که از آن به بالا سبد کنارِ کاتالوگ است (کمتر ⇒ زیرِ آن) */
  const val SIDE_CART_MIN_DP = 760f
  fun sideCart(widthDp: Float): Boolean = widthDp >= SIDE_CART_MIN_DP

  /** پهنای سبدِ کناری: پنجرهٔ پهن ⇒ سبدِ پهن‌تر، ولی کاتالوگ همیشه بیشترِ جا را دارد */
  fun cartWidth(widthDp: Float): Int = when {
    widthDp >= 1500f -> 420
    widthDp >= 1100f -> 372
    else -> 336
  }

  /** کمینهٔ هدفِ لمس: لمسی ۴۸ (۵.۳)، کامپیوتر ۳۶ (کمینهٔ دکمهٔ کامپیوتر ۳۴ است) */
  fun minTarget(touch: Boolean): Int = if (touch) 48 else 36
}

/** کارِ هر کلید در صندوق */
enum class PosAction {
  FINISH, CUSTOMER, EDIT_ROW, FREE_ITEM, REPRINT,
  /** F7 — دریافتِ قسط/بدهی از مشتری (POS-39)؛ صفحه فقط با `TillReceivePref` روشن کاری می‌کند */
  RECEIVE,
  SUBMIT, HINT_DOWN, HINT_UP, ROW_DOWN, ROW_UP, CLEAR_QUERY, DELETE_ROW, QTY_UP, QTY_DOWN,
  /** POS-15 — Ctrl+I (`KeyMap.SALE_PRICE_CHECK`)؛ صفحه فقط با `PosPriceCheckPrefs` روشن آن را می‌خورد */
  PRICE_CHECK,
  /** POS-09، S05 — Ctrl+U (`KeyMap.SALE_UNIT`): واحدِ ردیف؛ صفحه فقط با `TillGoodsPref.units` روشن آن را می‌خورد */
  UNIT,
}

/**
 *  نگاشتِ کلید ⇒ کارِ صندوق. همان دو `when`ِ پیشینِ `DeskSaleScreen` (سطحِ صفحه
 *  و کادرِ اسکن)، کلمه به کلمه، روی نامِ کلیدِ فیزیکی (`KeyName`، مستقل از
 *  چیدمان — ۵.۱ بند ۳). صفحه با `KeyName.matches(Key)` نام را می‌گیرد و
 *  آزمونِ «فروشِ سه‌قلمی با ≤ ۸ کلید» همین جدول را می‌راند.
 */
object PosKeys {
  /** پیش‌نمایشِ کلید روی کلِ صفحه — پیش از کادر */
  fun screen(key: KeyName?, primary: Boolean): PosAction? = when {
    key == KeyName.F9 || key == KeyName.F12 || (primary && key == KeyName.Enter) -> PosAction.FINISH
    key == KeyName.F2 -> PosAction.CUSTOMER
    key == KeyName.F3 -> PosAction.EDIT_ROW
    key == KeyName.F4 -> PosAction.FREE_ITEM
    key == KeyName.F7 -> PosAction.RECEIVE
    key == KeyName.F8 -> PosAction.REPRINT
    primary && key == KeyName.I -> PosAction.PRICE_CHECK
    primary && key == KeyName.U -> PosAction.UNIT
    else -> null
  }

  /**
   *  RET-01/05 (S13/S15) — «حالتِ برگشت» (`sale.returnMode`، Shift+F9 از `keymap.json`)، پیش از [screen]:
   *  فقط با برگشت و تعویضِ تازهٔ روشن (`ReturnSettings`). خاموش ⇒ `false` و همان کارِ امروزِ کلید
   *  (Shift+F9 مثلِ F9 فاکتور را می‌بندد)، بیت‌به‌بیت.
   */
  fun returnMode(key: KeyName?, primary: Boolean, shift: Boolean, alt: Boolean, enabled: Boolean): Boolean =
    enabled && key != null && KeyMap.SALE_RETURN_MODE.keys.any { it.key == key && it.mod == primary && it.shift == shift && it.alt == alt }

  /**
   *  PAY-19 — «کشو بی فروش» (`sale.drawer`، Shift+F8 از `keymap.json`)، پیش از [screen]: بی آن Shift+F8 مثلِ F8
   *  فاکتورِ آخر را دوباره نشان می‌داد. پیرایه‌ها دقیق‌اند (Ctrl/Alt نه).
   */
  fun noSaleDrawer(key: KeyName?, primary: Boolean, shift: Boolean, alt: Boolean): Boolean =
    key != null && KeyMap.SALE_DRAWER.keys.any { it.key == key && it.mod == primary && it.shift == shift && it.alt == alt }

  /**
   *  POS-18 — «لیستِ قیمتِ فاکتور» (`sale.priceList`، Ctrl+R از `keymap.json`)، پیش از [screen]: خرده ⇄ عمده،
   *  همان کارِ زدنِ نشانِ «لیستِ قیمت». فقط با «لیستِ قیمت در صندوق» ِ روشن ([enabled] = `PriceListPrefs.on`)؛
   *  خاموش ⇒ `false` و کلید مالِ صندوق نیست (همان امروز). پیرایه‌ها دقیق‌اند (Shift/Alt نه).
   */
  fun priceList(key: KeyName?, primary: Boolean, shift: Boolean, alt: Boolean, enabled: Boolean): Boolean =
    enabled && key != null && KeyMap.SALE_PRICE_LIST.keys.any { it.key == key && it.mod == primary && it.shift == shift && it.alt == alt }

  /**
   *  POS-23 — «فروشندهٔ ردیف» (`sale.lineSeller`، Shift+F2 از `keymap.json`)، پیش از [screen]: برگهٔ فروشندهٔ ردیفِ
   *  انتخاب‌شده. فقط با «فروشندهٔ هر ردیف» ِ روشن ([enabled] = `LineSellerPref.on`)؛ خاموش ⇒ `false` و Shift+F2 همان
   *  «مشتری» ِ F2 است (همان امروز، بیت‌به‌بیت). پیرایه‌ها دقیق‌اند (Ctrl/Alt نه).
   */
  fun lineSeller(key: KeyName?, primary: Boolean, shift: Boolean, alt: Boolean, enabled: Boolean): Boolean =
    enabled && key != null && KeyMap.SALE_LINE_SELLER.keys.any { it.key == key && it.mod == primary && it.shift == shift && it.alt == alt }

  /** کادرِ اسکن/جست‌وجو */
  fun field(key: KeyName?, primary: Boolean, queryEmpty: Boolean, hasMatches: Boolean, hasSelection: Boolean): PosAction? = when (key) {
    KeyName.Enter -> if (!primary) PosAction.SUBMIT else null
    KeyName.Down -> if (hasMatches) PosAction.HINT_DOWN else PosAction.ROW_DOWN
    KeyName.Up -> if (hasMatches) PosAction.HINT_UP else PosAction.ROW_UP
    KeyName.Escape -> if (!queryEmpty) PosAction.CLEAR_QUERY else null
    KeyName.Delete -> if (queryEmpty && hasSelection) PosAction.DELETE_ROW else null
    KeyName.Plus, KeyName.Equals -> if (queryEmpty && hasSelection) PosAction.QTY_UP else null
    KeyName.Minus -> if (queryEmpty && hasSelection) PosAction.QTY_DOWN else null
    else -> null
  }
}
