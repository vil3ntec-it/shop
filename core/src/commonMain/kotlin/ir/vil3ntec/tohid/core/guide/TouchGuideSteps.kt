package ir.vil3ntec.tohid.core.guide

/** Instructions for the touch layout shared by phones and tablets. */
internal val touchGuideSteps = mapOf(
  "dashboard" to listOf(
    GuideText("برای شروع فروش، «فروش» را لمس کنید.", "Tap Sale to start a sale."),
    GuideText("برای دیدن جزئیات یک بخش، کارت همان بخش را لمس کنید.", "Tap a dashboard card to open its details."),
  ),
  "products" to listOf(
    GuideText("برای ثبت کالا، دکمهٔ + را لمس کنید. نام کالا و قیمت فروش را بنویسید.", "Tap + to add a product. Enter its name and sale price."),
    GuideText("قیمت خرید، دسته، واحد، بارکد، موجودی و تاریخ‌ها در همان فرم هستند. برای دیدن ادامهٔ فرم، صفحه را بالا بکشید.", "Cost, category, unit, barcode, stock and dates are in the same form. Swipe up to see the remaining fields."),
    GuideText("برای کالای بعدی «افزودن ردیف» را بزنید. با لمس عنوان هر ردیف می‌توانید آن را باز یا جمع کنید. در پایان ذخیره کنید.", "Tap Add row for another product. Tap a row heading to expand or collapse it, then save when finished."),
    GuideText("برای تغییر کالای قبلی، آن را در فهرست لمس کنید و دکمهٔ مداد را بزنید.", "To change an existing product, tap it in the list, then tap the pencil."),
  ),
  "sale" to listOf(
    GuideText("برای افزودن یک عدد، کالا را لمس کنید. برای وارد کردن مقدار، انگشتتان را روی کالا نگه دارید.", "Tap a product to add one. Touch and hold it to enter a quantity."),
    GuideText("برای دیدن اقلام و جمع فروش، نوار سبد پایین صفحه را لمس کنید. برای برگشت به کالاها، سبد را پایین بکشید.", "Tap the cart at the bottom to review items and the total. Drag the cart down to return to the catalog."),
    GuideText("برای تکمیل فروش، «پرداخت» را بزنید و روش پرداخت را انتخاب کنید.", "Tap Pay and choose the payment method to complete the sale."),
  ),
  "debtors" to listOf(
    GuideText("مشتری را با نام یا شماره پیدا کنید و ردیف او را لمس کنید تا مانده و گردش حسابش باز شود.", "Find the customer by name or phone, then tap their row to see the balance and account activity."),
    GuideText("برای ثبت پولی که مشتری آورده، دریافت وجه را باز کنید، مبلغ را بنویسید و ثبت کنید.", "To record money received, open the payment action, enter the amount, and save."),
  ),
  "receipts" to listOf(
    GuideText("بازهٔ زمانی را انتخاب کنید تا رسیدهای همان دوره را ببینید.", "Choose a period to view its receipts."),
    GuideText("رسید موردنظر را لمس کنید تا جزئیات آن باز شود.", "Tap a receipt to view its details."),
  ),
  "warehouse" to listOf(
    GuideText("در فهرست انبار، کالا را با نام یا بارکد پیدا کنید. ردیف کالا را لمس کنید تا موجودی و گردش آن باز شود.", "Find an item by name or barcode in Stock. Tap its row to see the balance and movements."),
    GuideText("برای ثبت افزایش موجودی، ورود انبار را باز کنید، کالا و مقدار را تعیین کنید و ذخیره کنید.", "To add stock, open a stock receipt, choose the item, enter the quantity, and save."),
  ),
  "purchasing" to listOf(
    GuideText("برای ثبت خرید، فاکتور تازه را باز کنید و تأمین‌کننده را انتخاب کنید.", "Start a new purchase invoice and choose the supplier."),
    GuideText("کالاها، تعداد و قیمت خرید را وارد کنید. مبلغ پرداختی را بررسی کنید و فاکتور را ذخیره کنید.", "Add the items, quantities and purchase prices. Review the amount paid, then save the invoice."),
  ),
  "sales" to listOf(
    GuideText("بازهٔ زمانی را انتخاب کنید تا فروش‌های همان دوره نمایش داده شوند.", "Choose a date range to see sales for that period."),
    GuideText("فروش موردنظر را لمس کنید تا اقلام و مبلغ آن را ببینید.", "Tap a sale to see its items and total."),
  ),
  "expenses" to listOf(
    GuideText("برای ثبت مصرف، افزودن را بزنید، مبلغ و دستهٔ مصرف را مشخص کنید و ذخیره کنید.", "Tap Add, enter the expense amount and category, then save."),
    GuideText("برای پیدا کردن یک مصرف قبلی، تاریخ و دستهٔ آن را در فهرست بررسی کنید.", "Check dates and categories in the list to find an earlier expense."),
  ),
  "reports" to listOf(
    GuideText("گزارش موردنظر و بازهٔ زمانی آن را انتخاب کنید.", "Choose a report and its date range."),
    GuideText("برای بررسی جزئیات، فهرست زیر جمع‌ها را بالا بکشید.", "Swipe up through the report to review the details below the totals."),
  ),
  "orders" to listOf(
    GuideText("سفارش را لمس کنید تا اقلام و اطلاعات مشتری را ببینید.", "Tap an order to see its items and customer details."),
    GuideText("بعد از آماده‌سازی یا تحویل، وضعیت همان سفارش را به‌روز کنید.", "Update the order status after preparing or handing it over."),
  ),
  "storefront" to listOf(
    GuideText("در تنظیمات ویترین، نام و روش تحویل را وارد کنید و ذخیره کنید.", "Enter the shop name and delivery options in storefront settings, then save."),
    GuideText("در بخش کالاها، کلید کنار هر کالا را لمس کنید تا نمایش آن در ویترین تغییر کند.", "In Products, tap the switch beside an item to change its storefront visibility."),
  ),
  "promos" to listOf(
    GuideText("برای ساخت تخفیف، قاعدهٔ تازه را انتخاب کنید و نام، نوع و مقدار را بنویسید.", "To create a discount, add a rule and enter its name, type and value."),
    GuideText("کالاهای مشمول را انتخاب کنید، زمان اعتبار را بررسی کنید و قاعده را ذخیره کنید.", "Choose the eligible items, check the validity period, and save the rule."),
  ),
  "team" to listOf(
    GuideText("برای دعوت کارمند، کد پیوستن دکان را از این صفحه کپی کنید و به همان کارمند بدهید.", "Copy the shop join code here and give it to the staff member you are inviting."),
    GuideText("نام کارمند را لمس کنید تا نقش و دسترسی‌های او را بررسی کنید.", "Tap a staff member to review their role and permissions."),
  ),
  "devices" to listOf(
    GuideText("دستگاه موردنظر را از فهرست انتخاب کنید تا تنظیمات اتصالش باز شود.", "Select a device from the list to open its connection settings."),
    GuideText("پس از تنظیم چاپگر، دکمهٔ آزمون را بزنید و برگهٔ چاپ‌شده را بررسی کنید.", "After setting up a printer, tap Test and check the printed page."),
  ),
  "settings" to listOf(
    GuideText("نام تنظیم را جست‌وجو کنید یا گروه مربوط به آن را لمس کنید.", "Search for a setting or tap its group."),
    GuideText("برای عوض کردن زبان همین دستگاه، بخش ظاهر و زبان را باز کنید.", "To change the language on this device, open Look and language."),
  ),
)
