package ir.vil3ntec.tohid.core.i18n

/**
 *  تنظیمات: زبان، هشدارها، ظاهر، تاریخ و رقم، قفل، کدِ شاگرد، داده و پشتیبان، درباره.
 *
 *  ساخته‌شده از جدولِ سه‌زبانه؛ دستی هم ویرایش‌پذیر است. قاعده‌ها سرِ `I18n.kt`.
 *  ترجمه‌های نامطمئن در `docs/i18n-glossary.md` برای بازبینیِ گویشور.
 */
@Suppress("unused")
object StrSettings {

  // زبان
  val language: String get() = t("زبان", "Language", "ژبه")
  val languageNote: String get() = t("زبانِ نوشته‌های برنامه روی همین دستگاه. داده، فاکتورهای ذخیره‌شده و همگام‌سازی عوض نمی‌شوند.", "The app's language on this device. Data, saved invoices and sync are not affected.", "په دې وسیله کې د اپ ژبه. معلومات، خوندي شوي بلونه او همغږي نه بدلېږي.")

  // فایل و پشتیبان (پیام‌ها)
  val pathNotWritable: String get() = t("این مسیر برای نوشتن باز نشد", "This location couldn't be opened for writing", "دا ځای د لیکلو لپاره خلاص نه شو")
  fun backupMadeWithPhotos(n: Any): String = t("پشتیبان ساخته شد — با ${asIs(n)} عکس", "Backup created — with $n ${pl(n, "photo", "photos")}", "بیک‌اپ جوړ شو — له $n ${pl(n, "انځور", "انځورونو")} سره")
  val backupMade: String get() = t("پشتیبان ساخته شد", "Backup created", "بیک‌اپ جوړ شو")
  fun backupFailed(r: Any): String = t("فایل پشتیبان ساخته نشد: ${asIs(r)}", "The backup file wasn't created: $r", "د بیک‌اپ دوتنه جوړه نه شوه: $r")
  val ledgerFileMade: String get() = t("فایل دفتر ساخته شد — بدون عکس‌ها", "Ledger file created — without photos", "د دفتر دوتنه جوړه شوه — بې انځورونو")
  fun fileFailed(r: Any): String = t("فایل ساخته نشد: ${asIs(r)}", "The file wasn't created: $r", "دوتنه جوړه نه شوه: $r")
  val exportOwnerOnly: String get() = t("خروجی کامل فقط برای صاحب دکان یا مدیر است", "Full export is only for the shop owner or a manager", "بشپړ ایستل یوازې د دوکان مالک یا مدیر لپاره دي")
  val excelExportMade: String get() = t("فایل اکسلِ همهٔ داده‌ها ساخته شد", "Excel file of all data created", "د ټولو معلوماتو اکسل دوتنه جوړه شوه")
  val jsonExportMade: String get() = t("فایل JSONِ همهٔ داده‌ها ساخته شد", "JSON file of all data created", "د ټولو معلوماتو JSON دوتنه جوړه شوه")
  fun exportFailed(r: Any): String = t("خروجی ساخته نشد: ${asIs(r)}", "Export failed: $r", "ایستل ونه شول: $r")
  val fileNotOpened: String get() = t("این فایل باز نشد", "This file couldn't be opened", "دا دوتنه خلاصه نه شوه")
  val invalidBackup: String get() = t("فایل پشتیبان معتبر نیست", "The backup file isn't valid", "د بیک‌اپ دوتنه سمه نه ده")
  val cameraReady: String get() = td("دوربین آماده است — بارکدخوان کار می‌کند", "Camera ready — the scanner works", "کمره چمتو ده — بارکوډ لوستونکی کار کوي", "Barcode scanner ready", "بارکوډ لوستونکی چمتو دی")
  val cameraDenied: String get() = t("بدون اجازهٔ دوربین، بارکدخوان باز نمی‌شود", "Without camera permission, the scanner can't open", "د کمرې له اجازې پرته بارکوډ لوستونکی نه خلاصېږي")
  val settingsIntro: String get() = t("هشدارها، ظاهر، داده‌ها و پشتیبان — حساب و نام دکان در «حساب من» است", "Alerts, appearance, data and backup — your account and shop name are under “My account”", "خبرتیاوې، بڼه، معلومات او بیک‌اپ — حساب او د دوکان نوم په «زما حساب» کې دي")

  // هشدارها
  fun debtFrom(a: Any): String = t("قرض از ${asIs(a)} ؋ به بالا", "Debts of $a ؋ or more", "له $a ؋ او زیات پور")
  /** مقدارِ کوتاهِ ردیفِ «هشدارها» (۶۵r: کنارِ پیکان، تا خطِ راهنما در ۳۶۰dp یک خط بماند) */
  fun debtAtLeast(a: Any): String = t("${asIs(a)} ؋ به بالا", "$a ؋ and up", "$a ؋ او پورته")
  val alertsNote: String get() = t("وقتی کالایی تمام شود، قرضِ کسی از این مبلغ بگذرد، یا اشتراک رو به پایان باشد، برنامه خبر می‌دهد — حتی وقتی بسته است.", "The app notifies you when an item runs out, someone's debt passes this amount, or the subscription is about to end — even when the app is closed.", "کله چې یو توکی خلاص شي، د چا پور له دې مبلغ واوړي، یا ګډون پای ته نږدې وي، اپ خبر درکوي — حتی کله چې بند وي.")
  val debtAlertLabel: String get() = t("هشدار قرض از این مبلغ به بالا (افغانی)", "Debt alert from this amount (AFN)", "له دې مبلغ څخه د پور خبرتیا (افغانۍ)")
  val zeroOff: String get() = t("صفر یعنی هشدارِ قرض خاموش. کالای تمام‌شده و اشتراک سرِ جایشان می‌مانند.", "Zero turns debt alerts off. Sold-out and subscription alerts stay on.", "صفر یعني د پور خبرتیا بنده ده. د خلاصو توکو او ګډون خبرتیاوې پاتې کېږي.")

  // ظاهر
  val light: String get() = t("روشن", "Light", "روښانه")
  val dark: String get() = t("تیره", "Dark", "تیاره")
  val likePhone: String get() = td("مثل گوشی", "Like the phone", "د موبایل په څېر", "Like the system", "د سیستم په څېر")
  val reduceMotionNote: String get() = td("اگر گوشی «کاهش حرکت» یا حالت ذخیرهٔ باتری روشن باشد، انیمیشن‌ها خاموش می‌شوند. با این کلید همیشه روشن می‌مانند.", "If the phone has “Reduce motion” or battery saver on, animations are turned off. With this switch they always stay on.", "که په موبایل کې «حرکت کمول» یا د بیټرۍ د سپما حالت روښانه وي، انیمیشنونه بندېږي. په دې کلي سره تل روښانه پاتې کېږي.", "If the system has “Reduce motion” on, animations are turned off. With this switch they always stay on.", "که سیستم «حرکت کمول» روښانه کړی وي، انیمیشنونه بندېږي. په دې کلي سره تل روښانه پاتې کېږي.")
  val compactCards: String get() = t("کارت‌های فشرده بدون عکس", "Compact cards without photos", "له انځورونو پرته کوچني کارتونه")
  val compactCardsHint: String get() = t("در فروش، کالاها و گدام روی این دستگاه", "For sales, products and stock on this device", "په دې وسیله د پلور، توکو او ګودام لپاره")
  val animationsOn: String get() = t("انیمیشن روشن", "Animations on", "انیمیشن روښانه")
  val likePhoneSetting: String get() = td("مثل تنظیم گوشی", "Follow the phone setting", "د موبایل د امستنې په څېر", "Follow the system setting", "د سیستم د امستنې په څېر")

  // کالای منقضی
  val notSold: String get() = t("فروخته نمی‌شود", "Not sold", "نه پلورل کېږي")
  val warnOnly: String get() = t("فقط هشدار", "Warn only", "یوازې خبرتیا")
  val expiryNote: String get() = t("هشدارِ انقضا همیشه هست. اگر «فروخته نشود» را بزنید، مقدارِ محموله‌های منقضی از موجودیِ فروختنی کم می‌شود و فروشِ بیش از آن ثبت نمی‌شود.", "Expiry alerts are always on. If you choose “Don't sell”, expired batches are taken out of sellable stock and sales beyond that aren't recorded.", "د نېټې د تېرېدو خبرتیا تل شته. که «ونه پلورل شي» وټاکئ، د تېرې نېټې د کڅوړو مقدار له پلورلو وړ موجودۍ کمېږي او له هغې زیات پلور نه ثبتېږي.")
  val dontSell: String get() = t("فروخته نشود", "Don't sell", "ونه پلورل شي")
  //  S22: «منقضی فقط با مجوز» و روزِ هشدارِ نزدیک به انقضا (`ExpiryPref`، همین دستگاه)
  val withApproval: String get() = t("با مجوزِ مدیر", "With manager approval", "د مدیر په اجازه")
  val expiryApprovalNote: String get() = t(
    "«با مجوزِ مدیر»: فروشِ کالای منقضی فقط با تأییدِ مدیر یا صاحب (PIN روی همین دستگاه، با دلیل در سابقه) ثبت می‌شود.",
    "“With manager approval”: selling expired stock is recorded only with a manager's or owner's approval (PIN on this device, with a reason kept in the log).",
    "«د مدیر په اجازه»: د تېرې نېټې توکي یوازې د مدیر یا خاوند په تایید پلورل کېږي (په همدې وسیله PIN، لامل په تاریخچه کې).",
  )
  val expiryNearDays: String get() = t("هشدارِ نزدیک به انقضا (چند روز پیش، ۱ تا ۳۶۵)", "Near-expiry alert (days before, 1–365)", "د نېټې تېرېدو ته نږدې خبرتیا (څو ورځې مخکې، ۱ تر ۳۶۵)")

  // دوربین
  val cameraScanner: String get() = td("دوربین بارکدخوان", "Barcode camera", "د بارکوډ کمره", "Barcode scanner", "بارکوډ لوستونکی")
  val permitted: String get() = t("اجازه داده شده", "Permission granted", "اجازه ورکړل شوې")
  val notPermitted: String get() = t("هنوز اجازه داده نشده", "Permission not granted yet", "لا اجازه نه ده ورکړل شوې")
  val cameraNeeded: String get() = td("برنامه برای اسکن بارکد محصولات به دوربین نیاز دارد.", "The app needs the camera to scan product barcodes.", "اپ د توکو د بارکوډ سکن کولو لپاره کمرې ته اړتیا لري.", "Connect a USB or Bluetooth barcode scanner to the computer; it works like a keyboard and needs no installation. Without a scanner, type the code in the sale box.", "د USB یا بلوتوث بارکوډ لوستونکی کمپیوټر ته وصل کړئ؛ د کیبورډ په څېر کار کوي او نصب ته اړتیا نه لري. بې بارکوډ لوستونکي، کوډ د پلور په بکس کې ولیکئ.")
  val testCamera: String get() = td("آزمایش دوربین", "Test camera", "کمره وازمویئ", "Test scanner", "بارکوډ لوستونکی وازمویئ")
  val requestCamera: String get() = t("درخواست دسترسی دوربین", "Request camera access", "د کمرې لاسرسی وغواړئ")

  // قفل برنامه
  val lockOnPin: String get() = t("روشن — با رمز باز می‌شود", "On — opens with a PIN", "روښانه — په پټنوم خلاصېږي")
  val off: String get() = t("خاموش", "Off", "بند")
  val lockNote: String get() = td("تا امروز هر کسی گوشی را برمی‌داشت، حساب‌های دکان جلویش باز بود: طلب مشتری‌ها، سود، قیمت خرید. با رمز، تا زده نشود هیچ‌چیز دیده نمی‌شود.", "Until now, anyone who picked up the phone could see the shop's accounts: customer debts, profit, purchase prices. With a PIN, nothing is visible until it's entered.", "تر نن پورې هر چا چې موبایل پورته کاوه، د دوکان حسابونه ورته خلاص وو: د پیرودونکو پورونه، ګټه، د پېرود بیه. په پټنوم سره، تر څو یې ونه لیکئ هېڅ شی نه ښکاري.", "Until now, anyone who sat at the computer could see the shop's accounts: customer debts, profit, purchase prices. With a PIN, nothing is visible until it's entered.", "تر نن پورې هر چا چې د کمپیوټر شاته کېناست، د دوکان حسابونه ورته خلاص وو: د پیرودونکو پورونه، ګټه، د پېرود بیه. په پټنوم سره، تر څو یې ونه لیکئ هېڅ شی نه ښکاري.")
  val oldPin4: String get() = t("رمز شما چهار رقمی است. رمزهای تازه شش رقمی‌اند — اگر خواستید عوضش کنید.", "Your PIN has four digits. New PINs have six — change it if you like.", "ستاسو پټنوم څلور عدده دی. نوي پټنومونه شپږ عدده دي — که مو خوښه وي بدل یې کړئ.")
  val changePin: String get() = t("عوض کردن رمز", "Change PIN", "پټنوم بدل کړئ")
  val removePin: String get() = t("برداشتن رمز", "Remove PIN", "پټنوم لرې کړئ")
  val lockRemoved: String get() = t("قفل برداشته شد", "Lock removed", "قفل لرې شو")
  val setPin: String get() = t("گذاشتن رمز", "Set a PIN", "پټنوم کېږدئ")
  val appPin: String get() = t("رمز برنامه", "App PIN", "د اپ پټنوم")
  val pinNote: String get() = t("یک رمزِ شش رقمی. هر بار که برنامه باز شود همین پرسیده می‌شود.", "A six-digit PIN. It's asked every time the app opens.", "یو شپږ عدده پټنوم. هر ځل چې اپ خلاصېږي، همدا پوښتل کېږي.")
  val pin: String get() = t("رمز", "PIN", "پټنوم")
  val pinAgain: String get() = t("دوباره", "Repeat", "بیا")
  val put: String get() = t("بگذار", "Set", "کېږدئ")
  val passwordChanged: String get() = t("رمز عوض شد", "Password changed", "پټنوم بدل شو")
  val lockTurnedOn: String get() = t("قفل برنامه روشن شد", "App lock turned on", "د اپ قفل روښانه شو")

