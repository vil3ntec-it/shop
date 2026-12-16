package ir.vil3ntec.tohid.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ir.vil3ntec.tohid.core.i18n.StrNav
import ir.vil3ntec.tohid.core.nav.AppMode
import ir.vil3ntec.tohid.core.nav.Need
import ir.vil3ntec.tohid.core.nav.RoutePaths
import ir.vil3ntec.tohid.data.CartStore
import ir.vil3ntec.tohid.data.ShopStore
import ir.vil3ntec.tohid.ui.components.common.NavCatalog
import ir.vil3ntec.tohid.ui.components.common.NavLayouts
import ir.vil3ntec.tohid.ui.components.common.PhoneNav
import ir.vil3ntec.tohid.ui.components.common.PhoneNavBar
import ir.vil3ntec.tohid.ui.screens.AppLockScreen
import ir.vil3ntec.tohid.ui.screens.CommandPalette
import ir.vil3ntec.tohid.ui.screens.DESK_RAIL_COMPACT
import ir.vil3ntec.tohid.ui.screens.DESK_RAIL_WIDTH
import ir.vil3ntec.tohid.ui.screens.DeliveryGate
import ir.vil3ntec.tohid.ui.screens.DeskHeader
import ir.vil3ntec.tohid.ui.screens.DeskRail
import ir.vil3ntec.tohid.ui.screens.DeskStatusBar
import ir.vil3ntec.tohid.ui.screens.DraftRecoveryPrompt
import ir.vil3ntec.tohid.ui.screens.LockSetupScreen
import ir.vil3ntec.tohid.ui.screens.PageWidth
import ir.vil3ntec.tohid.ui.screens.PhoneLinkHost
import ir.vil3ntec.tohid.ui.screens.PhotoPrefs
import ir.vil3ntec.tohid.ui.screens.RailMode
import ir.vil3ntec.tohid.ui.screens.Screen
import ir.vil3ntec.tohid.ui.screens.ShopSetupScreen
import ir.vil3ntec.tohid.ui.screens.StorefrontGate
import ir.vil3ntec.tohid.ui.screens.TohidLoadingState
import ir.vil3ntec.tohid.ui.screens.screenSize
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.LocalV3Notice
import ir.vil3ntec.tohid.ui.v3.LocalV3SystemBottom
import ir.vil3ntec.tohid.ui.v3.LocalV3Toasts
import ir.vil3ntec.tohid.ui.v3.V3SnackbarHost
import ir.vil3ntec.tohid.ui.v3.nav.ModuleFlags
import ir.vil3ntec.tohid.ui.v3.nav.ShellContext
import ir.vil3ntec.tohid.ui.v3.nav.V3Modules
import ir.vil3ntec.tohid.ui.v3.nav.V3RouteHost
import ir.vil3ntec.tohid.ui.v3.nav.ShellFrame
import ir.vil3ntec.tohid.ui.v3.nav.rememberV3Nav
import ir.vil3ntec.tohid.ui.v3.products.ProductsPaths
import ir.vil3ntec.tohid.ui.v3.rememberV3Toasts
import ir.vil3ntec.tohid.ui.v3.stock.StockPaths
import kotlinx.coroutines.launch
import ir.vil3ntec.tohid.core.i18n.Str

/**
 *  ریشهٔ برنامهٔ دکان (حالتِ «دکان») — پوسته، نه صفحه.
 *
 *  ناوبری یک پشتهٔ نوع‌دار است (`V3Nav`) و هر صفحه از فهرستِ ماژول‌ها
 *  (`V3Modules`) کشیده می‌شود (`V3RouteHost`)؛ این‌جا فقط کارهای سراسری می‌ماند:
 *  همگام‌سازی، دروازه‌ها (قفل، ساختِ دکان، پیشنهادِ رمز)، اعلان‌ها و لوکیشن،
 *  پیام‌های سراسری، منوی کناری و سربرگِ کامپیوتر، و نوارِ شناورِ پایینِ گوشی.
 *  سربرگِ آبیِ قدیم (`TohidTopBar`) روی گوشی دیگر نیست: هر صفحه `V3Scaffold`
 *  خودش را دارد و نوارهای اشتراک/به‌روزرسانی در جای `notice` ِ همان سربرگ‌اند.
 */
@Composable
fun AppRoot(
  store: ShopStore,
  theme: ir.vil3ntec.tohid.ui.theme.ThemeChoice,
  onTheme: (ir.vil3ntec.tohid.ui.theme.ThemeChoice) -> Unit,
) {
  /*
   *  OPS-07: حالتِ آموزشی ⇒ همهٔ صفحه‌ها روی دفترِ جدای آموزشی (`TrainingLedger`)، زیرِ نوارِ همیشه‌پیدا
   *  (`TrainingFrame`). شاخهٔ جدا ⇒ هر `remember` (سبد، فاکتورِ باز، فیلترها) از نو ساخته می‌شود و هیچ حالتِ
   *  صفحه‌ای میانِ دو دفتر جابه‌جا نمی‌شود. خاموش (پیش‌فرض) ⇒ همان `AppRootActive(store)` ِ امروز.
   */
  val training by ir.vil3ntec.tohid.data.TrainingLedger.store.collectAsState()
  val inTraining = training
  val businessRevision by ir.vil3ntec.tohid.data.BusinessDesks.revision.collectAsState()
  val workspaceContext = androidx.compose.ui.platform.LocalContext.current
  val workspaceUser = ir.vil3ntec.tohid.data.LedgerOwner.currentUser(workspaceContext)
  val workspaceId = ir.vil3ntec.tohid.data.LedgerOwner.currentShop(workspaceContext)
  androidx.compose.runtime.LaunchedEffect(inTraining, workspaceUser, workspaceId) {
    if (inTraining == null && workspaceUser.isNotBlank() && workspaceId.isNotBlank()) {
      while (true) {
        if (ir.vil3ntec.tohid.data.repo.Backend.isReady(workspaceContext) && ir.vil3ntec.tohid.data.repo.Backend.isOnline(workspaceContext)) {
          try { ir.vil3ntec.tohid.data.BusinessDesks.refresh(workspaceContext) }
          catch (e: kotlinx.coroutines.CancellationException) { throw e }
          catch (_: Exception) { /* Keep the last catalog while offline. */ }
        }
        kotlinx.coroutines.delay(300_000L)
      }
    }
  }
  if (inTraining == null) androidx.compose.runtime.key(businessRevision) { AppRootActive(store, theme, onTheme) }
  else ir.vil3ntec.tohid.ui.screens.TrainingFrame { AppRootActive(inTraining, theme, onTheme) }
}

