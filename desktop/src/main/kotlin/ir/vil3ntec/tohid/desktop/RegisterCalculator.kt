package ir.vil3ntec.tohid.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrSale
import ir.vil3ntec.tohid.core.i18n.StrSalePages
import ir.vil3ntec.tohid.data.SalesEngine
import ir.vil3ntec.tohid.money
import ir.vil3ntec.tohid.qty
import ir.vil3ntec.tohid.ui.desk.*
import ir.vil3ntec.tohid.ui.screens.TillCalculation
import ir.vil3ntec.tohid.ui.screens.TillCalculator
import ir.vil3ntec.tohid.ui.screens.calculatorTitle
import ir.vil3ntec.tohid.ui.screens.isMeasured
import java.math.BigDecimal
import java.math.RoundingMode

/** Only arithmetic. Reject partial expressions, grouping separators, exponents and non-decimal input. */
internal object TillMath {
  const val LIMIT = 72
  fun evaluate(raw: String): BigDecimal? {
    if (raw.length !in 1..LIMIT) return null
    val input = buildString {
      for (c in raw.trim()) append(when (c) {
        in '۰'..'۹', in '٠'..'٩' -> c.digitToInt().digitToChar()
        '٫' -> '.'
        '×', 'x', 'X' -> '*'
        '÷' -> '/'
        '−' -> '-'
        else -> c
      })
    }
    var pos = 0
    fun peek(): Char? {
      while (input.getOrNull(pos) == ' ') pos++
      return input.getOrNull(pos)
    }
    fun number(): BigDecimal {
      val sign = peek()
      if (sign == '-' || sign == '+') pos++
      peek()
      val start = pos
      while (pos < input.length && (input[pos] in '0'..'9' || input[pos] == '.')) pos++
      val value = input.substring(start, pos).toBigDecimal()
      return if (sign == '-') -value else value
    }
    fun term(): BigDecimal {
      var value = number()
      while (true) {
        when (peek()) {
          '*' -> { pos++; value *= number() }
          '/' -> { pos++; value = value.divide(number(), 16, RoundingMode.HALF_UP) }
          else -> return value
        }
      }
    }
    return try {
      var value = term()
      while (pos < input.length) {
        when (peek()) {
          '+' -> { pos++; value += term() }
          '-' -> { pos++; value -= term() }
          else -> return null
        }
      }
      value.stripTrailingZeros().takeIf { it.toPlainString().length <= LIMIT }
    } catch (_: NumberFormatException) { null } catch (_: ArithmeticException) { null }
  }

  fun positive(value: BigDecimal?, decimals: Int): Double? =
    value?.takeIf { it.signum() > 0 && it.scale() <= decimals && it < BigDecimal("1000000000000") }?.toDouble()
}

internal object RegisterCalculator : TillCalculator {
  @Composable
  override fun Show(request: TillCalculation, room: Double, dismiss: () -> Unit, add: (Double, Double) -> Unit) {
    Body(request, room, dismiss, add)
  }

  @Composable
  override fun Inline(dismiss: () -> Unit) {
    Body(TillCalculation(), 0.0, dismiss, null)
  }

