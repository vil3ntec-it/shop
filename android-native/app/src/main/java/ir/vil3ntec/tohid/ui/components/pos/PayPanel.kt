package ir.vil3ntec.tohid.ui.components.pos

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ir.vil3ntec.tohid.core.keymap.KeyMap
import ir.vil3ntec.tohid.core.pay.CashKeys
import ir.vil3ntec.tohid.core.pay.Settlement
import ir.vil3ntec.tohid.core.pay.GiftCard
import ir.vil3ntec.tohid.core.pay.PayMethod
import ir.vil3ntec.tohid.core.pay.StoredPay
import ir.vil3ntec.tohid.core.pay.TillMethods
import ir.vil3ntec.tohid.core.i18n.StrGiftCard
import ir.vil3ntec.tohid.core.i18n.StrRounding
import ir.vil3ntec.tohid.data.GiftCards
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.CreditDebtor
import ir.vil3ntec.tohid.data.PayFlow
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.numericInput
import ir.vil3ntec.tohid.ui.Platform
import ir.vil3ntec.tohid.ui.components.common.PillTone
import ir.vil3ntec.tohid.ui.components.common.StatusPill
import ir.vil3ntec.tohid.ui.screens.matches
import ir.vil3ntec.tohid.ui.theme.Shop
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.core.i18n.StrPos
import kotlin.time.TimeSource

/*
 *  پنلِ پرداختِ ترکیبی (PAY-01، 02، 04، 05، 06، 07؛ S01، S06) — فقط با پرچمِ
 *  `ShopPolicy.payV2`. همهٔ حساب از `PayFlow` (هستهٔ `core/pay`)؛ این‌جا فقط کادر و کلید.
 *  گوشی (`CheckoutDialog`) و کامپیوتر (`PayPanelDialog`): نقدِ دریافتی و «نقدِ دقیق»، ردیف‌های
 *  کیف پول/کارت/حواله با شمارهٔ مرجع، دریافتی، پولِ پس (فقط از نقد) و باقی‌مانده.
 *
 *  کلیدها: Enter روی نقدِ خالی = نقدِ دقیق، وگرنه ثبت؛ Enter در مرجع ⇒ مبلغ؛ Enter
 *  در مبلغ ⇒ ثبت؛ PgDn در نقد ⇒ ردیفِ تازه (HesabPay)، در ردیف ⇒ روشِ بعدی؛ PgUp ⇒ قبلی.
 *  PAY-03: دکمه‌های اسکناسِ ۱۰ تا ۱۰۰۰، و Shift+1 تا Shift+6 (کدِ فیزیکی، `KeyMap.SALE_PAYMENT_NOTE*`) در
 *  هر کادرِ پنل، هر کدام یک اسکناس به «نقدِ دریافتی» می‌افزایند (`CashKeys.addNote`).
 *  PAY-04: Enter تا ۴۰۰ میلی‌ثانیه پس از باز شدنِ پنل خورده می‌شود و کاری نمی‌کند (`CashKeys.enterArmed`):
 *  Enterِ بارکدخوان یا دستِ جامانده فاکتور را نمی‌بندد.
 */

/** کلیدِ هر اسکناس، به ترتیبِ `CashKeys.NOTES` (۱۰ … ۱۰۰۰) */
internal val NOTE_KEYS = listOf(
  KeyMap.SALE_PAYMENT_NOTE10, KeyMap.SALE_PAYMENT_NOTE20, KeyMap.SALE_PAYMENT_NOTE50,
  KeyMap.SALE_PAYMENT_NOTE100, KeyMap.SALE_PAYMENT_NOTE500, KeyMap.SALE_PAYMENT_NOTE1000,
).zip(CashKeys.NOTES)

/** متنِ کادرهای پنل؛ مشتری از صفحه می‌آید */
class PayPanelState {
  var cash by mutableStateOf("")
  val rows = mutableStateListOf<PayFlow.DraftRow>()
  /** PAY-24 — کارتِ هدیه و اعتبارِ فروشگاه در فهرستِ روش‌ها (`GiftCardPref`)؛ پیش‌فرض خاموش ⇒ همان فهرستِ امروز */
  var stored by mutableStateOf(false)
  /** PAY-09 — پلهٔ گردکردنِ نقدی به پول (`CashRoundPref`)؛ ۰ (پیش‌فرض) ⇒ همان پنلِ امروز */
  var cashRounding by mutableStateOf(0L)
  /** PAY-10 — جدولِ نرخِ دکان، فقط با تنظیمِ روشن (`FxTillPref.tillRates`)؛ خالی (پیش‌فرض) ⇒ بی کادرِ ارز، همان پنلِ امروز */
  var fxRates by mutableStateOf<List<ir.vil3ntec.tohid.core.pay.FxRate>>(emptyList())
  var fxCurrency by mutableStateOf("")
  var fxAmount by mutableStateOf("")
  /** «اکنون» ِ صفحه برای کهنگیِ نرخ (`CheckoutRoute`)؛ حالت نیست تا هر کشیدن دوباره نکشد */
  var clock: () -> Long = { 0L }