@Composable
private fun AppRootActive(
  store: ShopStore,
  theme: ir.vil3ntec.tohid.ui.theme.ThemeChoice,
  onTheme: (ir.vil3ntec.tohid.ui.theme.ThemeChoice) -> Unit,
) {
  val context = LocalContext.current
  //  پرچمِ موتورِ تازهٔ موجودی (`shop.stock_v2`، پیش‌فرض خاموش) پیش از نخستین صفحه
  remember(context) { ir.vil3ntec.tohid.data.StockFlag.load(context) }; remember(context) { ir.vil3ntec.tohid.data.LayawayPref.load(context) } // POS-27: کنار گذاشتنِ کالای امانی فقط با تنظیمِ همین دستگاه
  val scope = rememberCoroutineScope()
  val data by store.data.collectAsState()
  val loaded by store.loaded.collectAsState()
  val cartStore = remember { CartStore(context) }
  val nav = rememberV3Nav(V3Modules.table, "home")
  //  OPS-06: صفحهٔ باز برای راهنمای F1 (پنجرهٔ کامپیوتر بیرونِ همین درخت است)؛ شناسهٔ راهنما همان
  //  شناسهٔ `AppNav.SHORTCUTS` است (`ScreenGuides.screenOf`: «خانه» ⇐ `dashboard`، `stock` ⇐ `warehouse`)
  LaunchedEffect(nav.current) { AppNav.screen.value = ir.vil3ntec.tohid.core.guide.ScreenGuides.screenOf(RoutePaths.base(nav.current)); AppNav.route.value = RoutePaths.base(nav.current) }
  var migration by remember { mutableStateOf<String?>(null) }

  //  «رمز را دوباره بزنید» برای هر کارِ حساس (`reauth_required`، بندِ ۲۱.۱)
  ReauthHost()
  //  شعبه درونِ یک دکان (فازِ ۲): «در کدام شعبه…» پس از ورود؛ پرچمِ خاموشِ `shop.branches` ⇒ هیچ
  ir.vil3ntec.tohid.ui.v3.branches.BranchHost(store)

  /*
   *  وضعیت دکان را در شروع و پس از هر ورود می‌پرسیم. کلید فقط با ورود عوض می‌شود
   *  تا بازترکیب، درخواست در حال اجرا را پیش از رسیدن پاسخ لغو نکند.
   */
  var shopCheckGeneration by remember { mutableIntStateOf(0) }
  var needsShop by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(shopCheckGeneration) {
    //  PAY-07 (د۱۸): آینهٔ ذخیرهٔ وضعیتِ حساب‌پی از دیسک (بی شبکه)؛ پرچمِ خاموش ⇒ خالی
    runCatching { ir.vil3ntec.tohid.data.PayMirrorAndroid.load(context) }
    if (!ir.vil3ntec.tohid.data.repo.Backend.isReady(context)) return@LaunchedEffect
    ir.vil3ntec.tohid.data.repo.Backend.shop(context).current()
      .onSuccess { state ->
        needsShop = !state.hasShop
        state.role?.let { ir.vil3ntec.tohid.data.ShopRole.remember(context, it) }
        if (state.hasShop) ir.vil3ntec.tohid.data.ShopRole.rememberPolicy(context, state.policy?.toString())
        if (state.hasShop) ir.vil3ntec.tohid.data.ShopRole.rememberShopId(context, state.shop?.id)
        //  حساب از دکانی به دکانِ دیگر رفته ⇒ دفترِ روی گوشی هم همین‌جا جابه‌جا می‌شود
        if (state.hasShop) {
          runCatching { ir.vil3ntec.tohid.data.LedgerOwner.shopChanged(context, store, state.shop?.id.orEmpty()) }
          //  گوشیِ مانده در حالِ خرابِ پیش از «یک درِ ورود» ⇒ دفترِ واقعیِ همین حساب از بایگانی (`AccountBind.healOnStart`)
          runCatching { ir.vil3ntec.tohid.data.AccountBind.healOnStart(context, store) }
        }
      }
      .onFailure { failure ->
        if ((failure as? ir.vil3ntec.tohid.core.net.ApiFailure)?.code == "no_shop") needsShop = true
        //  این حساب حالا «پیک» است (DLV-01) ⇒ حالتِ پیک
        if ((failure as? ir.vil3ntec.tohid.core.net.ApiFailure)?.code == "courier_scope") {
          ir.vil3ntec.tohid.data.ShopRole.remember(context, ir.vil3ntec.tohid.data.ShopRole.COURIER)
        }
      }
  }
  //  همگام‌سازی گفت دکان نیست ⇒ همان‌جا بپرس
  LaunchedEffect(ir.vil3ntec.tohid.sync.AutoSync.needsShop) {
    if (ir.vil3ntec.tohid.sync.AutoSync.needsShop) needsShop = true
  }

  //  قفلِ برنامه؛ و قفلِ خودکار پس از بی‌کاری (STF-05، پیش‌فرض خاموش)
  val lockStore = remember { ir.vil3ntec.tohid.data.LockStore(context) }
  var unlocked by rememberSaveable { mutableStateOf(false) }
  val lastActivity = remember { java.util.concurrent.atomic.AtomicLong(System.nanoTime() / 1_000_000) }
  LaunchedEffect(unlocked) {
    if (!unlocked) return@LaunchedEffect
    lastActivity.set(System.nanoTime() / 1_000_000)
    while (true) {
      kotlinx.coroutines.delay(15_000)
      if (ir.vil3ntec.tohid.core.perm.IdleLock.shouldLock(
          lockStore.enabled, lockStore.idleMinutes, lastActivity.get(), System.nanoTime() / 1_000_000,
        )) {
        unlocked = false
        break
      }
    }
  }

  //  یک بار: دفترِ دکان از نسخهٔ قبلی آورده می‌شود
  LaunchedEffect(Unit) {
    if (store.hasData()) return@LaunchedEffect
    val legacy = runCatching { ir.vil3ntec.tohid.data.Migration.readLegacyData(context) }.getOrNull()
    if (legacy.isNullOrBlank()) return@LaunchedEffect
    store.importJson(legacy)
      .onSuccess { migration = StrNav.migrationOk }
      .onFailure { migration = StrNav.migrationFailed }
  }

  //  همگام‌سازیِ خودکار هر بار که برنامه جلوی چشم می‌آید؛ در پس‌زمینه خاموش
  var navigationActive by remember { mutableStateOf(true) }
  LifecycleEventEffect(Lifecycle.Event.ON_START) {
    navigationActive = true
    ir.vil3ntec.tohid.data.push.DevicePush.syncSoon(context)   //  O-01: پوشِ گوشی — حداکثر هر ۱۰ دقیقه، پرچمِ دکان
    ir.vil3ntec.tohid.data.StaffDeviceKey.ensureSoon(context)   //  رازِ دستگاهِ شاگرد برای نشستِ پیش از ۲.۱۴.۵ (یک بار)
    if (loaded) {
      ir.vil3ntec.tohid.sync.AutoSync.now(context, store)
      ir.vil3ntec.tohid.sync.AutoSync.startPolling(context, store)
      ir.vil3ntec.tohid.sync.ShopNews.flush(context)
    }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
    navigationActive = false
    ir.vil3ntec.tohid.sync.AutoSync.stopPolling()
  }
  //  بخشِ «سفارش‌ها»: فقط اگر سرور برای این دکان روشن گفته، و فقط وقتی برنامه جلوی چشم است
  OrdersLive.Host(store)
  //  تخفیف‌های دکان (PRM): پیش‌فرض خاموش؛ نسخهٔ همین دستگاه برای کارِ آفلاین؛ کدها با پیش‌نویسِ سبد
  PromoLive.Host(cartStore)

  //  اگر دفتر دیرتر از ON_START آماده شد، همان‌جا شروع می‌کنیم
  LaunchedEffect(loaded) {
    if (loaded) {
      ir.vil3ntec.tohid.sync.AutoSync.now(context, store)
      ir.vil3ntec.tohid.sync.AutoSync.startPolling(context, store)
      ir.vil3ntec.tohid.sync.ShopNews.flush(context)
    }
  }

  //  یادآوریِ روزانه، خبرِ فوری و پشتیبانِ شبانه؛ اجازهٔ اعلان (اندروید ۱۳+) یک بار
  val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
  //  لوکیشنِ دکان — فقط با رضایتِ صریح (F0-07)
  val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
    if (granted.values.any { it }) scope.launch { ir.vil3ntec.tohid.sync.LocationPing.send(context) }
  }
  LaunchedEffect(Unit) {
    ir.vil3ntec.tohid.data.Reminders.schedule(context)
    ir.vil3ntec.tohid.data.Watchman.schedule(context)
    ir.vil3ntec.tohid.data.AutoBackup.schedule(context)
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
      val granted = androidx.core.content.ContextCompat.checkSelfPermission(
        context, android.Manifest.permission.POST_NOTIFICATIONS,
      ) == android.content.pm.PackageManager.PERMISSION_GRANTED
      if (!granted) runCatching { askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    }
    if (ir.vil3ntec.tohid.data.DeviceLocation.granted(context)) {
      ir.vil3ntec.tohid.sync.LocationPing.send(context)
    } else if (ir.vil3ntec.tohid.sync.LocationPing.shouldAsk(context)) {
      runCatching { askLocation.launch(ir.vil3ntec.tohid.data.DeviceLocation.PERMISSIONS) }
    }
    //  «من آمدم» — هیچ داده‌ای از دفترِ دکان نمی‌رود
    ir.vil3ntec.tohid.sync.VisitPing.send(context)
  }
  LaunchedEffect(data) {
    if (loaded) {
      ir.vil3ntec.tohid.sync.AutoSync.nudge(context, store)
      ir.vil3ntec.tohid.sync.ShopNews.checkStock(context, data)
    }
  }

  val snackbar = remember { SnackbarHostState() }
  val toasts = rememberV3Toasts(snackbar)
  LaunchedEffect(migration) { migration?.let { toasts.show(it) } }
  //  POS-13: فاکتورِ نیمه‌کارهٔ بارِ پیش — ادامه یا دور انداختن
  DraftRecoveryPrompt(cartStore, data, loaded, snackbar)
  //  HW-02/03: کشوی بی فروش (`no_sale`) و چاپِ دوباره (`reprint`) از صفِ چاپ ⇐ سابقهٔ دکان.
  //  `appendAudit` روی دفترِ همان لحظه و زیرِ قفلِ نوشتن می‌سازد (نه تصویرِ کهنهٔ `data.value`)
  //  تا فروشِ هم‌زمان گم نشود؛ پس از بارِ دفتر، و مثلِ هر نوشتنی همگام می‌شود
  LaunchedEffect(store, loaded) {
    if (loaded) ir.vil3ntec.tohid.print.PrintSpooler.attachAudit { row -> store.appendAudit(row) }
  }
  //  نوشتنی که قفلِ نرمِ پایانِ اشتراک ردش کرد ⇐ راستش گفته می‌شود، با راهِ تمدید
  LaunchedEffect(store) {
    store.blocked.collect {
      snackbar.currentSnackbarData?.dismiss()
      val r = snackbar.showSnackbar(StrNav.subscriptionBlocked, actionLabel = ir.vil3ntec.tohid.core.i18n.Str.renew, duration = SnackbarDuration.Long)
      if (r == SnackbarResult.ActionPerformed) nav.open("subscription/plans")
    }
  }
  //  دفتر روی دیسک ننشست (F0-01) ⇐ پیامِ «ثبت شد» برداشته و راستش گفته می‌شود
  LaunchedEffect(store) {
    store.diskError.collect { reason ->
      snackbar.currentSnackbarData?.dismiss()
      snackbar.showSnackbar(StrNav.diskError(reason), duration = SnackbarDuration.Long)
    }
  }

  //  SEC-01: دفترِ رمزدار باز نشد ⇐ نوشتن بسته است (`ShopStore.unreadable`)؛ پنجره با
  //  «بازسازی از سرور» و راهِ «تنظیمات ← امنیت» (بازبینیِ #331). با دفترِ ساده هرگز پیش نمی‌آید.
  val unreadable by store.unreadable.collectAsState()
  var unreadableOpen by remember { mutableStateOf(false) }
  LaunchedEffect(unreadable) { unreadableOpen = unreadable != null }
  //  پشتِ قفلِ برنامه نه: پنجره رویِ صفحهٔ قفل باز نمی‌شود
  if (unreadableOpen && unreadable != null && !(lockStore.enabled && !unlocked)) {
    ir.vil3ntec.tohid.ui.screens.UnreadableLedgerDialog(
      store = store,
      onOpenSecurity = { unreadableOpen = false; AppNav.go("settings") },
      onDismiss = { unreadableOpen = false },
      toast = { msg -> scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(msg, duration = SnackbarDuration.Long) } },
    )
  }
  //  نتیجهٔ بازیابیِ پشتیبان وقتی دفترِ رمزدار باز نمی‌شود (`ShopStore.notice`)
  LaunchedEffect(store) {
    store.notice.collect { msg ->
      snackbar.currentSnackbarData?.dismiss()
      snackbar.showSnackbar(msg, duration = SnackbarDuration.Long)
    }
  }
  //  DATA-SAFETY: دفترِ خرابی که هنگامِ باز شدن خودکار از نسخهٔ سالم برگشت (`LedgerRecovery.Guard.recovered`) — یک بار گفته می‌شود
  val recovered by store.guard.recovered.collectAsState()
  LaunchedEffect(recovered) {
    val found = recovered ?: return@LaunchedEffect
    store.guard.ack()
    snackbar.currentSnackbarData?.dismiss()
    snackbar.showSnackbar(
      ir.vil3ntec.tohid.core.i18n.StrSecurity.recoveredAuto(ir.vil3ntec.tohid.displayMillis(found.at)),
      duration = SnackbarDuration.Indefinite, withDismissAction = true,
    )
  }

  //  دروازه‌های خودکار: تا یکی باز است پیوندهای بیرونی نگه داشته می‌شوند
  val syncState = remember { ir.vil3ntec.tohid.sync.SyncStore(context) }
  var lockAsked by rememberSaveable { mutableStateOf(false) }
  val hasAccount = ir.vil3ntec.tohid.ui.screens.hasShopSession(context)
  val locked = lockStore.enabled && !unlocked
  val askLock = hasAccount && !lockStore.enabled && !lockAsked && !syncState.lockDeclined
  //  S46/STF-04: Ctrl+L ⇒ نخست قفلِ «هر کس با PIN ِ خودش» (`TillUser`)؛ آن خاموش یا بی راهِ برگشت ⇒ قفلِ برنامه
  //  همان دم، و بی رمزِ برنامه فقط راهش گفته می‌شود (`AppLockKey`)
  val lockAsk by AppNav.lockNow
  var lockSeen by rememberSaveable { mutableStateOf(AppNav.lockNow.intValue) }
  LaunchedEffect(lockAsk) {
    if (lockAsk == lockSeen) return@LaunchedEffect
    lockSeen = lockAsk
    when (AppLockKey.after(ir.vil3ntec.tohid.data.TillUser.lock(context, lockStore.enabled), lockStore.enabled)) {
      AppLockKey.Then.TILL -> ir.vil3ntec.tohid.data.TillUser.serverEnd(context)   //  STF-04: نوبتِ سرورِ صندوق هم بسته
      AppLockKey.Then.APP -> unlocked = false
      AppLockKey.Then.HINT -> toasts.show(ir.vil3ntec.tohid.core.i18n.StrTill.lockNeedsPassword, ir.vil3ntec.tohid.ui.theme.V3Tone.WARNING)
    }
  }
  val tillLocked = ir.vil3ntec.tohid.data.TillUser.locked.value
  val held = !loaded || locked || needsShop || askLock || tillLocked
  SideEffect { nav.held = held }
  if (locked) { AppLockScreen { unlocked = true }; return }
  if (tillLocked) { ir.vil3ntec.tohid.ui.components.staff.TillLockScreen(cartStore, store, lockStore.enabled); return }
  //  «دکانت کدام است؟» — فقط وقتی مطمئنیم دکانی نیست
  if (needsShop) { ShopSetupScreen(store) { needsShop = false }; return }
  //  رمزِ برنامه، یک بار، بعد از ساختنِ حساب
  if (askLock) {
    LockSetupScreen {
      lockAsked = true
      syncState.lockDeclined = true
      unlocked = true
    }
    return
  }

  //  کامپیوتر همیشه چیدمانِ کامپیوتری دارد (منوی کناری، نوارِ وضعیت) — حتی پنجرهٔ باریک
  val catalogRevision by ir.vil3ntec.tohid.data.BusinessDesks.catalogRevision.collectAsState()
  val currentShop = ir.vil3ntec.tohid.data.LedgerOwner.currentShop(context)
  val book = remember(catalogRevision, currentShop, ir.vil3ntec.tohid.data.LedgerOwner.currentUser(context), context) { ir.vil3ntec.tohid.data.BusinessDesks.cached(context) }
  if (!store.training && currentShop in book.unavailableIds) {
    ir.vil3ntec.tohid.ui.v3.account.profile.BusinessPage(store, maintenance = true) {}
    return
  }
  val wide = Platform.DESKTOP || screenSize() == Screen.WIDE
  val uiPrefs = remember { context.getSharedPreferences("tohid-ui", 0) }
  var railMode by remember { mutableStateOf(uiPrefs.getString("desk_rail", RailMode.FULL) ?: RailMode.FULL) }
  var railOverlay by remember { mutableStateOf(false) }
  fun setRail(m: String) {
    railMode = m
    railOverlay = false
    uiPrefs.edit().putString("desk_rail", m).apply()
  }
  val railRequest = AppNav.rail.value
  LaunchedEffect(railRequest) { if (railRequest != null) { setRail(railRequest); AppNav.rail.value = null } }
  /*
   *  نسخهٔ ۲ — منو در صندوق (بازبینیِ ۱۴۰۵/۰۷/۲۷): صندوق حالتِ منوی **خودش** را دارد
   *  (`desk_rail_pos`، پیش‌فرض «فقط آیکن») تا کاتالوگ جا بگیرد؛ بقیهٔ صفحه‌ها همان انتخابِ
   *  کاربر (`desk_rail`). «پنهان» در همه‌جا پنهان است.
   */
  val onSale = Platform.DESKTOP && RoutePaths.base(nav.current) == "sale"
  var posRail by remember { mutableStateOf(uiPrefs.getString("desk_rail_pos", RailMode.COMPACT) ?: RailMode.COMPACT) }
  fun setPosRail(m: String) {
    posRail = m
    railOverlay = false
    uiPrefs.edit().putString("desk_rail_pos", m).apply()
  }
  /*
   *  e-desk-d1: پنجرهٔ کامپیوترِ باریک‌تر از `DeskSize.sidebarAutoCompactBelow` ⇒ منو خودبه‌خود فقط‌آیکن (انتخابِ ذخیره‌شده
   *  دست نمی‌خورد)؛ «باز کردن» در همان پنجره منوی کامل را روی صفحه می‌آورد.
   */
  val deskNarrow = Platform.DESKTOP && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < ir.vil3ntec.tohid.ui.desk.DeskSize.sidebarAutoCompactBelow.value
  val chosenRail = if (onSale && railMode != RailMode.HIDDEN) posRail else railMode
  val shownRail = if (deskNarrow && chosenRail == RailMode.FULL) RailMode.COMPACT else chosenRail
  /** حالتِ منوی همین صفحه را عوض می‌کند (صندوق: `desk_rail_pos`؛ بقیه: `desk_rail`) */
  fun setShownRail(m: String) {
    if (deskNarrow && m == RailMode.FULL && chosenRail != RailMode.HIDDEN) { railOverlay = true; return }
    if (onSale && m != RailMode.HIDDEN) setPosRail(m) else setRail(m)
  }
  /** ☰: ثابت ⇄ آیکن (برای همین صفحه)؛ در حالتِ پنهان، منو را روی صفحه باز/بسته می‌کند */
  fun onMenuPress() {
    when (shownRail) {
      RailMode.FULL -> setShownRail(RailMode.COMPACT)
      RailMode.COMPACT -> setShownRail(RailMode.FULL)
      else -> railOverlay = !railOverlay
    }
  }

  //  نوارِ پایینِ گوشی قابلِ تنظیم است (`NavLayouts`): هر چه در نوار نشسته «تب» است
  val phoneNav = !wide
  val canManage = ir.vil3ntec.tohid.data.ShopRole.canOpenSettings(context)
  val navUser = runCatching { syncState.accountId }.getOrDefault("")
  val availability = ir.vil3ntec.tohid.ui.v3.nav.rememberSectionAvailability(
    context, hasAccount, navUser, ir.vil3ntec.tohid.data.ShopRole.shopId(context), navigationActive,
  )
  val roleAllowed = NavCatalog.allowed(canManage = canManage, ordersLive = OrdersLive.enabled)
  val navAllowed = remember(roleAllowed, availability) {
    roleAllowed.filterTo(HashSet()) { id -> NavCatalog.of(id)?.let { availability.visible(it.route) } == true }
  }
  LaunchedEffect(navUser, roleAllowed) { PhoneNav.layout.value = PhoneNav.load(context, roleAllowed) }
  LaunchedEffect(Unit) { ModuleFlags.load(context) }
  val savedLayout = PhoneNav.layout.value
  val navLayout = remember(savedLayout, navAllowed) { NavLayouts.normalize(savedLayout, navAllowed) }
  val tabRoutes = remember(navLayout) { navLayout.ids.mapNotNull { NavCatalog.of(it)?.route?.substringBefore('?') } }
  val navRoutes = remember(tabRoutes) { tabRoutes.toSet() + "home" }
  nav.wide = wide
  nav.sectionsRoot = if (phoneNav) NavCatalog.MORE else "home"
  nav.tabOrder = remember(phoneNav, tabRoutes) { if (phoneNav) listOf("home") + tabRoutes else DESK_TABS.toList() }
  nav.isTab = { base -> if (phoneNav) base in navRoutes else base in DESK_TABS }
  BackHandler(enabled = nav.canBack) { nav.back() }

  //  اشتراکی که تا ۳ روزِ دیگر تمام می‌شود ⇒ قرصِ سیاهِ «تمدیدِ اشتراک» بالای نوار (r10)
  var renewal by remember { mutableStateOf<Int?>(null) }
  val renewDays = renewal.takeIf { availability.visible("subscription") }
  LaunchedEffect(nav.current, loaded, navUser, currentShop) {
    renewal = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      runCatching { ir.vil3ntec.tohid.sync.v1.SoftLock.warnDays(context) }.getOrNull()?.takeIf { it in 0..3 }
    }
  }
  val current = nav.current
  val base = RoutePaths.normalize(current.substringBefore('?'))
  //  کارِ یک‌دستی: نوار روی هر بخشِ اصلی (`ShellFrame`)؛ برگه، صفحه‌کلید، سبدِ باز و دروازه نه
  val page = RoutePaths.normalize(nav.page.substringBefore('?'))
  val bar = ShellFrame.bar(
    phone = phoneNav, page = page, barTabs = navRoutes, sections = V3Modules.sections, gate = nav.gate != null,
    cartOpen = ir.vil3ntec.tohid.ui.components.pos.PhoneCartUi.sheetOpen.value,
    sheetOnTop = nav.current != nav.page, keyboard = ir.vil3ntec.tohid.ui.v3.nav.rememberKeyboardOpen(),
  )
  val navVisible = ShellFrame.navVisible(bar)
  val saleNavigation = !Platform.DESKTOP && availability.enabled(current) && page == ir.vil3ntec.tohid.ui.v3.sales.SalesPaths.SALE && nav.gate == null
  val darkCartEdge = saleNavigation && ir.vil3ntec.tohid.ui.components.pos.PhoneCartUi.darkEdge.value
  Platform.SaleNavigationBar(darkCartEdge, PhoneV3.colors.source.isDark)
  val saleNavigationColor = remember { ir.vil3ntec.tohid.ui.v3.sales.cart.tillCartColors().backgroundSubtle }
  val fullProfile = !Platform.DESKTOP && page == ir.vil3ntec.tohid.ui.v3.account.AccountPaths.PROFILE && nav.gate == null && availability.enabled(page)
  //  ۶۳w: دکمهٔ جست‌وجوی نوار روی این بخش ⇒ جست‌وجوی همین بخش؛ نه ⇒ ذره‌بینِ سربرگ (`LocalV3NavSearch`)
  val navSearch = ShellFrame.navSearch(phoneNav, page, navRoutes, V3Modules.sections, nav.gate != null, NavCatalog.SEARCH in navLayout.ids)
  val navReserve = PhoneNav.RESERVE + (if (renewDays != null) PhoneNav.RENEW_RESERVE else 0.dp)

  //  ویترین و میزِ تحویل: فقط وقتی سرور می‌گوید روشن است، بخششان دیده می‌شود
  val storefrontShop = ir.vil3ntec.tohid.data.ShopRole.shopId(context)
  androidx.compose.runtime.DisposableEffect(navUser, storefrontShop, hasAccount) {
    onDispose {
      StorefrontGate.config.value = null
      ir.vil3ntec.tohid.ui.v3.online.storefront.StorefrontHub.products.value = null
      ir.vil3ntec.tohid.ui.v3.online.storefront.StorefrontHub.error.value = null
    }
  }
  LaunchedEffect(navUser, storefrontShop, hasAccount, navigationActive, availability.visible("storefront")) {
    if (hasAccount && navigationActive && availability.visible("storefront")) runCatching { StorefrontGate.refresh(context) }
  }
  LaunchedEffect(Unit) { runCatching { DeliveryGate.refresh(context) } }
  LaunchedEffect(Unit) {
    ir.vil3ntec.tohid.sync.PhoneScanner.load(context)
    PhotoPrefs.load(context); ir.vil3ntec.tohid.scan.ScanPrefs.load(context) // HW-05: تنظیمِ بارکدخوان پیش از نخستین کلید
    ir.vil3ntec.tohid.data.ShopChatSync.refreshConfig(context)
  }
  //  گوشیِ جفت‌شده بارکد فرستاد ⇒ صندوق باز می‌شود و کالا به سبد می‌رود
  val phoneScan = ir.vil3ntec.tohid.sync.PhoneScanner.lastReceived.value
  LaunchedEffect(phoneScan) {
    if (!Platform.DESKTOP && phoneScan != null && base != "sale") nav.open("sale")
  }
  if (Platform.DESKTOP) {
    LaunchedEffect(Unit) {
      for (code in ir.vil3ntec.tohid.sync.PhoneScanner.inbox) {
        ir.vil3ntec.tohid.scan.ScanRouter.dispatch(code) { nav.open("sale") }
      }
    }
    //  انبار: کالای ثبت‌شده ⇐ ورودِ انبارِ همان؛ ناشناس ⇐ فرمِ کالای تازه با همین بارکد
    val stockOwner = remember { Any() }
    val latestData by rememberUpdatedState(data)
    DisposableEffect(base) {
      if (base == StockPaths.LIST) {
        ir.vil3ntec.tohid.scan.ScanRouter.register(stockOwner) { code ->
          val id = ShopStore.barcodeIndex(latestData)[code]
          nav.open(if (id != null) StockPaths.entry(product = id) else ProductsPaths.new(barcode = code))
          true
        }
      }
      onDispose { ir.vil3ntec.tohid.scan.ScanRouter.unregister(stockOwner) }
    }
  }

  //  «دستگاه‌ها»: بارکدخوانِ وصل‌شده (SPP، COM) با برنامهٔ جلوی چشم ⇒ صفحه‌ای که گوش می‌دهد، وگرنه سبدِ صندوق
  val scanBase by rememberUpdatedState(base)
  ir.vil3ntec.tohid.ui.components.devices.LiveScans { code ->
    if (!ir.vil3ntec.tohid.scan.ScanRouter.offer(code)) {
      ir.vil3ntec.tohid.ui.v3.sales.scan.SaleScan.reads.trySend(ir.vil3ntec.tohid.ui.v3.sales.scan.SaleScan.Read(code))
      if (scanBase != ir.vil3ntec.tohid.ui.v3.sales.SalesPaths.SALE) nav.open(ir.vil3ntec.tohid.ui.v3.sales.SalesPaths.SALE)
    }
  }
  //  «N اسکن در انتظار» (اسکن‌هایی که وقتِ بسته بودنِ برنامه رسیدند) — فقط پس از دروازه‌ها
  if (nav.gate == null) {
    ir.vil3ntec.tohid.ui.components.devices.PendingScansPrompt(
      data,
      open = { t ->
        nav.open(
          when (t) {
            ir.vil3ntec.tohid.core.hw.ScanTarget.COUNT -> StockPaths.COUNT
            ir.vil3ntec.tohid.core.hw.ScanTarget.RECEIVE -> StockPaths.entry()
            ir.vil3ntec.tohid.core.hw.ScanTarget.SALE -> ir.vil3ntec.tohid.ui.v3.sales.SalesPaths.SALE
          },
        )
      },
      onNewItem = { code -> nav.open(ProductsPaths.new(barcode = code)) },
    )
  }
  //  RATE-01: «ستاره بدهید» — فقط Play/بازار، فقط روی خانه با سبدِ خالی و پس از کارِ واقعی (`ui/v3/rate/RatePromptAndroid.kt`)
  if (nav.gate == null) {
    val onHome = base == "home" && !ir.vil3ntec.tohid.ui.components.pos.PhoneCartUi.sheetOpen.value
    ir.vil3ntec.tohid.ui.v3.rate.RatePromptHost(store, data, loaded, cartStore, onHome = onHome)
  }

  //  میان‌برها و پیوندهای درونی (`AppNav.go`) — نامِ قدیمی خودکار به مسیرِ امروز
  val navRequest = AppNav.request.value
  LaunchedEffect(navRequest) {
    if (navRequest != null) {
      //  پهن: بخشِ سرِ زنجیره (میان‌برِ Ctrl+…) هم‌سطح باز می‌شود، جزئیات روی پشته (AUDIT-NAV N3)
      if (wide && V3Modules.table.chain(navRequest).size <= 1) nav.openFromRail(navRequest) else nav.open(navRequest)
      AppNav.request.value = null
    }
  }
  //  پیوندِ بیرونی (اعلان، `vill3n://app/…`) — پس از دروازه‌ها باز می‌شود
  val link = ir.vil3ntec.tohid.ui.v3.modes.ModeState.pendingLink.value
  LaunchedEffect(link) {
    if (link != null && link.mode == AppMode.SHOP) {
      ir.vil3ntec.tohid.ui.v3.modes.ModeState.pendingLink.value = null
      nav.openDeep(link.path)
    }
  }

  val access = ir.vil3ntec.tohid.core.nav.Access(
    granted = buildSet {
      if (canManage) add(Need.MANAGE)
      if (ir.vil3ntec.tohid.data.ShopRole.canSeeAudit(context)) add(Need.AUDIT)
      if (OrdersLive.enabled) add(Need.ORDERS_LIVE)
      if (StorefrontGate.visible) add(Need.STOREFRONT)
      if (ir.vil3ntec.tohid.data.ShopChatSync.config.value?.enabled == true) add(Need.CHAT)
      if (DeliveryGate.visible) add(Need.DELIVERY)
    },
    flags = ModuleFlags.on.value,
    mode = AppMode.SHOP,
  )
  val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val pageBottom = ShellFrame.pageBottom(phoneNav, bar, page, navReserve, navInset)
  val shell = ShellContext(
    store = store, data = data, cart = cartStore, snackbar = snackbar, toasts = toasts,
    theme = theme, onTheme = onTheme, bottomReserve = if (fullProfile) pageBottom else navReserve, wide = wide, access = access,
    navAllowed = navAllowed,
    pinnedRoutes = if (phoneNav) navRoutes else emptySet(),
    availability = availability,
    afterSignIn = {
      shopCheckGeneration++
      ir.vil3ntec.tohid.data.push.DevicePush.syncSoon(context, force = true)
      ir.vil3ntec.tohid.sync.AutoSync.now(context, store)
    },
  )
  val title = nav.resolve(current)?.takeIf { availability.visible(current) }?.route?.title?.invoke().orEmpty().ifBlank { ir.vil3ntec.tohid.core.i18n.Str.appName }

  CompositionLocalProvider(ir.vil3ntec.tohid.ui.v3.nav.LocalSectionAvailability provides availability) {
  Box(Modifier.fillMaxSize().background(PhoneV3.colors.bg)) {
  Scaffold(
    //  STF-05: هر لمس یا کلید (بی آنکه مصرفش کند) ساعتِ بی‌کاری را صفر می‌کند
    modifier = Modifier
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            lastActivity.set(System.nanoTime() / 1_000_000)
          }
        }
      }
      .onPreviewKeyEvent { lastActivity.set(System.nanoTime() / 1_000_000); false },
    containerColor = androidx.compose.ui.graphics.Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    //  کامپیوتر: سربرگ (`DeskHeader`) درونِ ستونِ محتواست، کنارِ منوی کناریِ تمام‌قد (e-desk-d1) — پایین‌تر. گوشی سربرگ
    //  ندارد — هر صفحه `V3Scaffold` ِ خودش را دارد
    topBar = {},
    //  پیام‌ها بالای صفحه می‌آیند، سرِ راهِ هیچ‌چیز نیستند
    snackbarHost = {
      Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars), contentAlignment = Alignment.TopCenter) {
        V3SnackbarHost(snackbar)
      }
    },
    bottomBar = { if (Platform.DESKTOP) DeskStatusBar(data) },
  ) { padding ->
    Box(Modifier.padding(padding).fillMaxSize()) {
      if (!loaded) {
        //  دفتر هنوز از دیسک خوانده نشده؛ «چیزی نیست» گفتن در این لحظه دروغ است
        TohidLoadingState(rows = 5, modifier = Modifier.padding(16.dp))
        return@Box
      }
      if (wide && shownRail != RailMode.HIDDEN) {
        //  PERF-DESK: همان هشدارهای سربرگ، یک بار و بیرون از رشتهٔ صفحه (`DeskAlerts`)
        val railBoard = ir.vil3ntec.tohid.ui.screens.rememberDeskAlerts(data)
        DeskRail(
          current = V3Modules.railId(current), onPick = { nav.openFromRail(it) }, compact = shownRail == RailMode.COMPACT, mode = shownRail, onMode = ::setShownRail,
          path = current,
          badges = mapOf(
            "products" to railBoard.outOfStock.size + railBoard.lowStock.size,
            "warehouse" to railBoard.expiring.size,
            "debtors" to railBoard.debtOverdue.size,
            "orders" to OrdersLive.newCount,
          ),
        )
      }
      //  دوربینِ گوشی برای کامپیوتر — درخواست، فرستادن و استودیو
      PhoneLinkHost(store, data, snackbar)
      //  OPS-05: «چه چیزی تازه است» یک بار پس از به‌روزرسانی (نخستین اجرا هیچ) — پشتِ قفل‌ها و دروازه‌ها نه
      if (availability.enabled("whats-new")) ir.vil3ntec.tohid.ui.screens.WhatsNewOnUpdate()
      //  جست‌وجوی سریع (Ctrl+K)
      if (AppNav.palette.value) {
        CommandPalette(data, onDismiss = { AppNav.palette.value = false }) { hit ->
          AppNav.palette.value = false
          when (hit.kind) {
            "product" -> nav.open(ProductsPaths.item(hit.id))
            "debtor" -> nav.open(ir.vil3ntec.tohid.ui.v3.money.MoneyPaths.debtor(hit.id))
            else -> nav.openFromRail(hit.id)
          }
        }
      }
      if (wide && railOverlay) {
        androidx.compose.ui.window.Dialog(
          onDismissRequest = { railOverlay = false },
          properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
          Box(Modifier.fillMaxSize().clickable { railOverlay = false }) {
            Box(Modifier.align(Alignment.CenterStart).fillMaxHeight()) {
              DeskRail(
                current = V3Modules.railId(current), onPick = { nav.openFromRail(it); railOverlay = false },
                //  پنجرهٔ باریک: منوی کاملِ روی صفحه همان حالتِ «باز» است
                mode = if (deskNarrow && chosenRail == RailMode.FULL) RailMode.FULL else shownRail,
                onMode = { m -> if (deskNarrow && m == RailMode.COMPACT) railOverlay = false else setShownRail(m) },
                path = current,
              )
            }
          }
        }
      }
      val railPad = when {
        !wide -> 0.dp
        shownRail == RailMode.FULL -> if (Platform.DESKTOP) ir.vil3ntec.tohid.ui.desk.DeskSize.sidebar else DESK_RAIL_WIDTH
        shownRail == RailMode.COMPACT -> if (Platform.DESKTOP) ir.vil3ntec.tohid.ui.desk.DeskSize.sidebarCompact else DESK_RAIL_COMPACT
        else -> 0.dp
      }
      //  جای نوارِ شناور: خانه خودش زیرِ نوار می‌کشد؛ صفحهٔ بی‌نوار (صندوق) فقط نوارِ سیستم
      CompositionLocalProvider(
        LocalV3Toasts provides toasts,
        //  نوارِ سیستم را پوسته همین‌جا حساب کرده است
        LocalV3SystemBottom provides 0.dp,
        //  نوارِ «نسخهٔ پیش‌نمایش» دیگر روی هر صفحه نیست (۱۴۰۵/۰۸/۲۴) — فقط هشدارِ یک‌باره، یک بار در پوسته؛ نشانش در «درباره»
        LocalV3Notice provides { ir.vil3ntec.tohid.ui.v3.shell.ShellNotice() },
        ir.vil3ntec.tohid.ui.v3.LocalV3NavSearch provides navSearch,
      ) {
        if (Platform.DESKTOP) Column(Modifier.padding(start = railPad).fillMaxSize()) {
          //  کامپیوتر: سربرگِ همین ستون (عنوان، مسیر، جست‌وجو، کارِ اصلی)، سپس نوارِ اشتراک و نسخهٔ تازه، سپس صفحه
          val crumbs = nav.stack.entries.dropLast(1).filter { nav.resolve(it)?.route?.kind != ir.vil3ntec.tohid.ui.v3.nav.RouteKind.SHEET }
            .filter(availability::visible).takeLast(2).mapNotNull { p -> nav.resolve(p)?.route?.title?.invoke()?.takeIf { it.isNotBlank() }?.let { it to p } }
          DeskHeader(
            title = title,
            d = data,
            onBack = if (nav.canBack) ({ nav.back() }) else null,
            onMenu = { onMenuPress() },
            onSearch = { AppNav.palette.value = true },
            onOpen = { nav.open(it) },
            page = V3Modules.legacyId(current),
            menuVisible = shownRail != RailMode.HIDDEN,
            crumbs = crumbs,
            onCrumb = { target ->
              //  برگشت تا همان صفحهٔ مسیر (حداکثر به اندازهٔ پشته)
              repeat(nav.stack.entries.size) { if (nav.current != target && nav.canBack) nav.back() }
            },
          )
          CompositionLocalProvider(ir.vil3ntec.tohid.ui.v3.nav.LocalV3Nav provides nav) { PreviewBanner(); ir.vil3ntec.tohid.ui.v3.shell.ShellNotice() }
          PageWidth(Modifier.weight(1f).padding(bottom = pageBottom)) {
            CompositionLocalProvider(ir.vil3ntec.tohid.ui.v3.LocalDeskPageTitle provides title) {
              V3RouteHost(nav, shell, Modifier.fillMaxSize())
            }
          }
        } else {
          //  گوشی (e-phone-p2): نوارِ «نسخهٔ پیش‌نمایش» روی هیچ صفحه‌ای نیست؛ فقط هشدارِ یک‌باره، یک بار در پوسته
          PreviewBanner(strip = false)
          PageWidth(Modifier.padding(start = railPad, bottom = if (fullProfile) 0.dp else pageBottom), fullWidth = saleNavigation || fullProfile) {
            V3RouteHost(nav, shell, Modifier.fillMaxSize())
          }
        }
      }
      if (darkCartEdge && navInset > 0.dp) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navInset).background(saleNavigationColor))
      }
      //  نوارِ شناورِ r10 — دایرهٔ شروع، قرص، دایرهٔ پایان؛ نگه‌داشتن = ویرایشگر
      if (navVisible) PhoneNavBar(
        layout = navLayout,
        scrim = page == ShellFrame.UNDER_BAR,
        //  فعال از ریشهٔ پشته (تبی که صفحه درونش است)، نه بالای پشته (AUDIT-NAV N1)
        current = NavCatalog.of(NavCatalog.activeForStack(navLayout, nav.stack.entries, V3Modules.table::canonical) ?: NavCatalog.MORE)?.route,
        //  ۶۳w: جست‌وجو روی بخشی که فهرست دارد ⇒ جست‌وجوی همان بخش؛ وگرنه صفحهٔ جست‌وجوی کل
        onPick = { item -> if (item.id != NavCatalog.SEARCH || !ir.vil3ntec.tohid.ui.v3.V3ScopedSearch.openCurrent()) nav.open(item.route) },
        onEdit = { nav.open(ir.vil3ntec.tohid.ui.v3.settings.SettingsPaths.NAVBAR) },
        modifier = Modifier.align(Alignment.BottomCenter),
        renewDays = renewDays,
        onRenew = { nav.open("subscription/plans") },
      )
    }
  }
  }
}
}

/** تب‌های کامپیوتر (منوی کناری ریشه‌هایش را هم‌سطح باز می‌کند) */
private val DESK_TABS = setOf("home", "sale", "debtors", "products", "more")

