package ir.vil3ntec.tohid.ui.v3.sales.cart

import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.SalesEngine
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.ui.components.pos.CatalogSearch
import ir.vil3ntec.tohid.ui.components.pos.PhoneCatalogItem

/** چه چیزی جای کاشی‌ها دیده شود */
enum class CatalogEmpty {
  /** کاشی هست */
  NONE,

  /** دکان هنوز کالای فعالی ندارد */
  NO_PRODUCTS,

  /** جست‌وجو چیزی نیافت */
  NO_MATCH,

  /** این دسته کالای فعالی ندارد */
  EMPTY_CATEGORY,
}

/**
 *  کاتالوگِ صندوق و «فروشِ سریع» — یک قاعده برای هر دو: نمایهٔ جست‌وجو (`CatalogSearch`:
 *  پرفروش‌ترین اول، «ي/ی» و رقم‌ها یکی، بارکدِ کامل پیش از همه)، دادهٔ کاشی
 *  (`PhoneCatalogItem`) با موجودیِ `ShopStore.stock`، «پرفروش‌ها» و پیامِ خالی.
 */
object CatalogModel {

  /**
   *  نمایه — یک بار با هر تغییرِ کالاها یا فروش‌ها، نه با هر حرف؛ شمارِ فروش پس از یک فروش افزایشی (`CatalogSearch.counts`).
   *  [codes] (POS-01، `ProductInfoPrefs`): کدِ کالا (SKU) هم در جست‌وجوی همان یک کادر، مثلِ بارکد.
   */
  private class Cached(val products: List<Product>, val counts: Map<String, Int>, val codes: Boolean, val index: CatalogSearch.Index)
  @Volatile private var last: Cached? = null

  fun index(d: ShopData, codes: Boolean = false): CatalogSearch.Index {
    val counts = CatalogSearch.counts(d.sales, d.saleItems)
    last?.let { if (it.products === d.products && it.counts === counts && it.codes == codes) return it.index }
    return CatalogSearch.index(d.products, counts, codes).also { last = Cached(d.products, counts, codes, it) }
  }

  fun item(d: ShopData, p: Product, inCart: Double, held: Map<String, Double> = emptyMap()): PhoneCatalogItem = PhoneCatalogItem(
    id = p.id,
    name = p.name,
    price = p.salePrice,
    unit = p.unit,
    stock = ir.vil3ntec.tohid.data.HeldStock.sellable(ShopStore.stock(d, p.id), p.id, held),
    hasPhoto = p.photo,
    inCart = inCart,
    weighed = SalesEngine.isFractionalUnit(p.unit),
    stockless = p.stockless == true,
  )

  /**
   *  POS-03 — پیشوندِ شمار «۳*» یا «۳×» پیش از نام یا بارکد (همان `CartQuery` ِ صندوقِ کامپیوتر، رقمِ فارسی هم): جست‌وجو با
   *  بخشِ پس از ستاره و هر لمسِ کاشی همان شمار را می‌افزاید. بی پیشوند ⇒ شمار ۱ و همان نوشته (رفتارِ امروز).
   *  با [d]: متنی که خودش بارکدِ کامل است («12x34») بی پیشوند می‌ماند (`PosSearch.isFullCode`، همان صندوقِ کامپیوتر و وب)؛
   *  نمایه‌ها فقط وقتی ساخته می‌شوند که پیشوندی خوانده شد.
   */
  fun query(text: String, d: ShopData? = null): ir.vil3ntec.tohid.data.CartQuery.Parsed =
    if (d == null) ir.vil3ntec.tohid.data.CartQuery.parse(text)
    else ir.vil3ntec.tohid.data.CartQuery.parse(text) { ir.vil3ntec.tohid.ui.components.pos.PosSearch.isFullCode(it, ShopStore.barcodeIndex(d), ShopStore.packIndex(d)) }

  /**
   *  کاشی‌های جورشده به ترتیبِ نمایش — با پیشوندِ شمار فقط بخشِ پس از ستاره جست‌وجو می‌شود. [pins] (POS-06، `TillPins`
   *  ِ همین دستگاه): بی جست‌وجو سنجاق‌شده‌ها اول؛ خالی ⇒ همان ترتیبِ امروز.
   */
  fun items(
    d: ShopData,
    index: CatalogSearch.Index,
    query: String,
    category: String?,
    inCart: Map<String, Double>,
    held: Map<String, Double> = emptyMap(),
    pins: List<String> = emptyList(),
    synonyms: CatalogSearch.Synonyms = ir.vil3ntec.tohid.TillSynonyms.search,
  ): List<PhoneCatalogItem> {
    val byId = ShopStore.productsById(d.products).let { if (it.size == d.products.size) it else d.products.associateBy { p -> p.id } }
    val term = query(query, d).term
    //  POS-04: فهرستِ مرکزیِ مترادف (روزی یک بار از سرور، بی‌شبکه همان نسخهٔ ذخیره‌شده؛ تهی ⇒ همان جست‌وجوی پیشین)
    val ids = index.ordered(term, category, synonyms, pins)
    if (last?.let { it.index === index && it.products === d.products } != true) {
      return ids.mapNotNull { id -> byId[id]?.let { item(d, it, inCart[id] ?: 0.0, held) } }
    }
    return Tiles(ids, byId, d, inCart.toMap(), held.toMap())
  }

  // Only visible rows need a tile. The basket and reservations are snapshots.
  internal class Tiles(
    private val ids: List<String>,
    private val byId: Map<String, Product>,
    private val data: ShopData,
    private val cart: Map<String, Double>,
    private val held: Map<String, Double>,
  ) : AbstractList<PhoneCatalogItem>() {
    override val size get() = ids.size
    override fun get(index: Int): PhoneCatalogItem {
      val id = ids[index]
      return item(data, byId.getValue(id), cart[id] ?: 0.0, held)
    }
    fun photos() = photoIds(data.products).let { photos -> photos.isNotEmpty() && ids.any { it in photos } }
  }

  private val photoIds = ir.vil3ntec.tohid.data.ProductIndexes.LastOf { products ->
    products.filter { it.photo }.mapTo(HashSet()) { it.id }
  }

  /** «پرفروش‌ها» ِ سرِ کاتالوگ — کالایی که هرگز فروخته نشده نه */
  fun bestsellers(d: ShopData, index: CatalogSearch.Index, inCart: Map<String, Double>, held: Map<String, Double> = emptyMap()): List<PhoneCatalogItem> {
    val byId = ShopStore.productsById(d.products).let { if (it.size == d.products.size) it else d.products.associateBy { p -> p.id } }
    return CatalogSearch.top(index).mapNotNull { id -> byId[id]?.let { item(d, it, inCart[id] ?: 0.0, held) } }
  }

  /** کاشی‌ای نیست ⇒ کدام پیام */
  fun empty(index: CatalogSearch.Index, shown: Int, query: String): CatalogEmpty = when {
    shown > 0 -> CatalogEmpty.NONE
    index.size == 0 -> CatalogEmpty.NO_PRODUCTS
    query.isNotBlank() -> CatalogEmpty.NO_MATCH
    else -> CatalogEmpty.EMPTY_CATEGORY
  }

  /** دستهٔ انتخاب‌شده‌ای که دیگر نیست (پاک شد) انتخاب نمی‌ماند */
  fun keepCategory(selected: String?, categories: List<String>): String? = selected?.takeIf { it in categories }
}