  /** PAY-06 — روش‌هایی که دکان برداشته (`PayMethodsPref.off`)؛ خالی (پیش‌فرض) ⇒ همان پنلِ امروز */
  var off by mutableStateOf<Set<String>>(emptySet())

  fun methods(): List<PayMethod> = PayFlow.panelMethods(stored, off)

  /** کادرِ ارزِ همین لحظه؛ بی جدول ⇒ `null` */
  fun fxTender(): ir.vil3ntec.tohid.data.FxTillFlow.Tender? = fxRates.takeIf { it.isNotEmpty() }?.let { r ->
    ir.vil3ntec.tohid.data.FxTillFlow.Tender(r, fxCurrency.takeIf { c -> r.any { it.currency == c } } ?: r.first().currency, fxAmount, clock())
  }

  fun draft(total: Double, customerId: String?) = PayFlow.Draft(total, cash, rows.toList(), customerId, stored, cashRounding, fxTender())

  fun addRow(): Int {
    rows += PayFlow.DraftRow(methods().firstOrNull()?.id.orEmpty())
    return rows.lastIndex
  }

  fun cycle(i: Int, step: Int) {
    val ids = methods().map { it.id }
    if (ids.isEmpty() || i !in rows.indices) return
    val at = ids.indexOf(rows[i].method)
    rows[i] = rows[i].copy(method = ids[(at + step + ids.size) % ids.size])
  }

  /** PAY-03 — یک اسکناس به نقدِ دریافتی؛ متنِ نامعتبر دست نمی‌خورد (`false`) */
  fun addNote(note: Long): Boolean {
    cash = CashKeys.addNote(cash, note) ?: return false
    return true
  }

  /** «نقدِ دقیق»: نقدی که با ردیف‌های غیرنقدِ فعلی فاکتور را می‌بندد */
  fun fillExact(total: Double, customerId: String?) {
    val r = PayFlow.exactCash(draft(total, customerId))
    if (r is PayFlow.Outcome.Ok) cash = if (r.value > 0) plainAmount(r.value) else ""
  }

  /**
   *  e-paymethods — «نقد» ِ پیش‌فرضِ تسویهٔ گوشی: تا صندوقدار خودش عددی ننوشته یا روشِ دیگری نزده، نقد همان مبلغِ لازم می‌ماند
   *  (با هر تغییرِ تخفیف یا ردیف دوباره [syncAuto])، پس «ثبتِ فروش» بی هیچ زدنی همان فروشِ نقدیِ «نقدی» ِ پیشین است. پنلِ
   *  کامپیوتر خاموش می‌گذاردش (Enter ِ کادرِ خالی همان «نقدِ دقیق» است).
   */
  var cashAuto by mutableStateOf(false)

  /** نقدِ خودکار ⇒ همان «نقدِ دقیق» ِ همین لحظه (نوشتنِ همان متن صفحه را دوباره نمی‌کشد) */
  fun syncAuto(total: Double, customerId: String?) { if (cashAuto) fillExact(total, customerId) }

  /** کاشیِ «نقد»: نقد همان مبلغِ لازم و خودکار تا صندوقدار عوضش کند */
  fun takeCash(total: Double, customerId: String?) {
    cashAuto = true
    fillExact(total, customerId)
  }

  /** نوعِ کاشیِ ردیف‌های غیرنقدِ همین پنل (کارت، کیف پول، حواله) */
  fun tileKinds(): Set<TillMethods.Kind> =
    rows.mapNotNullTo(LinkedHashSet()) { r -> PayFlow.method(r.method)?.let(TillMethods::kindOf) }

