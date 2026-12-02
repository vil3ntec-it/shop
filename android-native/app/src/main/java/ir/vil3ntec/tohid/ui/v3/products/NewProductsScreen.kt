package ir.vil3ntec.tohid.ui.v3.products

import ir.vil3ntec.tohid.ui.v3.v3Shake
import ir.vil3ntec.tohid.ui.v3.V3Collapse
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.i18n.StrNewProduct
import ir.vil3ntec.tohid.core.i18n.StrProductSuggest
import ir.vil3ntec.tohid.core.i18n.StrProducts
import ir.vil3ntec.tohid.data.DEFAULT_UNITS
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.data.OpeningStock
import ir.vil3ntec.tohid.data.WarehouseEngine
import ir.vil3ntec.tohid.ui.screens.Haptics
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.screens.MotionTokens
import ir.vil3ntec.tohid.ui.screens.newId
import ir.vil3ntec.tohid.ui.theme.V3ButtonKind
import ir.vil3ntec.tohid.ui.theme.V3Tone
import ir.vil3ntec.tohid.ui.v3.V3Button
import ir.vil3ntec.tohid.ui.v3.V3Divider
import ir.vil3ntec.tohid.ui.v3.V3Form
import ir.vil3ntec.tohid.ui.v3.V3Section
import ir.vil3ntec.tohid.ui.v3.V3Message
import ir.vil3ntec.tohid.ui.v3.V3SuccessCheck
import ir.vil3ntec.tohid.ui.v3.V3Toasts
import ir.vil3ntec.tohid.ui.v3.rememberV3Stagger
import ir.vil3ntec.tohid.ui.v3.v3Stagger
import ir.vil3ntec.tohid.ui.v3.products.ProductFormModel.Mode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** ناوبریِ فرم‌های کالا — مسیرها را `ProductsRoutes` می‌دهد */
internal class ProductFormNav(
  val back: () -> Unit,
  /** اسکنِ بارکد برای نتیجه (`scan?for=product`) */
  val scan: (onCode: (String) -> Unit) -> Unit,
)

