package ir.vil3ntec.tohid.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import ir.vil3ntec.tohid.core.net.userText
import ir.vil3ntec.tohid.core.sync.LogoutGuard
import ir.vil3ntec.tohid.data.BackupMirror
import ir.vil3ntec.tohid.data.PhotoStore
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.formatMillis
import ir.vil3ntec.tohid.plain
import ir.vil3ntec.tohid.spanText
import ir.vil3ntec.tohid.sync.AutoSync
import ir.vil3ntec.tohid.sync.License
import ir.vil3ntec.tohid.sync.LicenseGuard
import ir.vil3ntec.tohid.sync.SyncStore
import ir.vil3ntec.tohid.sync.v1.SyncV1Engine
import ir.vil3ntec.tohid.sync.v1.SyncV1Worker
import ir.vil3ntec.tohid.ui.AppNav
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Colors
import ir.vil3ntec.tohid.ui.theme.Shop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 *  پیش‌نمایشِ عکس‌های خودکار (`PhonePreview`) — حسابِ نمایشی به‌جای `SyncStore`،
 *  تا «واردشده» و «مهمان» هر دو عکس بگیرند. در برنامهٔ دستِ کاربر همیشه null است.
 */
object ProfileShot {
  val account = mutableStateOf<ProfileModel.Account?>(null)
  val plan = mutableStateOf<ProfileModel.Plan?>(null)
}

private const val ROOT = "root"
private const val EDIT = "edit"

/**
 *  «حساب من» — گوشی نسخهٔ ۳، تصویرِ مرجعِ r4 (راست)، راست‌به‌چپ.
 *
 *  زمینهٔ مه‌گرفته، عنوانِ درشت و زنگِ گرد؛ عکسِ گرد که لبهٔ پایینش زیرِ کارتِ
 *  شیشه‌ای می‌رود؛ در کارت نام و شماره، نشانِ سیاهِ نقش، سه کادرِ سفیدِ آمار از
 *  دفترِ واقعی (فاکتور، کالا، قرض‌دار) و نوارِ تیرهٔ اشتراک با دکمهٔ سفید؛ زیرش
 *  فهرستِ سفید با آیکنِ خطی و خطِ مویی. «مهمان» (وارد نشده) همان چیدمان است با
 *  دکمهٔ «ورود».
 *
 *  ── چه چیزی کجا رفت (هیچ‌چیز برداشته نشد) ─────────────────────────
 *   • ویرایشِ نام، دیدنِ ایمیلِ قفل، ثبتِ یک‌بارهٔ شماره، نامِ دکان، عکسِ حساب و
 *     مدتِ عضویت ⇐ ردیفِ «ویرایش حساب و دکان» (زیرصفحهٔ همین صفحه).
 *   • اشتراک ⇐ نوارِ تیره (`ProfileModel.banner`) و ردیفِ «اشتراک و پرداخت».
 *   • همگام‌سازی ⇐ «تنظیمات ⇐ داده‌ها ⇐ همگام‌سازی».
 *   • خروج ⇐ ردیفِ سرخِ «خروج از حساب» با همان قفلِ SYN-10.
 *  ──────────────────────────────────────────────────────────────────
 *
 *  سه قاعدهٔ حساب سرِ جایش است: **نام عوض می‌شود**؛ **ایمیل قفل است** (راهِ ورود
 *  و بازیابیِ رمز)؛ **شماره یک بار ثبت می‌شود و بعد قفل** (سرور هم جدا می‌سنجد).
 *  بی‌اینترنت هم باز می‌شود: هرچه نشان می‌دهد از حافظهٔ گوشی است و اگر آنتن بود،
 *  همان لحظه از سرور تازه می‌شود.
 */