  // حساب و دستگاه‌ها
  val serverPassword: String get() = t("رمزِ ورود به سرور", "Your server sign-in password", "سرور ته د ننوتلو پټنوم")
  val lostPhone: String get() = td("گوشی گم شد؟ نشستش را ببندید", "Lost a phone? Close its session", "موبایل مو ورک شو؟ ناسته یې بنده کړئ", "Lost a device? Close its session", "وسیله مو ورکه شوه؟ ناسته یې بنده کړئ")
  val signedInDevicesHint: String get() = t("دستگاه‌هایی که با این حساب وارد شده‌اند", "Devices signed in with this account", "هغه وسیلې چې په دې حساب ننوتې دي")
  val pwdMin8: String get() = t("رمزِ تازه دستِ‌کم هشت نویسه باشد.", "The new password must be at least eight characters.", "نوی پټنوم باید لږ تر لږه اته توري وي.")
  val currentPassword: String get() = t("رمز فعلی", "Current password", "اوسنی پټنوم")
  val changePassword: String get() = t("تغییر رمز", "Change password", "پټنوم بدل کړئ")
  val reading: String get() = t("در حال خواندن…", "Loading…", "لوستل کېږي…")
  val noDevices: String get() = t("دستگاهی ثبت نشده است.", "No devices registered.", "هېڅ وسیله نه ده ثبت شوې.")
  val thisDevice: String get() = td("همین گوشی", "This phone", "همدا موبایل", "This computer", "همدا کمپیوټر")
  val closeSession: String get() = t("ببند", "Close", "بند یې کړه")
  val sessionClosed: String get() = t("نشست بسته شد", "Session closed", "ناسته بنده شوه")

  // کدِ شاگرد
  val staffCodeSub: String get() = t("کدی که کارمندتان با آن روی همین دکان می‌آید", "The code your staff use to join this shop", "هغه کوډ چې کارکوونکی مو پرې همدې دوکان ته راځي")
  val staffCodeCopied: String get() = t("کد شاگرد کپی شد", "Staff code copied", "د شاګرد کوډ کاپي شو")
  val staffCodeNote: String get() = t("این کد را به شاگردتان بدهید تا در صفحهٔ ورود بزند و روی همین دکان بیاید — ایمیل و شماره لازم نیست. با کد، حسابِ خودش ساخته می‌شود و هر کارش در «سابقه عملیات» به نامِ خودش می‌نشیند. تنظیمات و عددهای سود برای او بسته است.", "Give this code to your staff member to enter on the sign-in screen and join this shop — no email or phone number needed. The code creates their own account, and everything they do is recorded under their name in the “Activity log”. Settings and profit figures are closed to them.", "دا کوډ خپل شاګرد ته ورکړئ چې د ننوتلو په پاڼه کې یې ولیکي او همدې دوکان ته راشي — ایمیل او شمېرې ته اړتیا نشته. په کوډ سره د هغه خپل حساب جوړېږي او هر کار یې په «د کړنو تاریخچه» کې د هغه په نوم ثبتېږي. امستنې او د ګټې شمېرې د هغه لپاره بندې دي.")
  val creating: String get() = t("در حال ساخت…", "Creating…", "جوړېږي…")
  val newCode: String get() = t("ساخت کد تازه", "Create a new code", "نوی کوډ جوړ کړئ")
  val staffCodeNeedsAccount: String get() = t("کد شاگرد روی سرور ساخته می‌شود، پس اول وارد حساب شوید و دکانتان را بسازید.", "Staff codes are created on the server, so sign in and create your shop first.", "د شاګرد کوډ په سرور کې جوړېږي، نو لومړی حساب ته ننوځئ او خپل دوکان جوړ کړئ.")
  val staffCodeOffline: String get() = t("کد خوانده نشد — برای گرفتنش به اینترنت نیاز است. همین کد در «بیشتر → کارمندان دکان» هم هست.", "Couldn't load the code — you need internet to get it. The same code is also under “More → Shop staff”.", "کوډ ونه لوستل شو — د اخیستو لپاره یې انټرنېټ ته اړتیا ده. همدا کوډ په «نور → د دوکان کارکوونکي» کې هم شته.")
  val rotateQ: String get() = t("کد شاگرد تازه ساخته شود؟", "Create a new staff code?", "د شاګرد نوی کوډ جوړ شي؟")
  val rotateWarn: String get() = t("کد فعلی از کار می‌افتد و هر شاگردی که با آن وارد شده، دفعهٔ بعد باید کد تازه را بزند.", "The current code stops working, and any staff member who signed in with it will need the new code next time.", "اوسنی کوډ له کاره لوېږي، او هر شاګرد چې پرې ننوتلی، بله ځل به نوی کوډ لیکي.")
  val newCodeMade: String get() = t("کد شاگرد تازه ساخته شد", "New staff code created", "د شاګرد نوی کوډ جوړ شو")
  val make: String get() = t("بساز", "Create", "جوړ یې کړه")

