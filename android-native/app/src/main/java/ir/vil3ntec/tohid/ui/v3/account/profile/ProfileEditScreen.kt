package ir.vil3ntec.tohid.ui.v3.account.profile

import ir.vil3ntec.tohid.ui.desk.DeskSize
import ir.vil3ntec.tohid.ui.desk.DeskMenuRow
import ir.vil3ntec.tohid.ui.desk.DeskDivider
import ir.vil3ntec.tohid.ui.desk.DeskCard
import ir.vil3ntec.tohid.ui.desk.DeskType
import ir.vil3ntec.tohid.ui.desk.Desk
import ir.vil3ntec.tohid.ui.desk.DeskBrief
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import ir.vil3ntec.tohid.ui.desk.DeskToolbar
import ir.vil3ntec.tohid.ui.desk.DeskButton
import ir.vil3ntec.tohid.ui.desk.DeskButtonKind
import ir.vil3ntec.tohid.ui.v3.V3Hue
import ir.vil3ntec.tohid.ui.v3.V3NavRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.account.EmailClaimForm
import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.i18n.StrShellPages
import ir.vil3ntec.tohid.core.net.ApiFailure
import ir.vil3ntec.tohid.data.PhotoStore
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.sync.SyncStore
import ir.vil3ntec.tohid.ui.screens.Haptics
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.theme.PhoneV3Roles
import ir.vil3ntec.tohid.ui.theme.V3ButtonKind
import ir.vil3ntec.tohid.ui.theme.V3Tone
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3Form
import ir.vil3ntec.tohid.ui.v3.V3Section
import ir.vil3ntec.tohid.ui.v3.V3TextButton
import ir.vil3ntec.tohid.ui.v3.V3TextField
import ir.vil3ntec.tohid.ui.v3.V3Type
import ir.vil3ntec.tohid.ui.v3.account.AccountFormat
import ir.vil3ntec.tohid.ui.v3.account.AccountPaths
import ir.vil3ntec.tohid.ui.v3.nav.RouteScope
import ir.vil3ntec.tohid.ui.v3.onboarding.OnboardingPaths
import ir.vil3ntec.tohid.ui.v3.rememberV3Stagger
import ir.vil3ntec.tohid.ui.v3.v3Pressable
import ir.vil3ntec.tohid.ui.v3.v3Shake
import ir.vil3ntec.tohid.ui.v3.v3Stagger
import ir.vil3ntec.tohid.core.i18n.StrReceipt
import ir.vil3ntec.tohid.data.ReceiptProfileStore
import ir.vil3ntec.tohid.data.ShopRole
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** فیلدهای فرمِ «ویرایش حساب و دکان» */
internal data class ProfileEditUi(
  val accountId: String,
  val avatarVersion: Int,
  val name: String,
  val nameError: String? = null,
  val email: String,
  /** «فقط ایمیل»: ایمیلی که حسابِ بی‌ایمیل می‌افزاید (کادر فقط وقتی `email` خالی است) */
  val newEmail: String = "",
  val emailError: String? = null,
  /** شمارهٔ تماس (راهِ ورود نیست؛ بی کد عوض/پاک) */
  val newPhone: String,
  val phoneError: String? = null,
  val shopName: String,
  val sellerName: String? = null,
  val createdAt: Long,
  val busy: Boolean = false,
  val dirty: Boolean = false,
  /** AUTH-08 ⇐ ایمیل: کادرِ «کدِ همان ایمیل» — فقط وقتی سرور کد خواست (`email_code_required`) */
  val codeShown: Boolean = false,
  val code: String = "",
  val codeError: String? = null,
  /** ثانیه‌های ماندهٔ «ارسالِ دوباره» از مهلتِ پاسخِ سرور */
  val resendWait: Int = 0,
)

