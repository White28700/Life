@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NextPlan
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.scheduling.CurrentItemStatus
import com.example.domain.scheduling.DayOverview
import com.example.domain.scheduling.HomeInsights
import com.example.domain.scheduling.PlanTimelineItem
import com.example.domain.scheduling.TimeFormatting
import com.example.domain.scheduling.TodaysPlanSummary

private sealed interface NowState {
    data class Active(val item: PlanTimelineItem, val status: CurrentItemStatus) : NowState
    data object Empty : NowState
    data object AllDone : NowState
    data class AnytimeOnly(val items: List<PlanTimelineItem>) : NowState
}

@Composable
fun NowCard(
    plan: TodaysPlanSummary,
    overview: DayOverview,
    anytime: List<PlanTimelineItem>,
    nowMinutes: Int,
    nowMillis: Long,
    dailyXp: Int,
    onboarded: Boolean,
    actions: HomeActions,
    onPlanTomorrow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val current = plan.currentItem
    val state: NowState = when {
        current != null -> NowState.Active(current, plan.currentStatus)
        anytime.isNotEmpty() -> NowState.AnytimeOnly(anytime)
        overview.isAllDone -> NowState.AllDone
        else -> NowState.Empty
    }
    val sky = HomePalette.sky(nowMinutes)

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = HomePalette.Ink,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            // Soft time-of-day glow from the top-right corner.
            Modifier.drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(sky[1].copy(alpha = 0.38f), Color.Transparent),
                        center = Offset(size.width, 0f),
                        radius = size.width * 0.95f
                    )
                )
            }
        ) {
            AnimatedContent(
                targetState = state,
                contentKey = { s ->
                    when (s) {
                        is NowState.Active -> "item-${s.item.taskId}-${s.status}"
                        else -> s::class.simpleName
                    }
                },
                transitionSpec = {
                    (slideInVertically(tween(380)) { it / 3 } + fadeIn(tween(380))) togetherWith
                        (slideOutVertically(tween(260)) { -it / 4 } + fadeOut(tween(200)))
                },
                label = "now-card"
            ) { s ->
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (s) {
                        is NowState.Active -> ActiveItem(
                            item = s.item,
                            status = s.status,
                            plan = plan,
                            nowMinutes = nowMinutes,
                            nowMillis = nowMillis,
                            sky = sky,
                            actions = actions
                        )
                        is NowState.AnytimeOnly -> AnytimeOnly(s.items, actions)
                        NowState.AllDone -> AllDone(overview, dailyXp, onPlanTomorrow)
                        NowState.Empty -> EmptyDay(onboarded, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveItem(
    item: PlanTimelineItem,
    status: CurrentItemStatus,
    plan: TodaysPlanSummary,
    nowMinutes: Int,
    nowMillis: Long,
    sky: List<Color>,
    actions: HomeActions
) {
    val haptics = LocalHapticFeedback.current
    val paused = item.pausedAtMillis != null
    val pausedAtMinutes = item.pausedAtMillis?.let { nowMinutes - ((nowMillis - it) / 60_000L).toInt() }
    val end = HomeInsights.end(item)

    // Status line
    Row(verticalAlignment = Alignment.CenterVertically) {
        when {
            paused -> Pill("PAUSED", HomePalette.Amber, leading = Icons.Filled.Pause)
            status == CurrentItemStatus.IN_PROGRESS -> LivePill()
            status == CurrentItemStatus.UPCOMING -> Pill(
                "UP NEXT · in ${friendlyDuration(HomeInsights.minutesUntil(nowMinutes, item.startTimeMinutes))}",
                sky[1], textColor = HomePalette.OnInk
            )
            else -> Pill(
                "MISSED · was ${TimeFormatting.formatMinutesOfDay(item.startTimeMinutes)}",
                HomePalette.Coral, textColor = HomePalette.OnInk
            )
        }
        Spacer(Modifier.weight(1f))
        val routineProgress = item.routineId?.let { rid ->
            val steps = plan.timeline.filter { it.routineId == rid }
            " · ${steps.indexOf(item) + 1}/${steps.size}"
        } ?: ""
        Pill(itemKindLabel(item) + routineProgress, itemColor(item), textColor = HomePalette.OnInk)
    }

    // Title & time
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = HomePalette.OnInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Schedule, null, tint = HomePalette.OnInkMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(timeRange(item), style = MaterialTheme.typography.bodyMedium, color = HomePalette.OnInkMuted)
            if (item.isFixedCommitment) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Filled.Lock, "Fixed commitment", tint = HomePalette.OnInkMuted, modifier = Modifier.size(14.dp))
            }
            if (item.locationOrNote.isNotBlank()) {
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Filled.Place, null, tint = HomePalette.OnInkMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text(
                    item.locationOrNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HomePalette.OnInkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // Time left / free time / missed explanation
    when {
        status == CurrentItemStatus.IN_PROGRESS || paused -> {
            val at = pausedAtMinutes ?: nowMinutes
            val left = (end - at).coerceAtLeast(0)
            val progress by animateFloatAsState(
                targetValue = HomeInsights.progressOf(item, nowMinutes, pausedAtMinutes),
                animationSpec = tween(600, easing = FastOutSlowInEasing),
                label = "now-progress"
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (left > 0) friendlyDuration(left) else "Time's up",
                    style = HeroNumberStyle,
                    color = HomePalette.OnInk
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (left > 0) "left" else "· finish or add time",
                    style = MaterialTheme.typography.titleMedium,
                    color = HomePalette.OnInkMuted,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            GradientProgress(progress = progress, colors = sky)
        }
        status == CurrentItemStatus.UPCOMING -> {
            Text(
                text = "You're free until ${TimeFormatting.formatMinutesOfDay(item.startTimeMinutes)}. " +
                    "Start early if you like.",
                style = MaterialTheme.typography.bodyLarge,
                color = HomePalette.OnInk
            )
        }
        else -> {
            Text(
                text = "This was planned for earlier. Do it now, move it to tomorrow, or skip it.",
                style = MaterialTheme.typography.bodyLarge,
                color = HomePalette.OnInk
            )
        }
    }

    // Controls: one clear main action, then labelled secondary actions.
    when {
        status == CurrentItemStatus.IN_PROGRESS || paused -> {
            PrimaryAction("Done", Icons.Filled.Check, Modifier.fillMaxWidth()) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.onComplete(item.taskId)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val secondary = Modifier.weight(1f)
                InkAction(Icons.Filled.Add, "+5 min", "Add 5 minutes", secondary) { actions.onExtend(item.taskId, 5) }
                if (paused) {
                    InkAction(Icons.Filled.PlayArrow, "Resume", "Resume", secondary) { actions.onResume(item.taskId) }
                } else {
                    InkAction(Icons.Filled.Pause, "Pause", "Pause", secondary) { actions.onPause(item.taskId) }
                }
                InkAction(Icons.Filled.SkipNext, "Skip", "Skip for today", secondary) { actions.onSkip(item.taskId) }
                MoreMenu(item = item, status = status, actions = actions, modifier = secondary)
            }
        }
        status == CurrentItemStatus.UPCOMING -> {
            PrimaryAction("Start now", Icons.Filled.PlayArrow, Modifier.fillMaxWidth()) {
                actions.onPush(item.taskId, nowMinutes - item.startTimeMinutes)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val secondary = Modifier.weight(1f)
                InkAction(Icons.Filled.Check, "Done", "Already done", secondary) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    actions.onComplete(item.taskId)
                }
                InkAction(Icons.Filled.SkipNext, "Skip", "Skip for today", secondary) { actions.onSkip(item.taskId) }
                MoreMenu(item = item, status = status, actions = actions, modifier = secondary)
            }
        }
        else -> {
            PrimaryAction("Do it now", Icons.Filled.PlayArrow, Modifier.fillMaxWidth()) {
                actions.onPush(item.taskId, 0)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val secondary = Modifier.weight(1f)
                InkAction(Icons.Filled.NextPlan, "Tomorrow", "Move to tomorrow", secondary) { actions.onMoveToTomorrow(item.taskId) }
                InkAction(Icons.Filled.SkipNext, "Skip", "Skip for today", secondary) { actions.onSkip(item.taskId) }
                MoreMenu(item = item, status = status, actions = actions, modifier = secondary)
            }
        }
    }

    plan.upNextItem?.takeIf { it != item }?.let { next ->
        HorizontalDivider(color = HomePalette.OnInk.copy(alpha = 0.12f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Then", style = MaterialTheme.typography.labelLarge, color = HomePalette.OnInkMuted)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(8.dp).clip(CircleShape).background(itemColor(next)))
            Spacer(Modifier.width(8.dp))
            Text(
                "${TimeFormatting.formatMinutesOfDay(next.startTimeMinutes)}  ${next.title}",
                style = MaterialTheme.typography.bodyMedium,
                color = HomePalette.OnInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LivePill() {
    val transition = rememberInfiniteTransition(label = "live")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "live-pulse"
    )
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(HomePalette.Mint.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).alpha(pulse).clip(CircleShape).background(HomePalette.Mint))
        Spacer(Modifier.width(6.dp))
        Text("NOW", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = HomePalette.Mint)
    }
}

@Composable
fun GradientProgress(progress: Float, colors: List<Color>, modifier: Modifier = Modifier, track: Color = Color.White.copy(alpha = 0.12f)) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(10.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(colors))
        )
    }
}

@Composable
private fun PrimaryAction(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = HomePalette.Mint, contentColor = Color(0xFF05291C)),
        modifier = modifier.heightIn(min = 52.dp)
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun InkAction(icon: ImageVector, label: String, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(HomePalette.InkRaised)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = HomePalette.OnInk, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = HomePalette.OnInk, maxLines = 1)
    }
}

