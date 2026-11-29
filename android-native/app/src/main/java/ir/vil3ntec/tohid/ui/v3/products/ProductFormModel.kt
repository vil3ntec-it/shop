package ir.vil3ntec.tohid.ui.v3.products

import ir.vil3ntec.tohid.core.product.PackBarcodes
import ir.vil3ntec.tohid.core.product.UnitSale
import ir.vil3ntec.tohid.data.OpeningStock
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.ProductCycle
import ir.vil3ntec.tohid.data.WarehouseEngine

/**
 *  یک کالا در فرمِ «کالای تازه» (چندردیفی) یا «ویرایش کالا» — همه رشته، همان‌طور
 *  که تایپ می‌شود. قیمت‌ها و مقدارها خام‌اند (رقمِ لاتین، بی جداکننده؛ کادرِ پولِ
 *  کیت خودش جدا می‌کند).
 */
data class ProductRowDraft(
  val key: Int = 0,
  val name: String = "",
  val category: String = "",
  val unit: String = "",
  val purchase: String = "",
  val sale: String = "",
  val minStock: String = "",
  val barcode: String = "",
  //  فقط ویرایش («بیشتر»)
  val subcategory: String = "",
  val supplierId: String = "",
  val active: Boolean = true,
  val saleUnit: String = "",
  val unitFactor: String = "",
  /** MKT-06 «چرخهٔ مصرف» (روز، اختیاری) — فقط ویرایش؛ نوشتن با `ProductCycle.apply` پس از ویرایشِ موفق */
  val cycle: String = "",
  /** PRD-12 قیمتِ عمده — فقط ویرایش، و فقط با «لیستِ قیمت در صندوق» (صفحه وگرنه `wholesalePrice = null` می‌فرستد) */
  val wholesale: String = "",
  //  فقط کالای تازه، بخشِ «اختیاری» (`NewProductStock`): موجودیِ آغاز به واحدِ کالا، و دو تاریخ به هشت رقم (`14050824`)
  val stock: String = "",
  val made: String = "",
  val expiry: String = "",
)

/**
 *  قاعده‌های فرمِ کالا — عیناً همان‌هایی که امروز هست، فقط جای نشان دادنشان عوض
 *  شده (زیرِ همان کادر، نه یک پیامِ کلی):
 *
 *   • کالای تازه = قاعدهٔ `BulkProductSheet` (`bpReadyRows` ِ وب): نام، دسته، واحد و
 *     هر دو قیمت (≥ ۰). ردیفِ دست‌نخورده نادیده گرفته می‌شود، ردیفِ نیمه‌پر خطاست. بخشِ «اختیاری»
 *     (موجودی و دو تاریخ، `NewProductStock`) هم باید درست باشد؛ «حداقلِ موجودی» و «قیمتِ عمده» در فرمِ
 *     تازه نیستند (۱۴۰۵/۰۸/۲۴) ⇒ ۰ و null، همان کالای تازهٔ پیشین؛ ویرایش هر دو را دارد.
 *   • ویرایش = قاعدهٔ `ProductDialog`: نام و قیمتِ فروش؛ قیمتِ خریدِ خالی ⇐ ۰؛ واحدِ
 *     فروشِ دوم ضریب می‌خواهد. باقیِ سنجش (نامِ تکراری، بارکدِ تکراری) کارِ
 *     `WarehouseEngine` است و پیامش بالای فرم می‌آید.
 *
 *  پیش‌نویسِ موتور (`ProductDraft`) هم عیناً همان است که آن دو پنجره می‌ساختند.
 *  آزمون: `ProductFormModelTest`.
 */
object ProductFormModel {

  /**
   *  کادرهایی که خطا می‌گیرند — به ترتیبِ دیده شدن در فرم (نخستین خطا = کمترین). کالای تازه: نام، دسته | واحد، دو قیمت،
   *  سپس «اختیاری»؛ ویرایش «واحد» را خطادار نمی‌کند، پس جایش در ترتیبِ ویرایش اثری ندارد.
   */
  enum class Field { NAME, CATEGORY, UNIT, PURCHASE, SALE, WHOLESALE, STOCK, MADE, EXPIRY, UNIT_FACTOR, CYCLE }

