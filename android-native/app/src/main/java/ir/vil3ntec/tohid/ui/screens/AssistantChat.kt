package ir.vil3ntec.tohid.ui.screens

import ir.vil3ntec.tohid.ui.v3.account.support.SubscriptionPass
import ir.vil3ntec.tohid.core.report.SimpleAsk
import ir.vil3ntec.tohid.ui.v3.account.support.chatAccent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.StrAccount
import ir.vil3ntec.tohid.core.i18n.StrShellPages
import ir.vil3ntec.tohid.core.i18n.StrSimpleAsk
import ir.vil3ntec.tohid.data.ChatSubscription
import ir.vil3ntec.tohid.data.ShopData
import ir.vil3ntec.tohid.ui.theme.Shop
import kotlinx.coroutines.launch

/** The input is never persisted. Redemption is a send event, independent of report recomposition. */
@Composable
internal fun AssistantChat(
  d: ShopData,
  modifier: Modifier,
  onRedeem: suspend (String) -> ChatSubscription.Reply,
  onReview: (String) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var draft by remember { mutableStateOf("") }
  var preset by remember { mutableStateOf<SimpleAsk.Template?>(null) }
  var question by remember { mutableStateOf<String?>(null) }
  var result by remember { mutableStateOf<ChatSubscription.Reply?>(null) }
  var tips by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf(false) }
  var turn by remember { mutableIntStateOf(0) }
  val voice = rememberVoiceSearch { if (!busy) draft = it.take(500) }

  fun send() {
    val text = draft.trim()
    if (busy || text.isEmpty()) return
    draft = ""
    tips = false
    turn++
    result = null
    val code = ChatSubscription.extract(text)
    preset = null
    question = if (code == null) text else null
    if (code != null) {
      busy = true
      scope.launch {
        try { result = onRedeem(code) }
        finally { busy = false }
      }
    }
  }

  Column(modifier.imePadding()) {
    key(turn) {
      Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!tips) question?.let { text ->
          Text(text, textAlign = TextAlign.Start, color = Shop.colors.text, modifier = Modifier.align(Alignment.End)
            .background(chatAccent(true).copy(alpha = .12f), RoundedCornerShape(16.dp)).padding(12.dp))
          SimpleAskPanel(d, true, Modifier.fillMaxWidth(), submitted = text, onReview = onReview)
        }
        if (!tips) preset?.let { template ->
          SimpleAskPanel(d, true, Modifier.fillMaxWidth(), preset = template, onReview = onReview)
        }
        if (!tips && (busy || result != null)) SubscriptionPass(result, busy)
        if (tips) {
          OwnerInsights.shortcuts.forEach { label ->
            TextButton(onClick = { draft = label; tips = false }) { Text(label) }
          }
          SimpleAsk.templates(true).forEach { template ->
            val title = simpleAskTitle(template)
            TextButton(onClick = { question = null; result = null; preset = template; tips = false; turn++ }) { Text(title) }
          }
        }
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      TextButton(onClick = { tips = !tips }, enabled = !busy) { Text(StrSimpleAsk.presets) }
      Text(StrSimpleAsk.chatPrivacy, style = MaterialTheme.typography.bodySmall, color = Shop.colors.muted,
        modifier = Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      OutlinedTextField(
        draft, { if (it.length <= 500) draft = it },
        Modifier.weight(1f).onPreviewKeyEvent { event ->
          if ((event.key == Key.Enter || event.key == Key.NumPadEnter) && !event.isShiftPressed) {
            if (event.type == KeyEventType.KeyDown) send()
            true
          } else false
        },
        enabled = !busy, maxLines = 4, shape = RoundedCornerShape(18.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Start, color = Shop.colors.text),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = chatAccent(true), cursorColor = chatAccent(true)),
        placeholder = { Text(StrSimpleAsk.chatPrompt, textAlign = TextAlign.Start, color = chatAccent(true)) },
        trailingIcon = voice?.let { listen ->
          { IconButton(onClick = listen, enabled = !busy) { Icon(Icons.Filled.Mic, StrShellPages.voiceSearch) } }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { send() }),
      )
      Spacer(Modifier.width(8.dp))
      Button(onClick = ::send, enabled = draft.isNotBlank() && !busy) { Text(StrAccount.send) }
    }
  }
}