/** فرمِ V3: عکس با نشانِ دوربین، گروه‌های حساب/دکان/عضویت، دکمهٔ چسبانِ «ذخیره تغییرات» */
@Composable
internal fun ProfileEditContent(
  ui: ProfileEditUi,
  onName: (String) -> Unit,
  onNewPhone: (String) -> Unit,
  onNewEmail: (String) -> Unit = {},
  onShopName: (String) -> Unit,
  onSellerName: (String) -> Unit = {},
  onPhoto: () -> Unit,
  onSave: () -> Unit,
  onBack: (() -> Unit)?,
  onPrivacy: () -> Unit = {},
  onDelete: () -> Unit = {},
  onCode: (String) -> Unit = {},
  onResend: () -> Unit = {},
) {
  val c = PhoneV3.colors
  val desktop = ir.vil3ntec.tohid.ui.v3.nav.LocalDeskLayout.current
  var section by rememberSaveable { mutableStateOf(0) }
  androidx.compose.runtime.LaunchedEffect(ui.nameError, ui.phoneError, ui.emailError, ui.codeError, ui.codeShown) {
    if (desktop && (ui.nameError != null || ui.phoneError != null || ui.emailError != null || ui.codeError != null || ui.codeShown)) section = 0
  }
  val width = if (desktop) 1040.dp else ir.vil3ntec.tohid.ui.v3.LocalFormWidth.current
  androidx.compose.runtime.CompositionLocalProvider(
    ir.vil3ntec.tohid.ui.v3.LocalFormWidth provides width,
    ir.vil3ntec.tohid.ui.v3.LocalFormUsesShellBack provides desktop,
  ) {
    V3Form(
      title = StrAccount.menuEdit,
      primary = if (ui.busy) StrAccount.saving else StrAccount.saveChanges,
      onPrimary = {
        if (desktop && (ui.codeShown || ui.name.isBlank() || ui.phoneError != null || ui.emailError != null)) section = 0
        onSave()
      },
      onBack = onBack,
      loading = ui.busy,
      dirty = ui.dirty,
    ) {
      //  عکس و گروه‌ها با ورودِ پلکانیِ کیت می‌نشینند
      val stagger = rememberV3Stagger()
      val contact: @Composable () -> Unit = {
        if (!desktop) Column(Modifier.fillMaxWidth().padding(top = 12.dp).v3Stagger(stagger, "photo", 0), horizontalAlignment = Alignment.CenterHorizontally) {
          Box(Modifier.v3Pressable(label = StrAccount.changePhoto, scale = 0.96f, onClick = onPhoto)) {
            ProfileAvatar(ui.accountId, ui.avatarVersion, 88.dp)
            val pair = PhoneV3Roles.button(c, V3ButtonKind.PRIMARY)
            Box(
              Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape).background(c.card).padding(2.dp).clip(CircleShape).background(pair.bg),
              contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = pair.fg, modifier = Modifier.size(16.dp)) }
          }
          Spacer(Modifier.height(8.dp))
          Text(StrAccount.photoLocal, style = V3Type.footnote, color = c.inkMuted, textAlign = TextAlign.Center)
        }

        V3Section(StrAccount.groupAccount, Modifier.v3Stagger(stagger, "account", 1), padding = PaddingValues(16.dp)) {
          V3TextField(ui.name, onName, StrAccount.fullName, Modifier.v3Shake(ui.nameError), error = ui.nameError, required = true)
          Spacer(Modifier.height(14.dp))
          if (ProfileEditModel.emailClaimable(ui.email)) {
            //  «فقط ایمیل»: حسابِ کهنهٔ بی‌ایمیل ایمیل را با کدِ همان ایمیل می‌افزاید (AUTH-08 ⇐ ایمیل)
            V3TextField(
              ui.newEmail, onNewEmail, StrAccount.email, Modifier.v3Shake(ui.emailError),
              kind = V3FieldKind.EMAIL, placeholder = "name@example.com",
              helper = ProfileEditModel.emailNote(ui.email), error = ui.emailError,
            )
            //  کدی که سرور به همین ایمیل فرستاد؛ ایمیل عوض شود ⇒ کادر بسته
            if (ui.codeShown) {
              Spacer(Modifier.height(14.dp))
              V3TextField(
                ui.code, onCode, StrShellPages.smsCodeLabel, Modifier.v3Shake(ui.codeError),
                kind = V3FieldKind.NUMBER, error = ui.codeError, imeAction = ImeAction.Done, onImeAction = onSave,
              )
              V3TextButton(
                ProfileEditModel.resendLabel(ui.resendWait), onResend, Modifier.padding(top = 4.dp),
                enabled = !ui.busy && ui.resendWait == 0,
              )
            }
          } else {
            LockedEmail(ui.email, ProfileEditModel.emailNote(ui.email))
          }
          Spacer(Modifier.height(14.dp))
          //  شمارهٔ تماس: راهِ ورود نیست ⇒ همیشه آزاد، بی کد
          V3TextField(
            ui.newPhone, onNewPhone, StrAccount.phone, Modifier.v3Shake(ui.phoneError),
            kind = V3FieldKind.PHONE, placeholder = "07XXXXXXXX",
            helper = StrAccount.phoneOnceHelper, error = ui.phoneError,
          )
        }
      }
      val shop: @Composable () -> Unit = {
        V3Section(StrAccount.groupShop, Modifier.v3Stagger(stagger, "shop", 2), padding = PaddingValues(16.dp)) {
          V3TextField(ui.shopName, onShopName, StrAccount.shopName, helper = StrAccount.shopNameHelper)
          ui.sellerName?.let {
            Spacer(Modifier.height(14.dp))
            V3TextField(it, onSellerName, StrReceipt.sellerName)
          }
        }

      }
      val details: @Composable () -> Unit = {
        V3Section(StrAccount.groupMembership, Modifier.v3Stagger(stagger, "member", 3)) {
          //  ۶۵r: همان ردیفِ «بیشتر» (`V3NavRow`) — کاشیِ رنگی، عنوان، یک خطِ کم‌رنگ، مقدار در پایان
          V3NavRow(
            StrAccount.memberFor,
            icon = Icons.Outlined.Schedule,
            hue = V3Hue.BRAND,
            value = AccountFormat.span(ui.createdAt),
            help = if (ui.createdAt > 0) StrAccount.memberSince(AccountFormat.date(ui.createdAt)) else StrAccount.createdUnknown,
            chevron = false,
          )
        }

        //  قاعدهٔ Google Play: حریمِ خصوصی و «حذفِ حساب» در خودِ برنامه، پیدا و یک لمس دورتر
        V3Section(StrAccount.privacyPolicy, Modifier.v3Stagger(stagger, "privacy", 4)) {
          V3NavRow(StrAccount.privacyPolicy, icon = Icons.Outlined.PrivacyTip, hue = V3Hue.BRAND, help = StrAccount.privacyLine, onClick = onPrivacy)
        }
        Spacer(Modifier.height(24.dp))
        V3Section(StrAccount.groupAccountDeletion, Modifier.v3Stagger(stagger, "delete-account", 5)) {
          V3NavRow(StrAccount.deleteAccount, icon = Icons.Outlined.DeleteForever, hue = null, help = StrAccount.deleteAccountLine, danger = true, onClick = onDelete)
        }
        Spacer(Modifier.height(24.dp))
      }
      if (desktop) {
        val pages = listOf(
          StrAccount.groupAccount to Icons.Outlined.Person,
          StrAccount.groupShop to Icons.Outlined.Storefront,
          StrAccount.privacyPolicy to Icons.Outlined.PrivacyTip,
        )
        @Composable fun Page() {
          when (section) {
            1 -> shop()
            2 -> details()
            else -> contact()
          }
        }
        @Composable fun Identity() {
          ProfileAvatar(ui.accountId, ui.avatarVersion, 50.dp)
          if (ui.name.isNotBlank()) DeskBrief(ui.name, style = DeskType.sectionTitle)
          if (ui.shopName.isNotBlank()) DeskBrief(ui.shopName, style = DeskType.secondary, color = Desk.colors.inkSecondary)
          DeskButton(StrAccount.changePhoto, onPhoto, icon = Icons.Outlined.PhotoCamera)
          DeskBrief(StrAccount.photoLocal, style = DeskType.caption, color = Desk.colors.inkSecondary)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
          if (ir.vil3ntec.tohid.ui.screens.layoutWidth(maxWidth) >= 740.dp) {
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
              DeskCard(Modifier.width(238.dp).padding(top = 12.dp), padding = PaddingValues(10.dp)) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) { Identity() }
                DeskDivider(Modifier.padding(vertical = 6.dp))
                pages.forEachIndexed { index, (label, icon) ->
                  DeskMenuRow(label, selected = section == index, icon = icon) { section = index }
                }
              }
              Column(Modifier.weight(1f)) { Page() }
            }
          } else Column {
            DeskToolbar(Modifier.padding(top = 10.dp)) {
              pages.forEachIndexed { index, (label, icon) ->
                DeskButton(label, { section = index }, icon = icon,
                  kind = if (section == index) DeskButtonKind.PRIMARY else DeskButtonKind.SECONDARY)
              }
            }
            if (section == 0) DeskCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
              DeskToolbar { Identity() }
            }
            Page()
          }
        }
      } else { contact(); shop(); details() }
    }
  }
}