  // داده‌ها و پشتیبان
  fun dataSummary(p: Any, s: Any, d: Any): String = t("${asIs(p)} کالا — ${asIs(s)} فاکتور — ${asIs(d)} قرض‌دار", "$p ${pl(p, "item", "items")} — $s ${pl(s, "invoice", "invoices")} — $d ${pl(d, "debtor", "debtors")}", "$p ${pl(p, "توکی", "توکي")} — $s ${pl(s, "بل", "بلونه")} — $d پوروړي")
  val fullBackup: String get() = t("گرفتن پشتیبان کامل", "Full backup", "بشپړ بیک‌اپ واخلئ")
  val fullBackupDesc: String get() = t("دفتر، فاکتورها، کالاها، عکس‌ها و تنظیمات دکان در یک فایل", "Ledger, invoices, products, photos and shop settings in one file", "دفتر، بلونه، توکي، عکسونه او د دوکان تنظیمات په یوه دوتنه کې")
  fun differentDesk(source: String, destination: String): String = t(
    "این فایل برای «${asIs(source)}» است. اکنون «${asIs(destination)}» باز است. اول دکان درست را باز کنید.",
    "This file belongs to $source. You are in $destination. Open the matching shop first.",
    "دا د $source دوتنه ده. اوس $destination پرانیستی دی. لومړی سم دوکان پرانیزئ.")
  val transferPartial: String get() = t("دفتر بازیابی شد. انتقال عکس یا بایگانی کامل نشد. فایل اصلی را نگه دارید.",
    "Ledger restored. Some photos or history could not be transferred. Keep the original file.",
    "دفتر بېرته راغی. عکسونه یا مخینه بشپړه نه ده. اصلي دوتنه وساتئ.")
  val transfer: String get() = t("انتقال آفلاین بین موبایل و کامپیوتر", "Offline phone and computer transfer", "د موبایل او کمپیوټر ترمنځ آفلاین لېږد")
  val copyTransfer: String get() = t("فایل را با کابل یا فلش کپی کنید. در دستگاه دوم، همین‌جا فایل را بدون باز کردن ZIP انتخاب کنید.", "Copy the file by cable or USB drive. On the other device, select it here without unzipping it.", "دوتنه د کېبل یا فلش له لارې کاپي کړئ. په بل وسیله کې یې دلته د ZIP له پرانیستلو پرته وټاکئ.")
  val sealedTransfer: String get() = t("برای باز کردن روی دستگاه دیگر، عبارت بازیابی را همراه داشته باشید.", "Keep your recovery phrase for the other device.", "د بلې وسیلې لپاره د بېرته راګرځولو عبارت وساتئ.")
  val ledgerOnly: String get() = t("پشتیبان فقط دفتر", "Ledger-only backup", "یوازې د دفتر بیک‌اپ")
  val ledgerOnlyDesc: String get() = t("بدون عکس — همان فایلی که نسخهٔ وب می‌خواند", "Without photos — the same file the web version reads", "بې انځورونو — همغه دوتنه چې وېب نسخه یې لولي")
  val exportExcel: String get() = t("خروجی کامل داده — اکسل", "Full data export — Excel", "د ټولو معلوماتو ایستل — اکسل")
  val exportExcelDesc: String get() = t("همهٔ داده‌ها، هر بخش در یک برگه با سرستونِ فارسی", "All data, each section on its own sheet with Persian column headers", "ټول معلومات، هره برخه په جلا پاڼه کې د فارسي سرلیکونو سره")
  val exportJson: String get() = t("خروجی کامل داده — JSON", "Full data export — JSON", "د ټولو معلوماتو ایستل — JSON")
  val exportJsonDesc: String get() = t("همهٔ داده‌ها با سرآیندِ نسخه‌دار، برای بردن به هر جای دیگر", "All data with a versioned header, to take anywhere else", "ټول معلومات د نسخې لرونکي سرلیک سره، بل هر ځای ته د وړلو لپاره")
  val restoreFromFile: String get() = t("بازیابی از فایل", "Restore from file", "له دوتنې بېرته راګرځول")
  val restoreDesc: String get() = t("ابتدا محتوا را ببینید. فقط با تأیید شما جای اطلاعات فعلی را می‌گیرد.", "Preview the file first. Only confirmation replaces current data.", "لومړی دوتنه وګورئ. یوازې ستاسو له تایید وروسته اوسني معلومات بدلوي.")
  val autoSnapshots: String get() = t("نسخه‌های خودکار — هر نیم ساعت اگر دفتر عوض شده؛ ۷ روز و ۴ هفتهٔ اخیر", "Automatic copies — every half hour if the ledger changed; last 7 days and 4 weeks", "اتومات کاپيانې — هر نیم ساعت که دفتر بدل شوی وي؛ وروستۍ ۷ ورځې او ۴ اونۍ")
  fun snapshotDesc(kb: Any): String = t("${asIs(kb)} کیلوبایت — برای بازگرداندن بزنید", "$kb KB — tap to restore", "$kb KB — د بېرته راګرځولو لپاره ټک کړئ")
  val snapshotUnreadable: String get() = t("این نسخه خوانده نشد", "This copy couldn't be read", "دا کاپي ونه لوستل شوه")
  val cloudBackup: String get() = t("پشتیبان روی سرور", "Server backup", "په سرور کې بیک‌اپ")
  val sendToServerNow: String get() = t("همین حالا روی سرور بگذار", "Put it on the server now", "همدا اوس یې سرور ته واستوئ")
  val needSignIn: String get() = t("برای این کار باید وارد حساب شده باشید", "You need to be signed in for this", "د دې کار لپاره باید حساب ته ننوتلي یاست")
  val nothingSentOrOffline: String get() = t("هنوز چیزی نرفته — یا نت نیست", "Nothing sent yet — or no internet", "لا هېڅ نه دي لېږل شوي — یا انټرنېټ نشته")
  val nothingSent: String get() = t("هنوز چیزی نرفته", "Nothing sent yet", "لا هېڅ نه دي لېږل شوي")
  fun cloudStats(n: Any, used: Any, quota: Any): String = t("${asIs(n)} نسخه روی سرور · ${asIs(used)} از ${asIs(quota)} مگابایت", "$n ${pl(n, "copy", "copies")} on the server · $used of $quota MB", "$n ${pl(n, "کاپي", "کاپيانې")} په سرور کې · له $quota MB څخه $used")
  val signInFirst: String get() = t("اول وارد حساب شوید", "Sign in first", "لومړی حساب ته ننوځئ")
  val cloudSent: String get() = t("پشتیبان روی سرور نشست", "The backup is on the server", "بیک‌اپ سرور ته ورسېد")
  val cloudNotSent: String get() = td("نرفت — نت یا حساب را ببینید. نسخهٔ روی گوشی سرِ جایش است.", "Not sent — check the internet or your account. The copy on the phone is safe.", "ونه لېږل شو — انټرنېټ یا حساب وګورئ. په موبایل کې کاپي خوندي ده.", "Not sent — check the internet or your account. The copy on this computer is safe.", "ونه لېږل شو — انټرنېټ یا حساب وګورئ. په کمپیوټر کې کاپي خوندي ده.")
  fun kb(n: Any): String = t("${asIs(n)} کیلوبایت", "$n KB", "$n کیلوبایټ")
  val manual: String get() = t("دستی", "Manual", "لاسي")
  val auto: String get() = t("خودکار", "Automatic", "اتومات")
  val restoreFromPanel: String get() = t("برای برگرداندن، فایل را از پنل بگیرید و «بازیابی از فایل» را بزنید", "To restore, download the file from the panel and tap “Restore from file”", "د بېرته راګرځولو لپاره، دوتنه له پینل څخه واخلئ او «له دوتنې بېرته راګرځول» ټک کړئ")
  val folderBackup: String get() = t("پشتیبانِ کامل در پوشه", "Full backup to a folder", "په فولډر کې بشپړ بیک‌اپ")
  val buildingDots: String get() = t("در حالِ ساختن…", "Creating…", "جوړېږي…")
  val mirrorNow: String get() = t("پشتیبانِ کامل همین حالا (پوشه + سرور)", "Full backup now (folder + server)", "همدا اوس بشپړ بیک‌اپ (فولډر + سرور)")
  fun mirrorDesc(n: Any): String = t("دفتر و همهٔ عکس‌ها · ${asIs(n)} نسخه در پوشه", "Ledger and all photos · $n ${pl(n, "copy", "copies")} in the folder", "دفتر او ټول انځورونه · $n ${pl(n, "کاپي", "کاپيانې")} په فولډر کې")
  val lastLabel: String get() = t("آخرین:", "Latest:", "وروستۍ:")
  val savedToFolder: String get() = t("در پوشه نشست", "Saved to the folder", "په فولډر کې خوندي شو")
  fun folder(p: Any): String = t("پوشه: ${asIs(p)}", "Folder: $p", "فولډر: $p")
  val alsoOnServer: String get() = t("روی سرور هم رفت", "also sent to the server", "سرور ته هم ولېږل شو")
  val serverNotSent: String get() = t("سرور: نرفت (نت؟)", "server: not sent (internet?)", "سرور: ونه لېږل شو (انټرنېټ؟)")
  val chooseFolder: String get() = t("انتخابِ پوشه…", "Choose folder…", "فولډر وټاکئ…")
  val folderNotOpened: String get() = t("پوشه باز نشد", "The folder couldn't be opened", "فولډر خلاص نه شو")
  val openFolder: String get() = t("باز کردنِ پوشه", "Open folder", "فولډر پرانیزئ")
  val every12h: String get() = t("خودکار هر ۱۲ ساعت", "Automatic every 12 hours", "هر ۱۲ ساعته اتومات")
  val compactLedger: String get() = t("فشرده کردن دفتر", "Compact the ledger", "دفتر سپک کړئ")
  fun compactDesc(n: Any): String = t("${asIs(n)} ردیف سابقهٔ کهنه به بایگانی می‌رود — دفتر سبک‌تر و ثبت فروش تندتر می‌شود", "$n old history ${pl(n, "row moves", "rows move")} to the archive — the ledger gets lighter and sales save faster", "د زړې تاریخچې $n ${pl(n, "کرښه", "کرښې")} آرشیف ته ځي — دفتر سپک او د پلور ثبت چټک کېږي")
  val undoRestore: String get() = t("برگرداندن به پیش از بازیابی", "Undo the last restore", "له بېرته راګرځولو مخکې حالت ته ستنول")
  val undoRestoreDesc: String get() = t("اگر فایل اشتباهی بازیابی شد", "If the wrong file was restored", "که غلطه دوتنه بېرته راګرځول شوې وي")
  val undone: String get() = t("به وضعیت پیش از بازیابی برگشت", "Back to the state before the restore", "له بېرته راګرځولو مخکې حالت ته ستون شو")
  val undoFailed: String get() = t("برگرداندن ممکن نشد", "Couldn't undo", "ستنول ونه شول")
  val wipeAll: String get() = t("پاک‌سازی کامل اطلاعات", "Erase all data", "ټول معلومات پاکول")
  val aboutText: String get() = td("KARMOD3 — برنامهٔ اندروید.\nتمام اطلاعات روی همین گوشی ذخیره می‌شود؛ هر چند وقت یک‌بار پشتیبان بگیرید.", "KARMOD3 — Android app.\nAll data is stored on this phone; take a backup every now and then.", "KARMOD3 — د اندروید اپ.\nټول معلومات په همدې موبایل کې خوندي کېږي؛ وخت ناوخت بیک‌اپ واخلئ.", "KARMOD3 — computer app.\nAll data is stored on this computer; take a backup every now and then.", "KARMOD3 — د کمپیوټر اپ.\nټول معلومات په همدې کمپیوټر کې خوندي کېږي؛ وخت ناوخت بیک‌اپ واخلئ.")
  val getLatest: String get() = t("دریافت آخرین نسخه", "Get the latest version", "وروستۍ نسخه واخلئ")
  fun installedVersion(v: Any): String = t("نسخهٔ نصب‌شده: ${asIs(v)}", "Installed version: $v", "نصب شوې نسخه: $v")
  //  «چه چیزی تازه است» (OPS-05)
  //  OPS-05: «تازه‌ها» — نامی که صاحب‌کار به کار می‌برد (منو، برگهٔ پس از به‌روزرسانی، «دربارهٔ برنامه»)
  val whatsNew: String get() = t("تازه‌ها", "What's new", "څه نوي دي")
  val whatsNewNow: String get() = t("تازه‌های این نسخه", "New in this version", "په دې نسخه کې نوي")
  val whatsNewSetting: String get() = t("«تازه‌ها» پس از به‌روزرسانی", "“What's new” after updates", "له تازه کېدو وروسته «څه نوي دي»")
  val whatsNewPersianOnly: String get() = t("یادداشت‌ها به فارسی نوشته شده‌اند.", "These notes are written in Persian.", "یادښتونه په فارسي لیکل شوي دي.")
  val whatsNewShow: String get() = t("نشان دادن پس از هر به‌روزرسانی", "Show after each update", "له هر تازه کېدو وروسته ښودل")
  val whatsNewNote: String get() = t(
    "روشن: پس از هر به‌روزرسانی، تغییرهای همان نسخه یک بار نشان داده می‌شوند و هر قابلیتِ برداشته‌شده با جای تازه‌اش گفته می‌شود. فقط روی همین دستگاه.",
    "On: after each update, that version's changes are shown once, and any removed feature is announced with where to find it now. Only on this device.",
    "روښانه: له هر تازه کېدو وروسته، د هماغې نسخې بدلونونه یو ځل ښودل کېږي او هره لرې شوې ځانګړنه د خپل نوي ځای سره ویل کېږي. یوازې په همدې وسیله.",
  )
  val whatsNewAll: String get() = t("دیدنِ همهٔ تغییرها", "See all changes", "ټول بدلونونه وګورئ")
  val whatsNewEmpty: String get() = t("هنوز یادداشتی نیست.", "No notes yet.", "لا یادښت نشته.")
  fun whatsNewVersion(v: String): String = t("نسخهٔ ${asIs(v)}", "Version $v", "نسخه $v")
  val whatsNewKindNew: String get() = t("تازه", "New", "نوی")
  val whatsNewKindChanged: String get() = t("تغییر", "Changed", "بدل شوی")
  val whatsNewKindRemoved: String get() = t("برداشته شد", "Removed", "لرې شو")
  val whatsNewKindFixed: String get() = t("رفع شد", "Fixed", "سم شو")
  fun whatsNewInstead(text: String): String = t("به‌جایش: ${asIs(text)}", "Instead: $text", "پر ځای یې: $text")
  val whatsNewGotIt: String get() = t("فهمیدم", "Got it", "پوه شوم")
  val restoreQ: String get() = t("بازیابی اطلاعات؟", "Restore data?", "معلومات بېرته راوګرځول شي؟")
  val restoreWarn: String get() = t("بازیابی فقط روی همین دستگاه است: هیچ چیزی از سرور یا دستگاه‌های دیگر پاک یا عوض نمی‌شود. اگر این دستگاه با سرور همگام است، اطلاعاتی که روی سرور هست — از جمله فروش و دریافت‌هایی که پس از این پشتیبان ثبت شده — دوباره از سرور می‌آید و برای این کار اینترنت لازم است. یک نسخه از وضعیت فعلی نگه داشته می‌شود تا اگر اشتباه شد، برگردانده شود.", "Restoring only affects this device: nothing is deleted or changed on the server or on other devices. If this device syncs with the server, the data on the server — including sales and payments recorded after this backup — comes back from the server, so an internet connection is needed. A copy of the current state is kept so it can be undone if this was a mistake.", "بېرته راګرځول یوازې په همدې وسیله اغېز کوي: له سرور یا نورو وسیلو هېڅ شی نه پاکېږي او نه بدلېږي. که دا وسیله له سرور سره همغږې وي، هغه معلومات چې په سرور کې دي — د هغو پلورونو او ترلاسه شویو پیسو په ګډون چې له دې بیک‌اپ وروسته ثبت شوي — بیا له سرور څخه راځي، نو انټرنېټ پکار دی. د اوسني حالت یوه کاپي ساتل کېږي څو که غلطي وه، بېرته وګرځول شي.")
  //  بازیابی روی دستگاهِ همگام (S143، `ShopStore.restoreBackup`): هرگز چیزی از سرور پاک نمی‌کند
  val restoreNeedNet: String get() = t("این دستگاه با سرور همگام است و بازیابی اطلاعات را از سرور می‌گیرد تا فروش و اطلاعاتِ تازه‌تر از پشتیبان پاک نشود. به اینترنت وصل شوید و دوباره بازیابی کنید. هیچ چیزی پاک یا عوض نشده.", "This device syncs with the server, so a restore takes the data from the server and sales or data newer than the backup aren't deleted. Connect to the internet and restore again. Nothing was deleted or changed.", "دا وسیله له سرور سره همغږې ده، نو بېرته راګرځول معلومات له سرور څخه اخلي څو هغه پلورونه او معلومات چې له بیک‌اپ نوي دي پاک نه شي. انټرنېټ ته وصل شئ او بیا یې بېرته راوګرځوئ. هېڅ شی نه دی پاک یا بدل شوی.")
  val restoreSyncFirst: String get() = t("این دستگاه هنوز با حسابِ شما همگام نشده و حساب روی سرور اطلاعات دارد؛ بازیابی آن‌ها را از سرور می‌گیرد تا پشتیبانِ کهنه با اطلاعاتِ تازه‌تر قاطی نشود. اول به اینترنت وصل شوید و همگام کنید، بعد دوباره بازیابی کنید. هیچ چیزی پاک یا عوض نشده.", "This device hasn't synced with your account yet and the account has data on the server; a restore takes that data from the server so an old backup isn't mixed with newer data. Connect to the internet and sync first, then restore again. Nothing was deleted or changed.", "دا وسیله لا ستاسو له حساب سره همغږې شوې نه ده او حساب په سرور کې معلومات لري؛ بېرته راګرځول هغه له سرور څخه اخلي څو زوړ بیک‌اپ له نویو معلوماتو سره ګډ نه شي. لومړی انټرنېټ ته وصل شئ او همغږي یې کړئ، بیا یې بېرته راوګرځوئ. هېڅ شی نه دی پاک یا بدل شوی.")
  val restoreNotOnV3: String get() = t("بازیابیِ پشتیبان با همگام‌سازیِ نسخهٔ ۳ هنوز ممکن نیست، چون اطلاعاتِ تازه‌ترِ سرور را پاک می‌کرد. هیچ چیزی پاک یا عوض نشده.", "Restoring a backup isn't possible yet with sync version 3, because it would delete newer data on the server. Nothing was deleted or changed.", "د همغږۍ په ۳ نسخه کې د بیک‌اپ بېرته راګرځول لا ممکن نه دي، ځکه چې په سرور کې به یې نوي معلومات پاک کړي وای. هېڅ شی نه دی پاک یا بدل شوی.")
  fun restoreQueueLeft(n: Int): String = t("${asIs(n)} تغییرِ این دستگاه هنوز به سرور نرسیده؛ اول باید برسند تا گم نشوند. به اینترنت وصل شوید و دوباره بازیابی کنید. هیچ چیزی پاک یا عوض نشده.", "$n ${pl(n, "change", "changes")} on this device ${pl(n, "hasn't", "haven't")} reached the server yet; they must get there first so they aren't lost. Connect to the internet and restore again. Nothing was deleted or changed.", "د دې وسیلې $n ${pl(n, "بدلون", "بدلونونه")} لا سرور ته نه دي رسېدلي؛ لومړی باید ورسېږي څو ورک نه شي. انټرنېټ ته وصل شئ او بیا یې بېرته راوګرځوئ. هېڅ شی نه دی پاک یا بدل شوی.")
  fun restoreFailed(r: Any): String = t("بازیابی انجام نشد (${asIs(r)}). هیچ چیزی پاک یا عوض نشده؛ دوباره امتحان کنید.", "The restore didn't go through ($r). Nothing was deleted or changed; try again.", "بېرته راګرځول ونه شول ($r). هېڅ شی نه دی پاک یا بدل شوی؛ بیا هڅه وکړئ.")
  val restoreBusy: String get() = t("بازیابیِ پشتیبان در جریان است؛ این تغییر ثبت نشد. چند لحظهٔ دیگر دوباره امتحان کنید.", "A backup restore is in progress, so this change wasn't saved. Try again in a moment.", "د بیک‌اپ بېرته راګرځول روان دي، نو دا بدلون ثبت نه شو. یو څو شېبې وروسته بیا هڅه وکړئ.")
  val restoreRaced: String get() = t("در همین لحظه تغییرِ تازه‌ای روی این دستگاه ثبت شد", "a new change was saved on this device at the same moment", "په همدې شېبه کې په دې وسیله یو نوی بدلون ثبت شو")
  fun restoredFromServer(rows: Int, notOnServer: Int): String = t(
    "این دستگاه با سرور همگام است: تنظیماتِ پشتیبان نشست و ${asIs(rows)} ردیف اطلاعات از سرور آمد؛ از سرور و دستگاه‌های دیگر چیزی پاک نشد." +
      if (notOnServer > 0) " ${asIs(notOnServer)} ردیفِ پشتیبان روی سرور نیست (پس از پشتیبان حذف شده یا هرگز همگام نشده) و افزوده نشد؛ فایلِ پشتیبان دست‌نخورده است." else "",
    "This device syncs with the server: the backup's settings were restored and $rows ${pl(rows, "row", "rows")} of data came from the server; nothing was deleted on the server or other devices." +
      if (notOnServer > 0) " $notOnServer backup ${pl(notOnServer, "row isn't", "rows aren't")} on the server (deleted after the backup or never synced) and ${pl(notOnServer, "wasn't", "weren't")} added; the backup file is untouched." else "",
    "دا وسیله له سرور سره همغږې ده: د بیک‌اپ تنظیمات بېرته راغلل او د معلوماتو $rows ${pl(rows, "کرښه", "کرښې")} له سرور څخه راغلې؛ په سرور او نورو وسیلو کې هېڅ شی پاک نه شو." +
      if (notOnServer > 0) " د بیک‌اپ $notOnServer ${pl(notOnServer, "کرښه", "کرښې")} په سرور کې نشته (له بیک‌اپ وروسته پاکې شوې یا هېڅکله نه دي همغږې شوې) او ور زیاتې نه شوې؛ د بیک‌اپ دوتنه نه ده بدله شوې." else "",
  )
  val warehouseEntries: String get() = t("ورودهای انبار", "Warehouse entries", "د ګدام داخلې")
  fun restorePhotos(n: Any): String = t("${asIs(n)} عکس هم در این فایل هست", "This file also has $n ${pl(n, "photo", "photos")}", "په دې دوتنه کې $n ${pl(n, "انځور", "انځورونه")} هم شته")
  val restoreNoPhotos: String get() = t("این فایل عکسی ندارد — عکس‌های فعلی دست‌نخورده می‌مانند", "This file has no photos — current photos stay untouched", "دا دوتنه انځور نه لري — اوسني انځورونه نه بدلېږي")
  val restoreDiskFail: String get() = t("بازیابی روی حافظهٔ دستگاه نوشته نشد — اطلاعاتِ قبلی سرِ جایش است", "The restore couldn't be written to device storage — your previous data is still in place", "بېرته راګرځول د وسیلې په حافظه کې ونه لیکل شول — پخواني معلومات خپل ځای دي")
  fun restoredWithPhotos(n: Any): String = t("اطلاعات بازیابی شد — با ${asIs(n)} عکس", "Data restored — with $n ${pl(n, "photo", "photos")}", "معلومات بېرته راوګرځول شول — له $n ${pl(n, "انځور", "انځورونو")} سره")
  val restored: String get() = t("اطلاعات با موفقیت بازیابی شد", "Data restored successfully", "معلومات په بریالیتوب بېرته راوګرځول شول")
  val restore: String get() = t("بازیابی", "Restore", "بېرته راګرځول")
  val compactQ: String get() = t("دفتر فشرده شود؟", "Compact the ledger?", "دفتر سپک شي؟")
  fun compactWarn(n: Any): String = t("${asIs(n)} ردیف از حرکات انبار، سابقهٔ عملیات و تغییرات قیمت که بیش از یک سال از آن‌ها گذشته، به یک فایل بایگانی کنار دفتر منتقل می‌شوند. پاک نمی‌شوند و با پشتیبان کامل هم بیرون می‌روند — فقط از دفتری که هر فروش آن را بازنویسی می‌کند بیرون می‌آیند. فاکتورها، کالاها، قرض‌داران و موجودی دست‌نخورده می‌مانند.", "$n ${pl(n, "row", "rows")} of warehouse movements, activity log and price changes older than a year move to an archive file next to the ledger. They aren't deleted and are included in full backups — they just leave the ledger that every sale rewrites. Invoices, items, debtors and stock stay untouched.", "د ګدام د حرکتونو، د کړنو د تاریخچې او د بیو د بدلونونو $n ${pl(n, "کرښه", "کرښې")} چې له یو کال زیاتې زړې دي، د دفتر څنګ ته یوې آرشیف دوتنې ته ځي. نه پاکېږي او له بشپړ بیک‌اپ سره هم وځي — یوازې له هغه دفتر څخه وځي چې هر پلور یې بیا لیکي. بلونه، توکي، پوروړي او موجودي نه بدلېږي.")
  fun archived(n: Any): String = t("${asIs(n)} ردیف بایگانی شد", "$n ${pl(n, "row", "rows")} archived", "$n ${pl(n, "کرښه", "کرښې")} آرشیف شوې")
  fun compactFailed(r: Any): String = t("فشرده کردن انجام نشد: ${asIs(r)}", "Compacting failed: $r", "سپکول ونه شول: $r")
  val compactDo: String get() = t("فشرده کن", "Compact", "سپک یې کړه")
  val wipeQ: String get() = t("پاک‌سازی کامل اطلاعات؟", "Erase all data?", "ټول معلومات پاک شي؟")
  //  ⛔ «پاک کردنِ همه» برای هر ردیف DELETE به سرور می‌فرستد (`ShopStore.save` ⇐ `record`): همهٔ دستگاه‌های دکان، نه فقط این یکی
  val wipeWarn: String get() = t("همهٔ اطلاعاتِ دکان از همهٔ دستگاه‌ها و سرور پاک می‌شود و برنمی‌گردد. اگر پشتیبان نگرفته‌اید، اول پشتیبان بگیرید.", "All shop data will be erased from every device and the server, and can't be recovered. If you haven't made a backup, make one first.", "د دوکان ټول معلومات له ټولو وسیلو او سرور څخه پاکېږي او بېرته نه راځي. که مو بیک‌اپ نه دی اخیستی، لومړی بیک‌اپ واخلئ.")
  val wiped: String get() = t("تمام اطلاعات پاک شد", "All data erased", "ټول معلومات پاک شول")
  val wipe: String get() = t("پاک کن", "Erase", "پاک یې کړه")
  val wipeNext: String get() = t("ادامه", "Continue", "دوام ورکړئ")
  val wipeNameTitle: String get() = t("نامِ دکان را بنویسید", "Type the shop name", "د دوکان نوم ولیکئ")
  val wipeNameLabel: String get() = t("نامِ دکان", "Shop name", "د دوکان نوم")
  fun wipeNameHint(name: Any): String = t("برای پاک کردنِ همهٔ اطلاعات از همهٔ دستگاه‌ها و سرور، بنویسید: «${asIs(name)}»", "To erase all data from every device and the server, type: “$name”", "له ټولو وسیلو او سرور څخه د ټولو معلوماتو د پاکولو لپاره ولیکئ: «$name»")
  val wipeOwnerOnly: String get() = t("فقط صاحبِ دکان می‌تواند همهٔ اطلاعات را پاک کند", "Only the shop owner can erase all data", "یوازې د دوکان خاوند کولای شي ټول معلومات پاک کړي")
  //  OPS-02: `replaceAll` ننوشت (قفلِ نرمِ پایانِ اشتراک، سدِ نقش، خطای دیسک) ⇒ راستش، نه «پاک شد»؛ دلیل را پوسته جدا می‌گوید
  val wipeFailed: String get() = t("اطلاعات پاک نشد؛ هیچ چیزی تغییر نکرد", "Data was not erased; nothing changed", "معلومات پاک نه شول؛ هېڅ شی بدل نه شو")