/** One catalog form for a single item, multiple rows, or barcode-prefilled entry. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NewProductsScreen(
  store: ShopStore,
  data: ShopData,
  toasts: V3Toasts,
  barcode: String?,
  nav: ProductFormNav,
  /** ردیف‌های آغازین (عکس‌های صفحه، ورود از فایل) — وگرنه یک ردیفِ خالی با بارکدِ مسیر */
  seed: List<ProductRowDraft>? = null,
  /** خطاها از آغاز دیده شوند (همان حالِ پس از «ذخیره») */
  showErrors: Boolean = false,
  startMore: Boolean? = null,
  onSaved: (List<String>) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val defaultUnit = remember { data.productUnits.firstOrNull { it.isNotBlank() } ?: DEFAULT_UNITS.first() }
  val initial = remember { seed?.takeIf { it.isNotEmpty() } ?: listOf(ProductRowDraft(key = 0, barcode = barcode.orEmpty(), unit = defaultUnit)) }
  var details by remember {
    mutableStateOf(initial.associate { it.key to (startMore ?: ProductFormModel.quickHasMore(it)) })
  }
  var rows by remember { mutableStateOf(initial) }
  var seq by remember { mutableIntStateOf((initial.maxOfOrNull { it.key } ?: 0) + 1) }
  var expanded by remember { mutableIntStateOf(initial.first().key) }
  var touched by remember { mutableStateOf(FormTouched(all = showErrors)) }
  var banner by remember { mutableStateOf<String?>(null) }
  var shake by remember { mutableStateOf(0 to -1) }
  var saving by remember { mutableStateOf(false) }
  var done by remember { mutableStateOf(false) }
  var errorShake by remember { mutableIntStateOf(0) }
  val stagger = rememberV3Stagger()
  val firstKeys = remember { initial.map { it.key }.toSet() }
  val views = remember { HashMap<Int, BringIntoViewRequester>() }
  val focus = remember { HashMap<String, FocusRequester>() }
  val readyCount = remember(rows) { rows.count(ProductFormModel::quickReady) }
  //  AI-06: پیشنهادِ دسته از نام و «افزودن از متن» (کلیدِ همین دستگاه؛ خاموش ⇒ همان فرمِ پیشین)
  val suggest = rememberCategorySuggest(data)
  val pasteOn = rememberPasteOn()
  var pasting by remember { mutableStateOf(false) }
  //  «امروز» ِ دکان برای نمونهٔ تاریخ، «چند روز مانده» و تاریخِ ورودِ انبار
  val today = remember { ir.vil3ntec.tohid.todayIso() }

  fun update(key: Int, change: (ProductRowDraft) -> ProductRowDraft) { rows = ProductFormModel.update(rows, key, change) }

  fun jump(key: Int) {
    expanded = key
    shake = (shake.first + 1) to key
    val row = rows.firstOrNull { it.key == key } ?: return
    val field = ProductFormModel.quickFirst(ProductFormModel.errors(row, Mode.QUICK))
    if (field != null && field in ProductFormModel.QUICK_MORE) details = details + (key to true)
    scope.launch {
      delay(MotionTokens.MEDIUM.toLong())
      views[key]?.bringIntoView()
      field?.let { runCatching { focus["$key:${it.name}"]?.requestFocus() } }
    }
  }

  fun save() {
    //  دو بار زدن پیش از بسته شدنِ فرم: نخستین ثبت بس است (دفترِ ذخیره‌نشده پایهٔ دومی نمی‌شود)
    if (saving || done) return
    when (val check = ProductFormModel.checkQuick(rows, defaultUnit)) {
      is ProductFormModel.Check.Broken -> {
        touched = touched.copy(all = true)
        banner = StrProducts.rowIncomplete(check.index + 1).takeIf { rows.size > 1 }
        jump(rows[check.index].key)
      }
      ProductFormModel.Check.Empty -> {
        touched = touched.copy(all = true)
        banner = StrProducts.needOneRow.takeIf { rows.size > 1 }
        jump(rows.first().key)
      }
      is ProductFormModel.Check.Ok -> {
        saving = true
        banner = null
        scope.launch {
          var failure: String? = null
          var ids = emptyList<String>()
          val saved = store.update(checkRole = true) { current ->
            when (val result = OpeningStock.save(current, check.rows, today, System.currentTimeMillis(), ::newId)) {
              is WarehouseEngine.Result.Failed -> {
                failure = result.message
                null
              }
              is WarehouseEngine.Result.Ok -> {
                ids = ProductsListModel.added(current, result.data)
                result.data
              }
            }
          }
          saving = false
          if (saved != true) {
            banner = failure ?: StrProducts.saveFailed
            errorShake++
            return@launch
          }
          done = true
          Haptics.success(context)
          RecentlyAdded.mark(ids)
          val stocked = check.rows.count { it.stock != null }
          val name = check.rows.singleOrNull()?.product?.name?.trim()
          toasts.show(when {
            name != null && stocked > 0 -> StrNewProduct.savedOneWithStock(name)
            name != null -> StrNewProduct.savedOne(name)
            stocked > 0 -> StrNewProduct.savedWithStock(ids.size, stocked)
            else -> StrProducts.savedMany(ids.size)
          })
          if (Motion.enabled) delay(SUCCESS_MS)
          onSaved(ids)
        }
      }
    }
  }

  BackHandler(enabled = saving) {}
  Box(Modifier.fillMaxSize()) {
    V3Form(
      title = StrProducts.newProduct,
      primary = if (rows.size == 1) StrKit.save else StrProducts.saveAll,
      onPrimary = ::save,
      onBack = nav.back.takeUnless { saving },
      primaryEnabled = !done,
      loading = saving && !done,
      summary = StrProducts.readySummary(readyCount, rows.size).takeIf { rows.size > 1 },
      dirty = rows != initial && !done,
    ) {
      V3Collapse(banner != null) {
        V3Message(V3Tone.ERROR, StrProducts.saveFailed, Modifier.padding(top = 12.dp).v3Shake(errorShake.takeIf { it > 0 }), body = banner.orEmpty())
      }
      Column {
        rows.forEachIndexed { index, row -> key(row.key) {
          val req = views.getOrPut(row.key) { BringIntoViewRequester() }
          val hooks = FieldHooks(
            onChange = { change -> update(row.key, change) },
            onBlur = { f -> touched = touched.touch(row.key, f) },
            onScan = { nav.scan { code -> update(row.key) { it.copy(barcode = code) }; Haptics.confirm(context) } },
            focus = { f -> focus.getOrPut("${row.key}:${f.name}") { FocusRequester() } },
          )
          Spacer(Modifier.height(12.dp))
          val modifier = Modifier.bringIntoViewRequester(req).v3Stagger(stagger, row.key, if (row.key in firstKeys) index else 0)
          val errors = touched.visible(
            row.key, ProductFormModel.errors(row, Mode.QUICK)
              .takeUnless { ProductFormModel.quickUntouched(row, defaultUnit) && rows.size > 1 }.orEmpty(),
          )
          val moreFields: @Composable () -> Unit = {
            val open = details[row.key] ?: ProductFormModel.quickHasMore(row)
            QuickMoreHeader(open, moreSummary(row, defaultUnit, today)) { details = details + (row.key to !open) }
            V3Collapse(open) {
              V3Divider()
              Column(Modifier.fillMaxWidth().padding(16.dp)) {
                QuickMoreFields(row, errors, data.productCategories, data.productUnits, hooks, today)
              }
            }
          }
          if (rows.size == 1) {
            Column(modifier.v3Shake(shake.first.takeIf { shake.second == row.key && it > 0 })) {
              V3Section(null, padding = PaddingValues(16.dp)) { QuickRequiredFields(row, errors, hooks, suggest) }
              V3Section(null, padding = PaddingValues(0.dp)) { moreFields() }
            }
          } else ProductRowCard(
            number = index + 1,
            row = row,
            expanded = expanded == row.key,
            ready = ProductFormModel.quickReady(row),
            canRemove = true,
            shake = if (shake.second == row.key) shake.first else 0,
            onExpand = { expanded = row.key },
            onDuplicate = {
              val copy = ProductFormModel.duplicate(row, seq++)
              rows = rows.toMutableList().also { it.add(index + 1, copy) }
              expanded = copy.key
            },
            onRemove = {
              rows = rows.filterNot { it.key == row.key }
              if (expanded == row.key) expanded = rows[(index - 1).coerceAtLeast(0)].key
              toasts.undo(StrProducts.rowRemoved) {
                rows = rows.toMutableList().also { it.add(index.coerceAtMost(it.size), row) }
                expanded = row.key
              }
            },
            modifier = modifier,
          ) {
            Spacer(Modifier.height(16.dp))
            QuickRequiredFields(row, errors, hooks, suggest)
            Spacer(Modifier.height(8.dp))
            V3Divider()
            moreFields()
          }
        } }
      }
      Spacer(Modifier.height(12.dp))
      V3Button(
        StrProducts.addRow,
        {
          val next = ProductRowDraft(key = seq++, unit = defaultUnit)
          rows = rows + next
          expanded = next.key
          scope.launch { delay(MotionTokens.MEDIUM.toLong()); views[next.key]?.bringIntoView() }
        },
        Modifier.fillMaxWidth(),
        kind = V3ButtonKind.SECONDARY,
        icon = Icons.Outlined.Add,
      )
      if (pasteOn) {
        Spacer(Modifier.height(10.dp))
        V3Button(StrProductSuggest.fromText, { pasting = true }, Modifier.fillMaxWidth(), kind = V3ButtonKind.NEUTRAL, icon = Icons.Outlined.ContentPaste)
      }
      Spacer(Modifier.height(16.dp))
    }
    V3SuccessCheck(done, Modifier.align(Alignment.Center), haptic = false)
  }
  if (pasting) {
    PasteProductsSheet(
      existing = remember(data.products) { data.products.map { it.name } },
      onDismiss = { pasting = false },
    ) { names ->
      val first = seq
      seq += names.size
      rows = ProductFormModel.withPasted(rows, names, first, defaultUnit)
      banner = null
      expanded = first
      scope.launch { delay(MotionTokens.MEDIUM.toLong()); views[first]?.bringIntoView() }
    }
  }
}

/** درنگِ تیکِ موفقیت پیش از بستنِ فرم (کیت: ۳۵۰ms + کمی دیدن) */
internal const val SUCCESS_MS = 520L
