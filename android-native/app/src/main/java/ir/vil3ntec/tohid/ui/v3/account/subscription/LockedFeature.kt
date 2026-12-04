package ir.vil3ntec.tohid.ui.v3.account.subscription

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.account.DeviceCap
import ir.vil3ntec.tohid.core.support.SupportProblem
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.i18n.StrSettings
import ir.vil3ntec.tohid.ui.AppNav
import ir.vil3ntec.tohid.ui.v3.nav.V3PageFrame
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.V3Button
import ir.vil3ntec.tohid.ui.v3.V3Card
import ir.vil3ntec.tohid.ui.v3.V3EmptyState
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.art.V3ArtKind
import ir.vil3ntec.tohid.ui.v3.art.V3SceneArt
import ir.vil3ntec.tohid.ui.v3.account.AccountLinks
import ir.vil3ntec.tohid.ui.v3.account.AccountPaths
import ir.vil3ntec.tohid.ui.v3.account.support.AskSupportButton
import ir.vil3ntec.tohid.ui.v3.nav.LocalV3Nav

/**
 *  بخشِ پولیِ بسته (`VipGate`، فروش و قرض‌داران) روی کیتِ نسخهٔ ۳ — بی طلا.
 *  «حساب ندارد» و «اشتراکش تمام شده» دو کارِ بعدیِ متفاوت دارند: اولی ⇐ ساختِ حساب
 *  (`auth?mode=signup`، چون سربرگِ قدیم با کلیدِ حسابش دیگر نیست)، دومی ⇐
 *  «اشتراک و قیمت‌ها». بقیهٔ برنامه همیشه باز است و متن همین را می‌گوید.
 */
@Composable
internal fun LockedFeature(label: String, signedIn: Boolean, serverDenied: String? = null, feature: String? = null, expired: Boolean = false) {
  val nav = LocalV3Nav.current
  fun open(path: String) { nav?.open(path) ?: AppNav.go(path) }
  //  O-09: `device_limit` یعنی اشتراک هست و جای دستگاه نیست ⇒ «دستگاه‌های وصل»، نه «قیمت‌ها» (بن‌بست)
  val next = DeviceCap.lockedNext(signedIn, serverDenied)
  val icon = when (next) {
    DeviceCap.Next.SIGN_UP -> Icons.Outlined.PersonAdd
    DeviceCap.Next.DEVICES -> Icons.Outlined.Devices
    DeviceCap.Next.PLANS -> Icons.Outlined.WorkspacePremium
  }
  val title = when (next) {
    DeviceCap.Next.SIGN_UP -> StrAccount.lockedNeedAccount(label)
    DeviceCap.Next.DEVICES -> StrAccount.lockedDeviceFull(label)
    DeviceCap.Next.PLANS -> StrAccount.lockedNeedPlan(label)
  }
  val body = when (next) {
    DeviceCap.Next.SIGN_UP -> StrAccount.lockedAccountBody
    DeviceCap.Next.DEVICES -> StrAccount.lockedDeviceBody
    DeviceCap.Next.PLANS -> StrAccount.lockedPlanBody
  }
  val action = when (next) {
    DeviceCap.Next.SIGN_UP -> Str.createAccount
    DeviceCap.Next.DEVICES -> StrSettings.sessionsRow
    DeviceCap.Next.PLANS -> Str.plans
  }
  val target = when (next) {
    DeviceCap.Next.SIGN_UP -> AccountLinks.SIGN_UP
    DeviceCap.Next.DEVICES -> AccountLinks.SESSIONS
    DeviceCap.Next.PLANS -> AccountPaths.PLANS
  }
  val ask = when (next) {
    DeviceCap.Next.DEVICES -> SupportProblem.DEVICE_LIMIT
    DeviceCap.Next.PLANS -> SupportProblem.forLocked(feature, expired)
    DeviceCap.Next.SIGN_UP -> null
  }
  val support: @Composable (Modifier) -> Unit = { modifier ->
    if (ask != null) AskSupportButton(ask, modifier, facts = mapOf("screen" to "locked"), onOpen = ::open)
  }
  V3PageFrame(title = label, onBack = { if (nav?.back() != true) open("dashboard") }, scroll = false) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      val scroll = rememberScrollState()
      if (maxWidth >= 600.dp) {
        val inset = (maxHeight * .1f).coerceIn(12.dp, 64.dp)
        Column(Modifier.widthIn(max = 940.dp).fillMaxWidth().verticalScroll(scroll).padding(vertical = inset)) {
          V3Card(padding = PaddingValues(24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
              Column(Modifier.weight(1f)) {
                Text(title, style = V3Type.headline, color = PhoneV3.colors.ink)
                Spacer(Modifier.height(8.dp))
                Text(body, style = V3Type.callout, color = PhoneV3.colors.inkMuted)
                Spacer(Modifier.height(20.dp))
                V3Button(action, { open(target) }, Modifier.fillMaxWidth())
                support(Modifier.padding(top = 8.dp))
              }
              V3SceneArt(V3ArtKind.forIcon(icon), Modifier.weight(1f).aspectRatio(1.55f))
            }
          }
        }
      } else {
        Column(
          Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight).padding(vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
          V3EmptyState(icon, title, body = body, action = action, onAction = { open(target) })
          support(Modifier.widthIn(max = 320.dp).padding(horizontal = 16.dp))
        }
      }
    }
  }
}
