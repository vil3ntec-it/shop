package ir.vil3ntec.tohid.ui.v3.account.subscription

import ir.vil3ntec.tohid.ui.v3.V3NavRowSpec
import ir.vil3ntec.tohid.ui.v3.V3NavRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.net.ApiEndpoints
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.sync.v1.HeartbeatCache
import ir.vil3ntec.tohid.sync.v1.SoftLock
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles
import ir.vil3ntec.tohid.ui.theme.V3Status
import ir.vil3ntec.tohid.ui.theme.V3Tone
import ir.vil3ntec.tohid.ui.v3.V3Action
import ir.vil3ntec.tohid.ui.v3.V3Fab
import ir.vil3ntec.tohid.ui.v3.V3Summary
import ir.vil3ntec.tohid.ui.v3.summaryColors
import ir.vil3ntec.tohid.ui.v3.V3Divider
import ir.vil3ntec.tohid.ui.v3.V3EmptyState
import ir.vil3ntec.tohid.ui.v3.V3Message
import ir.vil3ntec.tohid.ui.v3.V3Scaffold
import ir.vil3ntec.tohid.ui.v3.V3Section
import ir.vil3ntec.tohid.ui.v3.V3Skeleton
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.account.AccountLinks
import ir.vil3ntec.tohid.ui.v3.account.AccountPaths
import ir.vil3ntec.tohid.ui.v3.account.DraftProgressBar
import ir.vil3ntec.tohid.ui.v3.rememberCountUp
import ir.vil3ntec.tohid.ui.v3.rememberV3Stagger
import ir.vil3ntec.tohid.ui.v3.v3Stagger
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** آن‌چه «اشتراکِ من» نشان می‌دهد */
internal data class SubscriptionUi(
  val signedIn: Boolean,
  val sub: JsonObject?,
  val payments: List<JsonObject> = emptyList(),
  val note: String = "",
  val busy: Boolean = false,
  val offlineUntil: Long? = null,
)

/**
 *  «اشتراکِ من»: کارتِ وارونهٔ پلن (روزِ مانده / دائمی ✓ / تمام شده، نوارِ دوره،
 *  آغاز و پایان) و «تمدید» ⇐ `subscription/plans`؛ هشدارِ هفت‌روزه و تمام‌شده با
 *  همان متن‌های امروز (هیچ داده‌ای پاک نمی‌شود)؛ تاریخچهٔ پرداخت‌های اشتراک.
 */
@Composable
internal fun SubscriptionContent(ui: SubscriptionUi, onBack: (() -> Unit)?, onRefresh: () -> Unit, onOpen: (String) -> Unit) {
  val stagger = rememberV3Stagger(ui.sub != null)
  V3Scaffold(
    title = Str.mySubscription,
    onBack = onBack,
    notice = null,
    actions = if (ui.signedIn) listOf(V3Action(Icons.Outlined.Refresh, StrAccount.refreshFromServer, onClick = onRefresh)) else emptyList(),
    //  p0 (کالبدِ یکسان): کارِ اصلی — «تمدید» — دکمهٔ شناورِ همیشگیِ همهٔ صفحه‌هاست، نه دکمهٔ تمام‌پهنای بدنه
    fab = if (ui.signedIn && ui.sub != null) ({ expanded -> V3Fab(Icons.Outlined.WorkspacePremium, Str.renew, expanded, onClick = { onOpen(AccountPaths.PLANS) }) }) else null,
  ) { pad ->
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = pad.calculateBottomPadding())) {
        if (!ui.signedIn) {
          V3EmptyState(Icons.Outlined.WorkspacePremium, StrAccount.signInFirst, body = StrAccount.subSignInBody, action = StrAccount.codeSignIn, onAction = { onOpen(AccountLinks.CODE_SIGN_IN) })
          return@Column
        }
        val sub = ui.sub
        when {
          sub == null && ui.busy -> { Spacer(Modifier.height(8.dp)); V3Skeleton(rows = 3) }
          sub == null -> V3EmptyState(Icons.Outlined.CloudOff, StrAccount.nothingYet, body = ui.note.ifBlank { null }, action = StrAccount.refreshFromServer, onAction = onRefresh)
          else -> {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.v3Stagger(stagger, "hero", 0)) { HeroCard(SubscriptionModel.hero(sub)) }
            when (SubscriptionModel.notice(sub)) {
              SubscriptionModel.Notice.ENDING -> { Spacer(Modifier.height(12.dp)); V3Message(V3Tone.WARNING, SubscriptionModel.warnTitle(sub), body = StrAccount.warnBody) }
              SubscriptionModel.Notice.EXPIRED -> { Spacer(Modifier.height(12.dp)); V3Message(V3Tone.ERROR, StrAccount.bannerExpiredTitle, body = StrAccount.expiredBody) }
              SubscriptionModel.Notice.NONE -> Unit
            }
          }
        }
        ui.offlineUntil?.let {
          Spacer(Modifier.height(10.dp))
          Text(StrAccount.offlineThrough(ir.vil3ntec.tohid.displayMillis(it)), style = V3Type.footnote, color = PhoneV3.colors.inkMuted)
        }
        if (ui.note.isNotBlank() && sub != null) { Spacer(Modifier.height(10.dp)); V3Message(V3Tone.ERROR, ui.note) }
        Lines(StrAccount.payments, SubscriptionModel.payments(ui.payments), StrAccount.noPayments, Modifier.v3Stagger(stagger, "payments", 1))
        Spacer(Modifier.height(24.dp))
      }
    }
  }
}

