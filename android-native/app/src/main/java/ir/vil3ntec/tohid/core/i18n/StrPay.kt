package ir.vil3ntec.tohid.core.i18n

/**
 *  پرداختِ درگاهی در صندوق: حساب‌پی (QR و NFC)، نمایشگرِ مشتری و کارت‌خوان (PAY-21، PAY-08).
 *
 *  قاعده‌ها سرِ `I18n.kt`. ترجمه‌های نامطمئن در `docs/i18n-glossary.md` برای بازبینیِ گویشور.
 *  ⚠️ هیچ عبارتی از جدولِ `phrases` ِ کامپیوتر (`DesktopPhrases`) در متنِ فارسیِ این جدول نیست.
 */
@Suppress("unused")
object StrPay {

  // دکمه و برگهٔ حساب‌پی
  val payWithHesab: String get() = t("پرداخت با حساب‌پی", "Pay with HesabPay", "د حساب‌پې له لارې ورکړه")
  val resumeHesab: String get() = t("ادامهٔ پرداختِ حساب‌پی", "Continue the HesabPay payment", "د حساب‌پې ورکړه پسې ونیسئ")
  fun coversRest(a: Any): String = t("حساب‌پی باقی‌مانده را می‌پردازد: ${asIs(a)} ؋", "HesabPay pays the rest: $a ؋", "حساب‌پې پاتې برخه ورکوي: $a ؋")
  val hesabTitle: String get() = t("حساب‌پی", "HesabPay", "حساب‌پې")

