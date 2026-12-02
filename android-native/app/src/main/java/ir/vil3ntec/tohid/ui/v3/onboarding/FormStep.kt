package ir.vil3ntec.tohid.ui.v3.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import ir.vil3ntec.tohid.core.onboarding.AuthStep
import ir.vil3ntec.tohid.ui.theme.PhoneV3
import ir.vil3ntec.tohid.ui.v3.V3BackButton
import ir.vil3ntec.tohid.ui.v3.V3Type
import androidx.compose.material.icons.outlined.Email
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrAuth
import ir.vil3ntec.tohid.core.i18n.StrKit
import ir.vil3ntec.tohid.core.onboarding.AuthRules
import ir.vil3ntec.tohid.core.onboarding.AuthUi
import ir.vil3ntec.tohid.ui.theme.V3Tone
import ir.vil3ntec.tohid.ui.v3.V3Button
import ir.vil3ntec.tohid.ui.theme.V3ButtonKind
import ir.vil3ntec.tohid.ui.v3.V3Divider
import ir.vil3ntec.tohid.ui.v3.V3FieldKind
import ir.vil3ntec.tohid.ui.v3.V3Hue
import ir.vil3ntec.tohid.ui.v3.V3IconButton
import ir.vil3ntec.tohid.ui.v3.V3ListRow
import ir.vil3ntec.tohid.ui.v3.V3Message
import ir.vil3ntec.tohid.ui.v3.V3Section
import ir.vil3ntec.tohid.ui.v3.V3SwipeAction
import ir.vil3ntec.tohid.ui.v3.V3TextField
import ir.vil3ntec.tohid.ui.v3.v3Shake