  /** نخستین کادرِ خراب به ترتیبِ فرم، یا null */
  fun firstField(errors: Map<Field, Problem>): Field? = errors.keys.minByOrNull { it.ordinal }

  /** خطای درجای یک کادر — سه تای آخر فقط بخشِ «اختیاری» ِ کالای تازه */
  enum class Problem { REQUIRED, NOT_A_NUMBER, BAD_DATE, MADE_AFTER_EXPIRY, NEEDS_STOCK }

  /**
   *  `NEW` = فرمِ چندردیفیِ «ثبتِ چند کالا با هم» (قاعدهٔ `bpReadyRows`: نام، دسته، واحد و هر دو قیمت)؛ `QUICK` = فرمِ سادهٔ یک‌کالاییِ
   *  دکمهٔ «کالای تازه» (۱۴۰۵/۰۸/۲۴، [quickReady]: فقط نام و قیمتِ فروش لازم)؛ `EDIT` = «ویرایش کالا».
   */
  enum class Mode { NEW, QUICK, EDIT }

  /** ردیفی که هیچ چیزش پر نشده — نادیده گرفته می‌شود، خطا نیست */
  fun untouched(r: ProductRowDraft): Boolean =
    r.name.isBlank() && r.purchase.isBlank() && r.sale.isBlank() && r.barcode.isBlank() && r.minStock.isBlank() && r.wholesale.isBlank() &&
      r.stock.isBlank() && r.made.isBlank() && r.expiry.isBlank()

  private fun nonNegative(s: String): Boolean = (s.toDoubleOrNull() ?: -1.0) >= 0

  /** آمادهٔ ثبت؟ — همان شرطِ `ProductRow.ready` (کالای تازه)، و بخشِ «اختیاری» بی خطا */
  fun ready(r: ProductRowDraft): Boolean =
    r.name.isNotBlank() && nonNegative(r.purchase) && nonNegative(r.sale) && r.unit.isNotBlank() && r.category.isNotBlank() &&
      NewProductStock.errors(r).isEmpty()

  /** خطای هر کادر — صفحه فقط خطای کادرهایی را نشان می‌دهد که لمس شده‌اند یا پس از «ذخیره» */
  fun errors(r: ProductRowDraft, mode: Mode): Map<Field, Problem> = buildMap {
    if (r.name.isBlank()) put(Field.NAME, Problem.REQUIRED)
    when (mode) {
      Mode.NEW -> {
        if (r.category.isBlank()) put(Field.CATEGORY, Problem.REQUIRED)
        if (r.unit.isBlank()) put(Field.UNIT, Problem.REQUIRED)
        number(r.purchase, required = true)?.let { put(Field.PURCHASE, it) }
        putAll(NewProductStock.errors(r))
      }
      //  فرمِ ساده: دسته و واحد اختیاری (واحدِ خالی ⇐ واحدِ پیش‌فرضِ دکان در [draftQuick])، قیمتِ خرید اختیاری ولی اگر نوشته شد عدد
      Mode.QUICK -> {
        number(r.purchase, required = false)?.let { put(Field.PURCHASE, it) }
        putAll(NewProductStock.errors(r))
      }
      Mode.EDIT -> {
        number(r.purchase, required = false)?.let { put(Field.PURCHASE, it) }
        if (r.saleUnit.isNotBlank()) {
          val f = r.unitFactor.toDoubleOrNull()
          when {
            r.unitFactor.isBlank() -> put(Field.UNIT_FACTOR, Problem.REQUIRED)
            f == null || f <= 0 -> put(Field.UNIT_FACTOR, Problem.NOT_A_NUMBER)
          }
        }
        if (ProductCycle.bad(r.cycle)) put(Field.CYCLE, Problem.NOT_A_NUMBER)
        //  PRD-12: خالی ⇒ عمده ندارد (کادر فقط با «لیستِ قیمت در صندوق» دیده می‌شود؛ خاموش ⇒ همیشه خالی)
        number(r.wholesale, required = false)?.let { put(Field.WHOLESALE, it) }
      }
    }
    number(r.sale, required = true)?.let { put(Field.SALE, it) }
    //  حداقلِ موجودیِ ناخوانا (فقط ویرایش) امروز هم بی‌صدا صفر است — خطا نیست
  }