  // «حساب‌پیِ دکان» — حالتِ ساده: شماره یا QR ِ خودِ دکان؛ تأیید فقط با «پول رسید» ِ صندوقدار
  val payToShop: String get() = t("حساب‌پی (حسابِ دکان)", "HesabPay (shop account)", "حساب‌پې (د دوکان حساب)")
  val shopHesabTitle: String get() = t("پرداخت به حساب‌پیِ دکان", "Pay to the shop's HesabPay", "د دوکان حساب‌پې ته ورکړه")
  /** کنارِ QR ِ صندوق: گیرندهٔ فعالِ پول (از حسابِ ذخیره‌شده در سرور) */
  fun payeeLine(name: Any, last4: Any): String = t(
    "پول به حسابِ ${asIs(name)} — ${asIs(last4)}",
    "Money goes to $name — $last4",
    "پیسې د $name حساب ته — $last4",
  )
  /** نوارِ پوسته و کارتِ «حساب‌پیِ دکان» (فقط صاحب): حسابِ گیرنده در انتظارِ فعال شدن است */
  fun changeNotice(name: Any, last4: Any): String = t(
    "حسابِ گیرندهٔ پولِ حساب‌پی عوض می‌شود: ${asIs(name)} — ${asIs(last4)}",
    "The HesabPay payout account is changing: $name — $last4",
    "د حساب‌پې د پیسو اخیستونکی حساب بدلېږي: $name — $last4",
  )
  val changeNoticeDetail: String get() = t(
    "اگر شما نبودید، همین حالا لغو کنید؛ تا ۲۴ ساعت پول به همان حسابِ قبلی می‌رود.",
    "If it wasn't you, cancel now; for 24 hours money still goes to the old account.",
    "که تاسو نه وئ، همدا اوس یې لغوه کړئ؛ تر ۲۴ ساعتونو پیسې زاړه حساب ته ځي.",
  )
  val notMe: String get() = t("این من نبودم — لغو کن", "This wasn't me — cancel", "دا زه نه وم — لغوه یې کړه")
  /** X/Z: «پول رسید» ِ حساب‌پی به تفکیکِ حسابِ گیرنده (`DrawerModel.hesabPayLines`) */
  fun xzPayee(label: Any, amount: Any, n: Any): String = t(
    "حساب‌پی — ${asIs(label)}: ${asIs(amount)} (${asIs(n)} پرداخت)",
    "HesabPay — $label: $amount ($n payments)",
    "حساب‌پې — $label: $amount ($n ورکړې)",
  )
  fun xzPayeeCount(label: Any, n: Any): String = t(
    "حساب‌پی — ${asIs(label)}: ${asIs(n)} پرداخت",
    "HesabPay — $label: $n payments",
    "حساب‌پې — $label: $n ورکړې",
  )
  fun xzRetired(name: Any, last4: Any): String = t(
    "حسابِ پیشینِ ${asIs(name)} — ${asIs(last4)}",
    "previous account $name — $last4",
    "پخوانی حساب $name — $last4",
  )
  val xzUnknown: String get() = t("⚠️ حسابی که مالِ این دکان نیست", "⚠️ an account that is not this shop's", "⚠️ داسې حساب چې د دې دوکان نه دی")
  val xzNone: String get() = t("بی نشانِ حساب (نسخهٔ کهنه)", "no account mark (old version)", "د حساب نښه نشته (زوړ نسخه)")
  val changeCancelled: String get() = t(
    "لغو شد؛ پول به همان حسابِ قبلی می‌رود و بخشِ حساب‌پی ۲۴ ساعت بسته است.",
    "Cancelled; money keeps going to the old account and the HesabPay section is locked for 24 hours.",
    "لغوه شو؛ پیسې زاړه حساب ته ځي او د حساب‌پې برخه ۲۴ ساعته تړل ده.",
  )
  fun simpleSteps(account: Any, ref: Any): String = t(
    "مشتری با برنامهٔ حساب‌پی همین QR را اسکن کند یا به شمارهٔ ${asIs(account)} بفرستد، همین مبلغ را بزند و کدِ ${asIs(ref)} را در یادداشت بنویسد.",
    "The customer scans this QR with the HesabPay app or sends to $account, enters this exact amount and writes $ref in the note.",
    "پیرودونکی دا QR د حساب‌پې په اپ سکن کړي یا $account ته ولېږي، همدا مبلغ ولیکي او $ref په یادښت کې ولیکي.",
  )
  val invoiceCode: String get() = t("کدِ فاکتور", "Invoice code", "د فاکتور کوډ")
  val moneyArrived: String get() = t("پول رسید", "Money received", "پیسې ورسېدې")
  val confirmOnlyWhenSeen: String get() = t(
    "فقط وقتی پول را در حسابِ حساب‌پیِ دکان دیدید «پول رسید» را بزنید؛ برنامه خودش تأیید نمی‌کند.",
    "Tap «Money received» only after you see the money in the shop's HesabPay account; the app never confirms on its own.",
    "یوازې هغه وخت «پیسې ورسېدې» ووهئ چې پیسې د دوکان د حساب‌پې په حساب کې ووینئ؛ اپ پخپله تایید نه کوي.",
  )
  fun hintSuggest(amount: Any, ref: Any): String = t("${asIs(amount)} ؋ رسید — فاکتورِ ${asIs(ref)}؟", "$amount ؋ arrived — invoice $ref?", "$amount ؋ ورسېدې — فاکتور $ref؟")
  val hintNoRef: String get() = t("کدِ فاکتور در اعلان نبود؛ مطمئن شوید همین مشتری است.", "The invoice code wasn't in the notification; make sure it's this customer.", "د فاکتور کوډ په خبرتیا کې نه و؛ ډاډ ترلاسه کړئ چې همدا پیرودونکی دی.")
  val scanHint: String get() = t(
    "مشتری این کد را با برنامهٔ حساب‌پی اسکن کند — با کیف پولِ حساب‌پی یا کارتِ بانکیِ AfPay",
    "The customer scans this code with the HesabPay app — HesabPay wallet or AfPay bank card",
    "پیرودونکی دا کوډ د حساب‌پې په اپ سکن کړي — د حساب‌پې بټوه یا د AfPay بانکي کارت",
  )
  val tapHint: String get() = t("یا گوشیِ مشتری را به این دستگاه نزدیک کنید", "Or hold the customer's phone near this device", "یا د پیرودونکي موبایل دې وسیلې ته نږدې کړئ")
  val nfcOff: String get() = t("NFC خاموش است — برای لمسِ گوشیِ مشتری روشنش کنید", "NFC is off — turn it on so the customer can tap", "NFC بند دی — چالان یې کړئ چې پیرودونکی خپل موبایل ولګوي")
  val nfcSettings: String get() = t("تنظیماتِ NFC", "NFC settings", "د NFC امستنې")
  fun expiresIn(left: Any): String = t("مهلت: ${asIs(left)}", "Expires in $left", "پای ته وخت: $left")