/** چیزی که هست ولی عوض نمی‌شود: سطحِ درونی، قفل، و راهنمای زیرش */
@Composable
private fun LockedEmail(value: String, note: String) {
  val c = PhoneV3.colors
  if (ir.vil3ntec.tohid.ui.v3.inDesktopWorkspace) {
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
      Text(StrAccount.email, style = DeskType.label, color = Desk.colors.ink)
      val shape = RoundedCornerShape(12.dp)
      Row(Modifier.fillMaxWidth().background(Desk.colors.mist, shape).border(1.dp, Desk.colors.hairline, shape)
        .padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        DeskBrief(value, Modifier.weight(1f), style = DeskType.body.copy(textDirection = TextDirection.Ltr),
          textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left)
        Icon(Icons.Outlined.Lock, StrAccount.notEditable, Modifier.size(DeskSize.glyph), tint = Desk.colors.icon)
      }
      Text(note, style = DeskType.secondary, color = Desk.colors.inkSecondary)
    }
    return
  }
  val shape = RoundedCornerShape(10.dp)
  Column {
    Text(StrAccount.email, style = V3Type.subhead, color = c.inkMuted, modifier = Modifier.padding(start = 2.dp, bottom = 6.dp))
    Row(
      Modifier.fillMaxWidth().clip(shape).background(c.tile).border(1.dp, c.hairline, shape).padding(horizontal = 14.dp, vertical = 13.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        value, modifier = Modifier.weight(1f), color = c.ink,
        style = V3Type.body.copy(textDirection = TextDirection.Ltr),
        textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left,
      )
      Spacer(Modifier.width(10.dp))
      Icon(Icons.Outlined.Lock, contentDescription = StrAccount.notEditable, tint = c.inkMuted, modifier = Modifier.size(15.dp))
    }
    Text(note, style = V3Type.footnote, color = c.inkMuted, modifier = Modifier.padding(start = 2.dp, top = 6.dp))
  }
}

