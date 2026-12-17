package ir.vil3ntec.tohid.data

import ir.vil3ntec.tohid.LocaleText
import ir.vil3ntec.tohid.core.i18n.StrCatalogPages
import ir.vil3ntec.tohid.core.purchase.InvoiceOcr

/** Explicit contact sheet only. No cross-entity lookup, automatic merging or existing row updates. */
internal object ContactImport {
  private val fields = setOf("account_type", "name", "phone", "opening_debt_afn", "date", "due_date")
  private fun normalize(s: String) = s.trim().trimStart('\uFEFF').lowercase()
  fun matches(rows: List<List<String>>) = rows.firstOrNull()?.any { normalize(it) == "account_type" } == true
  data class Row(val number: Int, val supplier: Boolean, val name: String, val phone: String,
    val minor: Long, val date: String, val due: String, val problem: String?)
  data class Plan(val rows: List<Row>, val problem: String? = null) {
    val valid get() = problem == null && rows.isNotEmpty() && rows.none { it.problem != null }
  }
  private val amount = Regex("""[0-9]{1,10}(?:\.[0-9]{1,2})?""")
  private val phonePattern = Regex("""\+?[0-9 ]{5,20}""")

  private fun validIso(s: String) = DebtBook.isIsoDate(s) && s >= "1900-01-01" &&
    ir.vil3ntec.tohid.core.report.ReportDates.addDays(s, 0) == s

  fun plan(d: ShopData, rows: List<List<String>>, today: String): Plan {
    val header = rows.firstOrNull()?.map(::normalize).orEmpty()
    if (!matches(rows) || "name" !in header || header.toSet().size != header.size ||
      header.any { it !in fields } || rows.size !in 2..501) return Plan(emptyList(), StrCatalogPages.contactSchema)
    val names = hashSetOf<Pair<Boolean, String>>()
    val phones = hashSetOf<Pair<Boolean, String>>()
    fun remember(supplier: Boolean, name: String, phone: String): Boolean {
      val seen = !names.add(supplier to normalize(name))
      val samePhone = phone.isNotEmpty() && !phones.add(supplier to LocaleText.phoneForSave(phone))
      return seen || samePhone
    }
    d.debtors.forEach { remember(false, it.name, it.phone) }
    d.suppliers.forEach { remember(true, it.name, it.phone) }
    return Plan(rows.drop(1).mapIndexedNotNull { i, cells ->
      if (cells.all { it.isBlank() }) return@mapIndexedNotNull null
      fun read(key: String) = cells.getOrNull(header.indexOf(key))?.trim().orEmpty()
      val type = normalize(read("account_type"))
      val supplier = type == "supplier"
      val name = read("name")
      val phone = InvoiceOcr.latinDigits(read("phone"))
      val value = InvoiceOcr.latinDigits(read("opening_debt_afn")).replace('٫','.').ifBlank { "0" }
      val minor = if (amount.matches(value)) value.substringBefore('.').toLong() * 100 +
        value.substringAfter('.', "").padEnd(2, '0').toLong() else -1L
      val date = InvoiceOcr.latinDigits(read("date"))
      val due = InvoiceOcr.latinDigits(read("due_date"))
      val problem = when {
        type !in setOf("customer","supplier") || name.isEmpty() || name.length > 150 ||
          name.first() in "=+-@" || cells.drop(header.size).any { it.isNotBlank() } -> StrCatalogPages.contactSchema
        phone.isNotEmpty() && (!phonePattern.matches(phone) || phone.count { it.isDigit() } !in 5..15) -> StrCatalogPages.badContact
        minor < 0 || (minor == 0L && (due.isNotEmpty() || date.isNotEmpty())) -> StrCatalogPages.badContact
        supplier && minor != 0L -> StrCatalogPages.supplierOpening
        minor > 0 && (!validIso(date) || date > today ||
          (due.isNotEmpty() && (!validIso(due) || due < date)) ||
          DebtorEngine.transactionAmountError(PayFlow.major(minor)) != null) -> StrCatalogPages.badContact
        remember(supplier,name,phone) -> StrCatalogPages.duplicateContact
        else -> null
      }
      Row(i + 2,supplier,name,phone,minor,date,due,problem)
    })
  }

  fun apply(d: ShopData, rows: List<List<String>>, seen: Plan, today: String, now: Long, id: () -> String): WarehouseEngine.Result {
    if (!seen.valid || plan(d, rows, today) != seen) return WarehouseEngine.Result.Failed(StrCatalogPages.badContact)
    val people = mutableListOf<Debtor>()
    val suppliers = mutableListOf<Supplier>()
    val entries = mutableListOf<DebtTransaction>()
    // Validate isolated new identities with the existing engines. Append once, only after every row passes.
    val empty = ShopData()
    for (r in seen.rows) {
      if (r.supplier) {
        val result = LedgerEngine.addSupplier(empty, LedgerEngine.SupplierDraft(r.name,r.phone),now,id)
        if (result !is LedgerEngine.Result.Ok) return WarehouseEngine.Result.Failed(StrCatalogPages.badContact)
        suppliers += result.data.suppliers.single()
      } else {
        val result = DebtorEngine.add(empty, DebtorEngine.DebtorDraft(r.name,r.phone),now,id)
        if (result !is DebtorEngine.Result.Ok) return WarehouseEngine.Result.Failed(StrCatalogPages.badContact)
        people += result.data.debtors.single()
        if (r.minor > 0) {
          val entry = DebtorEngine.addTransaction(result.data,result.id,DebtorEngine.Kind.GIVE,PayFlow.major(r.minor),
            r.date,StrCatalogPages.openingDebt,today,now,id,dueDate=r.due.ifBlank { null })
          if (entry !is DebtorEngine.Result.Ok) return WarehouseEngine.Result.Failed(StrCatalogPages.badContact)
          entries += entry.data.transactions.single()
        }
      }
    }
    val audit = AuditEntry(id=id(), type="contact_import", date=today, createdAt=now, notes=StrCatalogPages.contactCount(seen.rows.size))
    return WarehouseEngine.Result.Ok(d.copy(debtors=d.debtors+people, suppliers=d.suppliers+suppliers,
      transactions=d.transactions+entries, auditLog=d.auditLog+audit),audit.id)
  }
}