  private fun number(s: String, required: Boolean): Problem? = when {
    s.isBlank() -> if (required) Problem.REQUIRED else null
    nonNegative(s) -> null
    else -> Problem.NOT_A_NUMBER
  }

  /** نخستین ردیفِ نیمه‌پر (اندیس) یا -۱ — «ذخیره» به همان‌جا می‌پرد */
  fun firstBroken(rows: List<ProductRowDraft>): Int = rows.indexOfFirst { !untouched(it) && !ready(it) }

  fun readyCount(rows: List<ProductRowDraft>): Int = rows.count(::ready)

  /** نتیجهٔ «ذخیرهٔ همه»: یا ردیف‌های آماده (کالا و موجودیِ آغاز)، یا ردیفِ خراب، یا «هیچ ردیفِ کاملی نیست» */
  sealed interface Check {
    data class Ok(val rows: List<OpeningStock.Row>) : Check {
      /** فقط پیش‌نویسِ کالاها */
      val drafts: List<WarehouseEngine.ProductDraft> get() = rows.map { it.product }
    }
    /** شمارهٔ ردیف از یک */
    data class Broken(val index: Int) : Check
    data object Empty : Check
  }

  fun check(rows: List<ProductRowDraft>): Check {
    val broken = firstBroken(rows)
    if (broken >= 0) return Check.Broken(broken)
    val ready = rows.filter(::ready)
    if (ready.isEmpty()) return Check.Empty
    return Check.Ok(ready.map { OpeningStock.Row(draftNew(it), NewProductStock.stockOf(it)) })
  }

  /** A unit prefilled by the shop is not an edit. A user-selected category or unit is. */
  fun quickUntouched(r: ProductRowDraft, defaultUnit: String): Boolean =
    untouched(r) && r.category.isBlank() && (r.unit.isBlank() || r.unit == defaultUnit)

  /** One validation rule for every row in the shared catalog form. */
  fun checkQuick(rows: List<ProductRowDraft>, defaultUnit: String): Check {
    val broken = rows.indexOfFirst { !quickUntouched(it, defaultUnit) && !quickReady(it) }
    if (broken >= 0) return Check.Broken(broken)
    val ready = rows.filter(::quickReady)
    if (ready.isEmpty()) return Check.Empty
    return Check.Ok(ready.map { quickRow(it, defaultUnit) })
  }

  /**
   *  پیش‌نویسِ کالای تازه — همان `ProductRow.draft()`. «حداقلِ موجودی» و «قیمتِ عمده» در فرمِ تازه نیستند ⇒ ۰ و null
   *  (همان کالای تازهٔ پیشین با کادرِ خالی)؛ هر دو در «ویرایش کالا» سرِ جایشان‌اند.
   */
  fun draftNew(r: ProductRowDraft) = WarehouseEngine.ProductDraft(
    name = r.name,
    category = r.category,
    unit = r.unit,
    purchasePrice = r.purchase.toDoubleOrNull() ?: 0.0,
    salePrice = r.sale.toDoubleOrNull() ?: -1.0,
    minStock = 0.0,
    barcode = r.barcode,
    wholesalePrice = null,
  )

  /** فرمِ سادهٔ «کالای تازه» آمادهٔ ثبت است؟ — فقط نام و قیمتِ فروش لازم، و هر کادرِ اختیاریِ نوشته‌شده درست ([errors] با `QUICK`) */
  fun quickReady(r: ProductRowDraft): Boolean = errors(r, Mode.QUICK).isEmpty()