@Composable
fun ProfileScreen(
  store: ir.vil3ntec.tohid.data.ShopStore,
  snackbar: SnackbarHostState,
  onBack: () -> Unit,
  onSignIn: () -> Unit,
  onSubscription: () -> Unit,
  /** جای نوارِ شناورِ پایین وقتی صفحه زیرِ آن کشیده می‌شود (زمینهٔ مه‌گرفته تا ته) */
  bottomReserve: Dp = 0.dp,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val state = remember { SyncStore(context) }
  val shot = ProfileShot.account.value
  val signedIn = shot?.signedIn ?: !state.accessToken.isNullOrBlank()

  var name by remember { mutableStateOf(state.accountName) }
  var email by remember { mutableStateOf(state.accountEmail) }
  var phone by remember { mutableStateOf(state.accountPhone) }
  var createdAt by remember { mutableStateOf(state.accountCreatedAt) }
  var newPhone by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  val v1 by SyncV1Engine.of(context).status.collectAsState()
  var confirmSignOut by remember { mutableStateOf(false) }
  //  SYN-10: صفِ پُر ⇒ خروج بسته؛ «خروجِ اجباری» = پشتیبانِ دیدنی + دو تأیید
  var blockSignOut by remember { mutableStateOf(false) }
  var forcedBackup by remember { mutableStateOf<String?>(null) }
  var alertsOpen by remember { mutableStateOf(false) }
  //  SEC-01: دفترِ رمزدارِ خوانده‌نشده پشتیبانِ پوشه نمی‌دهد ⇒ خروجِ اجباری با دو تأیید، بی پشتیبان
  val unreadable by store.unreadable.collectAsState()
  var forceUnreadable by remember { mutableStateOf(false) }

  /*
   *  نامِ دکان — همان‌جایی که تنظیمات هم از آن می‌خواند
   *  (`SharedPreferences("tohid")`، کلیدِ `store_name`). مالِ همین حساب است و
   *  روی سربرگِ فاکتورِ همین دکان چاپ می‌شود.
   */
  val prefs = remember { context.getSharedPreferences("tohid", android.content.Context.MODE_PRIVATE) }
  var shopName by remember { mutableStateOf(prefs.getString("store_name", "").orEmpty()) }

  //  عکسِ حساب — با هر تغییر این عدد بالا می‌رود تا نسخهٔ کش‌شده دور ریخته شود
  var avatarVersion by remember { mutableStateOf(0) }
  var pickOpen by remember { mutableStateOf(false) }

  var page by rememberSaveable { mutableStateOf(ROOT) }
  BackHandler(enabled = page != ROOT) { page = ROOT }

  fun toast(text: String) {
    scope.launch { snackbar.showSnackbar(text) }
  }

  /*
   *  تازه‌سازی از سرور — بی‌صدا. شکستش پیام ندارد: کسی که آفلاین پروفایلش را
   *  باز می‌کند نباید خطای شبکه ببیند.
   */
  LaunchedEffect(signedIn) {
    if (!signedIn || shot != null || !Backend.isReady(context)) return@LaunchedEffect
    Backend.account(context).me().onSuccess { me ->
      state.accountName = me.user.name
      state.accountEmail = me.user.email.orEmpty()
      state.accountPhone = me.user.phone.orEmpty()
      state.accountCreatedAt = me.user.createdAt
      name = me.user.name
      email = me.user.email.orEmpty()
      phone = me.user.phone.orEmpty()
      createdAt = me.user.createdAt
    }
  }

  PhotoSourceSheet(
    open = pickOpen,
    onDismiss = { pickOpen = false },
    note = ir.vil3ntec.tohid.core.i18n.StrAccount.photoLocal,
  ) { uri ->
    PhotoStore.saveAvatar(context, state.accountId.ifBlank { "local" }, uri)
      .onSuccess { avatarVersion++; toast(ir.vil3ntec.tohid.core.i18n.StrAccount.photoSaved) }
      .onFailure { toast(ir.vil3ntec.tohid.core.i18n.StrAccount.photoFailed) }
  }

  val ledger by store.data.collectAsState()
  val alerts = rememberAlerts(ledger)
  //  نقش فقط برای حسابِ واردشده معنا دارد (همان `ShopRole`ِ سدِ تنظیمات)
  val account = shot ?: ProfileModel.Account(
    signedIn = signedIn,
    name = name,
    email = email,
    phone = phone,
    role = if (signedIn) ir.vil3ntec.tohid.data.ShopRole.current(context) else "",
  )
  //  وضعیتِ اشتراک فقط برای حسابِ واردشده خوانده می‌شود
  val livePlan = if (signedIn && shot == null) rememberPlan() else null
  val plan = ProfileShot.plan.value ?: livePlan
  val canSettings = remember { ir.vil3ntec.tohid.data.ShopRole.canOpenSettings(context) }
  val accountId = state.accountId.ifBlank { "local" }

  fun signOutPressed() {
    when (LogoutGuard.decide(v1.queued, AutoSync.pendingCount)) {
      LogoutGuard.Allow -> confirmSignOut = true
      is LogoutGuard.Block -> blockSignOut = true
    }
  }

  val c = PhoneV3.colors
  Box(Modifier.fillMaxSize().frosted(c)) {
    V3Pages(page, depth = { if (it == ROOT) 0 else 1 }) { p ->
      if (p == ROOT) {
        ProfileRoot(
          store = store,
          account = account,
          shopName = shopName,
          accountId = accountId,
          avatarVersion = avatarVersion,
          stats = listOf(
            ir.vil3ntec.tohid.core.i18n.StrAccount.statInvoices to ledger.sales.size,
            ir.vil3ntec.tohid.core.i18n.Str.product to ledger.products.size,
            ir.vil3ntec.tohid.core.i18n.Str.debtor to ledger.debtors.size,
          ),
          banner = ProfileModel.banner(signedIn, plan, SUBSCRIPTION_WARN_DAYS, ::plain),
          menu = ProfileModel.menu(signedIn, canSettings),
          alerts = alerts.size,
          bottomReserve = bottomReserve,
          onBell = { alertsOpen = true },
          onAvatar = { pickOpen = true },
          onBanner = { action ->
            when (action) {
              ProfileModel.Action.SIGN_IN -> onSignIn()
              ProfileModel.Action.RENEW, ProfileModel.Action.PLANS -> onSubscription()
            }
          },
          onMenu = { item ->
            when {
              item.id == ProfileModel.EDIT -> page = EDIT
              item.id == ProfileModel.SIGN_OUT -> signOutPressed()
              item.route == "settings" -> SettingsNav.open(from = "profile")
              item.route != null -> AppNav.go(item.route)
            }
          },
        )
      } else {
        ProfileEditPage(
          accountId = accountId,
          avatarVersion = avatarVersion,
          name = name,
          onName = { name = it },
          email = email,
          phone = phone,
          newPhone = newPhone,
          onNewPhone = { newPhone = it },
          shopName = shopName,
          onShopName = {
            shopName = it
            prefs.edit().putString("store_name", it.trim()).apply()
          },
          createdAt = createdAt,
          busy = busy,
          onBack = { page = ROOT },
          onPhoto = { pickOpen = true },
          onSave = save@{
            val cleanName = name.trim()
            if (cleanName.isBlank()) {
              toast(ir.vil3ntec.tohid.core.i18n.StrAccount.nameRequired)
              return@save
            }
            //  نامِ دکان همین‌جا و همان لحظه می‌نشیند؛ روی گوشی است و اینترنت نمی‌خواهد
            prefs.edit().putString("store_name", shopName.trim()).apply()
            val claim = newPhone.trim()
            busy = true
            scope.launch {
              //  نام روی گوشی همان لحظه می‌نشیند: برنامه آفلاین هم کار می‌کند و
              //  همین نام است که در سربرگ و رسیدها دیده می‌شود
              state.accountName = cleanName
              name = cleanName

              if (!Backend.isReady(context) || !Backend.isOnline(context)) {
                busy = false
                toast(
                  if (claim.isBlank()) ir.vil3ntec.tohid.core.i18n.StrAccount.nameSavedOffline
                  else ir.vil3ntec.tohid.core.i18n.StrAccount.phoneNeedsInternet
                )
                return@launch
              }

              Backend.account(context).updateProfile(cleanName, claim.ifBlank { null })   //  خالی ⇒ دست نزن (`""` پاک می‌کند)
                .onSuccess { done ->
                  state.accountName = done.user.name
                  state.accountEmail = done.user.email.orEmpty()
                  state.accountPhone = done.user.phone.orEmpty()
                  name = done.user.name
                  email = done.user.email.orEmpty()
                  phone = done.user.phone.orEmpty()
                  newPhone = ""
                  toast(if (claim.isNotBlank()) ir.vil3ntec.tohid.core.i18n.StrAccount.phoneSaved else ir.vil3ntec.tohid.core.i18n.StrAccount.saved)
                }
                .onFailure { toast(it.userMessage) }
              busy = false
            }
          },
        )
      }
    }
  }

  /* ---------------------------- هشدارها (زنگ) ---------------------------- */
  if (alertsOpen) {
    AdaptiveSheet(onDismissRequest = { alertsOpen = false }, containerColor = c.bg) {
      Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 28.dp)) {
        Text(ir.vil3ntec.tohid.core.i18n.StrNav.shopAlerts, style = v3Text(17, FontWeight.Bold, 24), color = c.ink, modifier = Modifier.padding(start = 6.dp, bottom = 12.dp))
        if (alerts.isEmpty()) {
          EmptyNote(ir.vil3ntec.tohid.core.i18n.StrHome.alertsEmpty)
        } else {
          V3Card {
            alerts.forEach { alert ->
              //  زدنِ هشدار همان صفحه‌ای را باز می‌کند که کار در آن درست می‌شود
              V3Row(
                icon = null,
                label = alert.title,
                description = alert.detail,
                value = alert.value,
                onClick = { alertsOpen = false; AppNav.go(alert.target) },
              )
            }
          }
        }
      }
    }
  }

  /**
   *  خروج — همان راهِ برگهٔ v3 (`data/SafeSignOut`): اول همه به سرور و سنجیدنِ پاسخ؛ نگرفت ⇒ همان پنجرهٔ
   *  «هنوز همه‌چیز به سرور نرفته» و هیچ چیزی پاک نمی‌شود. اجباری (پس از دو تأیید) ⇒ صفِ نرفته به گاوصندوقِ
   *  رمزدارِ همین حساب، بعد خروج.
   */
  fun signOutNow(forced: Boolean = false) {
    busy = true
    scope.launch {
      if (!forced) {
        val verdict = runCatching { ir.vil3ntec.tohid.data.SafeSignOut.check(context, store).first }.getOrNull()
        if (verdict !is ir.vil3ntec.tohid.core.sync.SignOutSafety.Allow) {
          busy = false
          blockSignOut = true
          return@launch
        }
      } else {
        ir.vil3ntec.tohid.data.SafeSignOut.sealForAccount(context)
      }
      //  همان سه گامِ `SafeSignOut.finish` (برگهٔ v3): نشستِ سرور، توکن و نامِ حساب؛ دفتر و صف و کلیدِ همگام‌سازی می‌مانند
      runCatching { Backend.auth(context).signOut() }
      state.signOut()
      //  S1: تخفیف‌ها و کدهای این حساب در حافظه نمی‌مانند
      ir.vil3ntec.tohid.ui.PromoLive.reset(context)
      busy = false
      page = ROOT
      toast(ir.vil3ntec.tohid.core.i18n.StrAccount.signedOut)
      onBack()
    }
  }

  /*
   *  SYN-10 — داده‌ای که هنوز به سرور نرفته، خروج را می‌بندد.
   *
   *  عدد از همان صفِ واقعیِ Sync v1 است و زنده تازه می‌شود: صف که خالی شد،
   *  همین پنجره «حالا می‌توانید خارج شوید» می‌گوید. راهِ دیگر فقط «خروجِ
   *  اجباری» است: اول پشتیبانِ کامل در پوشهٔ دیدنی (`BackupMirror`)، و اگر
   *  نوشته نشد خروجی هم در کار نیست؛ بعد پرسشِ دوم.
   */
  val colors = Shop.colors
  if (blockSignOut) {
    val verdict = LogoutGuard.decide(v1.queued, AutoSync.pendingCount)
    val online = remember(v1) { Backend.isOnline(context) }
    ir.vil3ntec.tohid.ui.components.common.ShopAlertDialog(danger = true,
      onDismissRequest = { if (!busy) blockSignOut = false },
      containerColor = colors.bg,
      title = { Text(if (verdict is LogoutGuard.Block) LogoutGuard.TITLE else ir.vil3ntec.tohid.core.i18n.StrAccount.allSentTitle, color = colors.text) },
      text = {
        Column {
          Text(
            when (verdict) {
              is LogoutGuard.Block -> LogoutGuard.message(verdict.pending, online)
              LogoutGuard.Allow -> ir.vil3ntec.tohid.core.i18n.StrAccount.allSentBody
            },
            color = colors.muted,
          )
          ir.vil3ntec.tohid.ui.v3.settings.sections.SyncModel.reason(v1.lastError).takeIf { it.isNotBlank() }?.let { plain ->   //  ⛔ خطای خام نه
            Spacer(Modifier.height(8.dp))
            Text(plain, style = MaterialTheme.typography.labelMedium, color = colors.danger)
          }
          if (verdict is LogoutGuard.Block && unreadable != null) {
            //  پشتیبانِ پوشه از دفترِ خوانده‌نشده ساخته نمی‌شود؛ صف را «همین حالا همگام کن» می‌فرستد
            Spacer(Modifier.height(8.dp))
            ir.vil3ntec.tohid.ui.components.common.ShopTextButton(enabled = !busy, onClick = { blockSignOut = false; forceUnreadable = true }) {
              Text(LogoutGuard.FORCE_UNREADABLE, color = colors.danger)
            }
          } else if (verdict is LogoutGuard.Block) {
            Spacer(Modifier.height(8.dp))
            ir.vil3ntec.tohid.ui.components.common.ShopTextButton(enabled = !busy, onClick = {
              busy = true
              scope.launch {
                val written = withContext(Dispatchers.IO) { BackupMirror.write(context) }
                busy = false
                written
                  .onSuccess { forcedBackup = it.absolutePath; blockSignOut = false }
                  .onFailure { toast(it.userText(ir.vil3ntec.tohid.core.i18n.StrAccount.backupFailed)) }
              }
            }) { Text(if (busy) ir.vil3ntec.tohid.core.i18n.StrAccount.writingBackup else LogoutGuard.FORCE, color = colors.danger) }
          }
        }
      },
      confirmButton = {
        if (verdict is LogoutGuard.Block) {
          ir.vil3ntec.tohid.ui.components.common.ShopTextButton(enabled = !busy, onClick = {
            runCatching { SyncV1Worker.reconnect.userAsked(); SyncV1Worker.now(context) }
              .onSuccess { toast(ir.vil3ntec.tohid.core.i18n.StrAccount.syncStarted) }
              .onFailure { toast(it.userText(ir.vil3ntec.tohid.core.i18n.StrAccount.syncFailed)) }
          }) { Text(LogoutGuard.SYNC_NOW, color = colors.primary) }
        } else {
          ir.vil3ntec.tohid.ui.components.common.ShopTextButton(enabled = !busy, onClick = { blockSignOut = false; confirmSignOut = true }) {
            Text(ir.vil3ntec.tohid.core.i18n.StrAccount.signOutAction, color = colors.danger)
          }
        }
      },
      dismissButton = {
        ir.vil3ntec.tohid.ui.components.common.ShopTextButton(enabled = !busy, onClick = { blockSignOut = false }) { Text(LogoutGuard.STAY, color = colors.muted) }
      },
    )
  }

  if (forceUnreadable) {
    val pending = (LogoutGuard.decide(v1.queued, AutoSync.pendingCount) as? LogoutGuard.Block)?.pending ?: 0
    ir.vil3ntec.tohid.ui.components.common.ShopAlertDialog(danger = true,
      onDismissRequest = { forceUnreadable = false },
      containerColor = colors.bg,
      title = { Text(LogoutGuard.FORCE_TITLE, color = colors.text) },
      text = { Text(LogoutGuard.forceUnreadableMessage(pending), color = colors.muted) },
      confirmButton = {
        ir.vil3ntec.tohid.ui.components.common.ShopTextButton(enabled = !busy, onClick = {
          forceUnreadable = false
          //  کلیکِ «خروج بی پشتیبان» تأییدِ اول بود، این دومی است
          if (LogoutGuard.canForceUnreadable(unreadable != null, confirmations = 2)) signOutNow(forced = true)
        }) { Text(ir.vil3ntec.tohid.core.i18n.StrAccount.signOutAnyway, color = colors.danger) }
      },
      dismissButton = {
        ir.vil3ntec.tohid.ui.components.common.ShopTextButton(onClick = { forceUnreadable = false }) { Text(LogoutGuard.STAY, color = colors.muted) }
      },
    )
  }

  forcedBackup?.let { path ->
    val pending = (LogoutGuard.decide(v1.queued, AutoSync.pendingCount) as? LogoutGuard.Block)?.pending ?: 0
    ir.vil3ntec.tohid.ui.components.common.ShopAlertDialog(danger = true,
      onDismissRequest = { forcedBackup = null },
      containerColor = colors.bg,
      title = { Text(LogoutGuard.FORCE_TITLE, color = colors.text) },
      text = { Text(LogoutGuard.forceMessage(pending, path), color = colors.muted) },
      confirmButton = {
        ir.vil3ntec.tohid.ui.components.common.ShopTextButton(enabled = !busy, onClick = {
          forcedBackup = null
          //  کلیکِ «خروجِ اجباری» تأییدِ اول بود، این دومی است
          if (LogoutGuard.canForce(backupWritten = true, confirmations = 2)) signOutNow(forced = true)
        }) { Text(ir.vil3ntec.tohid.core.i18n.StrAccount.signOutAnyway, color = colors.danger) }
      },
      dismissButton = {
        ir.vil3ntec.tohid.ui.components.common.ShopTextButton(onClick = { forcedBackup = null }) { Text(LogoutGuard.STAY, color = colors.muted) }
      },
    )
  }

  if (confirmSignOut) {
    ir.vil3ntec.tohid.ui.components.common.ShopAlertDialog(danger = true,
      onDismissRequest = { confirmSignOut = false },
      containerColor = colors.bg,
      title = { Text(ir.vil3ntec.tohid.core.i18n.StrAccount.signOutTitle, color = colors.text) },
      text = {
        Text(
          ir.vil3ntec.tohid.core.i18n.StrAccount.signOutBody,
          color = colors.muted,
        )
      },
      confirmButton = {
        ir.vil3ntec.tohid.ui.components.common.ShopTextButton(enabled = !busy, onClick = {
          confirmSignOut = false
          /*
           *  خروج، واقعاً: اول به سرور می‌گوییم نشست را باطل کند و بعد گوشی را
           *  پاک می‌کنیم (`SyncStore.signOut` توکن را پاک می‌کند و بعد از آن
           *  چیزی برای فرستادن نمی‌ماند). نتیجهٔ سرور جلوی خروج را نمی‌گیرد:
           *  کسی که «خروج» زده باید خارج شود، حتی اگر نت نباشد.
           */
          //  میانِ دو کلیک چیزی ثبت شده باشد، قفل دوباره سر می‌رسد (SYN-10)
          if (LogoutGuard.decide(v1.queued, AutoSync.pendingCount) is LogoutGuard.Block) blockSignOut = true
          else signOutNow()
        }) { Text(ir.vil3ntec.tohid.core.i18n.StrAccount.signOutAction, color = colors.danger) }
      },
      dismissButton = {
        ir.vil3ntec.tohid.ui.components.common.ShopTextButton(onClick = { confirmSignOut = false }) { Text(ir.vil3ntec.tohid.core.i18n.StrAccount.stay, color = colors.muted) }
      },
    )
  }
}