  /**
   *  کاشیِ کارت/کیف پول/حواله: ردیفِ همان نوع اگر هست همان (دوتایی نه)؛ وگرنه ردیفِ تازهٔ [method] با باقیِ فاکتور — آنچه
   *  ردیف‌های دیگر و نقدِ نوشته‌شده نپوشانده‌اند؛ نقدی که همهٔ فاکتور را می‌پوشاند (نقدِ خودکار یا «نقدِ دقیق») کنار می‌رود و
   *  همان مبلغ به این روش می‌آید. شمارهٔ مرجع را صندوقدار می‌نویسد (هسته بی آن ثبت نمی‌کند). شمارهٔ ردیف برمی‌گردد.
   */
  fun takeMethod(method: String, total: Double): Int {
    val kind = PayFlow.method(method)?.let(TillMethods::kindOf)
    rows.indexOfFirst { r -> kind != null && PayFlow.method(r.method)?.let(TillMethods::kindOf) == kind }.takeIf { it >= 0 }?.let { return it }
    cashAuto = false
    val others = rows.sumOf { PayFlow.minor(PayFlow.amountOf(it.amount)?.takeIf { a -> !a.isNaN() } ?: 0.0) }
    val rest = PayFlow.minor(total) - others
    val typed = PayFlow.minor(PayFlow.amountOf(cash)?.takeIf { !it.isNaN() } ?: 0.0)
    val amount = when {
      rest <= 0 -> 0L
      typed in 1 until rest -> rest - typed
      else -> { cash = ""; rest }
    }
    rows += PayFlow.DraftRow(method, "", if (amount > 0) plainAmount(PayFlow.major(amount)) else "")
    return rows.lastIndex
  }

  /** کاشیِ «نسیه» (مشتری انتخاب شده): نقدِ نوشته کنار ⇒ باقیِ فاکتور پس از ردیف‌های دیگر به حسابِ مشتری (`Pay.settle`) */
  fun takeCredit() {
    cashAuto = false
    cash = ""
  }

  /** کاشیِ «حساب‌پی»: نقدی که همهٔ فاکتور را می‌پوشاند کنار می‌رود تا حساب‌پی باقی را بگیرد؛ نقدِ بخشی (دستی) می‌ماند */
  fun clearCoveringCash(total: Double) {
    val others = rows.sumOf { PayFlow.minor(PayFlow.amountOf(it.amount)?.takeIf { a -> !a.isNaN() } ?: 0.0) }
    val typed = PayFlow.minor(PayFlow.amountOf(cash)?.takeIf { !it.isNaN() } ?: 0.0)
    if (cashAuto || typed >= PayFlow.minor(total) - others) cash = ""
    cashAuto = false
  }
}

private fun plainAmount(v: Double): String = if (v == Math.rint(v)) v.toLong().toString() else v.toString()

//  `Key` کلاسِ مقداری است و vararg نمی‌گیرد — دو کلید بس است (Enter و Enterِ عددی)
private fun KeyEvent.down(k: Key, also: Key? = null) = type == KeyEventType.KeyDown && (key == k || key == also)

