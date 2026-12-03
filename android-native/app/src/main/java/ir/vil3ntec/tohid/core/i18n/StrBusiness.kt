package ir.vil3ntec.tohid.core.i18n

object StrBusiness {
  val retail: String get() = t("دکان معمولی", "Retail shop", "پرچون دوکان")
  val wholesale: String get() = t("عمده‌فروشی", "Wholesale", "عمده پلور")
  val mobile: String get() = t("موبایل‌فروشی", "Phone shop", "د موبایل دوکان")
  val autoParts: String get() = t("قطعات موتر", "Auto parts", "د موټر پرزې")
  val switchFailed: String get() = t("تغییر محیط کامل نشد. دکان فعال را بررسی کنید.", "Switching did not finish. Check the active shop.", "بدلون بشپړ نه شو. فعال دوکان وګورئ.")
  val mine: String get() = t("کسب‌وکارهای من", "My businesses", "زما کاروبارونه")
  val newDesk: String get() = t("کسب‌وکار تازه", "New business", "نوی کاروبار")
  val choose: String get() = t("انتخاب کسب‌وکار", "Choose a business", "کاروبار وټاکئ")
  val name: String get() = t("نام کسب‌وکار", "Business name", "د کاروبار نوم")
  val subscription: String get() = t("اشتراک این دکان جداگانه است.", "This shop has its own subscription.", "دا دوکان خپل ګډون لري.")
  val createFailed: String get() = t("ساخت کسب‌وکار تأیید نشد. پس از اتصال دوباره تلاش کنید.", "Business creation could not be confirmed. Reconnect and try again.", "د کاروبار جوړېدل تایید نه شول. تر نښلېدو وروسته بیا هڅه وکړئ.")
  val create: String get() = t("ساخت", "Create", "جوړول")
  val back: String get() = t("بازگشت", "Back", "شاته")
  val badImei: String get() = t("IMEI باید ۱۵ رقم معتبر داشته باشد.", "Enter a valid 15-digit IMEI.", "د IMEI معتبرې ۱۵ شمېرې ولیکئ.")
  val badYear: String get() = t("سال ساخت موتر باید چهار رقم باشد.", "Enter a four-digit vehicle year.", "د موټر کال په څلورو شمېرو ولیکئ.")
  val badPrice: String get() = t("قیمت عمده معتبر نیست.", "Enter a valid wholesale price.", "سمه عمده بیه ولیکئ.")
  val badCarton: String get() = t("تعداد در کارتن باید یک عدد صحیح مثبت باشد.", "Units per carton must be a positive whole number.", "په کارتن کې شمېر باید مثبت بشپړ عدد وي.")

  /** Existing catalog metadata uses stable keys across language changes. */
  fun field(key: String): String = when (key) {
    "برند" -> t("برند", "Brand", "برانډ")
    "مدل گوشی" -> t("مدل گوشی", "Phone model", "د موبایل ماډل")
    "IMEI" -> t("IMEI", "IMEI", "IMEI")
    "شماره سریال" -> t("شماره سریال", "Serial number", "سریال شمېره")
    "مشخصات گوشی" -> t("مشخصات گوشی", "Specifications", "د موبایل ځانګړنې")
    "گارانتی" -> t("گارانتی", "Warranty", "تضمین")
    "وضعیت نو یا دست‌دوم" -> t("وضعیت نو یا دست‌دوم", "New or used", "نوی یا کارول شوی")
    "شماره فنی قطعه" -> t("شماره فنی قطعه", "Part number", "د پرزې شمېره")
    "برند قطعه" -> t("برند قطعه", "Part brand", "د پرزې برانډ")
    "مدل موتر" -> t("مدل موتر", "Vehicle model", "د موټر ماډل")
    "سال ساخت موتر" -> t("سال ساخت موتر", "Vehicle year", "د موټر د جوړېدو کال")
    "مدل‌های سازگار" -> t("مدل‌های سازگار", "Compatible models", "برابر ماډلونه")
    "موقعیت انبار" -> t("موقعیت انبار", "Stock location", "د ګودام ځای")
    "قیمت عمده" -> t("قیمت عمده", "Wholesale price", "عمده بیه")
    "تعداد در کارتن" -> t("تعداد در کارتن", "Units per carton", "په کارتن کې شمېر")
    else -> key
  }
}
