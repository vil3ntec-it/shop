package ir.vil3ntec.tohid.desktop

import ir.vil3ntec.tohid.data.*
import org.junit.Assert.*
import org.junit.Test

class BusinessCatalogTest {
  private val base = WarehouseEngine.ProductDraft(name = "Catalog item", category = "Stock", unit = "عدد", salePrice = 150.0)

  @Test fun mobileIdentifiersUseTheCatalogIndexAndSupportPersianDigits() {
    val digits = "۴۹۰۱۵۴۲۰۳۲۳۷۵۱۸"
    assertNull(BusinessProducts.problem("mobile", mapOf("imei" to digits)))
    assertNotNull(BusinessProducts.problem("mobile", mapOf("imei" to "490154203237511")))
    val draft = BusinessProducts.apply(base, "mobile", mapOf("imei" to digits, "serial" to "SN17", "model" to "Example"))
    val added = WarehouseEngine.addProduct(ShopData(), draft, 10L) { "mobile-1" } as WarehouseEngine.Result.Ok
    val p = added.data.products.single()
    val other = BusinessProducts.apply(base, "mobile", mapOf("serial" to "SN18", "model" to "Example"))
    assertTrue(WarehouseEngine.addProduct(added.data, other, 11L) { "mobile-2" } is WarehouseEngine.Result.Ok)
    assertEquals("490154203237518", p.sku)
    assertTrue(p.serialTracked == true)
    assertTrue("SN17" in p.barcodes)
    assertTrue(WarehouseEngine.addProduct(added.data, draft, 11L) { "mobile-2" } is WarehouseEngine.Result.Failed)
  }

  @Test fun editingCarFitmentPreservesOtherProductMetadata() {
    val original = Product(id = "P", name = "Part", salePrice = 150.0, sku = "AX77", shelf = "B2",
      nameEn = "Axle", keywords = listOf("steel"), customFields = mapOf("supplier note" to "keep"))
    val values = BusinessProducts.existing(original, "auto_parts") + mapOf("year" to "2017", "model" to "Corolla")
    val edited = BusinessProducts.apply(base, "auto_parts", values, original).info!!
    assertEquals("Axle", edited.nameEn)
    assertEquals("AX77", edited.sku)
    assertEquals("B2", edited.location.shelf)
    assertTrue("Corolla" in edited.searchWords && "2017" in edited.searchWords && "steel" in edited.searchWords)
    assertTrue("supplier note" to "keep" in edited.custom)
  }

  @Test fun retailAndWholesaleHaveIndependentCatalogRules() {
    val fields = mapOf("price" to "۱۱۰", "perCarton" to "۱۲")
    assertEquals(base, BusinessProducts.apply(base, "retail", fields))
    val result = BusinessProducts.apply(base, "wholesale", fields)
    assertEquals(110.0, result.wholesalePrice!!, 0.0)
    assertEquals(12.0, result.unitFactor!!, 0.0)
    assertNotNull(BusinessProducts.problem("wholesale", mapOf("perCarton" to "0")))
  }
  @Test fun incomingPhoneHasOneStockEntryAndOneNonCashCreditEvenAfterRetry() {
    val data = ShopData(debtors = listOf(ir.vil3ntec.tohid.data.Debtor(id = "C", name = "Customer")))
    val offer = ir.vil3ntec.tohid.data.PhoneTradeIn.Offer("C", "Model", "490154203237518", 375000, 410000)
    fun record(book: ShopData, key: String, terms: ir.vil3ntec.tohid.data.PhoneTradeIn.Offer = offer) =
      ir.vil3ntec.tohid.data.PhoneTradeIn.record(book, key, terms, "2026-01-15", 101, "owner")
    val saved = (record(data, "T") as WarehouseEngine.Result.Ok).data
    assertEquals(1.0, saved.warehouseEntries.single().units, 0.0)
    assertEquals(3750.0, saved.products.single().purchasePrice, 0.0)
    assertEquals(ir.vil3ntec.tohid.data.GiftCards.CREDIT, saved.transactions.single().kind)
    assertEquals(-375000L, ir.vil3ntec.tohid.data.GiftCards.balanceMinor(saved, "C"))
    assertTrue((record(saved, "T") as WarehouseEngine.Result.Ok).data === saved)
    assertTrue(record(saved, "T", offer.copy(creditMinor = 1)) is WarehouseEngine.Result.Failed)
    assertTrue(record(saved, "second") is WarehouseEngine.Result.Failed)
    assertTrue(record(data, "T", offer.copy(customer = "unknown")) is WarehouseEngine.Result.Failed)
  }
}