@Composable
fun PaySplitSection(
  state: PayPanelState,
  total: Double,
  customerId: String?,
  customerName: String?,
  target: Dp,
  cashFocus: FocusRequester,
  onSubmit: () -> Unit,
  /** PAY-24 — دفترِ صفحه برای ماندهٔ کارت و اعتبارِ مشتری (فقط با `state.stored`)؛ `null` ⇒ بی راهنما */
  ledger: ShopData? = null,
) {
  //  فوکوسِ هر ردیف — فهرستِ ساده، نه state: فقط هم‌اندازهٔ ردیف‌ها می‌ماند
  val refFocus = remember { ArrayList<FocusRequester>() }
  val amountFocus = remember { ArrayList<FocusRequester>() }
  while (refFocus.size < state.rows.size) { refFocus += FocusRequester(); amountFocus += FocusRequester() }
  var focusRef by remember { mutableStateOf(-1) }
  LaunchedEffect(focusRef, state.rows.size) {
    if (focusRef in state.rows.indices) runCatching { refFocus[focusRef].requestFocus() }
    focusRef = -1
  }
  fun addRow() { focusRef = state.addRow() }
  val preview = PayFlow.preview(state.draft(total, customerId))
  val giftView = remember(ledger, state.stored) { if (state.stored) ledger?.let(GiftCards::view) else null }
  //  PAY-04: زمانِ باز شدنِ پنل (ساعتِ یکنواخت، نه ساعتِ دیواری)
  val opened = remember { TimeSource.Monotonic.markNow() }
  fun armed() = CashKeys.enterArmed(opened.elapsedNow().inWholeMilliseconds)
  fun enterOnCash() { if (state.cash.isBlank()) state.fillExact(total, customerId) else onSubmit() }
  //  PAY-03: Shift+رقم پیش از کادر می‌رسد، پس «!@#…» در کادر نوشته نمی‌شود
  val noteKeys = Modifier.onPreviewKeyEvent { e ->
    val hit = NOTE_KEYS.firstOrNull { e.matches(it.first) } ?: return@onPreviewKeyEvent false
    state.addNote(hit.second)
    true
  }

  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedTextField(
      value = state.cash,
      onValueChange = { state.cash = numericInput(it) },
      label = { Text(StrPos.cashReceived) },
      supportingText = { Text(StrPos.enterExactHint) },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { if (armed()) enterOnCash() }),
      modifier = Modifier.weight(1f).focusRequester(cashFocus).then(noteKeys).onPreviewKeyEvent { e ->
        when {
          e.down(Key.Enter, Key.NumPadEnter) -> { if (armed()) enterOnCash(); true }
          e.down(Key.PageDown) -> { addRow(); true }
          else -> false
        }
      },
    )
    OutlinedButton(
      onClick = { state.fillExact(total, customerId); runCatching { cashFocus.requestFocus() } },
      modifier = Modifier.heightIn(min = maxOf(target, 44.dp)),
    ) { Text(StrPos.exactCash) }
  }

  //  PAY-03: دکمه‌های اسکناس — هر لمس یک اسکناس به نقدِ دریافتی
  Row(
    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    CashKeys.NOTES.forEach { note ->
      OutlinedButton(
        onClick = { state.addNote(note) },
        modifier = Modifier.heightIn(min = maxOf(target, 44.dp)),
      ) { Text(money(PayFlow.major(note))) }
    }
  }
  if (Platform.DESKTOP) Text(StrPos.notesKeysHint, style = MaterialTheme.typography.labelSmall, color = Shop.colors.muted)
  //  PAY-10: ارزِ نقد فقط با جدولِ نرخِ روشنِ دکان (`state.fxRates`؛ خالی ⇒ همان پنل) — همان `FxTillFlow` ِ گوشی
  FxTenderBox(state, bad = preview is PayFlow.Outcome.Bad && preview.problem.method == ir.vil3ntec.tohid.core.pay.Pay.FX) { if (armed()) onSubmit() }

  state.rows.forEachIndexed { i, row ->
    val bad = preview is PayFlow.Outcome.Bad && preview.problem.index == i
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      MethodPicker(row.method, state.methods(), target, Modifier.weight(1.2f)) { m -> state.rows[i] = row.copy(method = m) }
      val keys = noteKeys.onPreviewKeyEvent { e ->
        when {
          e.down(Key.PageDown) -> { state.cycle(i, 1); true }
          e.down(Key.PageUp) -> { state.cycle(i, -1); true }
          else -> false
        }
      }
      OutlinedTextField(
        value = row.ref,
        onValueChange = { state.rows[i] = row.copy(ref = it) },
        label = { Text(StrPos.reference) },
        singleLine = true,
        isError = bad,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { runCatching { amountFocus[i].requestFocus() } }),
        modifier = Modifier.weight(1f).focusRequester(refFocus[i]).then(keys).onPreviewKeyEvent { e ->
          if (e.down(Key.Enter, Key.NumPadEnter)) { runCatching { amountFocus[i].requestFocus() }; true } else false
        },
      )
      OutlinedTextField(
        value = row.amount,
        onValueChange = { state.rows[i] = row.copy(amount = numericInput(it)) },
        label = { Text(StrPos.amount) },
        singleLine = true,
        isError = bad,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (armed()) onSubmit() }),
        modifier = Modifier.weight(1f).focusRequester(amountFocus[i]).then(keys).onPreviewKeyEvent { e ->
          if (e.down(Key.Enter, Key.NumPadEnter)) { if (armed()) onSubmit(); true } else false
        },
      )
      IconButton(onClick = { state.rows.removeAt(i); refFocus.removeAt(i); amountFocus.removeAt(i); runCatching { cashFocus.requestFocus() } }) {
        Icon(Icons.Filled.Close, contentDescription = StrPos.removeMethod, tint = Shop.colors.muted)
      }
    }
    //  PAY-24: ماندهٔ کارت (با کدِ درست) و اعتبارِ مشتریِ همین فاکتور
    val hint = when (if (giftView != null) PayFlow.method(row.method)?.kind else null) {
      StoredPay.GIFT -> giftView?.card(GiftCard.normalize(row.ref))?.let { StrGiftCard.cardLeft(money(PayFlow.major(it.spendableMinor))) }
      StoredPay.CREDIT -> ledger?.let { StrGiftCard.creditLeft(money(PayFlow.major(GiftCards.creditOf(it, customerId)))) }
      else -> null
    }
    if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = Shop.colors.muted)
  }
  TextButton(onClick = { addRow() }) { Text(StrPos.addMethod) }

  //  خلاصه — همان عددِ هسته
  val s: Settlement? = preview.valueOrNull()
  Column(
    Modifier.fillMaxWidth().background(Shop.colors.surface2, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    //  PAY-09: ردیفِ جدای گرد (فقط سهمِ نقدی که فاکتور را می‌بندد) و «قابلِ پرداخت» با آن
    val rounding = s?.rounding ?: 0L
    if (rounding != 0L) SumRow(StrRounding.line, (if (rounding < 0) "−" else "+") + money(PayFlow.major(kotlin.math.abs(rounding))))
    SumRow(StrSale.payable, money(if (rounding != 0L) PayFlow.major(s!!.due) else total), strong = true)
    SumRow(StrSale.received, s?.let { money(PayFlow.major(it.tendered)) } ?: "—")
    SumRow(StrPos.changeCashOnly, s?.let { money(PayFlow.major(it.change)) } ?: "—")
    SumRow(
      if ((s?.toAccount ?: 0) > 0) StrPos.toAccountOf(customerName ?: StrPos.customer) else StrSale.remaining,
      s?.let { money(PayFlow.major(it.remaining)) } ?: "—",
      warn = (s?.remaining ?: 0) > 0,
    )
    if (s != null && s.payments.any { it.status == "pending" }) {
      Spacer(Modifier.height(4.dp))
      StatusPill(StrPos.nonCashPending, PillTone.AWAITING)
    }
  }
  //  PAY-24: خرج بیش از ماندهٔ کارت یا طلبِ مشتری همین‌جا دیده می‌شود (`SalesEngine.record` هم دوباره می‌سنجد)
  val storedError = if (s != null && giftView != null && ledger != null) GiftCards.problem(ledger, s, customerId)?.let(GiftCards::message) else null
  val error = when {
    preview is PayFlow.Outcome.Bad -> PayFlow.message(preview.problem)
    storedError != null -> storedError
    s != null && s.status == "short" && (s.tendered > 0 || state.rows.isNotEmpty()) -> PayFlow.message(PayFlow.Problem("SHORT", remaining = s.remaining))
    else -> null
  }
  if (error != null) {
    Spacer(Modifier.height(6.dp))
    Text(error, style = MaterialTheme.typography.labelMedium, color = Shop.colors.danger)
  }
}

