package ir.vil3ntec.tohid.ui.v3.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import ir.vil3ntec.tohid.ui.theme.Brand
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrHome
import ir.vil3ntec.tohid.data.repo.Backend
import ir.vil3ntec.tohid.data.repo.EventsRepository.SubscriberGoal
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.theme.PhoneV3Support
import ir.vil3ntec.tohid.ui.v3.V3LiveEffect
import ir.vil3ntec.tohid.ui.v3.rememberV3Live
import kotlinx.coroutines.delay

@Composable
internal fun SubscriberGoalSlot(modifier: Modifier, fallback: @Composable () -> Unit) {
  val context = LocalContext.current
  val live = rememberV3Live()
  var published by remember(context) { mutableStateOf<SubscriberGoal?>(null) }
  V3LiveEffect(context, live = live) {
    if (!Backend.isReady(context)) return@V3LiveEffect
    while (true) {
      Backend.events(context).subscriberGoal().onSuccess { published = it }
      delay(if (published == null) 60_000 else 30_000)
    }
  }
  Box(modifier.then(live.area), contentAlignment = Alignment.Center) {
    val goal = published
    if (goal == null) fallback() else GoalStrip(goal, live.active)
  }
}

@Composable
private fun GoalStrip(goal: SubscriberGoal, visible: Boolean) {
  val label = when (goal.metric) {
    "custom" -> goal.title
    "active" -> StrHome.goalActive
    "shops" -> StrHome.goalShops
    "payments" -> StrHome.goalPayments
    else -> StrHome.subscriberGoal
  }
  val amount = StrHome.goalProgress(goal.progress, goal.target)
  val remaining = if (goal.metric == "buyers") StrHome.subscribersLeft(goal.target - goal.progress)
    else StrHome.goalLeft(goal.target - goal.progress)
  var details by remember(label, goal.metric) { mutableStateOf(false) }
  val left = goal.target - goal.progress
  val near = left > 0 && left <= goal.target / 10
  var hint by remember(goal.target, near) { mutableStateOf(false) }
  val motion = Motion.enabled && visible
  LaunchedEffect(motion, near, details) {
    hint = false
    if (near && motion && !details) {
      delay(1_800)
      hint = true
      delay(3_500)
      hint = false
    }
  }
  val title = when {
    left == 0 -> StrHome.subscriberGoalReached
    hint -> remaining
    else -> label
  }
  val progress = goal.progress.toFloat() / goal.target
  var entered by remember { mutableStateOf(false) }
  LaunchedEffect(visible) { if (visible) entered = true }
  val animated by animateFloatAsState(
    if (entered || !motion) progress else 0f, tween(if (motion) 650 else 0), label = "subscriberGoal",
  )
  val spectrum = remember { Brush.horizontalGradient(listOf(PhoneV3Support.rose, Brand.purple, PhoneV3Support.blue, PhoneV3Support.teal)) }
  val scheme = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(15.dp)
  Column(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
      .background(scheme.surface)
      .clickable(role = Role.Button, onClickLabel = label) { details = true }
      .padding(horizontal = 12.dp, vertical = 5.dp),
    verticalArrangement = Arrangement.Center,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Outlined.Flag, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(17.dp))
      Spacer(Modifier.width(6.dp))
      AnimatedContent(title, Modifier.weight(1f),
        transitionSpec = { slideInVertically(tween(if (motion) 200 else 0)) { it / 2 } togetherWith fadeOut(tween(if (motion) 100 else 0)) },
        label = "goalMessage") {
        Text(it, color = scheme.onSurface, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
          maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Spacer(Modifier.width(6.dp))
      Text(amount, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface,
        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
    }
    Spacer(Modifier.height(5.dp))
    Box(Modifier.fillMaxWidth().height(6.dp).clip(shape).background(scheme.onSurface.copy(alpha = 0.09f)).progressSemantics(progress)) {
      Box(Modifier.fillMaxWidth(animated).fillMaxHeight().clip(shape)
        .background(spectrum))
    }
  }
  if (details) AlertDialog(onDismissRequest = { details = false },
    title = { Text(label) },
    text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      if (goal.description.isNotBlank()) Text(goal.description)
      else if (goal.metric == "buyers") Text(StrHome.subscriberGoalInfo)
      Text(if (goal.metric == "custom") "$amount ${goal.unit}" else amount)
      if (left > 0) Text(remaining) else Text(StrHome.subscriberGoalReached)
    } },
    confirmButton = { TextButton(onClick = { details = false }) { Text(Str.close) } })
}