  /**
   *  پیش‌نویسِ فرمِ ساده — همان [draftNew] با دو پیش‌فرض برای کادرهای اختیاری: قیمتِ خریدِ خالی ⇐ ۰ (همان «ویرایش») و واحدِ خالی ⇐
   *  [defaultUnit] (نخستین واحدِ دکان؛ همان پیش‌فرضِ برگهٔ چندردیفیِ پیشین). دستهٔ خالی خالی می‌ماند.
   */
  fun draftQuick(r: ProductRowDraft, defaultUnit: String) = draftNew(r).copy(unit = r.unit.ifBlank { defaultUnit })

  /** ردیفِ موتور برای فرمِ ساده: کالا و (اگر نوشته شده) موجودیِ آغاز — همان `OpeningStock.Row` ِ «ذخیرهٔ همه» */
  fun quickRow(r: ProductRowDraft, defaultUnit: String): OpeningStock.Row =
    OpeningStock.Row(draftQuick(r, defaultUnit), NewProductStock.stockOf(r))

  /** کادرِ اختیاری‌ای («بیشتر») پر شده؟ — فرمِ ساده با بارکدِ اسکن‌شده یا پیش‌نویسِ پر، «بیشتر» را باز نشان می‌دهد */
  fun quickHasMore(r: ProductRowDraft): Boolean =
    r.purchase.isNotBlank() || r.barcode.isNotBlank() || r.category.isNotBlank() || r.stock.isNotBlank() || r.made.isNotBlank() || r.expiry.isNotBlank()

  /** کادرهای «بیشتر» ِ فرمِ ساده — خطای یکی از این‌ها ⇒ «بیشتر» باز می‌شود تا کادر دیده شود */
  val QUICK_MORE: Set<Field> = setOf(Field.CATEGORY, Field.UNIT, Field.PURCHASE, Field.STOCK, Field.MADE, Field.EXPIRY)

  /** ترتیبِ کادرهای فرمِ ساده از بالا: دو کادرِ لازم، سپس «بیشتر» */
  private val QUICK_ORDER = listOf(Field.NAME, Field.SALE, Field.PURCHASE, Field.CATEGORY, Field.UNIT, Field.STOCK, Field.MADE, Field.EXPIRY)

  /** نخستین کادرِ خرابِ فرمِ ساده به ترتیبِ دیده شدن (نام و فروش پیش از «بیشتر») */
  fun quickFirst(errors: Map<Field, Problem>): Field? = QUICK_ORDER.firstOrNull { it in errors } ?: firstField(errors)

  /** پیش‌نویسِ ویرایش — همان دکمهٔ «ذخیره تغییرات» ِ `ProductDialog` */
  fun draftEdit(r: ProductRowDraft) = WarehouseEngine.ProductDraft(
    name = r.name,
    category = r.category,
    unit = r.unit,
    purchasePrice = r.purchase.toDoubleOrNull() ?: 0.0,
    salePrice = r.sale.toDoubleOrNull() ?: -1.0,
    minStock = r.minStock.toDoubleOrNull() ?: 0.0,
    barcode = r.barcode,
    subcategory = r.subcategory,
    supplierId = r.supplierId,
    active = r.active,
    saleUnit = r.saleUnit,
    //  خالی یا نادرست ⇒ NaN تا موتور با پیامِ روشن ردش کند
    unitFactor = if (r.saleUnit.isBlank()) 1.0 else r.unitFactor.toDoubleOrNull() ?: Double.NaN,
    //  خالی ⇒ ۰ (= عمده ندارد)؛ نادرست ⇒ NaN تا موتور رد کند
    wholesalePrice = if (r.wholesale.isBlank()) 0.0 else r.wholesale.toDoubleOrNull() ?: Double.NaN,
  )