/* ============================ صفحهٔ اصلی (r4) ============================ */

@Composable
private fun ProfileRoot(
  store: ir.vil3ntec.tohid.data.ShopStore,
  account: ProfileModel.Account,
  shopName: String,
  accountId: String,
  avatarVersion: Int,
  stats: List<Pair<String, Int>>,
  banner: ProfileModel.Banner,
  menu: List<ProfileModel.MenuItem>,
  alerts: Int,
  bottomReserve: Dp,
  onBell: () -> Unit,
  onAvatar: () -> Unit,
  onBanner: (ProfileModel.Action) -> Unit,
  onMenu: (ProfileModel.MenuItem) -> Unit,
) {
  var businesses by rememberSaveable { mutableStateOf(false) }
  if (businesses && account.signedIn && !store.training) {
    androidx.activity.compose.BackHandler { businesses = false }
    ir.vil3ntec.tohid.ui.v3.account.profile.BusinessPage(store) { businesses = false }
    return
  }
  val c = PhoneV3.colors
  //  کامپیوتر سربرگِ خودش را دارد؛ عنوانِ درشت و زنگ فقط در عرضِ گوشی
  val ownHeader = !ir.vil3ntec.tohid.ui.Platform.DESKTOP || screenSize() == Screen.PHONE
  Column(
    Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .windowInsetsPadding(WindowInsets.statusBars),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
      if (ownHeader) {
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            ir.vil3ntec.tohid.core.i18n.Str.myAccount,
            style = v3Text(30, FontWeight.Bold, 40),
            color = c.ink,
            modifier = Modifier.weight(1f).padding(start = 2.dp),
          )
          V3RoundButton(Icons.Outlined.Notifications, ir.vil3ntec.tohid.core.i18n.Str.alerts, size = 54.dp, iconSize = 24.dp, dot = alerts > 0, onClick = onBell)
        }
      } else Spacer(Modifier.height(24.dp))

      /*
       *  عکس و کارت: عکسِ ۱۲۸dp وسط که ۲۵dp روی لبهٔ بالای کارتِ شیشه‌ای می‌نشیند
       *  و حلقهٔ سفیدش کامل دیده می‌شود (بندِ B) — عکس بعد از کارت کشیده می‌شود.
       */
      val avatarSize = 128.dp
      val overlap = 25.dp
      Box(Modifier.fillMaxWidth().offset(y = if (ownHeader) (-12).dp else 0.dp)) {
        ProfileCard(
          account = account,
          shopName = shopName,
          stats = stats,
          banner = banner,
          onBanner = onBanner,
          modifier = Modifier.padding(top = avatarSize - overlap).zIndex(0f),
        )
        ProfileAvatar(
          accountId = accountId,
          version = avatarVersion,
          size = avatarSize,
          modifier = Modifier
            .align(Alignment.TopCenter)
            .zIndex(1f)
            .clickable(role = Role.Button, onClickLabel = ir.vil3ntec.tohid.core.i18n.StrAccount.changePhotoA11y, onClick = onAvatar),
        )
      }
      Spacer(Modifier.height(if (ownHeader) 0.dp else 12.dp))
      ProfileMenu(menu, onMenu)
      if (account.signedIn && !store.training) ir.vil3ntec.tohid.ui.v3.account.profile.BusinessSelectorRow { businesses = true }
      //  حالتِ برنامه (دکان / پیک / خرید) — فقط حالت‌هایی که این کاربر دارد
      if (!ir.vil3ntec.tohid.ui.Platform.DESKTOP) ir.vil3ntec.tohid.ui.v3.modes.ModeSwitcher()
      Spacer(Modifier.height(24.dp + bottomReserve))
    }
  }
}