@Composable
private fun SumRow(label: String, value: String, strong: Boolean = false, warn: Boolean = false) {
  Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted)
    Text(
      "$value ؋",
      style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
      fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium,
      color = if (warn) Shop.colors.warning else Shop.colors.text,
    )
  }
}

/**
 *  PAY-10 — کادرِ «ارزِ نقد» ِ پنلِ کامپیوتر (و پنجرهٔ پرداختِ قدیم): ارز با تراشه، مبلغ به همان ارز، خطِ نرخ با منبع و زمان،
 *  ارزشِ افغانیِ همان لحظه و یادداشتِ «پولِ پس افغانی». حساب همه `FxTillFlow`/هسته (هم‌شکلِ `CheckoutFxBox` ِ نسخهٔ ۳).
 */
@Composable
private fun FxTenderBox(state: PayPanelState, bad: Boolean, onEnter: () -> Unit) {
  val t = state.fxTender() ?: return
  val rate = t.rates.firstOrNull { it.currency == t.currency }
  val afn = (ir.vil3ntec.tohid.data.FxTillFlow.record(t) as? ir.vil3ntec.tohid.core.pay.PayResult.Ok)?.value?.toAmount
  val muted = Shop.colors.muted
  Column(
    Modifier.fillMaxWidth().padding(top = 8.dp).background(Shop.colors.surface2, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    Text(ir.vil3ntec.tohid.core.i18n.StrFx.tillTitle, style = MaterialTheme.typography.labelLarge, color = muted)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      t.rates.forEach { r ->
        androidx.compose.material3.FilterChip(
          selected = r.currency == t.currency,
          onClick = { state.fxCurrency = r.currency },
          label = { Text(ir.vil3ntec.tohid.data.FxTillFlow.name(r.currency)) },
        )
      }
    }
    OutlinedTextField(
      value = state.fxAmount,
      onValueChange = { state.fxAmount = numericInput(it) },
      label = { Text(ir.vil3ntec.tohid.core.i18n.StrFx.amountIn(ir.vil3ntec.tohid.data.FxTillFlow.name(t.currency))) },
      suffix = { Text(t.currency) },
      singleLine = true,
      isError = bad,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { onEnter() }),
      modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { e -> if (e.down(Key.Enter, Key.NumPadEnter)) { onEnter(); true } else false },
    )
    rate?.let { r ->
      Text(
        ir.vil3ntec.tohid.core.i18n.StrFx.rateNote(ir.vil3ntec.tohid.core.pay.FxTill.rateLine(r.rate, r.per, r.currency), r.source, ir.vil3ntec.tohid.ui.v3.sales.history.SaleTime.stamp(r.at)),
        style = MaterialTheme.typography.labelSmall, color = muted,
      )
    }
    afn?.let { Text(ir.vil3ntec.tohid.core.i18n.StrFx.afnValue(money(PayFlow.major(it))), style = MaterialTheme.typography.bodyMedium, color = Shop.colors.text) }
    Text(ir.vil3ntec.tohid.core.i18n.StrFx.changeNote, style = MaterialTheme.typography.labelSmall, color = muted)
  }
}