  @Composable
  private fun Body(request: TillCalculation, room: Double, dismiss: () -> Unit, add: ((Double, Double) -> Unit)?) {
    val inline = add == null
    val c = Desk.colors
    val product = request.product
    val needsPrice = product != null && request.price <= 0
    val focus = remember { FocusRequester() }
    val priceFocus = remember { FocusRequester() }
    var pricing by remember { mutableStateOf(false) }
    var expression by remember { mutableStateOf(if (request.count == 1.0) "" else request.count.toBigDecimal().stripTrailingZeros().toPlainString()) }
    var price by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    val value = remember(expression) { TillMath.evaluate(expression) }
    val rate = remember(price) { TillMath.evaluate(price) }
    val decimals = if (product == null || isMeasured(product.unit)) 3 else 0
    val amount = TillMath.positive(value, decimals)
    val unitPrice = if (needsPrice) TillMath.positive(rate, 2) else request.price
    val tooMuch = product != null && amount != null && amount > room
    val total = if (amount != null && unitPrice != null && unitPrice > 0 && unitPrice * amount < 1e12)
      SalesEngine.lineTotal(unitPrice, amount) else null
    val problem = when {
      product == null -> if (invalid) StrSale.registerExpression else null
      needsPrice && request.previous != null -> StrSale.editQtyPrice
      amount == null && expression.isNotBlank() -> StrSale.badNumber(StrSale.qty)
      tooMuch -> StrSale.registerStock
      needsPrice && price.isNotBlank() && unitPrice == null -> StrSale.badNumber(StrSale.price)
      amount != null && unitPrice != null && total == null -> StrSale.badNumber(StrSale.total)
      else -> null
    }
    val ready = product != null && problem == null && total != null
    fun submit() {
      if (ready && amount != null && unitPrice != null) add?.invoke(amount, unitPrice)
      else if (needsPrice && amount != null) priceFocus.requestFocus()
    }
    fun put(s: String) {
      if (s.length > TillMath.LIMIT) return
      invalid = false
      if (pricing) price = s else expression = s
    }
    fun equals() {
      val result = if (pricing) rate else value
      if (result != null) put(result.toPlainString()) else invalid = true
    }
    fun enter() {
      if (product == null) equals() else submit()
    }
    val unit = product?.unit.orEmpty()
    val label = if (product == null) calculatorTitle else if (unit.isBlank()) StrSale.qty else StrSalePages.qtyIn(unit)
    val priceLabel = if (unit.isBlank()) StrSale.price else StrSale.registerPrice(unit)
    val fields: @Composable () -> Unit = {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          if (product != null) Text(label, style = DeskType.label, color = c.inkSecondary)
          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            DeskTextField(expression, { if (it.endsWith('=')) equals() else if (it.length <= TillMath.LIMIT) { expression = it; invalid = false } },
              if (product == null) "0" else label, Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) pricing = false },
              focus = focus, onEnter = ::enter, onEscape = dismiss)
          }
        }
        if (product != null) Column(Modifier.weight(1f)) {
          Text(priceLabel, color = c.inkSecondary, style = DeskType.label)
          if (needsPrice) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            DeskTextField(price, { if (it.endsWith('=')) equals() else if (it.length <= TillMath.LIMIT) price = it },
              priceLabel, Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) pricing = true },
              focus = priceFocus, onEnter = ::enter, onEscape = dismiss)
          } else Box(Modifier.height(DeskSize.control), contentAlignment = Alignment.CenterStart) {
            Text(money(request.price) + " ؋", color = c.ink, style = DeskType.sectionTitle)
          }
        }
      }
      Row(Modifier.fillMaxWidth().background(c.selected, DeskRadius.controlShape).padding(if (inline) 5.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (product == null) "=" else StrSale.total, color = c.brandInk, style = DeskType.label)
        val result = if (product == null) value?.toPlainString() else total?.let { money(it) + " ؋" }
        Text(problem ?: result ?: "—", color = if (problem == null) c.brandInk else c.negative,
          style = if (problem == null && (result?.length ?: 0) < 20) DeskType.pageTitle else DeskType.bodyStrong)
      }
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          for (row in keys) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (key in row) {
              val op = key in operators
              Box(Modifier.weight(1f).heightIn(min = if (inline) 30.dp else 39.dp)
                .deskClickable(label = key, hover = if (key == "=") c.brandInk else null, rest = when { key == "=" -> c.brand; op -> c.selected; else -> c.surfaceAlt }) {
                  val input = if (pricing) price else expression
                  when (key) {
                    "C" -> put("")
                    "⌫" -> put(input.dropLast(1))
                    "=" -> equals()
                    else -> put(input + key)
                  }
                  (if (pricing) priceFocus else focus).requestFocus()
                }, contentAlignment = Alignment.Center) {
                Text(key, color = when { key == "=" -> c.onPrimary; op -> c.brandInk; else -> c.ink }, style = DeskType.sectionTitle)
              }
            }
          }
        }
      }
    }
    if (inline) {
      androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { fields() }
    } else {
      DeskDialog(
        title = product?.name ?: calculatorTitle, onDismiss = dismiss, icon = Icons.Outlined.Calculate,
        subtitle = product?.takeUnless { it.stockless == true }?.let { StrSale.stock + "  " + qty(room.coerceAtLeast(0.0)) + " " + unit },
        initialFocus = focus,
        confirm = if (product == null) null else DeskDialogAction(StrSale.addToCart, enabled = ready, shortcut = "Enter") { submit() },
        dismiss = DeskDialogAction(StrKit.close, shortcut = "Esc") { dismiss() },
      ) {
        fields()
      }
    }
  }

  private val keys = listOf("C⌫÷×", "789−", "456+", "123=").map { row -> row.map { it.toString() } } + listOf(listOf("0", "00", "."))
  private val operators = setOf("C", "⌫", "÷", "×", "−", "+")
}
