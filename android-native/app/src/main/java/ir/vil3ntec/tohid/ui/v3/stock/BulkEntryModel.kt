package ir.vil3ntec.tohid.ui.v3.stock

import ir.vil3ntec.tohid.core.i18n.StrStock
import ir.vil3ntec.tohid.data.Product
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.data.WarehouseEngine

/** یک ردیفِ «ورودِ چند قلم»: کالای موجود یا محصولِ تازه (نام، دسته، بارکد)، مقدار و قیمت */
data class BulkRow(
  val key: Int,
  val productId: String = "",
  val newProduct: Boolean = false,
  val newName: String = "",
  val newCategory: String = "",
  val newBarcode: String = "",
  val qty: String = "",
  val price: String = "",
  val unit: String = "",
  /** بارکدِ اسکن‌شده‌ای که در دکان نبود — راهنمای «نامش را بنویسید» */
  val scanMiss: Boolean = false,
  val salePrice: String = "",
  /** Carton quantities and shipment metadata used by both single and multi-row intake. */
  val shipment: EntryForm = EntryForm(),
) {
  val untouched: Boolean
    get() = !newProduct && productId.isBlank() && qty.isBlank() && price.isBlank() && shipment == EntryForm()
  val entryForm: EntryForm get() = shipment.copy(productId = productId, units = qty, price = price, unit = unit)
  val saleValid: Boolean
    get() = salePrice.isBlank() || salePrice.toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true
  val ready: Boolean
    get() = entryForm.errors(if (newProduct) newName.isNotBlank() else productId.isNotBlank()).isEmpty() && (!newProduct || saleValid)

  val amount: Double get() = entryForm.amount
  val value: Double get() = entryForm.total ?: 0.0

  fun withEntry(form: EntryForm): BulkRow = copy(
    qty = form.units,
    price = form.price,
    unit = form.unit,
    shipment = form.copy(productId = "", units = "", price = "", unit = ""),
  )

  fun pick(p: Product): BulkRow = copy(
    productId = p.id,
    newProduct = false,
    scanMiss = false,
    unit = p.unit.ifBlank { unit },
    price = if (price.isBlank() && p.purchasePrice > 0) EntryForm.plainNumber(p.purchasePrice) else price,
  )

  fun asNew(barcode: String = newBarcode): BulkRow = copy(productId = "", newProduct = true, newBarcode = barcode)
}

/** حالتِ خالصِ صفحهٔ «ورودِ چند قلم» (آزمون: `BulkEntryModelTest`) */
data class BulkEntryState(val rows: List<BulkRow>, val date: String, val seq: Int) {
  val ready: List<BulkRow> get() = rows.filter { it.ready }
  val dirty: Boolean get() = rows.any { !it.untouched }

  fun update(key: Int, change: (BulkRow) -> BulkRow) = copy(rows = rows.map { if (it.key == key) change(it) else it })

  fun add(defaultUnit: String) = copy(rows = rows + BulkRow(key = seq, unit = defaultUnit), seq = seq + 1)

  fun duplicate(key: Int): BulkEntryState {
    val i = rows.indexOfFirst { it.key == key }.takeIf { it >= 0 } ?: return this
    val copy = rows[i].copy(key = seq, newBarcode = "", scanMiss = false)
    return copy(rows = rows.toMutableList().also { it.add(i + 1, copy) }, seq = seq + 1)
  }

  fun remove(key: Int) = if (rows.size <= 1) this else copy(rows = rows.filterNot { it.key == key })

  /**
   *  یک اسکن ⇒ یک ردیف: کالای شناخته ⇐ ردیفِ همان کالا؛ ناشناس ⇐ ردیفِ «محصولِ تازه» با
   *  همین بارکد. اگر آخرین ردیف هنوز دست‌نخورده است، همان پر می‌شود.
   */
  fun scanned(d: ShopData, code: String, defaultUnit: String): BulkEntryState {
    val clean = code.trim()
    if (clean.isEmpty()) return this
    val base = if (rows.lastOrNull()?.untouched == true) this else add(defaultUnit)
    val key = base.rows.last().key
    val hit = ShopStore.barcodeIndex(d)[clean]?.let { id -> d.products.find { it.id == id } }
    return base.update(key) { row -> if (hit != null) row.pick(hit) else row.asNew(clean).copy(scanMiss = true) }
  }

  /** نخستین ردیفِ نیمه‌کاره (شمارهٔ یک‌پایه) یا null */
  fun brokenRow(): Int? = rows.indexOfFirst { !it.untouched && !it.ready }.takeIf { it >= 0 }?.plus(1)

  /** ردیف‌های آماده برای `WarehouseEngine.addEntries` — همان ساختِ صفحهٔ پیشین */
  fun entries(d: ShopData): List<WarehouseEngine.BulkEntry> = ready.map { row ->
    WarehouseEngine.BulkEntry(
      entry = row.entryForm.draft().copy(date = date),
      newProduct = if (!row.newProduct) null else WarehouseEngine.ProductDraft(
        name = row.newName,
        category = row.newCategory,
        unit = row.unit.ifBlank { d.productUnits.firstOrNull() ?: DEFAULT_UNIT },
        purchasePrice = row.price.toDoubleOrNull() ?: 0.0,
        salePrice = row.salePrice.toDoubleOrNull() ?: 0.0,
        barcode = row.newBarcode,
      ),
    )
  }

  /** پیش از ثبت: پیامِ ردیفِ نیمه‌کاره یا «هیچ ردیفِ کاملی»؛ null ⇒ آماده */
  fun problem(): String? = brokenRow()?.let { StrStock.errRow(it) } ?: if (ready.isEmpty()) StrStock.errNoRows else null

  companion object {
    /** همان پیش‌فرضِ صفحهٔ پیشین وقتی دکان هیچ واحدی ندارد — دادهٔ دفتر است، نه نوشتهٔ صفحه */
    const val DEFAULT_UNIT = "عدد"

    fun start(d: ShopData, today: String, product: String? = null, barcode: String? = null): BulkEntryState {
      val form = EntryForm.start(d, product, barcode)
      val row = BulkRow(key = 0, productId = form.productId).withEntry(form)
      val initial = BulkEntryState(listOf(row), today, seq = 1)
      return if (form.productId.isEmpty() && !barcode.isNullOrBlank()) initial.scanned(d, barcode, defaultUnit(d)) else initial
    }

    fun defaultUnit(d: ShopData): String = d.products.firstOrNull()?.unit.orEmpty()
  }
}