@Composable
internal fun MethodPicker(selected: String, methods: List<PayMethod>, target: Dp, modifier: Modifier, onPick: (String) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box(modifier) {
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = maxOf(target, 44.dp))) {
      Text(PayFlow.methodName(selected), maxLines = 1)
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      methods.forEach { m ->
        DropdownMenuItem(text = { Text(m.name) }, onClick = { onPick(m.id); open = false })
      }
    }
  }
}

/**
 *  پنلِ پرداختِ کامپیوتر (F9 با پرچم): همان `PaySplitSection` در پنجره. مشتری را صفحه
 *  پیش از F9 با F2 می‌گذارد؛ باقی‌مانده فقط با مشتری به حساب می‌رود.
 */
/** POS-41 — کلیدهای سطحِ پنلِ پرداخت (`sale.payment.*` ِ keymap.json)؛ بقیه (Enter، PageUp/Down، Shift+رقم) مالِ کادرهاست */
internal enum class PayPanelKey { BACK, CUSTOMER, TOGGLE_PRINT, NEXT_FIELD, PREV_FIELD }

/**
 *  خالص: [hit] = «این رویداد همین کار است؟»؛ F2 فقط وقتی صفحه گزینشِ مشتری را دارد ([canCustomer])؛ Alt+P
 *  (`sale.payment.togglePrint`) فقط وقتی چاپگرِ پیش‌فرض هست و صفحه کلید را می‌گیرد ([canPrint])
 */
internal fun payPanelKey(
  hit: (ir.vil3ntec.tohid.core.keymap.KeyAction) -> Boolean,
  canCustomer: Boolean,
  canPrint: Boolean = false,
): PayPanelKey? = when {
  hit(KeyMap.SALE_PAYMENT_BACK) -> PayPanelKey.BACK
  canCustomer && hit(KeyMap.SALE_PAYMENT_CUSTOMER) -> PayPanelKey.CUSTOMER
  canPrint && hit(KeyMap.SALE_PAYMENT_TOGGLE_PRINT) -> PayPanelKey.TOGGLE_PRINT
  //  Tab/Shift+Tab (`sale.payment.nextField`/`prevField`): کادر یا دکمهٔ بعدی/قبلیِ همین پنل
  hit(KeyMap.SALE_PAYMENT_NEXT_FIELD) -> PayPanelKey.NEXT_FIELD
  hit(KeyMap.SALE_PAYMENT_PREV_FIELD) -> PayPanelKey.PREV_FIELD
  else -> null
}