/** کارتِ شیشه‌ای: نام، شماره، نقش، سه کادرِ آمار، نوارِ تیرهٔ اشتراک */
@Composable
private fun ProfileCard(
  account: ProfileModel.Account,
  shopName: String,
  stats: List<Pair<String, Int>>,
  banner: ProfileModel.Banner,
  onBanner: (ProfileModel.Action) -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = PhoneV3.colors
  val shape = RoundedCornerShape(PhoneV3.cardRadius)
  Column(
    modifier
      .fillMaxWidth()
      .shadow(18.dp, shape, clip = false, ambientColor = c.ink.copy(alpha = 0.10f), spotColor = c.ink.copy(alpha = 0.12f))
      .clip(shape)
      //  شیشه: کمی از زمینه پیداست تا کادرهای سفیدِ آمار رویش دیده شوند (r4)، با مرزِ دیدنی
      .background(c.cardGlass.copy(alpha = c.cardGlass.alpha * 0.8f))
      .border(1.dp, c.border, shape)
      .padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 24.dp),
  ) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(
          ProfileModel.displayName(account),
          style = v3Text(20, FontWeight.Bold, 28),
          color = c.ink,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val contact = ProfileModel.contact(account, shopName)
        if (contact.isNotBlank()) {
          //  شماره و ایمیل چپ‌به‌راست خوانده می‌شوند، وگرنه `+93` ته خط می‌رود
          val ltr = account.signedIn
          CompositionLocalProvider(LocalLayoutDirection provides if (ltr) LayoutDirection.Ltr else LocalLayoutDirection.current) {
            Text(
              contact,
              style = v3Text(13, FontWeight.Medium, 18),
              color = c.inkMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
      ProfileModel.badge(account)?.let { role ->
        Spacer(Modifier.width(10.dp))
        RoleBadge(role)
      }
    }
    Spacer(Modifier.height(14.dp))
    val shown = rememberAppear(60)
    Row(Modifier.fillMaxWidth().appear(shown), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      stats.forEach { (label, count) -> StatBox(label, count, Modifier.weight(1f)) }
    }
    Spacer(Modifier.height(14.dp))
    val shownBanner = rememberAppear(140)
    PlanBanner(banner, Modifier.appear(shownBanner)) { onBanner(banner.action) }
  }
}

/** نشانِ سیاهِ نقش با تاج (r4 «Premium»); در تمِ شب سفید با متنِ تیره */
@Composable
private fun RoleBadge(role: String) {
  val c = PhoneV3.colors
  val bg = c.ink
  val fg = c.card
  Row(
    Modifier
      .clip(RoundedCornerShape(percent = 50))
      .background(bg)
      .padding(start = 12.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(CrownIcon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
    Spacer(Modifier.width(6.dp))
    Text(role, style = v3Text(13, FontWeight.Bold, 18), color = fg, maxLines = 1)
  }
}

/** کادرِ سفیدِ آمار (r4): عددِ درشت و برچسبِ خاکستری */
@Composable
private fun StatBox(label: String, count: Int, modifier: Modifier = Modifier) {
  val c = PhoneV3.colors
  val shape = RoundedCornerShape(PhoneV3.groupRadius)
  Column(
    modifier
      .height(76.dp)
      .shadow(6.dp, shape, clip = false, ambientColor = c.ink.copy(alpha = 0.08f), spotColor = c.ink.copy(alpha = 0.08f))
      .clip(shape)
      //  سطحِ درونی با مرز: روز سفید روی شیشه، شب `tile` روی کارت (VILL3N §۶)
      .background(if (c.isDark) c.tile else c.card)
      .border(1.dp, c.border, shape)
      .semantics(mergeDescendants = true) {},
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text(plain(count), style = v3Text(24, FontWeight.Bold, 30), color = c.ink, maxLines = 1)
    Spacer(Modifier.height(2.dp))
    Text(label, style = v3Text(12, FontWeight.Medium, 16), color = c.inkMuted, maxLines = 1)
  }
}

/**
 *  نوارِ تیرهٔ اشتراک (r4 «Kredin Tükendi!»): شیبِ خاکستری ⇐ سیاه، ستارهٔ سفید،
 *  عنوان و زیرعنوان، و دکمهٔ قرصیِ سفید. در راست‌به‌چپ سمتِ روشن در آغاز (راست).
 */
@Composable
private fun PlanBanner(b: ProfileModel.Banner, modifier: Modifier = Modifier, onClick: () -> Unit) {
  val c = PhoneV3.colors
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  //  r4: خاکستریِ میانه در یک سر، سیاه در سرِ دیگر — شیبِ یکنواخت. سرِ روشن سقف دارد
  //  (۰٫۴۰) تا متنِ سفید و زیرعنوان روی روشن‌ترین جا هم ≥ ۴٫۵:۱ بمانند (عنوان ~۶٫۵، زیرعنوان ~۵٫۲)
  val light = lerp(c.black, c.onBlackMuted, 0.40f)
  val stops = if (rtl) listOf(c.black, lerp(c.black, light, 0.35f), light) else listOf(light, lerp(c.black, light, 0.35f), c.black)
  Row(
    modifier
      .fillMaxWidth()
      .heightIn(min = 58.dp)
      .clip(RoundedCornerShape(PhoneV3.groupRadius))
      .background(Brush.horizontalGradient(stops))
      .padding(start = 16.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Filled.Star, contentDescription = null, tint = c.onBlack, modifier = Modifier.size(22.dp))
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
      Text(b.title, style = v3Text(14, FontWeight.Bold, 20), color = c.onBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(b.subtitle, style = v3Text(11, FontWeight.Medium, 16), color = c.onBlack.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.width(8.dp))
    Box(
      Modifier
        .v3PressScale(onClick, b.button)
        .heightIn(min = 34.dp)
        .clip(RoundedCornerShape(percent = 50))
        .background(c.onBlack)
        .padding(horizontal = 16.dp, vertical = 7.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(b.button, style = v3Text(13, FontWeight.SemiBold, 18), color = c.black, maxLines = 1)
    }
  }
}

/** فهرستِ سفیدِ r4: آیکنِ خطی، نام، فلش؛ خطِ مویی میانِ ردیف‌ها */
@Composable
private fun ProfileMenu(items: List<ProfileModel.MenuItem>, onClick: (ProfileModel.MenuItem) -> Unit) {
  val c = PhoneV3.colors
  val shape = RoundedCornerShape(24.dp)
  Column(
    Modifier
      .fillMaxWidth()
      .shadow(12.dp, shape, clip = false, ambientColor = c.ink.copy(alpha = 0.08f), spotColor = c.ink.copy(alpha = 0.08f))
      .clip(shape)
      .background(c.cardGlass)
      .border(1.dp, c.border, shape),
  ) {
    items.forEachIndexed { i, item ->
      if (i > 0) V3Divider()
      V3Row(
        icon = menuIcon(item.id),
        label = item.label,
        tile = false,
        height = 64.dp,
        danger = item.danger,
        chevron = !item.danger,
        onClick = { onClick(item) },
      )
    }
  }
}

private fun menuIcon(id: String): ImageVector = when (id) {
  ProfileModel.EDIT -> Icons.Outlined.ManageAccounts
  "devices" -> Icons.Outlined.Devices
  "plan" -> Icons.Outlined.StarBorder
  "stats" -> Icons.Outlined.InsertChart
  "settings" -> Icons.Outlined.Settings
  "support" -> Icons.Outlined.SupportAgent
  else -> Icons.AutoMirrored.Outlined.Logout
}

/**
 *  عکسِ حساب در حلقهٔ سفید؛ بی‌عکس، آدمکِ خطیِ تک‌رنگ روی دایرهٔ خاکستریِ نرم
 *  (بندِ F: «عکسِ کاربر یا نشانِ تک‌رنگِ آدمک»).
 */
@Composable
private fun ProfileAvatar(accountId: String, version: Int, size: Dp, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val c = PhoneV3.colors
  var bitmap by remember(accountId, version) { mutableStateOf<android.graphics.Bitmap?>(null) }
  //  خواندن از دیسک روی نخِ پس‌زمینه — هرچه کوچک، روی نخِ اصلی صفحه را می‌خواباند
  LaunchedEffect(accountId, version) {
    bitmap = withContext(Dispatchers.IO) { PhotoStore.loadAvatar(context, accountId) }
  }
  Box(
    modifier
      .size(size)
      .shadow(10.dp, CircleShape, clip = false, ambientColor = c.ink.copy(alpha = 0.12f), spotColor = c.ink.copy(alpha = 0.12f))
      .clip(CircleShape)
      .background(c.card)
      .border(1.dp, c.border, CircleShape)
      .padding(4.dp)
      .clip(CircleShape)
      .background(Brush.linearGradient(listOf(c.tile, lerp(c.tile, c.inkMuted, 0.28f)))),
    contentAlignment = Alignment.Center,
  ) {
    val image = bitmap
    when {
      image != null -> Image(
        bitmap = image.asImageBitmap(),
        contentDescription = ir.vil3ntec.tohid.core.i18n.StrAccount.accountPhoto,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      else -> Icon(Icons.Outlined.Person, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(size * 0.46f))
    }
  }
}

/* ============================ ویرایشِ حساب و دکان ============================ */

@Composable
private fun ProfileEditPage(
  accountId: String,
  avatarVersion: Int,
  name: String,
  onName: (String) -> Unit,
  email: String,
  phone: String,
  newPhone: String,
  onNewPhone: (String) -> Unit,
  shopName: String,
  onShopName: (String) -> Unit,
  createdAt: Long,
  busy: Boolean,
  onBack: () -> Unit,
  onPhoto: () -> Unit,
  onSave: () -> Unit,
) {
  val c = PhoneV3.colors
  Column(
    Modifier
      .fillMaxSize()
      .background(c.bg)
      .windowInsetsPadding(WindowInsets.statusBars)
      .imePadding(),
  ) {
    V3Header(ir.vil3ntec.tohid.core.i18n.StrAccount.menuEdit, onBack)
    Column(
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
        /* --- عکس --- */
        Spacer(Modifier.height(8.dp))
        V3Card(padding = PaddingValues(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(accountId, avatarVersion, 64.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
              Text(ir.vil3ntec.tohid.core.i18n.StrShellPages.accountPhoto, style = v3Text(15, FontWeight.SemiBold, 22), color = c.ink)
              Text(ir.vil3ntec.tohid.core.i18n.StrShellPages.onThisPhoneOnly, style = v3Text(12, FontWeight.Medium, 17), color = c.inkMuted)
            }
            V3PillButton(ir.vil3ntec.tohid.core.i18n.StrPanelPages.change, Icons.Outlined.PhotoCamera, onPhoto)
          }
        }

        /* --- حساب --- */
        V3GroupTitle(ir.vil3ntec.tohid.core.i18n.StrAccount.groupAccount, Modifier.padding(top = 18.dp))
        V3Card(padding = PaddingValues(16.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = onName,
            label = { Text(ir.vil3ntec.tohid.core.i18n.StrAccount.fullName) },
            singleLine = true,
            colors = v3FieldColors(c),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(Modifier.height(12.dp))
          /*
           *  ایمیل — دیده می‌شود، دست نمی‌خورد. کاربری که دو ایمیل دارد باید
           *  بتواند ببیند با کدام وارد شده.
           */
          LockedRow(
            icon = Icons.Outlined.AlternateEmail,
            label = ir.vil3ntec.tohid.core.i18n.StrAccount.email,
            value = email.ifBlank { ir.vil3ntec.tohid.core.i18n.StrAccount.emailNone },
            note = if (email.isBlank()) ir.vil3ntec.tohid.core.i18n.StrAccount.emailByPhone
            else ir.vil3ntec.tohid.core.i18n.StrAccount.emailLocked,
            ltr = email.isNotBlank(),
          )
          Spacer(Modifier.height(12.dp))
          if (phone.isBlank()) {
            /*
             *  شماره ندارد — یک بار می‌شود ثبتش کرد: بازیابیِ رمز و خبرهای دکان
             *  از راهِ شماره می‌روند.
             */
            OutlinedTextField(
              value = newPhone,
              onValueChange = onNewPhone,
              label = { Text(ir.vil3ntec.tohid.core.i18n.StrShellPages.mobileOnce) },
              placeholder = { Text("07XXXXXXXX") },
              singleLine = true,
              keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
              colors = v3FieldColors(c),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(ir.vil3ntec.tohid.core.i18n.StrAccount.phoneOnceHelper, style = v3Text(12, FontWeight.Medium, 17), color = c.inkMuted)
          } else {
            LockedRow(
              icon = Icons.Outlined.Lock,
              label = ir.vil3ntec.tohid.core.i18n.StrAccount.phone,
              value = phone,
              note = ir.vil3ntec.tohid.core.i18n.StrAccount.phoneLocked,
              ltr = true,
            )
          }
          Spacer(Modifier.height(16.dp))
          V3PrimaryButton(if (busy) ir.vil3ntec.tohid.core.i18n.StrAccount.saving else ir.vil3ntec.tohid.core.i18n.StrAccount.saveChanges, enabled = !busy, onClick = onSave)
        }

        /* --- دکان --- */
        V3GroupTitle(ir.vil3ntec.tohid.core.i18n.Str.shop, Modifier.padding(top = 18.dp))
        V3Card(padding = PaddingValues(16.dp)) {
          OutlinedTextField(
            value = shopName,
            onValueChange = onShopName,
            label = { Text(ir.vil3ntec.tohid.core.i18n.StrAccount.shopName) },
            leadingIcon = { Icon(Icons.Outlined.Storefront, contentDescription = null, tint = c.icon) },
            singleLine = true,
            colors = v3FieldColors(c),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(Modifier.height(4.dp))
          Text(ir.vil3ntec.tohid.core.i18n.StrAccount.shopNameHelper, style = v3Text(12, FontWeight.Medium, 17), color = c.inkMuted)
        }

        /* --- عضویت --- */
        V3GroupTitle(ir.vil3ntec.tohid.core.i18n.StrAccount.groupMembership, Modifier.padding(top = 18.dp))
        V3Card {
          V3Row(
            icon = Icons.Outlined.Schedule,
            label = ir.vil3ntec.tohid.core.i18n.StrAccount.memberFor,
            value = if (createdAt > 0) spanText(createdAt) else "—",
            description = if (createdAt > 0) ir.vil3ntec.tohid.core.i18n.StrAccount.memberSince(formatMillis(createdAt)) else ir.vil3ntec.tohid.core.i18n.StrAccount.createdUnknown,
          )
        }
      }
    }
  }
}

@Composable
private fun v3FieldColors(c: PhoneV3Colors) = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = c.ink,
  unfocusedBorderColor = c.hairline,
  focusedLabelColor = c.ink,
  unfocusedLabelColor = c.inkMuted,
  cursorColor = c.ink,
  focusedTextColor = c.ink,
  unfocusedTextColor = c.ink,
)

/**
 *  دکمهٔ اصلی (VILL3N §۷): روز برندِ #108B81 با متنِ سفید، شب #19A985 با متنِ تیره
 *  (همان جفتِ `cart`/`onCart`)؛ غیرفعال کم‌رنگ.
 */
@Composable
internal fun V3PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
  val c = PhoneV3.colors
  val bg = if (c.isDark) c.cart else c.accent
  val fg = if (c.isDark) c.onCart else c.onAccent
  Box(
    Modifier
      .then(if (enabled) Modifier.v3PressScale(onClick, text) else Modifier)
      .fillMaxWidth()
      .height(52.dp)
      .clip(RoundedCornerShape(percent = 50))
      .background(if (enabled) bg else c.hairline),
    contentAlignment = Alignment.Center,
  ) {
    Text(text, style = v3Text(15, FontWeight.SemiBold, 22), color = if (enabled) fg else c.inkMuted)
  }
}

/** دکمهٔ قرصیِ کوچکِ خاکستری با آیکن */
@Composable
internal fun V3PillButton(text: String, icon: ImageVector?, onClick: () -> Unit) {
  val c = PhoneV3.colors
  Row(
    Modifier
      .v3PressScale(onClick, text)
      .clip(RoundedCornerShape(percent = 50))
      .background(c.bg)
      .padding(horizontal = 14.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(icon, contentDescription = null, tint = c.icon, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
    }
    Text(text, style = v3Text(13, FontWeight.SemiBold, 18), color = c.ink)
  }
}

/**
 *  وضعیتِ اشتراکِ همین حساب — مجوزِ امضاشدهٔ روی گوشی، وگرنه حرفِ سرور.
 *  تصمیم در `ProfileModel.plan` است (خالص و آزمون‌شده) و نوارِ تیرهٔ کارت از
 *  همین می‌خواند. حرفِ سرور از همان کَشی می‌آید که سربرگ می‌خواند
 *  (`SubscriptionPulse`) — وگرنه دو جا دو حرف می‌زدند.
 */
@Composable
private fun rememberPlan(): ProfileModel.Plan {
  val context = LocalContext.current
  val status = remember {
    runCatching { LicenseGuard.status(context, SyncStore(context)) }.getOrNull()
  }
  LaunchedEffect(Unit) { SubscriptionPulse.refresh(context) }

  return ProfileModel.plan(
    localActive = status?.state == License.State.ACTIVE,
    localDays = status?.daysLeft() ?: 0,
    localExpired = status?.state == License.State.EXPIRED || status?.state == License.State.GRACE,
    serverActive = SubscriptionPulse.active,
    serverDays = SubscriptionPulse.days,
    serverTrial = SubscriptionPulse.trial,
    warnDays = SUBSCRIPTION_WARN_DAYS,
  )
}

/**
 *  کادرِ خواندنی — چیزی که هست ولی عوض نمی‌شود: خاکستری و با قفل، تا کاربر
 *  ببیند «اینجا نوشته شده» و بفهمد «اینجا نوشته نمی‌شود».
 */
@Composable
private fun LockedRow(
  icon: ImageVector,
  label: String,
  value: String,
  note: String,
  ltr: Boolean,
) {
  val c = PhoneV3.colors
  Column {
    Row(
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(c.bg)
        .padding(horizontal = 14.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(icon, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(10.dp))
      Column(Modifier.weight(1f)) {
        Text(label, style = v3Text(11, FontWeight.Medium, 15), color = c.inkMuted)
        CompositionLocalProvider(LocalLayoutDirection provides if (ltr) LayoutDirection.Ltr else LocalLayoutDirection.current) {
          Text(value, style = v3Text(14, FontWeight.Medium, 20), color = c.ink, textAlign = TextAlign.Start)
        }
      }
      Icon(Icons.Outlined.Lock, contentDescription = ir.vil3ntec.tohid.core.i18n.StrAccount.notEditable, tint = c.inkMuted, modifier = Modifier.size(15.dp))
    }
    Spacer(Modifier.height(4.dp))
    Text(note, style = v3Text(11, FontWeight.Medium, 16), color = c.inkMuted)
  }
}

/** تاجِ کوچکِ نشانِ نقش (r4) — Material تاج ندارد؛ سه دندانه و پایه */
private val CrownIcon: ImageVector by lazy {
  ImageVector.Builder("Crown", 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
      moveTo(3f, 7.5f)
      lineTo(8f, 11.5f)
      lineTo(12f, 5f)
      lineTo(16f, 11.5f)
      lineTo(21f, 7.5f)
      lineTo(19.2f, 17f)
      lineTo(4.8f, 17f)
      close()
      moveTo(5f, 18.5f)
      lineTo(19f, 18.5f)
      lineTo(19f, 20.5f)
      lineTo(5f, 20.5f)
      close()
    }
  }.build()
}