  // اشتراک (برچسبِ وضعیت)
  val active: String get() = t("فعال", "Active", "فعال")
  val graceEnded: String get() = t("تمام شده — در مهلت", "Ended — in grace period", "پای ته رسېدلی — په مهلت کې")
  val ended: String get() = t("تمام شده", "Ended", "پای ته رسېدلی")
  val notStarted: String get() = t("هنوز شروع نشده", "Not started yet", "لا نه دی پیل شوی")
  val licenseInvalid: String get() = t("مجوز معتبر نیست", "The license isn't valid", "جواز د اعتبار وړ نه دی")
  val noSubscription: String get() = t("بدون اشتراک", "No subscription", "ګډون نشته")

  // بخش‌های جمع‌شو
  val open: String get() = t("باز کردن", "Open", "پرانیستل")

  // پایانِ روزِ کاری (LocaleSection › ShopDayRow، LOC-03) — ۴-۲۰ (۲ الف): تنظیمِ دکان است، نه فقط همین دستگاه (`ShopSettingsKeys`)
  val dayEndNote: String get() = t(
    "پایانِ روزِ کاری. فروش و هر ثبتی که پس از نیمه‌شب و پیش از این ساعت باشد به نامِ دیروز نوشته می‌شود، تا یک شبِ کاری دو روز نشود. 00:00 یعنی نیمه‌شب، مثلِ همیشه. برای همهٔ دستگاه‌های این دکان (با همگام‌سازیِ تنظیماتِ دکان به آن‌ها می‌رسد).",
    "End of the business day. Sales and other entries made after midnight but before this time are dated to the previous day, so one working night isn't split into two days. 00:00 means midnight, as always. For all devices of this shop (it reaches them with the shop settings sync).",
    "د کاري ورځې پای. هغه پلور او نور ثبتونه چې له نیمې شپې وروسته او له دې وخت مخکې وي د پرون په نوم لیکل کېږي، څو یوه کاري شپه په دوو ورځو ونه وېشل شي. 00:00 یعني نیمه شپه، لکه تل. د دې دوکان د ټولو وسیلو لپاره (د دوکان د تنظیماتو له همغږۍ سره ورته رسېږي).",
  )
  fun dayEndNow(d: Any): String = t("فروشِ همین حالا به تاریخِ ${asIs(d)} ثبت می‌شود", "A sale made right now is dated $d", "همدا اوس پلور د $d په نېټه ثبتېږي")

  // هفتهٔ دکان (DigitsScreen، LOC-03)
  val weekStartNote: String get() = t(
    "آغازِ هفته. آمار، نمودارِ «هفته» ِ خانه، نقشهٔ «ساعت و روز» و روزهای تخفیف از همین روز شروع می‌شوند. پیش‌فرض شنبه.",
    "Start of the week. Stats, the home “Week” chart, the hour-and-day map and promotion days start on this day. Default: Saturday.",
    "د اونۍ پیل. احصایه، د کور د «اونۍ» چارټ، د «ساعت او ورځ» نقشه او د تخفیف ورځې له همدې ورځې پیلېږي. اصلي: شنبه.",
  )
  val workDays: String get() = t("روزهای کاریِ دکان", "Shop working days", "د دکان کاري ورځې")
  val workDaysNote: String get() = t(
    "روزِ خاموش تعطیلِ هفتگیِ دکان است: در «روزهای فروشِ این هفته» ِ آمار، اگر فروش نداشت «تعطیل» نشان داده می‌شود و شمرده نمی‌شود. پیش‌فرض: جمعه تعطیل. دست‌کم یک روزِ کاری می‌ماند.",
    "A day turned off is the shop's weekly day off: in “Days with sales this week” it shows as closed when there were no sales, and isn't counted. Default: closed on Friday. At least one working day stays on.",
    "بنده ورځ د دکان اونیزه رخصتي ده: د «د دې اونۍ د پلور ورځې» کې، که پلور یې نه وو «رخصت» ښودل کېږي او نه شمېرل کېږي. اصلي: جمعه رخصت. لږ تر لږه یوه کاري ورځ پاتې کېږي.",
  )