@Composable
internal fun WelcomeChoices(ui: AuthUi, env: AuthEnv, act: AuthActions, onBack: (() -> Unit)?) {
  BoxWithConstraints(
    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    val paneHeight = maxHeight.coerceAtMost(680.dp)
    Column(
      Modifier.widthIn(max = GATE_WIDTH).fillMaxWidth().verticalScroll(rememberScrollState())
        .heightIn(min = paneHeight).padding(horizontal = 24.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.SpaceBetween,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(Modifier.fillMaxWidth()) {
        if (onBack != null) V3BackButton(onBack)
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        WelcomeMark(size = 96.dp)
        Spacer(Modifier.height(12.dp))
        Text(StrAuth.welcome, style = V3Type.largeTitle, color = PhoneV3.colors.ink)
      }
      Column(
        Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val available = !ui.busy && !env.done
        if (env.showGoogle) {
          GoogleButton(enabled = env.google && available, onClick = act::google)
        }
        if (env.showApple) AppleButton(enabled = env.apple && available, onClick = act::apple)
        V3Button(StrAuth.continueEmail, { act.edit { it.backToForm() } }, Modifier.fillMaxWidth(),
          icon = Icons.Outlined.Email, enabled = available, height = GATE_BUTTON, pill = true)
        GateMessages(ui.error, ui.note, ui.failures)
        if (available) GateLink(StrAuth.haveStaffCode, { act.edit { it.openJoin() } })
      }
    }
  }
}

@Composable
internal fun FormStep(ui: AuthUi, env: AuthEnv, act: AuthActions, onBack: (() -> Unit)?) {
  val passwordStep = ui.step == AuthStep.PASSWORD
  val identityStep = ui.register && !passwordStep
  val focus = LocalFocusManager.current
  val next = { focus.moveFocus(FocusDirection.Next); Unit }
  val advance = { act.edit { it.openPassword() } }
  GateBackdrop {
    GateFrame(
      title = if (ui.register) Str.createAccount else StrAuth.emailSignIn,
      subtitle = null,
      onBack = onBack,
      stage = AuthRules.signupStage(ui),
      bare = true,
    ) {
      if (!ui.register && env.saved.isNotEmpty()) {
        var showSaved by rememberSaveable { mutableStateOf(false) }
        GateLink(StrAuth.savedSignIns, { showSaved = !showSaved })
        if (showSaved) SavedSignIns(env, act) { showSaved = false }
        FieldGap()
      }
      if (identityStep) {
        V3TextField(ui.name, { v -> act.edit { it.copy(name = v, error = null) } }, StrAuth.yourName,
          Modifier.fillMaxWidth(), placeholder = StrAuth.nameExample, onImeAction = next)
        FieldGap()
      }
      if (!passwordStep) {
        V3TextField(
          ui.email, { v -> act.edit { it.copy(email = v, emailIssue = null, error = null) } }, StrAuth.email,
          Modifier.fillMaxWidth().v3Shake(ui.failures.takeIf { ui.emailIssue != null && it > 0 }),
          kind = V3FieldKind.EMAIL, placeholder = EMAIL_EXAMPLE, error = ui.emailIssue?.text(),
          imeAction = if (identityStep) ImeAction.Done else ImeAction.Next,
          onImeAction = if (identityStep) advance else next,
        )
      }
      if (!identityStep) {
        if (!passwordStep) FieldGap()
        DraftSecretField(
          ui.password, { v -> act.edit { it.copy(password = v, error = null, passwordIssue = null) } },
          StrAuth.password, Modifier.fillMaxWidth(),
          helper = if (passwordStep) StrAuth.min8 else null, error = ui.passwordIssue?.text(),
          imeAction = if (passwordStep) ImeAction.Next else ImeAction.Done,
          onImeAction = if (passwordStep) next else act::submitForm,
        )
        if (passwordStep) {
          FieldGap()
          DraftSecretField(
            ui.password2, { v -> act.edit { it.copy(password2 = v, error = null) } },
            StrAuth.repeatPassword, Modifier.fillMaxWidth(),
            error = if (AuthRules.passwordsMatch(ui) == false) Str.passwordsDiffer else null,
            onImeAction = act::submitForm,
          )
        } else {
          GateLink(StrAuth.forgotPassword, { act.edit { it.openForgot() } }, enabled = !ui.busy)
        }
      }
      if (identityStep) {
        Spacer(Modifier.height(8.dp))
        Text(ir.vil3ntec.tohid.core.i18n.StrAccount.trialCreditTerms, style = V3Type.footnote, color = PhoneV3.colors.inkMuted)
      }
      GateMessages(ui.error, ui.note, ui.failures)
      Spacer(Modifier.height(20.dp))
      SubmitButton(
        text = if (ui.register) StrKit.continueLabel else Str.signIn,
        enabled = if (identityStep) !ui.busy && ui.name.isNotBlank() && ui.email.isNotBlank()
          else AuthRules.canSubmitForm(ui, env.ready),
        loading = ui.busy, done = env.done, onClick = if (identityStep) advance else act::submitForm,
      )
      if (!passwordStep) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
          GateLink(if (ui.register) Str.signIn else Str.createAccount,
            { act.edit { it.switchMode(!it.register) } }, enabled = !ui.busy)
        }
      }
      if (!ui.register && env.otpReady) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
          GateLink(StrAuth.signInWithCode, act::requestOtp, enabled = env.ready && !ui.busy)
        }
      }
      if (!env.ready) V3Message(V3Tone.INFO, StrAuth.noServerAccounts)
    }
  }
}

/** «ورودهای ذخیره شده»: زدن ⇐ ایمیل پر می‌شود؛ ✕ یا کشیدن ⇐ از فهرستِ همین گوشی برداشته می‌شود */
@Composable
private fun SavedSignIns(env: AuthEnv, act: AuthActions, onPick: () -> Unit) {
  V3Section(null, padding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
    env.saved.forEachIndexed { i, entry ->
      key(entry.identifier) {
        if (i > 0) V3Divider(start = 64.dp)
        V3ListRow(
          title = entry.identifier,
          subtitle = entry.shop.takeIf { it.isNotBlank() }?.let { StrAuth.shopLabel(it) },
          icon = Icons.Outlined.Person,
          hue = V3Hue.SKY,
          chevron = false,
          trailing = { V3IconButton(Icons.Outlined.Close, StrAuth.removeSaved, size = 34.dp, iconSize = 16.dp) { act.forgetSaved(entry) } },
          endActions = listOf(V3SwipeAction(Icons.Outlined.DeleteOutline, StrAuth.removeSaved, V3ButtonKind.DANGER) { act.forgetSaved(entry) }),
          onClick = { act.pickSaved(entry); onPick() },
        )
      }
    }
  }
}

/** نمونهٔ نشانی در کادرِ خالی — نشانیِ ساختگی، نه نوشته */
private const val EMAIL_EXAMPLE = "name@gmail.com"
