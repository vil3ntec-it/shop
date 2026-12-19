package ir.vil3ntec.tohid.core.i18n

object StrBusiness {
  val maintenance get() = t("این صنف موقتاً در دسترس نیست. اطلاعات دکان محفوظ است.", "This business type is temporarily unavailable. Your records are safe.", "دا صنف اوس مهال بند دی. ستاسو معلومات خوندي دي.")
  val handsets get() = t("گوشی‌ها", "Handsets", "موبایلونه")
  val phoneSearch get() = t("مدل، سریال یا IMEI", "Model, serial or IMEI", "ماډل، سریال یا IMEI")
  val partSearch get() = t("نام قطعه، شماره فنی یا مدل موتر", "Part name, part number or vehicle", "پرزه، فني شمېره یا موټر")
  val newPhone get() = t("ثبت گوشی", "Add handset", "موبایل ثبتول")
  val parts get() = t("قطعات", "Parts", "پرزې")
  val partName get() = t("نام قطعه", "Part name", "د پرزې نوم")
  val newPart get() = t("ثبت قطعه", "Add part", "پرزه ثبتول")
  val newWholesale get() = t("ثبت کالای عمده", "Add wholesale item", "عمده توکی ثبتول")
  val phoneDescription get() = t("مدل و سریال گوشی، گارانتی و معاوضه", "Handset models, serials, warranties and trade-ins", "ماډلونه، سریال، تضمین او تبادله")
  val partsDescription get() = t("شماره فنی، موترهای سازگار و جای قطعه در انبار", "Part numbers, vehicle fitment and bin locations", "د پرزې شمېره، مناسب موټر او د ګودام ځای")
  val wholesaleDescription get() = t("فروش کارتنی، قیمت عمده، سفارش و انتقال انبار", "Carton sales, wholesale prices, orders and transfers", "کارتني پلور، عمده بیه، فرمایش او لېږد")
  val retailDescription get() = t("فروش روزانه، کالا، موجودی و قرض‌داران", "Daily sales, products, stock and customer credit", "ورځنی پلور، توکي، موجودي او پوروړي")
  val saveFailed: String get() = t("ثبت نشد. دوباره تلاش کنید.", "Could not save. Please retry.", "ثبت نه شو. بیا هڅه وکړئ.")
  val tradeIn: String get() = t("معاوضهٔ گوشی", "Phone trade-in", "د موبایل تبادله")
  val newHandset get() = t("نو", "New", "نوی")
  val used: String get() = t("دست‌دوم", "Used", "کارول شوی")
  val tradeValue: String get() = t("اعتبار در برابر گوشی", "Trade-in credit", "د موبایل په بدل کې اعتبار")
  val resale: String get() = t("قیمت فروش مجدد", "Resale price", "د بیا پلور بیه")
  val reviewOffer: String get() = t("مشتری، مدل و هر دو قیمت را بررسی کنید.", "Check the customer, model and both prices.", "پېرودونکی، ماډل او دواړه بیې وګورئ.")
  val tradeHint: String get() = t("ارزش گوشی به حساب مشتری می‌رود و در فروش بعدی قابل استفاده است.", "The customer receives account credit toward their next purchase.", "پېرودونکي ته د راتلونکي پېر لپاره اعتبار ورکول کېږي.")
  val received: String get() = t("گوشی و اعتبار مشتری ثبت شد.", "Handset and customer credit recorded.", "موبایل او د پېرودونکي اعتبار ثبت شول.")
  val record: String get() = t("ثبت معاوضه", "Record trade-in", "تبادله ثبت کړئ")
  val retail: String get() = t("دکان معمولی", "Retail shop", "پرچون دوکان")
  val wholesale: String get() = t("عمده‌فروشی", "Wholesale", "عمده پلور")
  val mobile: String get() = t("فروشگاه موبایل", "Phone shop", "د موبایل دوکان")
  val autoParts: String get() = t("قطعات موتر", "Auto parts", "د موټر پرزې")
  val switchFailed: String get() = t("تغییر محیط کامل نشد. دکان فعال را بررسی کنید.", "Switching did not finish. Check the active shop.", "بدلون بشپړ نه شو. فعال دوکان وګورئ.")
  val currentDesk: String get() = t("دکان فعلی", "Current shop", "اوسنی دوکان")
  val offlineDesks: String get() = t("دکان‌های ذخیره‌شده روی این دستگاه در دسترس‌اند. برای دریافت فهرست تازه یا ساخت دکان، به سرور وصل شوید.", "Saved shops are available on this device. Connect to refresh the list or create a shop.", "په دې وسیله خوندي شوي دوکانونه شته. د لېست نوي کولو یا دوکان جوړولو لپاره له سرور سره وصل شئ.")
  val refresh: String get() = t("تازه‌سازی فهرست", "Refresh list", "لېست تازه کړئ")
  val creationUnavailable: String get() = t("ساخت دکان تازه روی این سرور فعال نیست.", "New shops are disabled on this server.", "په دې سرور کې د نوي دوکان جوړول فعال نه دي.")
  val mine: String get() = t("کسب‌وکارهای من", "My businesses", "زما کاروبارونه")
  val newDesk: String get() = t("کسب‌وکار تازه", "New business", "نوی کاروبار")
  val choose: String get() = t("انتخاب کسب‌وکار", "Choose a business", "کاروبار وټاکئ")
  val selectType get() = t("انتخاب صنف", "Choose a business type", "د کاروبار ډول وټاکئ")
  val offlineNew get() = t("برای ساخت دکان به اینترنت وصل شوید.", "Connect to create a shop.", "د دوکان جوړولو لپاره انټرنېټ سره وصل شئ.")
  val ownerOnly get() = t("فقط صاحب دکان می‌تواند دکان بسازد.", "Only the owner can create a shop.", "یوازې مالک دوکان جوړولی شي.")
  val createdNotOpened get() = t("دکان ساخته شد. برای باز کردن، نامش را از فهرست انتخاب کنید.", "Shop created. Select its name in the list to open it.", "دوکان جوړ شو. د خلاصولو لپاره یې نوم له لېسته وټاکئ.")
  val types get() = t("آشنایی با صنف‌ها", "Business types", "د کاروبار ډولونه")
  val name: String get() = t("نام کسب‌وکار", "Business name", "د کاروبار نوم")
  val subscription: String get() = t("اشتراک این دکان جداگانه است.", "This shop has its own subscription.", "دا دوکان خپل ګډون لري.")
  val createFailed: String get() = t("ساخت کسب‌وکار تأیید نشد. پس از اتصال دوباره تلاش کنید.", "Business creation could not be confirmed. Reconnect and try again.", "د کاروبار جوړېدل تایید نه شول. تر نښلېدو وروسته بیا هڅه وکړئ.")
  val create: String get() = t("ساخت", "Create", "جوړول")
  val back: String get() = t("بازگشت", "Back", "شاته")
  val badImei: String get() = t("IMEI باید ۱۵ رقم معتبر داشته باشد.", "Enter a valid 15-digit IMEI.", "د IMEI معتبرې ۱۵ شمېرې ولیکئ.")
  val badYear: String get() = t("سال ساخت موتر باید چهار رقم باشد.", "Enter a four-digit vehicle year.", "د موټر کال په څلورو شمېرو ولیکئ.")
  val badPrice: String get() = t("قیمت عمده معتبر نیست.", "Enter a valid wholesale price.", "سمه عمده بیه ولیکئ.")
  val badCarton: String get() = t("تعداد در کارتن باید یک عدد صحیح مثبت باشد.", "Units per carton must be a positive whole number.", "په کارتن کې شمېر باید مثبت بشپړ عدد وي.")