  // تاریخ و رقم (LocaleSection)
  val persianDigits: String get() = t("رقمِ فارسی", "Persian digits", "فارسي عددونه")
  val latinDigits: String get() = t("رقمِ لاتین", "Latin digits", "لاتین عددونه")
  val pashtoMonths: String get() = t("ماهِ پشتو", "Pashto months", "پښتو میاشتې")
  val dariMonths: String get() = t("ماهِ دری", "Dari months", "دري میاشتې")
  val digitsNote: String get() = t("رقم روی صفحه و فاکتورِ چاپی. چیزی که ذخیره و همگام می‌شود همیشه رقمِ لاتین است؛ با عوض کردنِ این کلید هیچ داده‌ای عوض نمی‌شود.", "Digits on screen and on printed receipts. What's saved and synced always uses Latin digits; switching this changes no data.", "په پرده او چاپي بل کې عددونه. هغه څه چې خوندي او همغږي کېږي تل لاتین عددونه دي؛ د دې کلي بدلول هېڅ معلومات نه بدلوي.")
  val digitsEnNote: String get() = t("در انگلیسی رقم همیشه لاتین است؛ این انتخاب برای فارسی و پشتو است.", "English always uses Latin digits; this choice applies to Persian and Pashto.", "په انګلیسي کې عددونه تل لاتین وي؛ دا ټاکنه د فارسي او پښتو لپاره ده.")
  fun monthsToday(d: Any): String = t("نامِ ماه‌های خورشیدی: امروز ${asIs(d)}", "Solar month names: today is $d", "د لمریزو میاشتو نومونه: نن $d دی")
  val monthsDari: String get() = t("دری (حمل، ثور…)", "Dari (Hamal, Sawr…)", "دري (حمل، ثور…)")
  val monthsPashto: String get() = t("پشتو (وری، غویی…)", "Pashto (Wray, Ghwayay…)", "پښتو (وری، غویی…)")
  //  LOC-01: تاریخِ قمریِ اختیاری روی فاکتور
  val lunarNote: String get() = t(
    "تاریخِ قمری روی فاکتور، اختیاری. ماهِ واقعی با دیدنِ هلال است؛ اگر یک روز جلو یا عقب بود، این‌جا درستش کنید.",
    "Hijri (lunar) date on receipts, optional. The real month follows the moon sighting; shift it here if it is a day off.",
    "په بل کې قمري نېټه، اختیاري. ریښتینې میاشت د سپوږمۍ په لیدو ده؛ که یوه ورځ مخکې یا وروسته وه، دلته یې سمه کړئ.",
  )
  val lunarOff: String get() = t("بی تاریخِ قمری", "No Hijri date", "بې قمري نېټې")
  val lunarOn: String get() = t("با تاریخِ قمری", "With Hijri date", "له قمري نېټې سره")
  val lunarEarlier: String get() = t("یک روز عقب", "A day earlier", "یوه ورځ مخکې")
  val lunarAsIs: String get() = t("همان حساب", "As calculated", "لکه حساب")
  val lunarLater: String get() = t("یک روز جلو", "A day later", "یوه ورځ وروسته")
  fun lunarToday(d: Any): String = t("امروز: ${asIs(d)}", "Today: $d", "نن: $d")
  val symbolNote: String get() = t("نمادِ پول در فاکتور. مبلغ همیشه بی اعشار است.", "Currency sign on receipts. Amounts never have decimals.", "په بل کې د پیسو نښه. مبلغ تل بې اعشاریې وي.")
  val calendar: String get() = t("تقویم", "Calendar", "جنتري")
  val calAuto: String get() = t("خودکار", "Automatic", "اتومات")
  val calSolar: String get() = t("خورشیدی", "Solar", "لمریز")
  val calGregorian: String get() = t("میلادی", "Gregorian", "میلادي")
  val calNote: String get() = t("خودکار یعنی فارسی و پشتو خورشیدی، انگلیسی میلادی. فقط نمایش است؛ تاریخِ ذخیره‌شده عوض نمی‌شود.", "Automatic means solar for Persian and Pashto, Gregorian for English. Display only; saved dates don't change.", "اتومات یعني فارسي او پښتو لمریز، انګلیسي میلادي. یوازې ښودنه ده؛ خوندي شوې نېټې نه بدلېږي.")

  // POS-39: دریافت از مشتری در صندوق (F7)
  val tillReceiveTitle: String get() = t("دریافت از مشتری", "Customer payments", "له پېرودونکي پیسې")
  val tillReceiveNote: String get() = t(
    "قسط یا بدهیِ مشتری بی رفتن به «قرض‌داران»، با رسید. همان ردیفِ دفترِ قرض است و در دخلِ شیفت شمرده می‌شود. فقط روی همین دستگاه.",
    "Take an instalment or debt payment without leaving the register, with a receipt. It is the same debt-book entry and counts in the shift's cash. On this device only.",
    "قسط یا پور پرته له دې چې «پوروړي» ته ولاړ شئ، له رسید سره. همغه د پور دفتر کرښه ده او د شیفټ په نغدو کې شمېرل کېږي. یوازې په همدې وسیله.",
  )

  // صفحه‌های تازهٔ تنظیمات (VILL3N، G9): گروه‌ها و ردیف‌ها
  val groupGeneral: String get() = t("عمومی", "General", "عمومي")
  val groupSecurity: String get() = t("امنیت", "Security", "امنیت")
  val groupSales: String get() = t("فروش و پرداخت", "Sales & payment", "پلور او تادیه")
  val groupDevices: String get() = t("دستگاه‌ها", "Devices", "وسیلې")
  val groupData: String get() = t("داده‌ها", "Data", "معلومات")
  val groupAbout: String get() = t("درباره", "About", "په اړه")
  val navBar: String get() = t("نوارِ پایین", "Bottom bar", "لاندینۍ پټه")
  val appLockRow: String get() = t("قفلِ برنامه", "App lock", "د اپ قفل")
  val staffCodeRow: String get() = t("کدِ شاگرد", "Staff code", "د شاګرد کوډ")
  val sessionsRow: String get() = t("دستگاه‌های وصل", "Signed-in devices", "ننوتې وسیلې")
  val passwordRow: String get() = t("رمزِ حساب", "Account password", "د حساب پټنوم")
  val printerRow: String get() = t("چاپگر و رسید", "Printer & receipt", "پرنټر او رسید")
  val scannerRow: String get() = t("بارکدخوان", "Barcode scanner", "بارکوډ لوستونکی")
  val peripheralsRow: String get() = t("همهٔ دستگاه‌ها", "All devices", "ټولې وسیلې")
  val syncRow: String get() = t("همگام‌سازی", "Sync", "همغږي")
  val backupRow: String get() = t("پشتیبان و بازگردانی", "Backup & restore", "بیک‌اپ او بېرته راوستل")
  val versionRow: String get() = t("نسخه و به‌روزرسانی", "Version & updates", "نسخه او تازه کول")
  val securityHelp: String get() = t("رمزِ برنامه دفتر را روی همین دستگاه می‌بندد؛ کدِ شاگرد و دستگاه‌های وصل روی سرورند و از هر دستگاهِ همین حساب دیده می‌شوند.", "The app PIN locks the ledger on this device; the staff code and signed-in devices live on the server and show on every device of this account.", "د اپ پټنوم دفتر په همدې وسیله تړي؛ د شاګرد کوډ او ننوتې وسیلې په سرور کې دي او د همدې حساب په هره وسیله کې ښکاري.")
  val accountElsewhere: String get() = t("حساب و نام دکان در «حساب من» است", "Your account and shop name are in “My account”", "حساب او د دوکان نوم په «زما حساب» کې دي")
  val notSignedIn: String get() = t("وارد نشده", "Not signed in", "نه یاست ننوتي")
  val notSyncedYet: String get() = t("هنوز همگام نشده", "Not synced yet", "لا همغږي شوې نه ده")
  val noPrinter: String get() = t("هنوز نیست", "None yet", "لا نشته")
  val ready: String get() = t("آماده", "Ready", "چمتو")
  val noPermission: String get() = t("بی‌اجازه", "No permission", "بې اجازې")
  val afghaniWord: String get() = t("افغانی", "AFN", "افغانۍ")
  val chosen: String get() = t("انتخاب‌شده", "Selected", "ټاکل شوی")
  val never: String get() = t("هرگز", "Never", "هېڅکله")
  fun minutes(n: Any): String = t("${asIs(n)} دقیقه", "$n ${pl(n, "minute", "minutes")}", "$n ${pl(n, "دقیقه", "دقیقې")}")
  fun ofCount(a: Any, b: Any): String = t("${asIs(a)} از ${asIs(b)}", "$a of $b", "$a له $b")
  val optional: String get() = t("اختیاری", "Optional", "اختیاري")
  val remove: String get() = t("حذف", "Remove", "لرې کول")
  val erase: String get() = t("پاک کردن", "Delete", "پاکول")
  val sendingDots: String get() = t("در حال فرستادن…", "Sending…", "لېږل کېږي…")
  fun scanned(code: Any, n: Any): String = t("خوانده شد: ${asIs(code)}  (${asIs(n)} نویسه)", "Read: $code  ($n ${pl(n, "character", "characters")})", "ولوستل شو: $code  ($n توري)")
  // هشدارها، ظاهر، زبان، رقم
  val alertsTitle: String get() = t("برنامه خودش خبر می‌دهد", "The app lets you know", "اپ پخپله خبر درکوي")
  val phoneNotifications: String get() = t("اعلان‌های گوشی", "Phone notifications", "د موبایل خبرتیاوې")
  val phoneNotificationsNote: String get() = td("صدا، لرزش و نشانِ اعلان‌ها در تنظیمات گوشی", "Sound, vibration and badges in the phone settings", "د موبایل په امستنو کې غږ، لړزه او نښې", "Sound, vibration and badges in the system settings", "د سیستم په امستنو کې غږ، لړزه او نښې")
  val themeNote: String get() = td("«خودکار» یعنی هر وقت گوشی تیره شد، برنامه هم تیره می‌شود.", "“Automatic” follows the phone's light or dark mode.", "«اتومات» یعنی د موبایل له روښانه یا تیاره حالت سره سم.", "“Automatic” follows the system's light or dark mode.", "«اتومات» یعنی د سیستم له روښانه یا تیاره حالت سره سم.")
  val appLanguage: String get() = t("زبانِ برنامه", "App language", "د اپ ژبه")
  val monthNames: String get() = t("نامِ ماه‌های خورشیدی", "Solar month names", "د لمریزو میاشتو نومونه")
  val sampleCaption: String get() = t("نمونه — همین‌طور روی صفحه و فاکتور", "Sample — as on screen and invoices", "بېلګه — لکه په پاڼه او بل کې")
  // نوارِ پایین
  val navHint: String get() = t("ردیف را با دستگیره بکشید، یا رویش بزنید و جا را انتخاب کنید", "Drag a row by its handle, or tap it and choose a place", "کرښه د لاستي په مرسته کش کړئ، یا پرې ووهئ او ځای وټاکئ")
  val slotStart: String get() = t("دایرهٔ شروع · یک مورد یا خاموش", "Start circle · one item or off", "د پیل کړۍ · یو توکی یا بند")
  fun slotPill(min: Any, max: Any): String = t("قرص · ${asIs(min)} تا ${asIs(max)} مورد؛ «بیشتر» همیشه هست", "Pill · $min to $max items; “More” is always there", "ګولۍ · له $min تر $max توکي؛ «نور» تل شته")
  val slotEnd: String get() = t("دایرهٔ پایان · یک مورد یا خاموش", "End circle · one item or off", "د پای کړۍ · یو توکی یا بند")
  val slotOut: String get() = t("بیرون از نوار", "Not in the bar", "له پټې بهر")
  val toStart: String get() = t("به دایرهٔ شروع", "To the start circle", "د پیل کړۍ ته")
  val toPill: String get() = t("به قرص", "To the pill", "ګولۍ ته")
  val toEnd: String get() = t("به دایرهٔ پایان", "To the end circle", "د پای کړۍ ته")
  val toOut: String get() = t("بیرون از نوار", "Out of the bar", "له پټې بهر")
  fun placeOf(x: Any): String = t("جای «${asIs(x)}»", "Place of “$x”", "د «$x» ځای")
  val restoreDefault: String get() = t("بازگرداندنِ پیش‌فرض", "Restore default", "لومړنی حالت")
  val alwaysInPill: String get() = t("همیشه در قرص", "Always in the pill", "تل په ګولۍ کې")
  val drag: String get() = t("کشیدن", "Drag", "کشول")
  val navMoreLocked: String get() = t("«بیشتر» همیشه در قرص می‌ماند تا هیچ بخشی گم نشود", "“More” always stays in the pill so nothing gets lost", "«نور» تل په ګولۍ کې پاتې کېږي چې هېڅ برخه ورکه نه شي")
  fun navPillFull(n: Any): String = t("قرص حداکثر ${asIs(n)} جا دارد", "The pill holds at most $n", "ګولۍ تر $n ځایه لري")
  fun navPillMin(n: Any): String = t("قرص دست‌کم ${asIs(n)} جا می‌خواهد", "The pill needs at least $n", "ګولۍ لږ تر لږه $n ځایه غواړي")
  val navNotAllowed: String get() = t("این مورد برای نقشِ شما باز نیست", "This item isn't open for your role", "دا توکی ستاسو د رول لپاره خلاص نه دی")