  // وضعیت
  val creating: String get() = t("در حالِ ساختنِ پرداخت…", "Creating the payment…", "ورکړه جوړېږي…")
  val waiting: String get() = t("در انتظارِ پرداختِ مشتری", "Waiting for the customer to pay", "د پیرودونکي ورکړې ته انتظار")
  val reconnecting: String get() = t("اتصال قطع شد — دوباره امتحان می‌شود…", "Connection lost — retrying…", "اړیکه پرې شوه — بیا هڅه کېږي…")
  val paidRecording: String get() = t("پرداخت شد — فروش ثبت می‌شود…", "Paid — recording the sale…", "ورکړه وشوه — پلور ثبتېږي…")
  val recordSale: String get() = t("ثبتِ فروش", "Record the sale", "پلور ثبت کړئ")
  val cancel: String get() = t("لغو", "Cancel", "لغوه")
  val close: String get() = t("بستن", "Close", "بندول")
  val retry: String get() = t("دوباره", "Try again", "بیا هڅه")
  val failed: String get() = t("پرداخت ناموفق بود — روشِ دیگری انتخاب کنید", "The payment failed — choose another method", "ورکړه ناکامه شوه — بله لاره وټاکئ")
  val expired: String get() = t("مهلتِ پرداخت تمام شد — فروش ثبت نشد", "The payment expired — the sale wasn't recorded", "د ورکړې وخت پای ته ورسېد — پلور ثبت نه شو")
  val cancelled: String get() = t("پرداخت لغو شد", "The payment was cancelled", "ورکړه لغوه شوه")
  val refunded: String get() = t("این پرداخت بازپرداخت شده است", "This payment was refunded", "دا ورکړه بېرته ورکړل شوې ده")
  val unknown: String get() = t(
    "وضعیتِ پرداخت هنوز معلوم نیست — فروش ثبت نشد؛ دوباره باز کنید تا همان پرداخت پیگیری شود",
    "The payment status is still unknown — the sale wasn't recorded; reopen to follow the same payment",
    "د ورکړې حالت لا معلوم نه دی — پلور ثبت نه شو؛ بیا یې پرانیزئ چې همدا ورکړه وڅارل شي",
  )
  val lost: String get() = t("سرور این پرداخت را نمی‌شناسد — دوباره بزنید", "The server doesn't know this payment — try again", "سرور دا ورکړه نه پېژني — بیا هڅه وکړئ")
  val disabled: String get() = t("حساب‌پی برای این دکان روشن نیست", "HesabPay isn't enabled for this shop", "حساب‌پې د دې دوکان لپاره فعال نه دی")
  val unreachable: String get() = t("سرور در دسترس نیست — دوباره بزنید", "The server can't be reached — try again", "سرور ته لاس نه رسېږي — بیا هڅه وکړئ")
  val providerDown: String get() = t("درگاهِ حساب‌پی پاسخ نداد — دوباره بزنید", "HesabPay didn't respond — try again", "حساب‌پې ځواب ورنه کړ — بیا هڅه وکړئ")
  val alreadyPaid: String get() = t(
    "این فاکتور پیش‌تر با حساب‌پی پرداخت شده ولی آن پرداخت روی این دستگاه نیست — به مدیر خبر دهید",
    "This invoice was already paid with HesabPay, but that payment isn't on this device — tell the manager",
    "دا بل مخکې د حساب‌پې له لارې ورکړل شوی، خو هغه ورکړه په دې وسیله کې نشته — مدیر ته خبر ورکړئ",
  )
  val otherOpen: String get() = t(
    "پرداختِ بازِ دیگری برای همین فاکتور هست — پس از پایانِ مهلتش دوباره بزنید",
    "Another open payment exists for this invoice — try again after it expires",
    "د همدې بل لپاره بله پرانیستې ورکړه شته — د هغې له پای وروسته بیا هڅه وکړئ",
  )
  val amountMismatch: String get() = t(
    "مبلغِ پرداختِ حساب‌پی با این فاکتور نمی‌خواند — فروش ثبت نشد؛ به مدیر خبر دهید",
    "The HesabPay amount doesn't match this invoice — the sale wasn't recorded; tell the manager",
    "د حساب‌پې مبلغ له دې بل سره سمون نه لري — پلور ثبت نه شو؛ مدیر ته خبر ورکړئ",
  )
  val nothingDue: String get() = t("چیزی برای پرداخت نمانده", "Nothing is left to pay", "د ورکړې لپاره څه نه دي پاتې")
  val needsReview: String get() = t("این پرداخت دیر رسید و مدیر باید بررسی‌اش کند", "This payment arrived late and needs a manager's review", "دا ورکړه ناوخته ورسېده او مدیر یې باید وګوري")