@Composable
private fun MoreMenu(item: PlanTimelineItem, status: CurrentItemStatus, actions: HomeActions, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        InkAction(Icons.Filled.MoreHoriz, "More", "More options for ${item.title}", Modifier.fillMaxWidth()) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (status == CurrentItemStatus.IN_PROGRESS) {
                DropdownMenuItem(
                    text = { Text("Add 15 minutes") },
                    leadingIcon = { Icon(Icons.Filled.Add, null) },
                    onClick = { open = false; actions.onExtend(item.taskId, 15) }
                )
            }
            listOf(15, 30, 60).forEach { minutes ->
                DropdownMenuItem(
                    text = { Text("Push ${friendlyDuration(minutes)} later") },
                    leadingIcon = { Icon(Icons.Filled.Snooze, null) },
                    onClick = { open = false; actions.onPush(item.taskId, minutes) }
                )
            }
            DropdownMenuItem(
                text = { Text(if (item.recurrence == com.example.domain.model.TaskRecurrence.ONCE) "Move to tomorrow" else "Skip today (repeats tomorrow)") },
                leadingIcon = { Icon(Icons.Filled.NextPlan, null) },
                onClick = { open = false; actions.onMoveToTomorrow(item.taskId) }
            )
            if (status != CurrentItemStatus.IN_PROGRESS) {
                DropdownMenuItem(
                    text = { Text("Mark done") },
                    leadingIcon = { Icon(Icons.Filled.CheckCircle, null) },
                    onClick = { open = false; actions.onComplete(item.taskId) }
                )
            }
            DropdownMenuItem(
                text = { Text("Edit") },
                leadingIcon = { Icon(Icons.Filled.Edit, null) },
                onClick = { open = false; actions.onEditTask(item.taskId) }
            )
        }
    }
}