/**
 *  مسیرِ `profile/edit`: نام و نامِ دکان همان لحظه روی گوشی (`SyncStore`،
 *  `store_name`)، و اگر آنتن بود `updateProfile` روی سرور؛ عکس فقط روی گوشی.
 *
 *  «فقط ایمیل» (۱۴۰۵/۰۸/۲۳): شمارهٔ تماس بی کد با همان ذخیره می‌رود. AUTH-08 ⇐ ایمیل — حسابِ بی‌ایمیل ایمیل را با کدِ همان
 *  ایمیل می‌افزاید: `PUT /api/me` ⇐ `email_code_required` ⇐ `POST /api/me/email/code` ⇐ کادرِ کد ⇐ `PUT` با `emailCode`.
 *  گامِ بعد فقط از `core/account/EmailClaimForm`؛ سقفِ تلاش، فاصلهٔ ارسالِ دوباره و سقفِ روزانه همان سرور است.
 */
@Composable
internal fun RouteScope.ProfileEditRoute() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val state = remember { SyncStore(context) }
  val prefs = remember { context.getSharedPreferences("tohid", android.content.Context.MODE_PRIVATE) }
  var savedName by rememberSaveable { mutableStateOf(state.accountName) }
  val canEditReceipt = !ShopRole.isStaff(context)
  val receipt = remember { ReceiptProfileStore.current(context) }
  var savedSeller by rememberSaveable { mutableStateOf(receipt.sellerName) }
  var seller by rememberSaveable { mutableStateOf(savedSeller) }
  var savedShop by rememberSaveable { mutableStateOf(prefs.getString("store_name", "").orEmpty().ifBlank { receipt.name }) }
  var name by rememberSaveable { mutableStateOf(savedName) }
  var shop by rememberSaveable { mutableStateOf(savedShop) }
  var claim by rememberSaveable { mutableStateOf("") }
  var phone by remember { mutableStateOf(state.accountPhone) }
  var typedPhone by rememberSaveable { mutableStateOf(state.accountPhone) }
  var email by remember { mutableStateOf(state.accountEmail) }
  var nameError by remember { mutableStateOf<String?>(null) }
  var phoneError by remember { mutableStateOf<String?>(null) }
  var emailError by remember { mutableStateOf<String?>(null) }
  var busy by remember { mutableStateOf(false) }
  var form by rememberSaveable(stateSaver = EmailFormSaver) { mutableStateOf(EmailClaimForm()) }
  var resendWait by remember { mutableIntStateOf(0) }
  //  شمارشِ «ارسالِ دوباره» از مهلتِ پاسخِ سرور، با هر کدِ تازه از نو
  LaunchedEffect(form.sent) {
    resendWait = form.resendSeconds
    while (resendWait > 0) { delay(1000); resendWait-- }
  }
  var version by remember { mutableIntStateOf(0) }
  var sheet by remember { mutableStateOf(false) }
  val accountId = state.accountId.ifBlank { "local" }

  val picker = rememberAvatarPicker { uri ->
    PhotoStore.saveAvatar(context, accountId, uri)
      .onSuccess { version++; toasts.show(StrAccount.photoSaved, V3Tone.SUCCESS) }
      .onFailure { toasts.show(StrAccount.photoFailed, V3Tone.ERROR) }
  }

  /** پاسخِ ناموفقی که پیامش را خودِ سرور داده */
  fun tell(what: EmailClaimForm.Next, f: ApiFailure, tone: V3Tone) {
    when (what) {
      EmailClaimForm.Next.SERVER_MESSAGE -> toasts.show(f.userMessage, tone)
      EmailClaimForm.Next.REQUEST_CODE, EmailClaimForm.Next.NONE -> Unit
    }
  }

  /** کدِ همان ایمیل (`POST /api/me/email/code`)؛ کادرِ کد باز می‌شود یا پیامِ سرور */
  fun requestCode(address: String) {
    busy = true
    scope.launch {
      val account = Backend.account(context)
      account.requestEmailCode(address)
        .onSuccess { seconds -> form = form.sent(address, seconds); toasts.show(StrShellPages.smsCodeSent, V3Tone.INFO) }
        .onFailure { f ->
          val (next, what) = form.sendFailed(f.code, address)
          form = next
          tell(what, f, V3Tone.WARNING)
        }
      busy = false
    }
  }

  fun save() {
    val clean = name.trim()
    val shopChanged = canEditReceipt && shop.trim() != ReceiptProfileStore.current(context).name
    val sellerChanged = canEditReceipt && seller.trim() != savedSeller
    val wanted = claim.trim()
    val phoneOut = if (ProfileEditModel.phoneChanged(typedPhone, phone)) typedPhone.trim() else null
    val step = ProfileEditModel.step(clean, wanted + (phoneOut?.let { "#$it" } ?: ""), Backend.isReady(context), Backend.isOnline(context))
    if (step == ProfileEditModel.Step.NAME_MISSING) { nameError = StrAccount.nameRequired; return }
    if (sellerChanged && step != ProfileEditModel.Step.SERVER) {
      toasts.show(StrReceipt.sellerNeedsInternet, V3Tone.WARNING)
      return
    }
    //  نام و نامِ دکان همان لحظه روی گوشی — سربرگِ فاکتور و رسیدها همین را دارند
    prefs.edit().putString("store_name", shop.trim()).apply()
    state.accountName = clean
    savedName = clean; savedShop = shop.trim(); name = clean
    when (step) {
      ProfileEditModel.Step.LOCAL_ONLY -> { toasts.show(StrAccount.nameSavedOffline, V3Tone.INFO); back() }
      ProfileEditModel.Step.NEEDS_INTERNET -> if (wanted.isNotBlank()) emailError = StrAccount.phoneNeedsInternet else phoneError = StrAccount.phoneNeedsInternet
      ProfileEditModel.Step.SERVER -> {
        //  کادرِ کد باز و کدِ نادرست ⇒ هیچ درخواستی، فقط خطای درجا
        val emailCode = form.codeToSend() ?: run { form = form.badCode(); return }
        busy = true
        scope.launch {
          val account = Backend.account(context)
          if (shopChanged || sellerChanged) {
            val error = ReceiptProfileStore.save(context, ReceiptProfileStore.Patch(
              name = shop.trim().takeIf { shopChanged },
              sellerName = seller.trim().takeIf { sellerChanged },
            ))
            if (error != null) {
              toasts.show(error, V3Tone.WARNING)
              busy = false
              return@launch
            }
            savedSeller = seller.trim()
          }
          account.updateProfile(clean, phoneOut, wanted, emailCode)
            .onSuccess { done ->
              state.accountName = done.user.name
              state.accountEmail = done.user.email.orEmpty()
              state.accountPhone = done.user.phone.orEmpty()
              name = done.user.name; savedName = done.user.name
              email = done.user.email.orEmpty(); phone = done.user.phone.orEmpty(); typedPhone = phone
              claim = ""; form = EmailClaimForm()
              Haptics.success(context)
              toasts.show(ProfileEditModel.savedMessage(wanted), V3Tone.SUCCESS)
              busy = false
              back()
            }
            .onFailure { f ->
              busy = false
              val (next, what) = form.afterSave(f.code, wanted)
              form = next
              when (what) {
                EmailClaimForm.Next.REQUEST_CODE -> requestCode(wanted)
                else -> tell(what, f, V3Tone.ERROR)
              }
            }
        }
      }
      ProfileEditModel.Step.NAME_MISSING -> Unit
    }
  }

  ProfileEditContent(
    ui = ProfileEditUi(
      accountId = accountId, avatarVersion = version,
      name = name, nameError = nameError, email = email,
      newEmail = claim, emailError = emailError,
      newPhone = typedPhone, phoneError = phoneError, shopName = shop, sellerName = seller.takeIf { canEditReceipt }, createdAt = state.accountCreatedAt,
      busy = busy,
      dirty = (canEditReceipt && seller.trim() != savedSeller) || ProfileEditModel.dirty(name, savedName, shop, savedShop, claim + if (ProfileEditModel.phoneChanged(typedPhone, phone)) "#" else ""),
      codeShown = form.shown, code = form.code, codeError = ProfileEditModel.codeError(form.problem), resendWait = resendWait,
    ),
    onName = { name = it; nameError = null },
    onNewPhone = { typedPhone = it; phoneError = null },
    onNewEmail = { claim = it; emailError = null; form = form.email(it) },
    onShopName = { shop = it.take(80) },
    onSellerName = { seller = it.take(80) },
    onPhoto = { sheet = true },
    onSave = ::save,
    onBack = backOrNull,
    onPrivacy = { nav.open(OnboardingPaths.PRIVACY) },   //  درونِ برنامه، نه صفحهٔ بیرونی
    onDelete = { nav.open(AccountPaths.DELETE) },
    onCode = { form = form.code(it) },
    onResend = { if (!busy && form.shown) requestCode(form.codeFor) },
  )
  if (sheet) AvatarSourceSheet(picker) { sheet = false }
}

/** حالِ کادرِ کد پس از چرخاندن: ایمیل و کدِ تایپ‌شده (مهلتِ ارسالِ دوباره از نو؛ سرور خودش می‌سنجد) */
private val EmailFormSaver = listSaver<EmailClaimForm, String>(
  save = { listOf(it.codeFor, it.code) },
  restore = { EmailClaimForm(codeFor = it[0], code = it[1]) },
)