  // نمایشگرِ رو به مشتری
  val customerAmount: String get() = t("مبلغِ قابلِ پرداخت", "Amount to pay", "د ورکړې مبلغ")
  val customerScan: String get() = t("این کد را با برنامهٔ حساب‌پی اسکن کنید", "Scan this code with the HesabPay app", "دا کوډ د حساب‌پې په اپ سکن کړئ")
  val customerPaid: String get() = t("پرداخت شد — سپاس از خرید شما", "Paid — thank you for your purchase", "ورکړه وشوه — له پېرود مو مننه")

  // کارت‌خوان (آداپتورِ دستی)
  val cardTerminal: String get() = t("کارت‌خوان", "Card terminal", "د کارت ماشین")
  val terminalCharge: String get() = t(
    "این مبلغ را روی کارت‌خوان بزنید؛ پس از تأییدِ کارت‌خوان، شمارهٔ تأیید یا مرجعِ رسیدش را بنویسید",
    "Enter this amount on the card terminal; once it approves, type the approval or reference number from its receipt",
    "دا مبلغ د کارت په ماشین کې ولیکئ؛ له تایید وروسته د هغې د رسید د تایید یا مرجع شمېره ولیکئ",
  )
  val terminalRef: String get() = t("شمارهٔ تأیید یا مرجع", "Approval or reference number", "د تایید یا مرجع شمېره")
  val terminalLast4: String get() = t("چهار رقمِ آخرِ کارت (اختیاری)", "Last four digits of the card (optional)", "د کارت وروستۍ څلور شمېرې (اختیاري)")
  val terminalBadRef: String get() = t("۴ تا ۳۲ حرف یا رقمِ لاتین", "4 to 32 Latin letters or digits", "له ۴ تر ۳۲ لاتیني توري یا شمېرې")
  val terminalBadCard: String get() = t("فقط چهار رقم", "Exactly four digits", "یوازې څلور شمېرې")
  val terminalApprove: String get() = t("تأیید و ثبت فروش", "Confirm and record sale", "تایید او پلور ثبت کړئ")
  val terminalDeclined: String get() = t("رد شد", "Declined", "رد شو")
  val terminalAdded: String get() = t(
    "ردیفِ کارت افزوده شد (ثبتِ دستی، در انتظارِ تأیید) — حالا فروش را ثبت کنید",
    "Card row added (manual entry, pending confirmation) — now record the sale",
    "د کارت کرښه زیاته شوه (لاسي ثبت، د تایید په تمه) — اوس پلور ثبت کړئ",
  )
  val terminalDeclinedNote: String get() = t("کارت رد شد — روشِ دیگری انتخاب کنید", "The card was declined — choose another method", "کارت رد شو — بله لاره وټاکئ")
}