@Composable
private fun EmptyDay(onboarded: Boolean, actions: HomeActions) {
    Icon(Icons.Filled.WbTwilight, null, tint = HomePalette.Amber, modifier = Modifier.size(36.dp))
    Text(
        "Your day is wide open",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = HomePalette.OnInk
    )
    Text(
        "Add what matters today and Life will walk you through it, one thing at a time.",
        style = MaterialTheme.typography.bodyLarge,
        color = HomePalette.OnInkMuted
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryAction("Add a task", Icons.Filled.Add) { actions.onAddTask() }
        GhostAction("Event", Icons.Filled.Event) { actions.onAddEvent() }
        GhostAction("Routine", Icons.Filled.Repeat) { actions.onAddRoutine() }
    }
    if (!onboarded) {
        Text(
            "New here? Personal setup takes 2 minutes →",
            style = MaterialTheme.typography.labelLarge,
            color = HomePalette.Mint,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button) { actions.onOpenOnboarding() }
                .padding(vertical = 8.dp)
        )
    }
}

@Composable
private fun AllDone(overview: DayOverview, dailyXp: Int, onPlanTomorrow: () -> Unit) {
    Icon(Icons.Filled.CheckCircle, null, tint = HomePalette.Mint, modifier = Modifier.size(40.dp))
    Text(
        "You finished everything today",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = HomePalette.OnInk
    )
    Text(
        buildString {
            append("${overview.doneCount} done")
            if (overview.skippedCount > 0) append(" · ${overview.skippedCount} skipped")
            append(" · $dailyXp XP today")
        },
        style = MaterialTheme.typography.bodyLarge,
        color = HomePalette.OnInkMuted
    )
    GhostAction("Look at tomorrow", Icons.Filled.CalendarMonth, onClick = onPlanTomorrow)
}

@Composable
private fun AnytimeOnly(items: List<PlanTimelineItem>, actions: HomeActions) {
    Pill("ANYTIME TODAY", HomePalette.Amber, textColor = HomePalette.OnInk)
    Text(
        "Nothing else is scheduled, so it's a good time for these:",
        style = MaterialTheme.typography.bodyLarge,
        color = HomePalette.OnInk
    )
    items.take(3).forEach { item ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(HomePalette.InkRaised)
                .clickable(role = Role.Checkbox, onClickLabel = "Mark ${item.title} done") { actions.onComplete(item.taskId) }
                .heightIn(min = 52.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(itemColor(item).copy(alpha = 0.3f))
            )
            Spacer(Modifier.width(12.dp))
            Text(item.title, color = HomePalette.OnInk, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(friendlyDuration(item.estimatedMinutes), color = HomePalette.OnInkMuted, style = MaterialTheme.typography.labelMedium)
        }
    }
    if (items.size > 3) {
        Text("+${items.size - 3} more below", color = HomePalette.OnInkMuted, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun GhostAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HomePalette.OnInk.copy(alpha = 0.3f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = HomePalette.OnInk),
        modifier = Modifier.heightIn(min = 52.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
        if (label == "Look at tomorrow") {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(16.dp))
        }
    }
}