  val brand: String get() = t("برند", "Brand", "برانډ")
  val phoneModel: String get() = t("مدل گوشی", "Phone model", "د موبایل ماډل")
  val imei: String get() = t("IMEI", "IMEI", "IMEI")
  val serial: String get() = t("شماره سریال", "Serial number", "سریال شمېره")
  val specs: String get() = t("مشخصات گوشی", "Specifications", "د موبایل ځانګړنې")
  val warranty: String get() = t("گارانتی", "Warranty", "تضمین")
  val condition: String get() = t("وضعیت نو یا دست‌دوم", "New or used", "نوی یا کارول شوی")
  val part: String get() = t("شماره فنی قطعه", "Part number", "د پرزې شمېره")
  val partBrand: String get() = t("برند قطعه", "Part brand", "د پرزې برانډ")
  val carModel: String get() = t("مدل موتر", "Vehicle model", "د موټر ماډل")
  val year: String get() = t("سال ساخت موتر", "Vehicle year", "د موټر د جوړېدو کال")
  val fit: String get() = t("مدل‌های سازگار", "Compatible models", "برابر ماډلونه")
  val shelf: String get() = t("موقعیت انبار", "Stock location", "د ګودام ځای")
  val price: String get() = t("قیمت عمده", "Wholesale price", "عمده بیه")
  val perCarton: String get() = t("تعداد در کارتن", "Units per carton", "په کارتن کې شمېر")
}

internal object BusinessFieldLabels {
  fun of(key: String): String = when (key) {
    "برند" -> StrBusiness.brand
    "مدل گوشی" -> StrBusiness.phoneModel
    "IMEI" -> StrBusiness.imei
    "شماره سریال" -> StrBusiness.serial
    "مشخصات گوشی" -> StrBusiness.specs
    "گارانتی" -> StrBusiness.warranty
    "وضعیت نو یا دست‌دوم" -> StrBusiness.condition
    "شماره فنی قطعه" -> StrBusiness.part
    "برند قطعه" -> StrBusiness.partBrand
    "مدل موتر" -> StrBusiness.carModel
    "سال ساخت موتر" -> StrBusiness.year
    "مدل‌های سازگار" -> StrBusiness.fit
    "موقعیت انبار" -> StrBusiness.shelf
    "قیمت عمده" -> StrBusiness.price
    "تعداد در کارتن" -> StrBusiness.perCarton
    else -> key
  }
}