  // قفل، کدِ شاگرد، دستگاه‌ها، رمز
  val lockStatusNote: String get() = t("رمزِ شش‌رقمی، فقط روی همین دستگاه", "A six-digit PIN, on this device only", "شپږ عددي پټنوم، یوازې په همدې وسیله")
  val idleTitle: String get() = t("قفلِ خودکار پس از بی‌کاری", "Auto-lock when idle", "له بې‌کارۍ وروسته اتومات قفل")
  val idleNote: String get() = t("اگر دستگاه روی پیشخوان بماند، پس از این مدت بی‌کاری دوباره رمز می‌خواهد.", "If the device is left on the counter, it asks for the PIN again after this idle time.", "که وسیله په مېز پاتې شي، له دې بې‌کارۍ وروسته بیا پټنوم غواړي.")
  val removePinQ: String get() = t("رمز برداشته شود؟", "Remove the PIN?", "پټنوم لرې شي؟")
  val removePinWarn: String get() = t("بی رمز، هر کسی دستگاه را بردارد حساب‌های دکان جلویش باز است.", "Without a PIN, anyone holding the device sees the shop's accounts.", "بې پټنومه، هر څوک چې وسیله واخلي د دوکان حسابونه یې مخې ته خلاص دي.")
  val pinRepeat: String get() = t("همان رمز را دوباره بزنید", "Enter the same PIN again", "همدا پټنوم بیا ووهئ")
  val pinChanged: String get() = t("رمز عوض شد", "PIN changed", "پټنوم بدل شو")
  val staffCodeSignInTitle: String get() = t("اول وارد حساب شوید", "Sign in first", "لومړی حساب ته ننوځئ")
  val staffCodeOfflineTitle: String get() = t("کد خوانده نشد", "Couldn't load the code", "کوډ ونه لوستل شو")
  val copyCode: String get() = t("کپیِ کد", "Copy code", "کوډ کاپي کړئ")
  val sessionsSignedOut: String get() = t("وارد حساب نشده‌اید", "You're not signed in", "حساب ته نه یاست ننوتي")
  val sessionsSignedOutNote: String get() = t("فهرستِ دستگاه‌ها و بستنِ نشستِ هر کدام روی سرور است؛ اول وارد حساب شوید.", "The device list and closing sessions live on the server; sign in first.", "د وسیلو لړ او د ناستو بندول په سرور کې دي؛ لومړی ننوځئ.")
  val sessionsNote: String get() = t("دستگاهِ گم‌شده را این‌جا ببندید تا دیگر دفتر را همگام نگیرد.", "Close a lost device here so it stops syncing the ledger.", "ورکه وسیله دلته بنده کړئ چې نور دفتر همغږي نه کړي.")
  fun closeSessionQ(x: Any): String = t("نشستِ «${asIs(x)}» بسته شود؟", "Close the session of “$x”?", "د «$x» ناسته بنده شي؟")
  val closeSessionWarn: String get() = t("آن دستگاه از حساب بیرون می‌رود و برای ادامه باید دوباره وارد شود.", "That device is signed out and has to sign in again.", "هغه وسیله له حساب وځي او بیا باید ننوځي.")
  val closeSessionAction: String get() = t("بستنِ نشست", "Close session", "ناسته بندول")
  fun lastSeen(x: Any): String = t("آخرین بار: ${asIs(x)}", "Last seen: $x", "وروستی ځل: $x")
  val repeatPassword: String get() = t("تکرارِ رمزِ تازه", "Repeat the new password", "نوی پټنوم بیا ولیکئ")
  val passwordSignedOut: String get() = t("بیرون از حساب رمزی برای عوض کردن نیست", "There's no password to change while signed out", "له حساب بهر د بدلولو پټنوم نشته")
  // دوربین و همگام‌سازی
  val cameraTestNote: String get() = td("«آزمایش دوربین» برگهٔ اسکن را باز می‌کند؛ کدِ خوانده‌شده همین‌جا می‌آید.", "“Test camera” opens the scanner; the code it reads shows here.", "«کمره وازمویئ» د سکن پاڼه پرانیزي؛ لوستل شوی کوډ دلته راځي.", "“Test scanner” opens the scanner; the code it reads shows here.", "«بارکوډ لوستونکی وازمویئ» د سکن پاڼه پرانیزي؛ لوستل شوی کوډ دلته راځي.")
  val syncNow: String get() = t("همگام‌سازی حالا", "Sync now", "اوس همغږي")
  val syncStarted: String get() = t("همگام‌سازی شروع شد؛ چند ثانیه بعد «آخرین همگام‌سازی» تازه می‌شود", "Sync started; “Last sync” updates in a few seconds", "همغږي پیل شوه؛ څو ثانیې وروسته «وروستۍ همغږي» تازه کېږي")
  val syncFailed: String get() = t("همگام‌سازی ناموفق بود", "Sync failed", "همغږي ناکامه شوه")
  val serverStatus: String get() = t("وضعیت", "Status", "حالت")

  // پشتیبان
  val manualBackup: String get() = t("پشتیبانِ دستی", "Manual backup", "لاسي بیک‌اپ")
  val exportTitle: String get() = t("خروجی", "Export", "ایستل")
  val autoTitle: String get() = t("نسخه‌های خودکار", "Automatic copies", "اتومات نسخې")
  val careTitle: String get() = t("نگه‌داری", "Maintenance", "ساتنه")

  // دستگاه‌های جانبی
  val printers: String get() = t("چاپگرها", "Printers", "پرنټرونه")
  val noPrinterYet: String get() = t("هنوز چاپگری ثبت نشده.", "No printer added yet.", "لا کوم پرنټر نه دی ثبت شوی.")
  fun paperMm(n: Any): String = t("${asIs(n)} میلی‌متر", "$n mm", "$n ملي‌متره")
  val defaultPrinter: String get() = t("پیش‌فرض", "Default", "لومړنی")
  val makeDefault: String get() = t("پیش‌فرض", "Make default", "لومړنی کړئ")
  val test: String get() = t("آزمون", "Test", "ازموینه")
  fun testSent(x: Any): String = t("برگهٔ آزمون به «${asIs(x)}» رفت…", "Test page sent to “$x”…", "د ازموینې پاڼه «$x» ته ولاړه…")
  val testDone: String get() = t("چاپِ آزمون انجام شد", "Test print done", "ازمیښتي چاپ وشو")
  val addPrinter: String get() = t("افزودنِ چاپگر", "Add a printer", "پرنټر زیات کړئ")
  val printerAdded: String get() = t("چاپگر ثبت شد", "Printer added", "پرنټر ثبت شو")
  val printerRemoved: String get() = t("چاپگر حذف شد", "Printer removed", "پرنټر لرې شو")
  val printerName: String get() = t("نامِ چاپگر", "Printer name", "د پرنټر نوم")
  val paperWidth: String get() = t("عرض کاغذ", "Paper width", "د کاغذ پلنوالی")
  val connectedBy: String get() = t("چاپگر با چه چیزی وصل است؟", "How is the printer connected?", "پرنټر په څه نښتی دی؟")
  val kindBluetooth: String get() = t("بلوتوث", "Bluetooth", "بلوتوث")
  val kindWifi: String get() = t("وای‌فای", "Wi-Fi", "وای‌فای")
  val kindCable: String get() = t("سیم", "Cable", "کېبل")
  val kindSystem: String get() = t("چاپگر سیستم", "System printer", "د سیستم پرنټر")
  val btPermission: String get() = t("برای دیدن چاپگرها، اجازهٔ بلوتوث لازم است.", "Bluetooth permission is needed to see printers.", "د پرنټرونو لیدو ته د بلوتوث اجازه اړینه ده.")
  val allow: String get() = t("اجازه دادن", "Allow", "اجازه ورکړئ")
  val btEmpty: String get() = td("چاپگری پیدا نشد. اول چاپگر را در تنظیمات بلوتوث گوشی جفت کنید، بعد اینجا برگردید.", "No printer found. Pair it in the phone's Bluetooth settings first, then come back.", "پرنټر ونه موندل شو. لومړی یې د موبایل د بلوتوث په امستنو کې جوړه کړئ، بیا دلته راشئ.", "On a computer, pair and install the Bluetooth printer in the system settings; it then shows under “System printer”.", "په کمپیوټر کې بلوتوث پرنټر د سیستم په امستنو کې جوړه او نصب کړئ؛ بیا په «د سیستم پرنټر» کې ښکاري.")
  val netNote: String get() = t("نشانیِ چاپگر در شبکهٔ دکان. روی خودِ چاپگر یا در برگهٔ تنظیماتش نوشته شده.", "The printer's address on the shop network — printed on the printer or its settings page.", "د دوکان په شبکه کې د پرنټر پته — په پرنټر یا د امستنو په پاڼه لیکل شوې.")
  val ipAddress: String get() = t("نشانیِ IP", "IP address", "IP پته")
  val port: String get() = t("درگاه", "Port", "دروازه")
  val portHint: String get() = t("تقریباً همهٔ چاپگرها روی ۹۱۰۰ گوش می‌دهند؛ تا وقتی چاپگرتان چیزِ دیگری نگفته، دست نزنید.", "Almost every printer listens on 9100; leave it unless yours says otherwise.", "نږدې ټول پرنټرونه په ۹۱۰۰ اوري؛ تر هغه یې مه بدلوئ چې ستاسو پرنټر بل څه ونه وايي.")
  val usbEmpty: String get() = td("چاپگرِ سیمی پیدا نشد. کابل را وصل کنید و همین برگه را دوباره باز کنید.", "No cable printer found. Plug in the cable and open this sheet again.", "د کېبل پرنټر ونه موندل شو. کېبل ونښلوئ او همدا پاڼه بیا پرانیزئ.", "No printer is installed on the system. Add it in Windows or macOS settings and open this sheet again.", "په سیستم کې کوم پرنټر نه دی نصب. په وینډوز یا مک امستنو کې یې زیات کړئ او همدا پاڼه بیا پرانیزئ.")
  val usbHint: String get() = td("اولین بار اندروید اجازه می‌خواهد؛ «همیشه» را بزنید تا هر بار نپرسد.", "The first time Android asks for permission; tap “Always” so it doesn't ask again.", "لومړی ځل اندروید اجازه غواړي؛ «تل» ووهئ چې بیا یې ونه پوښتي.", "Printers installed on the system; USB thermal and paired Bluetooth printers show here.", "په سیستم کې نصب شوي پرنټرونه؛ USB حرارتي او جوړه شوي بلوتوث پرنټرونه دلته ښکاري.")
  val savePrinter: String get() = t("ثبتِ چاپگر", "Add printer", "پرنټر ثبت کړئ")
  val scanners: String get() = t("بارکدخوان‌ها", "Barcode scanners", "بارکوډ لوستونکي")
  val scannersNote: String get() = t("بارکدخوانِ دستی، رومیزی یا بلوتوثی خودش را «صفحه‌کلید» معرفی می‌کند: وصل کنید (بلوتوثی را در تنظیماتِ دستگاه جفت کنید) و در صفحهٔ فروش اسکن کنید. چند بارکدخوان هم‌زمان هم کار می‌کنند.", "Handheld, desk or Bluetooth scanners act as a keyboard: connect it (pair Bluetooth ones in the device settings) and scan on the sale screen. Several can work at once.", "لاسي، مېزي یا بلوتوث لوستونکي ځان «کیبورډ» ښيي: ونښلوئ (بلوتوث یې د وسیلې په امستنو کې جوړه کړئ) او د پلور په پاڼه کې سکن کړئ. څو لوستونکي یوځای هم کار کوي.")
  val scannerTest: String get() = t("آزمون: این‌جا بزنید و یک کالا اسکن کنید", "Test: tap here and scan an item", "ازموینه: دلته ووهئ او یو توکی سکن کړئ")
  val scannersTrouble: String get() = t("اگر حروف به‌هم‌ریخته آمد، زبانِ صفحه‌کلید را انگلیسی کنید یا بارکدخوان را روی «USB HID / Keyboard» بگذارید (از دفترچهٔ خودش).", "If the text comes out scrambled, switch the keyboard to English or set the scanner to “USB HID / Keyboard” (see its manual).", "که توري ګډوډ راغلل، د کیبورډ ژبه انګلیسي کړئ یا لوستونکی په «USB HID / Keyboard» کېږدئ (د هغه له لارښود).")
  val phoneLink: String get() = t("گوشی ⇄ کامپیوتر", "Phone ⇄ computer", "موبایل ⇄ کمپیوټر")
  val phoneLinkSub: String get() = t("بارکدخوان و دوربینِ گوشی برای کامپیوتر — با یک کدِ شش‌رقمی", "The phone's scanner and camera for the computer — with a six-digit code", "د کمپیوټر لپاره د موبایل لوستونکی او کمره — په شپږ عددي کوډ")
  val phoneLinkNeedsAccount: String get() = t("برای این کار هر دو دستگاه باید با یک حساب وارد شده باشند.", "Both devices must be signed in to the same account.", "دواړه وسیلې باید په یوه حساب ننوتې وي.")
  val asReceiver: String get() = t("این دستگاه گیرنده باشد (کامپیوترِ صندوق):", "This device receives (the till computer):", "دا وسیله اخیستونکې وي (د صندوق کمپیوټر):")
  val asSender: String get() = t("این دستگاه فرستنده باشد (گوشی):", "This device sends (the phone):", "دا وسیله لېږونکې وي (موبایل):")
  val makePairCode: String get() = t("ساختنِ کدِ جفت‌شدن", "Create a pairing code", "د جوړېدو کوډ جوړ کړئ")
  val newPairCode: String get() = t("کدِ تازه", "New code", "نوی کوډ")
  val disconnect: String get() = t("قطع", "Disconnect", "پرې کول")
  val pairHowTo: String get() = t("در گوشی: دستگاه‌های جانبی ⇐ همین کد را بزنید. بعد صفحهٔ فروشِ گوشی را باز کنید و اسکن کنید.", "On the phone: Devices ⇒ enter this code, then open the phone's sale screen and scan.", "په موبایل کې: وسیلې ⇐ همدا کوډ ووهئ، بیا د موبایل د پلور پاڼه پرانیزئ او سکن کړئ.")
  fun lastFromPhone(code: Any, at: Any): String = t("آخرین بارکد از گوشی: ${asIs(code)} — ${asIs(at)}", "Last barcode from the phone: $code — $at", "له موبایل وروستی بارکوډ: $code — $at")
  val pcCode: String get() = t("کدِ شش‌رقمیِ کامپیوتر", "The computer's six-digit code", "د کمپیوټر شپږ عددي کوډ")
  val connect: String get() = t("وصل", "Connect", "وصل")
  val paired: String get() = t("وصل شد — حالا در صفحهٔ فروش اسکن کنید", "Connected — now scan on the sale screen", "وصل شو — اوس د پلور په پاڼه کې سکن کړئ")
  val codeSixDigits: String get() = t("کد باید شش رقم باشد", "The code must be six digits", "کوډ باید شپږ عدده وي")
  fun sendingTo(x: Any): String = t("بارکدها به کامپیوترِ ${asIs(x)} می‌روند", "Barcodes go to computer $x", "بارکوډونه $x کمپیوټر ته ځي")
  val sendPhoto: String get() = t("فرستادنِ عکس به کامپیوتر", "Send a photo to the computer", "کمپیوټر ته انځور ولېږئ")
  val photoArrived: String get() = t("عکس به کامپیوتر رسید", "The photo reached the computer", "انځور کمپیوټر ته ورسېد")
  fun inboxTitle(n: Any): String = t("عکس‌های رسیده از گوشی (${asIs(n)})", "Photos from the phone ($n)", "له موبایل راغلي انځورونه ($n)")
  fun photoAt(x: Any): String = t("عکس — ${asIs(x)}", "Photo — $x", "انځور — $x")
  val putOnProduct: String get() = t("گذاشتن روی کالا", "Put on an item", "په توکي یې کېږدئ")
  val putOnProductShort: String get() = t("گذاشتن روی کالا…", "Put on item…", "په توکي…")
  val discardPhoto: String get() = t("دور انداختن", "Discard", "لرې کول")
  val photoFrom: String get() = t("انتخاب تصویر", "Choose a picture", "انځور وټاکئ")
  val photoForPc: String get() = t("عکس برای کامپیوتر فرستاده می‌شود", "The photo is sent to the computer", "انځور کمپیوټر ته لېږل کېږي")
  val camera: String get() = t("دوربین", "Camera", "کمره")
  val cameraNewPhoto: String get() = td("گرفتنِ عکسِ تازه", "Take a new photo", "نوی انځور واخلئ", "A photo on this computer, taken with a phone or webcam", "په کمپیوټر کې انځور، چې په موبایل یا ویب‌کم اخیستل شوی")
  val gallery: String get() = t("گالری", "Gallery", "ګالري")
  val galleryPick: String get() = td("انتخاب از عکس‌های گوشی", "Pick from the phone's photos", "د موبایل له انځورونو وټاکئ", "Pick from the computer's folders", "د کمپیوټر له فولډرونو وټاکئ")
  val liveSync: String get() = t("همگام‌سازیِ زنده", "Live sync", "ژوندۍ همغږي")
  val liveNoAccount: String get() = t("بی حساب کار می‌کنید — دفتر فقط روی همین دستگاه است. برای دیدنِ فروش‌ها روی همهٔ دستگاه‌ها وارد حساب شوید.", "You're working without an account — the ledger is on this device only. Sign in to see sales on every device.", "بې حسابه کار کوئ — دفتر یوازې په همدې وسیله دی. په ټولو وسیلو د پلور لیدو ته ننوځئ.")
  val liveOn: String get() = t("وصل — هر فروش، کالا یا عکسی که روی دستگاهِ دیگرِ همین حساب ثبت شود، همان لحظه این‌جا می‌آید.", "Connected — every sale, item or photo added on another device of this account appears here instantly.", "وصل — هر پلور، توکی یا انځور چې د همدې حساب په بله وسیله ثبت شي، سمدستي دلته راځي.")
  val liveOff: String get() = t("الان وصل نیست (اینترنت؟) — کارها نگه داشته می‌شوند و با وصل شدن خودشان می‌روند.", "Not connected right now (internet?) — work is kept and goes out once connected.", "اوس وصل نه دی (انټرنېټ؟) — کارونه ساتل کېږي او د وصلېدو سره ځي.")
  val productPhotos: String get() = t("عکسِ کالاها", "Item photos", "د توکو انځورونه")
  val showPhotosOnThisDevice: String get() = t("نمایش عکس‌ها روی این دستگاه", "Show photos on this device", "پر دې وسیله انځورونه وښایئ")
  val showPhotos: String get() = t("نمایشِ عکس در فهرست‌ها و فروش", "Show photos in lists and sales", "په لړونو او پلور کې انځورونه ښکاره کړئ")
  val photoBotAuto: String get() = t("عکس‌های تازه خودکار بهتر شوند", "Improve new photos automatically", "نوي انځورونه اتومات ښه شي")
  val improveAll: String get() = t("بهبودِ همهٔ عکس‌ها", "Improve all photos", "ټول انځورونه ښه کړئ")
  val restoreOriginals: String get() = t("برگرداندنِ اصلی‌ها", "Restore originals", "اصلي بېرته راوړئ")