@Composable
fun PayPanelDialog(
  total: Double,
  customerId: String?,
  customerName: String?,
  busy: Boolean,
  target: Dp,
  onDismiss: () -> Unit,
  onConfirm: (Settlement) -> Unit,
  /** PAY-21: درگاه‌ها (حساب‌پی) برای باقی‌ماندهٔ همین پنل — فقط با پرچمِ سرور و نت دیده می‌شوند */
  gateways: GatewayHook? = null,
  /** PAY-24 — دفترِ صفحه و تنظیمِ `GiftCardPref` (کارتِ هدیه و اعتبار در روش‌ها)؛ پیش‌فرض خاموش ⇒ همان پنلِ امروز */
  ledger: ShopData? = null,
  stored: Boolean = false,
  /** PAY-09 — پلهٔ گردکردنِ نقدی (`CashRoundPref`)؛ ۰ ⇒ همان پنلِ امروز */
  cashRounding: Long = 0L,
  /** POS-41 — F2 (`sale.payment.customer`): مشتری برای باقی‌ماندهٔ قرضی؛ صفحه پنل را می‌بندد و پس از گزینش دوباره باز می‌کند. `null` ⇒ کلید هیچ */
  onCustomer: (() -> Unit)? = null,
  /** «انتخابِ مشتری (F2)» کنارِ پیامِ نسیهٔ بی مشتری (`CreditDebtor`)؛ `null` ⇒ فقط پیام */
  onPickCustomer: (() -> Unit)? = null,
  /**
   *  POS-41 — Alt+P (`sale.payment.togglePrint`): چاپِ همین فاکتور پس از ثبت (`PrintToggle.auto`)؛ `null` ⇒ چاپگرِ پیش‌فرض
   *  نیست یا صفحه نمی‌گیرد ⇒ نه دکمه، نه کلید (همان پنلِ امروز)
   */
  print: Boolean? = null,
  onTogglePrint: (() -> Unit)? = null,
  /** PAY-06 — روش‌هایی که دکان از پنل برداشته (`PayMethodsPref.off`)؛ خالی ⇒ همان پنلِ امروز */
  offMethods: Set<String> = emptySet(),
  /** PAY-10 — جدولِ نرخِ دکان فقط با تنظیمِ روشن (`FxTillPref.tillRates`)؛ خالی ⇒ بی کادرِ ارز، همان پنل */
  fxRates: List<ir.vil3ntec.tohid.core.pay.FxRate> = emptyList(),
  /** e-paymethods — کاشی‌های همهٔ روش‌های دکان (`TillMethods.tiles`) بالای پنل؛ خالی ⇒ همان پنلِ پیشین */
  tiles: List<TillMethods.Tile> = emptyList(),
  /** e-paymethods — کاشی‌ای که کنارِ سبد زده شد ⇒ با باز شدنِ پنل همان کار (یک بار) */
  initial: TillMethods.Tile? = null,
) {
  val printToggle = onTogglePrint.takeIf { print != null }
  val state = remember { PayPanelState().also { it.stored = stored; it.cashRounding = cashRounding; it.off = offMethods; it.fxRates = fxRates; it.clock = ir.vil3ntec.tohid.data.ReportBridge::nowMs } }
  val cashFocus = remember { FocusRequester() }
  LaunchedEffect(Unit) { runCatching { cashFocus.requestFocus() } }
  var error by remember { mutableStateOf<String?>(null) }
  //  e-paymethods: کاشیِ «حساب‌پی» ⇒ برگهٔ همان دکمهٔ درگاه (`CheckoutGateways.openHesab`)
  var hesabAsk by remember { mutableStateOf(0) }
  fun pick(t: TillMethods.Tile) {
    error = null
    when (t.kind) {
      TillMethods.Kind.CASH -> { state.fillExact(total, customerId); runCatching { cashFocus.requestFocus() } }
      TillMethods.Kind.CARD, TillMethods.Kind.WALLET, TillMethods.Kind.TRANSFER -> t.method?.let { state.takeMethod(it, total) }
      //  ⛔ نسیه بی مشتری ثبت نمی‌شود: گزینشِ مشتری (پنل پس از گزینش دوباره باز می‌شود، POS-41)
      TillMethods.Kind.CREDIT -> if (customerId == null) (onPickCustomer ?: onCustomer)?.invoke() else state.takeCredit()
      TillMethods.Kind.HESABPAY -> if (t.enabled && gateways != null) { state.clearCoveringCash(total); hesabAsk++ }
    }
  }
  LaunchedEffect(Unit) { initial?.let(::pick) }
  fun submit() {
    if (busy) return
    when (val r = PayFlow.checkout(state.draft(total, customerId))) {
      is PayFlow.Outcome.Ok -> {
        val bad = if (stored && ledger != null) GiftCards.problem(ledger, r.value, customerId) else null
        if (bad != null) error = GiftCards.message(bad) else onConfirm(r.value)
      }
      is PayFlow.Outcome.Bad -> error = PayFlow.message(r.problem)
    }
  }
  Dialog(onDismissRequest = onDismiss) {
    //  فوکوسِ همین پنجره (نه پنجرهٔ صندوق) — Tab/Shift+Tab
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    Surface(color = Shop.colors.surfaceSolid, shape = RoundedCornerShape(14.dp), modifier = Modifier.widthIn(max = 640.dp)) {
      Column(
        Modifier.padding(18.dp).verticalScroll(rememberScrollState()).onPreviewKeyEvent { e ->
          when (payPanelKey({ e.matches(it) }, canCustomer = onCustomer != null && !busy, canPrint = printToggle != null && !busy)) {
            PayPanelKey.BACK -> { onDismiss(); true }
            PayPanelKey.CUSTOMER -> { onCustomer?.invoke(); true }
            PayPanelKey.TOGGLE_PRINT -> { printToggle?.invoke(); true }
            PayPanelKey.NEXT_FIELD -> focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next)
            PayPanelKey.PREV_FIELD -> focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Previous)
            null -> false
          }
        },
      ) {
        Text(StrPos.payPanel, style = MaterialTheme.typography.titleMedium, color = Shop.colors.text)
        Text(
          customerName?.let { StrPos.customerRestToAccount(it) } ?: StrPos.noCustomerHint,
          style = MaterialTheme.typography.labelSmall, color = Shop.colors.muted,
        )
        Spacer(Modifier.height(10.dp))
        if (tiles.isNotEmpty()) PanelTiles(tiles, state, total, customerId, busy, target, ::pick)
        PaySplitSection(state, total, customerId, customerName, target, cashFocus, ::submit, ledger)
        if (gateways != null) CheckoutGateways(
          hook = gateways, total = total, panel = state, ledger = ledger, customerId = customerId, enabled = true, busy = busy,
          onPaid = onConfirm, modifier = Modifier.padding(top = 8.dp),
          openHesab = hesabAsk, onHesabOpened = { hesabAsk = 0 },
        )
        error?.let {
          Spacer(Modifier.height(4.dp))
          Text(it, style = MaterialTheme.typography.labelMedium, color = Shop.colors.danger)
        }
        //  ⛔ باقیِ پرداخت‌نشده بی مشتریِ موجود و فعال (`CreditDebtor`) ⇒ «ثبت» خاموش، پیام و «انتخابِ مشتری»
        val creditBlock = ledger?.let { CreditDebtor.tillBlock(it, customerId, CreditDebtor.splitOwed(PayFlow.preview(state.draft(total, customerId)).valueOrNull()), split = true) }
        CreditDebtorHint(creditBlock.takeIf { error == null }) { (onPickCustomer ?: onCustomer)?.invoke() }
        //  POS-41: برچسبِ کلید روی خودِ دکمه (`KeyAction.hint`) — همان Alt+P ِ keymap.json
        if (printToggle != null && print != null) {
          TextButton(onClick = printToggle, enabled = !busy, modifier = Modifier.heightIn(min = target)) {
            Text(StrPos.printThisInvoice(print, KeyMap.SALE_PAYMENT_TOGGLE_PRINT.hint()), color = if (print) Shop.colors.text else Shop.colors.muted)
          }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = Shop.colors.border)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text(StrPos.cancelEsc) }
          Button(onClick = { submit() }, enabled = !busy && creditBlock == null, modifier = Modifier.weight(1.6f).height(48.dp)) {
            Text(if (busy) StrSale.posting else StrPos.recordSaleEnter)
          }
        }
      }
    }
  }
}