  /** فرمِ ویرایش از کالای موجود — همان `ProductFormState.of` */
  fun of(p: Product) = ProductRowDraft(
    name = p.name,
    category = p.category,
    unit = p.unit,
    purchase = numberText(p.purchasePrice),
    sale = numberText(p.salePrice),
    minStock = if (p.minStock == 0.0) "" else numberText(p.minStock),
    barcode = p.barcodes.firstOrNull().orEmpty(),
    subcategory = p.subcategory,
    supplierId = p.supplierId,
    active = p.active,
    saleUnit = p.saleUnit,
    //  PRD-07: ضریبِ دقیق از همان هزارم (بی وابستگی به `Double.toString` ِ جاوا)؛ ضریبِ کهنهٔ ناجور همان متنِ پیشین
    unitFactor = if (p.saleUnit.isBlank()) "" else UnitSale.exactMilli(p.unitFactor)?.let(PackBarcodes::sizeText)
      ?: p.unitFactor.toBigDecimal().stripTrailingZeros().toPlainString(),
    cycle = ProductCycle.text(p.consumptionDays),
    wholesale = if (p.wholesalePrice == 0.0) "" else numberText(p.wholesalePrice),
  )

  /** عدد برای کادر: بی اعشارِ بی‌مورد و با رقمِ لاتین */
  fun numberText(value: Double): String =
    if (value == Math.floor(value) && !value.isInfinite()) value.toLong().toString() else value.toString()

  /** سودِ هر واحد وقتی هر دو قیمت خوانا و نامنفی‌اند؛ وگرنه null */
  fun unitProfit(r: ProductRowDraft): Double? {
    val buy = r.purchase.toDoubleOrNull() ?: return null
    val sell = r.sale.toDoubleOrNull() ?: return null
    return if (buy >= 0 && sell >= 0) sell - buy else null
  }

  /**
   *  «افزودن از متن» (AI-06): هر نام یک ردیفِ تازه فقط با همان نام (کلیدها از [firstKey])؛ قیمت، دسته، واحد و
   *  بارکد خالی می‌مانند تا کاربر بنویسد/برگزیند. ردیفِ کاملاً خالی (بی دسته و واحد هم) جایش را می‌دهد؛ هر ردیفِ
   *  دیگر سرِ جایش می‌ماند.
   */
  fun withPasted(rows: List<ProductRowDraft>, names: List<String>, firstKey: Int, defaultUnit: String = ""): List<ProductRowDraft> {
    if (names.isEmpty()) return rows
    val kept = rows.filterNot { quickUntouched(it, defaultUnit) }
    return kept + names.mapIndexed { i, n -> ProductRowDraft(key = firstKey + i, name = n) }
  }

  /** تکثیرِ ردیف — بی بارکد (بارکد یکتاست) */
  fun duplicate(r: ProductRowDraft, key: Int): ProductRowDraft = r.copy(key = key, barcode = "")

  /** یک ردیف را عوض می‌کند و بقیه دست نمی‌خورند */
  fun update(rows: List<ProductRowDraft>, key: Int, change: (ProductRowDraft) -> ProductRowDraft): List<ProductRowDraft> =
    rows.map { if (it.key == key) change(it) else it }

  /** کلیک روی تراشهٔ انتخاب‌شده آن را برمی‌دارد (همان `ChipPicker`) */
  fun toggle(current: String, option: String): String = if (current == option) "" else option
}

/**
 *  کدام خطاها دیده شوند: خطای هر کادر پس از ترکِ همان کادر (`touch`)، و همه پس از
 *  زدنِ «ذخیره» (`all`) — نه از همان لحظهٔ باز شدنِ فرمِ خالی.
 */
data class FormTouched(val keys: Set<String> = emptySet(), val all: Boolean = false) {
  fun touch(rowKey: Int, f: ProductFormModel.Field): FormTouched = copy(keys = keys + "$rowKey:${f.name}")

  fun visible(rowKey: Int, errors: Map<ProductFormModel.Field, ProductFormModel.Problem>): Map<ProductFormModel.Field, ProductFormModel.Problem> =
    if (all) errors else errors.filterKeys { "$rowKey:${it.name}" in keys }
}