  // گرهِ همگام‌سازی به زبانِ آدم (صفحهٔ همگام‌سازی؛ هشدارِ خانه همین‌جا را باز می‌کند)
  val diagOfflineTitle: String get() = t("دستگاه به سرور نرسید", "This device couldn't reach the server", "دې وسیلې سرور ته لاس رسی ونه موند")
  val diagOfflineBody: String get() = t("اینترنت قطع یا ضعیف است. تغییرها روی همین دستگاه نگه داشته می‌شوند و با وصل شدن خودشان می‌روند؛ چیزی گم نمی‌شود.", "The internet is off or weak. Changes are kept on this device and go out by themselves once connected; nothing is lost.", "انټرنېټ بند یا کمزوری دی. بدلونونه په همدې وسیله ساتل کېږي او د وصلېدو سره پخپله ځي؛ هېڅ نه ورکېږي.")
  val diagOfflineDo: String get() = t("اینترنت را ببینید و «همگام‌سازی حالا» را بزنید.", "Check the internet and tap “Sync now”.", "انټرنېټ وګورئ او «اوس همغږي» ووهئ.")
  val diagSignInTitle: String get() = t("نشستِ حساب تمام شده", "The account session has ended", "د حساب ناسته پای ته رسېدلې")
  val diagSignInBody: String get() = t("سرور این دستگاه را نشناخت؛ شاید رمز عوض شده یا نشستش از دستگاهِ دیگری بسته شده. تغییرها روی همین دستگاه مانده‌اند.", "The server didn't recognise this device — the password may have changed or its session was closed from another device. Changes are still on this device.", "سرور دا وسیله ونه پېژندله؛ ښايي پټنوم بدل شوی وي یا ناسته یې له بلې وسیلې بنده شوې وي. بدلونونه لا په همدې وسیله دي.")
  val diagSignInDo: String get() = t("از «حساب من» دوباره وارد شوید؛ همگام‌سازی خودش ادامه می‌دهد.", "Sign in again from “My account”; sync carries on by itself.", "له «زما حساب» بیا ننوځئ؛ همغږي پخپله دوام کوي.")
  val diagServerTitle: String get() = t("سرور الان جواب نمی‌دهد", "The server isn't answering right now", "سرور اوس ځواب نه ورکوي")
  val diagServerBody: String get() = t("گره در سرور است، نه در این دستگاه. تغییرها نگه داشته می‌شوند و بعد خودشان می‌روند.", "The problem is on the server, not this device. Changes are kept and go out later by themselves.", "ستونزه په سرور کې ده، نه په دې وسیله کې. بدلونونه ساتل کېږي او وروسته پخپله ځي.")
  val diagServerDo: String get() = t("چند دقیقهٔ دیگر «همگام‌سازی حالا» را بزنید؛ اگر ماند، به پشتیبانی خبر دهید.", "Tap “Sync now” in a few minutes; if it stays, tell support.", "څو دقیقې وروسته «اوس همغږي» ووهئ؛ که پاتې شوه، ملاتړ ته ووایاست.")
  val diagBehindTitle: String get() = t("سرور از برنامه عقب‌تر است", "The server is older than the app", "سرور له اپ زوړ دی")
  val diagBehindDo: String get() = t(
    "سرور را از «مرکزِ فرمان» به‌روز کنید یا به صاحبِ دکان بگویید؛ تا آن وقت کارتان را ادامه دهید — تغییرها پس از به‌روز شدن خودشان می‌روند.",
    "Update the server from the Control Center, or tell the shop owner; keep working until then — changes go through by themselves once it's updated.",
    "سرور له «د کنټرول مرکز» څخه تازه کړئ یا د دوکان خاوند ته ووایاست؛ تر هغه خپل کار ته دوام ورکړئ — بدلونونه له تازه کېدو وروسته پخپله ځي.",
  )
  /** e-syncdiag: سرور راهِ همگام‌سازی را ندارد (۴۰۴ ِ همان راه) — سرورِ قدیمی‌تر از برنامه */
  val diagOldServerTitle: String get() = t("سرورِ دکان قدیمی است", "The shop server is out of date", "د دوکان سرور زوړ دی")
  /** e-syncdiag: خطا در خودِ برنامهٔ این دستگاه (نه پاسخِ سرور) */
  val diagDeviceTitle: String get() = t("همگام‌سازی روی همین دستگاه گیر کرد", "Sync got stuck on this device", "همغږي په همدې وسیله کې بنده شوه")
  val diagDeviceBody: String get() = t(
    "گره در خودِ برنامهٔ این دستگاه است، نه در سرور. تغییرها روی همین دستگاه نگه داشته می‌شوند و گم نمی‌شوند.",
    "The problem is in the app on this device, not on the server. Changes are kept on this device and aren't lost.",
    "ستونزه د دې وسیلې په اپ کې ده، نه په سرور کې. بدلونونه په همدې وسیله ساتل کېږي او نه ورکېږي.",
  )
  /** e-syncdiag: ردِ سرور با متنِ فنی (۴xx ِ بی پیامِ ساده) — متنِ خام فقط در «جزئیات» */
  val diagRefusedBodyPlain: String get() = t(
    "سرور درخواستِ همگام‌سازیِ این دستگاه را نپذیرفت. تغییرها روی همین دستگاه نگه داشته می‌شوند و گم نمی‌شوند.",
    "The server refused this device's sync request. Changes are kept on this device and aren't lost.",
    "سرور د دې وسیلې د همغږۍ غوښتنه ونه منله. بدلونونه په همدې وسیله ساتل کېږي او نه ورکېږي.",
  )
  val diagNoShopTitle: String get() = t("برای این حساب دکانی ساخته نشده", "This account has no shop yet", "دې حساب ته لا دوکان نه دی جوړ شوی")
  val diagNoShopBody: String get() = t("همگام‌سازی جایی برای فرستادنِ دفتر ندارد؛ دفتر روی همین دستگاه کامل کار می‌کند.", "Sync has nowhere to send the ledger; the ledger works fully on this device.", "همغږي د دفتر لېږلو ځای نه لري؛ دفتر په همدې وسیله بشپړ کار کوي.")
  val diagNoShopDo: String get() = t("اگر دکان را پیش‌تر در برنامهٔ دیگری ساخته‌اید، خارج شوید و با همان ایمیلِ همان حساب وارد شوید؛ وگرنه دکان را بسازید یا با کدِ دکان بپیوندید.", "If you already made the shop in another app, sign out and sign in with that same account's email; otherwise create the shop or join with a shop code.", "که مو دوکان مخکې په بل اپ کې جوړ کړی، ووځئ او د هماغه حساب په برېښنالیک ننوځئ؛ که نه، دوکان جوړ کړئ یا د دوکان په کوډ یوځای شئ.")
  val diagShopAction: String get() = t("ساختن یا پیوستن به دکان", "Create or join a shop", "دوکان جوړول یا ورسره یوځای کېدل")
  //  e-newinstall: مهمان («ادامه بدون حساب») — تغییرها فقط روی همین دستگاه
  val diagGuestTitle: String get() = t("وارد حساب نشده‌اید", "You're not signed in", "تاسو حساب ته نه یاست ننوتي")
  fun diagGuestBody(queued: Any): String = t(
    "تا وارد نشوید هیچ چیزی به سرور نمی‌رود و از سرور هم چیزی نمی‌آید؛ ${asIs(queued)} تغییرِ این دستگاه همین‌جا نگه داشته شده و گم نمی‌شود.",
    "Nothing goes to the server or comes from it until you sign in; this device's $queued ${pl(queued, "change is", "changes are")} kept here and won't be lost.",
    "تر ننوتلو پورې هېڅ سرور ته نه ځي او له سرور هم څه نه راځي؛ د دې وسیلې $queued بدلونونه همدلته ساتل شوي او نه ورکېږي.",
  )
  val diagGuestBodyEmpty: String get() = t(
    "تا وارد نشوید هیچ چیزی به سرور نمی‌رود و از سرور هم چیزی نمی‌آید؛ هر چه این‌جا ثبت کنید روی همین دستگاه می‌ماند.",
    "Nothing goes to the server or comes from it until you sign in; whatever you enter here stays on this device.",
    "تر ننوتلو پورې هېڅ سرور ته نه ځي او له سرور هم څه نه راځي؛ هر څه چې دلته ثبت کړئ په همدې وسیله پاتې کېږي.",
  )
  val diagGuestDo: String get() = t("با همان ایمیلِ حسابِ دکان وارد شوید (اگر برنامهٔ قدیم را دارید، همان ایمیلِ آن)؛ همگام‌سازی خودش راه می‌افتد.", "Sign in with the shop account's email (the same one as in the old app, if you have it); sync starts by itself.", "د دوکان د حساب په برېښنالیک ننوځئ (که زوړ اپ لرئ، د هماغه برېښنالیک)؛ همغږي پخپله پیلېږي.")
  //  e-newinstall: سرور با پیامِ سادهٔ خودش رد کرد — همان پیام بدنهٔ کارت است
  val diagRefusedTitle: String get() = t("سرور همگام‌سازی را نپذیرفت", "The server refused to sync", "سرور همغږي ونه منله")
  val diagRefusedDo: String get() = t("همان کاری را که پیامِ بالا می‌گوید بکنید و «همگام‌سازی حالا» را بزنید؛ اگر روشن نبود، «جزئیات» را رونوشت کنید و به پشتیبانی بفرستید.", "Do what the message above says and tap “Sync now”; if it isn't clear, copy “Details” and send it to support.", "هغه څه وکړئ چې پورته پیغام یې وایي او «اوس همغږي» ووهئ؛ که روښانه نه وه، «جزئیات» کاپي او ملاتړ ته یې ولېږئ.")
  //  e-newinstall: «جزئیات» — فقط با زدن، در برگه (متنِ پوشانده برای پشتیبانی)
  val diagDetailsAction: String get() = t("جزئیات", "Details", "جزئیات")
  val diagDetailsTitle: String get() = t("جزئیات برای پشتیبانی", "Details for support", "د ملاتړ لپاره جزئیات")
  val diagDetailsNote: String get() = t("این متن را رونوشت کنید و برای پشتیبانی بفرستید. نشانیِ سرور در آن پوشانده شده است.", "Copy this text and send it to support. The server address is hidden in it.", "دا متن کاپي او ملاتړ ته یې ولېږئ. د سرور پته پکې پټه شوې ده.")
  val diagDetailsCopied: String get() = t("رونوشت شد — برای پشتیبانی بفرستید", "Copied — send it to support", "کاپي شو — ملاتړ ته یې ولېږئ")
  val diagLocalTitle: String get() = t("دفترِ تغییراتِ این دستگاه ناجور است", "This device's change log doesn't match", "د دې وسیلې د بدلونونو دفتر سمون نه خوري")
  val diagLocalBody: String get() = t("فهرستِ تغییرهای این دستگاه با دفتر نمی‌خواند و همگام‌سازی برای ایمنی ایستاد؛ هیچ داده‌ای پاک نشده.", "The list of changes doesn't match the ledger, so sync stopped for safety; no data was deleted.", "د بدلونونو لړ له دفتر سره سمون نه خوري، نو همغږي د خوندیتوب لپاره ودرېده؛ هېڅ معلومات نه دي پاک شوي.")
  val diagLocalDo: String get() = t("از «پشتیبان و بازگردانی» پشتیبانِ کامل بگیرید و به پشتیبانی خبر دهید.", "Take a full backup in “Backup & restore” and tell support.", "په «بیک‌اپ او بېرته راوستل» کې بشپړ بیک‌اپ واخلئ او ملاتړ ته ووایاست.")
  val diagRejectedDo: String get() = t("همان رکوردها را دوباره ببینید و اگر لازم است دوباره ثبت کنید.", "Check those records and enter them again if needed.", "هماغه ریکارډونه بیا وګورئ او که اړتیا وي بیا یې ثبت کړئ.")
  val diagUnknownTitle: String get() = t("همگام‌سازی کامل نشد", "Sync didn't finish", "همغږي بشپړه نه شوه")
  val diagUnknownBody: String get() = t("تغییرها روی همین دستگاه نگه داشته می‌شوند و گم نمی‌شوند.", "Changes are kept on this device and aren't lost.", "بدلونونه په همدې وسیله ساتل کېږي او نه ورکېږي.")
  val diagUnknownDo: String get() = t("«همگام‌سازی حالا» را بزنید؛ اگر باز همین شد، متنِ «جزئیات» را به پشتیبانی بفرستید.", "Tap “Sync now”; if it happens again, send the “Details” text to support.", "«اوس همغږي» ووهئ؛ که بیا همداسې شوه، د «جزئیات» متن ملاتړ ته ولېږئ.")
  //  SYN-12: قطعیِ ماندگارِ راهِ سرور (قطعیِ سراسری یا سرور) و قطعیِ کوتاه — هیچ‌کدام سرخ نیست
  val diagUnreachableTitle: String get() = t("به سرور نمی‌رسیم", "We can't reach the server", "سرور ته نه رسېږو")
  val diagUnreachableBody: String get() = t("این دستگاه به شبکه وصل است ولی سرور جواب نمی‌دهد؛ شاید اینترنتِ بیرون (قطعیِ سراسری) یا خودِ سرور قطع باشد. تغییرها روی همین دستگاه نگه داشته می‌شوند و با برگشتنِ اتصال خودشان می‌روند؛ چیزی گم نمی‌شود.", "This device is on a network but the server isn't answering — the wider internet (a nationwide outage) or the server itself may be down. Changes are kept on this device and go out by themselves once the connection is back; nothing is lost.", "دا وسیله له شبکې سره وصل ده خو سرور ځواب نه ورکوي؛ ښايي بهرنی انټرنېټ (سراسري بندښت) یا پخپله سرور بند وي. بدلونونه په همدې وسیله ساتل کېږي او د اړیکې په بېرته راتګ سره پخپله ځي؛ هېڅ نه ورکېږي.")
  val diagUnreachableDo: String get() = t("کاری لازم نیست؛ برنامه خودش با فاصله دوباره می‌کوشد. اگر سایت‌های دیگر هم باز نمی‌شوند، اینترنتِ بیرون قطع است و باید صبر کرد.", "Nothing to do; the app keeps retrying by itself at intervals. If other sites don't open either, the wider internet is down and it's a matter of waiting.", "هېڅ کار ته اړتیا نشته؛ اپ پخپله په وقفو بیا هڅه کوي. که نور سایټونه هم نه خلاصېږي، بهرنی انټرنېټ بند دی او باید صبر وشي.")
  val diagRetryingTitle: String get() = t("دوباره می‌کوشد", "Trying again", "بیا هڅه کوي")
  val diagRetryingBody: String get() = t("تلاشِ آخر به سرور نرسید؛ برنامه خودش چند لحظهٔ دیگر دوباره می‌فرستد. تغییرها روی همین دستگاه‌اند؛ چیزی گم نمی‌شود.", "The last try didn't reach the server; the app sends again by itself in a moment. Changes are on this device; nothing is lost.", "وروستۍ هڅه سرور ته ونه رسېده؛ اپ پخپله یوه شېبه وروسته بیا لېږي. بدلونونه په همدې وسیله دي؛ هېڅ نه ورکېږي.")
  val diagRetryingDo: String get() = t("کاری لازم نیست.", "Nothing to do.", "هېڅ کار ته اړتیا نشته.")
  val whatToDo: String get() = t("چه کنید", "What to do", "څه وکړئ")
  fun queueSize(n: Any): String = t("در صف: ${asIs(n)} تغییر", "Queued: $n ${pl(n, "change", "changes")}", "په کتار کې: $n ${pl(n, "بدلون", "بدلونونه")}")