/**
 *  e-paymethods — کاشی‌های «روشِ پرداخت» ِ پنلِ کامپیوتر (`TillMethods`): نقد، کارت (کارت‌خوان)، حساب‌پی (QR/NFC)، کیف پول،
 *  حواله، نسیه — همان کارهای کاشیِ گوشی روی همین [state]. حساب‌پیِ در انتظار ⇒ خاموش با زمانِ فعال شدن.
 */
@Composable
private fun PanelTiles(
  tiles: List<TillMethods.Tile>,
  state: PayPanelState,
  total: Double,
  customerId: String?,
  busy: Boolean,
  target: Dp,
  onPick: (TillMethods.Tile) -> Unit,
) {
  val s = PayFlow.preview(state.draft(total, customerId)).valueOrNull()
  val kinds = state.tileKinds()
  Text(ir.vil3ntec.tohid.core.i18n.StrTillPay.methodsTitle, style = MaterialTheme.typography.labelMedium, color = Shop.colors.muted)
  tiles.chunked(3).forEach { line ->
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      line.forEach { t ->
        val on = when (t.kind) {
          TillMethods.Kind.CASH -> (PayFlow.amountOf(state.cash)?.takeIf { !it.isNaN() } ?: 0.0) > 0
          TillMethods.Kind.CREDIT -> customerId != null && (s?.toAccount ?: 0L) > 0
          TillMethods.Kind.HESABPAY -> false
          else -> t.kind in kinds
        }
        androidx.compose.material3.FilterChip(
          selected = on,
          onClick = { onPick(t) },
          enabled = t.enabled && !busy,
          label = { Text(ir.vil3ntec.tohid.ui.v3.sales.checkout.tileLabel(t.kind).first, maxLines = 1) },
          leadingIcon = { Icon(ir.vil3ntec.tohid.ui.v3.sales.checkout.tileIcon(t.kind), contentDescription = null, modifier = Modifier.size(18.dp)) },
          modifier = Modifier.weight(1f).heightIn(min = maxOf(target, 40.dp)),
        )
      }
      repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
    }
  }
  tiles.firstOrNull { it.until != null }?.until?.let { until ->
    Text(
      ir.vil3ntec.tohid.core.i18n.StrTillPay.hesabPending(ir.vil3ntec.tohid.ui.v3.sales.history.SaleTime.stamp(until)),
      style = MaterialTheme.typography.labelSmall, color = Shop.colors.warning,
    )
  }
  if (TillMethods.Kind.CARD in kinds) Text(ir.vil3ntec.tohid.core.i18n.StrTillPay.cardRefHint, style = MaterialTheme.typography.labelSmall, color = Shop.colors.muted)
  Spacer(Modifier.height(8.dp))
}