@Composable
private fun Lines(title: String, lines: List<SubscriptionModel.Line>, empty: String, modifier: Modifier) {
  V3Section(title, modifier) {
    if (lines.isEmpty()) Text(empty, style = V3Type.callout, color = PhoneV3.colors.inkMuted, modifier = Modifier.padding(16.dp))
    lines.forEachIndexed { i, l ->
      if (i > 0) V3Divider(start = V3NavRowSpec.PAD_START_PLAIN)
      //  ۶۵r: همان نوشتهٔ ردیفِ «بیشتر» (عنوانِ ۱۶، مقدارِ کم‌رنگِ ۱۳ در پایان)
      V3NavRow(l.title.ifBlank { "—" }, icon = null, hue = null, value = l.value, chevron = false)
    }
  }
}

/**
 *  خلاصهٔ پلن — همان `V3Summary` ِ همهٔ بخش‌ها (p0: کالبدِ یکسان؛ پیش‌تر کارتِ وارونهٔ گرادیانیِ خودش): برچسب «پلن · نام»، عددِ
 *  درشت روزِ مانده (یا «دائمی ✓» / «تمام شده»)، یک خطِ کم‌رنگِ «آغاز – پایان · وضعیت» و نوارِ دوره به رنگِ وضعیت (`extra`).
 *  تاشو مثلِ هر خلاصه (`collapseKey = "subscription"`).
 */
@Composable
private fun HeroCard(h: SubscriptionModel.Hero) {
  val c = PhoneV3.colors
  val tone = PhoneV3Roles.status(c, when (h.tone) {
    SubscriptionModel.Tone.GREEN -> V3Status.DELIVERED
    SubscriptionModel.Tone.YELLOW -> V3Status.WARNING
    SubscriptionModel.Tone.RED -> V3Status.CANCELLED
    SubscriptionModel.Tone.GREY -> V3Status.INACTIVE
  }).fg
  //  روزِ مانده می‌شمارد (عددِ پایانی دقیق)
  val shown = rememberCountUp(h.days.toDouble()).toInt()
  V3Summary(
    label = StrAccount.plan + " · " + h.plan,
    value = if (h.countsDays) StrAccount.daysLeft(shown) else h.headline,
    caption = "${StrAccount.starts} ${h.starts} · ${StrAccount.ends} ${h.ends}",
    note = "${StrAccount.status}: ${h.status}",
    collapseKey = "subscription",
    //  رنگِ کاشیِ «اشتراکِ من» در «بیشتر» (زرِ گرم، `V3Modules.hueOf("myplan")`) — همان خانوادهٔ `PROMOS`؛ هر خلاصه رنگِ بخش دارد
    section = ir.vil3ntec.tohid.ui.theme.V3Section.PROMOS,
    extra = {
      Spacer(Modifier.height(10.dp))
      DraftProgressBar(h.progress, tone, summaryColors(ir.vil3ntec.tohid.ui.theme.V3Section.PROMOS).track)
    },
  )
}

/**
 *  مسیرِ `subscription`: تپشِ کش‌شده (آفلاین هم چیزی دارد)، بعد `heartbeat` و
 *  فهرستِ `/me/payments` — همان فراخوان‌های صفحهٔ پیشین. ورود با کدِ شش‌رقمی ⇐ `auth/code`.
 */
@Composable
internal fun RouteScope.SubscriptionRoute() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val cache = remember { HeartbeatCache(context) }
  //  پس از بسته شدنِ برگهٔ ورود (روی همین صفحه) دوباره سنجیده می‌شود
  val signedIn = remember(nav.current) { Backend.isReady(context) }
  var ui by remember { mutableStateOf(SubscriptionUi(signedIn = signedIn, sub = cache.read()?.get("subscription") as? JsonObject)) }

  suspend fun refresh() {
    if (!Backend.isReady(context)) { ui = ui.copy(signedIn = false); return }
    ui = ui.copy(signedIn = true, busy = true)
    Backend.codeLogin(context).heartbeat()
      .onSuccess { body ->
        cache.write(body)
        ui = ui.copy(sub = body["subscription"] as? JsonObject, note = "")
        //  قفلِ نرم از همین تپش تصمیم می‌گیرد، نه از ساعتِ گوشی
        SoftLock.refresh(context)
      }
      .onFailure { ui = ui.copy(note = it.userMessage) }
    val api = Backend.api(context)
    fun list(body: JsonObject, key: String) = (body[key] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
    runCatching { ui = ui.copy(payments = list(api.get(ApiEndpoints.Me.PAYMENTS), "payments")) }
    ui = ui.copy(busy = false)
  }

  LaunchedEffect(signedIn, ir.vil3ntec.tohid.sync.LicenseGuard.changes.intValue, ui.busy) {
    if (!signedIn) {
      ui = ui.copy(offlineUntil = null)
      return@LaunchedEffect
    }
    val state = ir.vil3ntec.tohid.sync.SyncStore(context)
    while (true) {
      val status = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        runCatching { ir.vil3ntec.tohid.sync.LicenseGuard.status(context, state) }.getOrNull()
      }
      val until = status?.takeIf { it.state == ir.vil3ntec.tohid.sync.License.State.ACTIVE }
        ?.payload?.let { minOf(it.expiresAt, it.subscriptionEndsAt) }
      val cached = cache.read()?.get("subscription") as? JsonObject
      ui = ui.copy(offlineUntil = until, sub = cached ?: ui.sub)
      if (until == null) break
      val left = until - ir.vil3ntec.tohid.sync.LicenseGuard.trustedNow(state)
      kotlinx.coroutines.delay(left.coerceIn(1L, 60_000L))
    }
  }
  LaunchedEffect(signedIn) { refresh() }
  SubscriptionContent(
    ui,
    onBack = backOrNull,
    onRefresh = { scope.launch { refresh() } },
    onOpen = { nav.open(it) },
  )
}