  // تمِ رنگ (۶۹ p3: چهار تمِ گزیده از پالتِ برند، فقط روی همین دستگاه)
  val themeRow: String get() = t("تم", "Theme", "تیم")
  val themeSky: String get() = t("آسمان", "Sky", "آسمان")
  val themeNavy: String get() = t("سرمه‌ای", "Navy", "تور شین")
  val themeIvory: String get() = t("عاجی", "Ivory", "عاجي")
  val themeGraphite: String get() = t("گرافیت", "Graphite", "ګرافیت")
  val themeOnDevice: String get() = t("تم فقط روی همین دستگاه عوض می‌شود.", "The theme changes on this device only.", "تیم یوازې په همدې وسیله بدلېږي.")

  // بخش‌های آمده از رابطِ امروز به نسخهٔ ۳ (SettingsLayout.ENCRYPTION، RETURNS)
  val encryptionRow: String get() = t("رمزگذاریِ دفتر", "Ledger encryption", "د دفتر رمزي کول")
  val returnsRow: String get() = t("برگشت و تعویض", "Returns & exchanges", "بېرته ورکړه او بدلون")
  val returnsOn: String get() = t("جریانِ تازه روشن است", "New returns flow is on", "د بېرته ورکړې نوې لړۍ روښانه ده")
  val returnsOff: String get() = t("همان مرجوعیِ ساده", "Simple returns (current)", "ساده بېرته ورکړه (اوسنۍ)")
  val returnsNote: String get() = t(
    "روشن: برگشت با اسکنِ QRِ رسید یا جست‌وجو، دلیلِ اجباری، «به موجودی» یا «ضایعات»، بازپرداخت به روشِ اصلی، نقد یا اعتبارِ فروشگاه، تعویض در یک سند، برگشتِ بی رسید با تأیید، و رسیدِ چاپیِ برگشت. رسیدِ فروش هم QR می‌گیرد. خاموش: همان پنجرهٔ مرجوعیِ امروز.",
    "On: returns by scanning the receipt QR or by search, a required reason, “back to stock” or “waste”, refund to the original method, cash or store credit, exchanges in one document, returns without a receipt with approval, and a printed return receipt. Sale receipts get a QR too. Off: the current return window.",
    "روښانه: بېرته ورکړه د رسید QR په سکن یا لټون، اړین دلیل، «زېرمې ته» یا «ضایع»، پیسې بېرته د اصلي لارې، نغدو یا د دوکان اعتبار ته، په یوه سند کې بدلون، بې رسیده بېرته ورکړه له تایید سره، او د بېرته ورکړې چاپي رسید. د پلور رسید هم QR اخلي. بند: د بېرته ورکړې اوسنۍ کړکۍ.",
  )
  val returnLimitNote: String get() = t(
    "سقفِ برگشت بی تأییدِ صاحبِ دکان (برای مدیر و شاگرد)؛ خالی = بی سقف. شاگرد برای برگشتِ بی رسید و ضایعات همیشه تأییدِ مدیر می‌خواهد.",
    "Largest return without the owner's approval (for managers and staff); empty = no limit. Staff always need a manager for returns without a receipt and for waste.",
    "تر کومې اندازې بېرته ورکړه د دوکاندار له تایید پرته (د مدیر او شاګرد لپاره)؛ تش = بې سقفه. شاګرد د بې رسیده بېرته ورکړې او ضایع لپاره تل د مدیر تایید غواړي.",
  )
  val returnLimitLabel: String get() = t("سقفِ برگشت بی تأیید", "Limit without approval", "له تایید پرته سقف")
  fun returnReasonsNote(max: Any, length: Any): String = t(
    "دلیل‌های برگشت — هر خط یک دلیل (حداکثر ${asIs(max)}، هر کدام تا ${asIs(length)} نویسه). صندوق فقط از همین فهرست دلیل می‌پذیرد؛ خالی = فهرستِ پیش‌فرض.",
    "Return reasons — one per line (up to $max, each up to $length characters). The register only accepts reasons from this list; empty = the default list.",
    "د بېرته ورکړې دلیلونه — هره کرښه یو دلیل (تر $max پورې، هر یو تر $length توري). صندوق یوازې له همدې لړلیک دلیل مني؛ تش = اصلي لړلیک.",
  )
  val returnReasonsLabel: String get() = t("دلیل‌ها", "Reasons", "دلیلونه")
}
