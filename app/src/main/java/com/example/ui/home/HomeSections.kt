@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NextPlan
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.DailyPriority
import com.example.domain.model.RoutineSchedule
import com.example.domain.model.TaskRecurrence
import com.example.domain.model.UserPreferences
import com.example.domain.platform.WeatherSnapshot
import com.example.domain.rewards.LevelProgressInfo
import com.example.domain.scheduling.DailyBriefingSummary
import com.example.domain.scheduling.DayOverview
import com.example.domain.scheduling.HomeInsights
import com.example.domain.scheduling.PlanTimelineItem
import com.example.domain.scheduling.TimeFormatting
import com.example.domain.scheduling.TodaysPlanSummary
import com.example.ui.components.routineCategoryIcon

// ---------------------------------------------------------------------------------------------
// Up next
// ---------------------------------------------------------------------------------------------

@Composable
fun UpNextSection(
    upcoming: List<PlanTimelineItem>,
    missed: List<PlanTimelineItem>,
    anytime: List<PlanTimelineItem>,
    afterMinutes: Int,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    actions: HomeActions
) {
    HomeCard {
        SectionHeader(
            title = HomeSection.NEXT.title,
            icon = Icons.Filled.ViewTimeline,
            tint = Color(0xFF3E7BFA),
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed,
            trailing = {
                TextButton(onClick = actions.onOpenSchedule) {
                    Text("Full day")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
        )
        AnimatedVisibility(visible = !collapsed) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                var previousEnd = afterMinutes
                upcoming.forEach { item ->
                    HomeInsights.gapBefore(previousEnd, item)?.let { FreeTimeMarker(it) }
                    TimelineRow(item = item, actions = actions)
                    previousEnd = maxOf(previousEnd, HomeInsights.end(item))
                }
                if (upcoming.isEmpty() && missed.isEmpty() && anytime.isEmpty()) {
                    Text(
                        "Nothing else on the clock today.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (missed.isNotEmpty()) {
                    GroupLabel("Missed earlier", HomePalette.Coral, Icons.Filled.History)
                    missed.take(4).forEach { MissedRow(it, actions) }
                }
                if (anytime.isNotEmpty()) {
                    GroupLabel("Anytime today", HomePalette.Amber, Icons.Filled.AutoAwesome)
                    anytime.forEach { AnytimeRow(it, actions) }
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String, color: Color, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun FreeTimeMarker(minutes: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 72.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .clip(CircleShape)
                .border(1.dp, HomePalette.Mint.copy(alpha = 0.6f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Text(
                "${friendlyDuration(minutes)} free",
                style = MaterialTheme.typography.labelMedium,
                color = HomePalette.MintDeep
            )
        }
    }
}

@Composable
private fun TimelineRow(item: PlanTimelineItem, actions: HomeActions) {
    var menu by remember { mutableStateOf(false) }
    val color = itemColor(item)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "Edit ${item.title}") { actions.onEditTask(item.taskId) }
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            TimeFormatting.formatMinutesOfDay(item.startTimeMinutes),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(64.dp)
        )
        Box(
            Modifier
                .width(4.dp)
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${itemKindLabel(item)} · ${friendlyDuration(item.estimatedMinutes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = color
                )
                if (item.isFixedCommitment) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.Lock, "Fixed", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                }
                if (item.isAdjustedToday) {
                    Spacer(Modifier.width(6.dp))
                    Text("moved today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Options for ${item.title}")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Mark done") },
                    leadingIcon = { Icon(Icons.Filled.CheckCircle, null) },
                    onClick = { menu = false; actions.onComplete(item.taskId) }
                )
                if (!item.isFixedCommitment) {
                    DropdownMenuItem(
                        text = { Text("Push 15 min later") },
                        leadingIcon = { Icon(Icons.Filled.Snooze, null) },
                        onClick = { menu = false; actions.onPush(item.taskId, 15) }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Skip today") },
                    leadingIcon = { Icon(Icons.Filled.SkipNext, null) },
                    onClick = { menu = false; actions.onSkip(item.taskId) }
                )
                DropdownMenuItem(
                    text = { Text("Edit") },
                    leadingIcon = { Icon(Icons.Filled.Edit, null) },
                    onClick = { menu = false; actions.onEditTask(item.taskId) }
                )
            }
        }
    }
}

@Composable
private fun MissedRow(item: PlanTimelineItem, actions: HomeActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(HomePalette.Coral.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "was ${TimeFormatting.formatMinutesOfDay(item.startTimeMinutes)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallAction("Do now", Icons.Filled.PlayArrow) { actions.onPush(item.taskId, 0) }
            SmallAction(if (item.recurrence == TaskRecurrence.ONCE) "Tomorrow" else "Skip today", Icons.Filled.NextPlan) {
                actions.onMoveToTomorrow(item.taskId)
            }
            SmallAction("Done", Icons.Filled.Check) { actions.onComplete(item.taskId) }
        }
    }
}

@Composable
private fun AnytimeRow(item: PlanTimelineItem, actions: HomeActions) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Checkbox, onClickLabel = "Mark ${item.title} done") { actions.onComplete(item.taskId) }
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.RadioButtonUnchecked, null, tint = itemColor(item))
        Spacer(Modifier.width(12.dp))
        Text(item.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(friendlyDuration(item.estimatedMinutes), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SmallAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, modifier = Modifier.size(16.dp)) },
        shape = CircleShape,
        colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface)
    )
}

// ---------------------------------------------------------------------------------------------
// Day at a glance
// ---------------------------------------------------------------------------------------------

@Composable
fun OverviewSection(
    overview: DayOverview,
    dailyXp: Int,
    dailyGoal: Int,
    level: LevelProgressInfo,
    nowMinutes: Int,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onOpenRewards: () -> Unit
) {
    HomeCard {
        SectionHeader(
            title = HomeSection.OVERVIEW.title,
            icon = Icons.Filled.Insights,
            tint = Color(0xFF12A89D),
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed
        )
        AnimatedVisibility(visible = !collapsed) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(
                        progress = overview.progress,
                        colors = HomePalette.sky(nowMinutes),
                        label = "${overview.doneCount}/${overview.totalCount - overview.skippedCount}",
                        modifier = Modifier.size(84.dp)
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatLine("Done", "${overview.doneCount} of ${overview.totalCount - overview.skippedCount}")
                        StatLine("Planned", friendlyDuration(overview.plannedMinutes))
                        StatLine("Free until bed", friendlyDuration(overview.freeMinutesLeft))
                        if (overview.skippedCount > 0) StatLine("Skipped", "${overview.skippedCount}")
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button, onClickLabel = "Open rewards", onClick = onOpenRewards)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EmojiEvents, null, tint = HomePalette.Amber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Level ${level.level} · ${level.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text("$dailyXp / $dailyGoal XP today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val xp by animateFloatAsState(
                        targetValue = if (dailyGoal <= 0) 0f else dailyXp.toFloat() / dailyGoal,
                        animationSpec = tween(700),
                        label = "xp"
                    )
                    GradientProgress(
                        progress = xp,
                        colors = listOf(HomePalette.Amber, HomePalette.Coral),
                        track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ProgressRing(progress: Float, colors: List<Color>, label: String, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(800), label = "ring")
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Box(modifier.semantics { contentDescription = "$label done" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(
                Brush.sweepGradient(colors + colors.first()),
                -90f, 360f * animated, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

// ---------------------------------------------------------------------------------------------
// Top priorities
// ---------------------------------------------------------------------------------------------

@Composable
fun PrioritiesSection(
    priorities: List<DailyPriority>,
    carryOverCount: Int,
    suggestions: List<PlanTimelineItem>,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    actions: HomeActions
) {
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DailyPriority?>(null) }
    val done = priorities.count { it.isDone }

    HomeCard {
        SectionHeader(
            title = HomeSection.PRIORITIES.title,
            icon = Icons.Filled.Flag,
            tint = Color(0xFFF2508B),
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed,
            trailing = {
                if (priorities.isNotEmpty()) {
                    Pill("$done/${priorities.size}", if (done == priorities.size) HomePalette.MintDeep else Color(0xFFF2508B))
                }
            }
        )
        AnimatedVisibility(visible = !collapsed) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (priorities.isEmpty()) {
                    Text(
                        "What are the 1–3 things that would make today a win?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                priorities.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { actions.onTogglePriority(p.id) }) {
                            Icon(
                                if (p.isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = if (p.isDone) "Mark ${p.title} not done" else "Mark ${p.title} done",
                                tint = if (p.isDone) HomePalette.MintDeep else Color(0xFFF2508B)
                            )
                        }
                        Text(
                            p.title,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (p.isDone) TextDecoration.LineThrough else null,
                            color = if (p.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(role = Role.Button, onClickLabel = "Edit priority") { editing = p }
                                .padding(vertical = 8.dp)
                        )
                        if (p.taskId != null) {
                            Icon(Icons.Filled.Event, "Linked to a task", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { editing = p }) {
                            Icon(Icons.Filled.Edit, "Edit ${p.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (priorities.size < 5) {
                        FilledTonalButton(onClick = { adding = true }) {
                            Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add a priority")
                        }
                    }
                    if (carryOverCount > 0) {
                        OutlinedButton(onClick = actions.onCarryOverPriorities) {
                            Icon(Icons.Filled.Undo, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("$carryOverCount from yesterday")
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        PriorityDialog(
            title = "New priority",
            initial = "",
            suggestions = suggestions,
            onDismiss = { adding = false },
            onSave = { text -> actions.onAddPriority(text, null); adding = false },
            onPickSuggestion = { item -> actions.onAddPriority(item.title, item.taskId); adding = false }
        )
    }
    editing?.let { p ->
        PriorityDialog(
            title = "Edit priority",
            initial = p.title,
            suggestions = emptyList(),
            onDismiss = { editing = null },
            onSave = { text -> actions.onRenamePriority(p.id, text); editing = null },
            onPickSuggestion = {},
            onDelete = { actions.onDeletePriority(p.id); editing = null },
            onMoveUp = if (priorities.firstOrNull() != p) ({ actions.onMovePriority(p.id, true) }) else null,
            onMoveDown = if (priorities.lastOrNull() != p) ({ actions.onMovePriority(p.id, false) }) else null
        )
    }
}

@Composable
private fun PriorityDialog(
    title: String,
    initial: String,
    suggestions: List<PlanTimelineItem>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onPickSuggestion: (PlanTimelineItem) -> Unit,
    onDelete: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(80) },
                    placeholder = { Text("e.g. Finish the report") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (suggestions.isNotEmpty()) {
                    Text("Or pick from today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        suggestions.take(6).forEach { item ->
                            AssistChip(onClick = { onPickSuggestion(item) }, label = { Text(item.title, maxLines = 1) })
                        }
                    }
                }
                if (onMoveUp != null || onMoveDown != null || onDelete != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        onMoveUp?.let { TextButton(onClick = it) { Text("Move up") } }
                        onMoveDown?.let { TextButton(onClick = it) { Text("Move down") } }
                        onDelete?.let {
                            TextButton(onClick = it) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(text) }, enabled = text.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------------------------------------------------------------------------------------------
// Routines
// ---------------------------------------------------------------------------------------------

@Composable
fun RoutinesSection(
    routines: List<RoutineSchedule>,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onStart: (Long) -> Unit,
    onOpenRoutines: () -> Unit
) {
    HomeCard {
        SectionHeader(
            title = HomeSection.ROUTINES.title,
            icon = Icons.Filled.Repeat,
            tint = Color(0xFF7B5CFF),
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed,
            trailing = { TextButton(onClick = onOpenRoutines) { Text("All") } }
        )
        AnimatedVisibility(visible = !collapsed) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(routines, key = { it.routine.id }) { schedule ->
                    RoutineTile(schedule = schedule, onStart = { onStart(schedule.routine.id) })
                }
            }
        }
    }
}

@Composable
private fun RoutineTile(schedule: RoutineSchedule, onStart: () -> Unit) {
    val steps = schedule.sortedSteps
    val done = steps.count { it.isCompletedToday }
    val finished = steps.isNotEmpty() && done == steps.size
    val color = Color(0xFF7B5CFF)
    Column(
        modifier = Modifier
            .width(200.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.16f), color.copy(alpha = 0.05f))))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(routineCategoryIcon(schedule.routine.category), color, size = 32.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                TimeFormatting.formatMinutesOfDay(schedule.routine.startTimeMinutes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(schedule.routine.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$done of ${steps.size} steps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GradientProgress(
            progress = if (steps.isEmpty()) 0f else done.toFloat() / steps.size,
            colors = listOf(color, Color(0xFFFF5C93)),
            track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
        if (finished) {
            Pill("Done today", HomePalette.MintDeep, leading = Icons.Filled.Check)
        } else {
            Button(onClick = onStart, modifier = Modifier.heightIn(min = 44.dp)) {
                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (done > 0) "Resume" else "Start")
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Briefing
// ---------------------------------------------------------------------------------------------

@Composable
fun BriefingSection(
    prefs: UserPreferences,
    briefing: DailyBriefingSummary,
    weather: WeatherSnapshot?,
    todayIndex: Int,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    actions: HomeActions
) {
    var editBreakfast by remember { mutableStateOf(false) }
    var editOutfit by remember { mutableStateOf(false) }
    var addBring by remember { mutableStateOf(false) }

    HomeCard {
        SectionHeader(
            title = if (prefs.hasCompletedOnboarding) "Today's briefing" else HomeSection.BRIEFING.title,
            icon = Icons.Filled.AutoAwesome,
            tint = Color(0xFFFF7A59),
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed
        )
        AnimatedVisibility(visible = !collapsed) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                fun shown(item: BriefingItem) = HomeLayout.isBriefingItemShown(prefs, item)

                if (weather != null && shown(BriefingItem.WEATHER)) {
                    BriefingRow(
                        icon = weatherIcon(weather.weatherCode, weather.isDay),
                        tint = Color(0xFF1FA8E0),
                        label = "Weather",
                        value = buildString {
                            append("${weatherLabel(weather.weatherCode)}, ${weather.temperatureNow}°${weather.unit}")
                            append(" · high ${weather.high}°, low ${weather.low}°")
                            weather.precipitationChance?.takeIf { it >= 20 }?.let { append(" · $it% chance of rain") }
                        }
                    )
                }

                if (!prefs.hasCompletedOnboarding) {
                    Text(
                        "Tell Life about your mornings — breakfast, outfit, commute, what to bring — and " +
                            "they'll show up here each day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = actions.onOpenOnboarding) { Text("Set up my briefing") }
                    return@Column
                }

                if (prefs.mealPlanningEnabled && shown(BriefingItem.BREAKFAST)) {
                    BriefingRow(
                        icon = Icons.Filled.Restaurant,
                        tint = Color(0xFFF59E0B),
                        label = "Breakfast",
                        value = briefing.breakfastSuggestion ?: "Not planned",
                        onEdit = { editBreakfast = true }
                    )
                }
                if (shown(BriefingItem.OUTFIT)) {
                    BriefingRow(
                        icon = Icons.Filled.Checkroom,
                        tint = Color(0xFFF2508B),
                        label = "Outfit",
                        value = briefing.outfitReminder,
                        onEdit = { editOutfit = true }
                    )
                }
                if (shown(BriefingItem.COMMUTE)) {
                    BriefingRow(
                        icon = Icons.Filled.DirectionsCar,
                        tint = Color(0xFF12A89D),
                        label = briefing.leaveByLabel ?: "Today",
                        value = briefing.primaryCommitmentSummary,
                        onEdit = actions.onOpenProfile
                    )
                }
                if (shown(BriefingItem.BRING) && prefs.bringChecklist.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 6.dp)) {
                        IconBadge(Icons.Filled.Backpack, Color(0xFF7B5CFF), size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Bring", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                prefs.bringChecklist.forEach { item ->
                                    val checked = item in prefs.checkedBringItems
                                    FilterChip(
                                        selected = checked,
                                        onClick = { actions.onToggleBringItem(item) },
                                        label = { Text(item) },
                                        leadingIcon = if (checked) {
                                            { Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp)) }
                                        } else null
                                    )
                                }
                                AssistChip(
                                    onClick = { addBring = true },
                                    label = { Text("Add") },
                                    leadingIcon = { Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }
                if (shown(BriefingItem.SLEEP)) {
                    BriefingRow(
                        icon = Icons.Filled.Bedtime,
                        tint = Color(0xFF7446E0),
                        label = "Sleep",
                        value = briefing.sleepTargetLabel
                    )
                }
            }
        }
    }

    if (editBreakfast) {
        TextEditDialog(
            title = "Today's breakfast",
            initial = briefing.breakfastSuggestion.orEmpty(),
            suggestions = prefs.favoriteBreakfasts,
            onDismiss = { editBreakfast = false },
            onSave = { actions.onUpdateBreakfast(todayIndex, it); editBreakfast = false }
        )
    }
    if (editOutfit) {
        TextEditDialog(
            title = "Today's outfit",
            initial = briefing.outfitReminder,
            suggestions = emptyList(),
            onDismiss = { editOutfit = false },
            onSave = { actions.onUpdateOutfit(todayIndex, it); editOutfit = false }
        )
    }
    if (addBring) {
        TextEditDialog(
            title = "Add something to bring",
            initial = "",
            suggestions = emptyList(),
            onDismiss = { addBring = false },
            onSave = { actions.onAddBringItem(it); addBring = false }
        )
    }
}

@Composable
private fun BriefingRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: String,
    onEdit: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (onEdit != null) Modifier.clickable(role = Role.Button, onClickLabel = "Edit $label", onClick = onEdit) else Modifier)
            .heightIn(min = 52.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, tint, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        if (onEdit != null) {
            Icon(Icons.Filled.Edit, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun TextEditDialog(
    title: String,
    initial: String,
    suggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it.take(80) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { s -> AssistChip(onClick = { text = s }, label = { Text(s) }) }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------------------------------------------------------------------------------------------
// Wake-up alarm (honest status: Life can't ring yet)
// ---------------------------------------------------------------------------------------------

@Composable
fun AlarmSection(
    wakeTimeMinutes: Int,
    challengeLabel: String,
    nowMinutes: Int,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onChangeTime: () -> Unit,
    onTryChallenge: () -> Unit
) {
    HomeCard {
        SectionHeader(
            title = HomeSection.ALARM.title,
            icon = Icons.Filled.Alarm,
            tint = HomePalette.Coral,
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed
        )
        AnimatedVisibility(visible = !collapsed) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        TimeFormatting.formatMinutesOfDay(wakeTimeMinutes),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "in ${friendlyDuration(HomeInsights.minutesUntil(nowMinutes, wakeTimeMinutes))} · $challengeLabel challenge",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(HomePalette.Amber.copy(alpha = 0.14f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.WarningAmber, null, tint = Color(0xFFB77800), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Not ringing yet. Life can't sound a real alarm until the alarm update, " +
                            "so keep your phone's own alarm set for now.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onChangeTime) { Text("Change time") }
                    TextButton(onClick = onTryChallenge) { Text("Try the challenge") }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Quick add
// ---------------------------------------------------------------------------------------------

@Composable
fun QuickActionsSection(actions: HomeActions) {
    HomeCard(contentPadding = 14.dp) {
        Text("Quick add", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            QuickTile("Task", Icons.Filled.Add, Color(0xFF3E7BFA), Modifier.weight(1f), actions.onAddTask)
            QuickTile("Event", Icons.Filled.Event, Color(0xFFFF7A2F), Modifier.weight(1f), actions.onAddEvent)
            QuickTile("Routine", Icons.Filled.Repeat, Color(0xFF7B5CFF), Modifier.weight(1f), actions.onAddRoutine)
            QuickTile("Alarm", Icons.Filled.Alarm, HomePalette.Coral, Modifier.weight(1f), actions.onOpenProfile)
        }
    }
}

@Composable
private fun QuickTile(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(color.copy(alpha = 0.1f))
            .clickable(role = Role.Button, onClickLabel = "Add $label", onClick = onClick)
            .heightIn(min = 76.dp)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------------------------------------------------------------------------------------
// Evening review
// ---------------------------------------------------------------------------------------------

@Composable
fun ReviewSection(
    overview: DayOverview,
    missed: List<PlanTimelineItem>,
    tomorrow: TodaysPlanSummary,
    wakeTimeMinutes: Int,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onSeeTomorrow: () -> Unit,
    actions: HomeActions
) {
    HomeCard {
        SectionHeader(
            title = "How today went",
            icon = Icons.Filled.Bedtime,
            tint = Color(0xFF7446E0),
            collapsed = collapsed,
            onToggleCollapsed = onToggleCollapsed
        )
        AnimatedVisibility(visible = !collapsed) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!overview.hasPlan) {
                    Text(
                        "A quiet day with nothing planned. That counts as rest.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ReviewStat("Done", overview.doneCount, HomePalette.MintDeep, Modifier.weight(1f))
                        ReviewStat("Skipped", overview.skippedCount, Color(0xFFB77800), Modifier.weight(1f))
                        ReviewStat("Missed", missed.size, HomePalette.Coral, Modifier.weight(1f))
                    }
                }
                if (missed.isNotEmpty()) {
                    Text("Not done yet", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    missed.take(4).forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(itemColor(item)))
                            Spacer(Modifier.width(10.dp))
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = { actions.onMoveToTomorrow(item.taskId) }) {
                                Text(if (item.recurrence == TaskRecurrence.ONCE) "Tomorrow" else "Skip")
                            }
                            TextButton(onClick = { actions.onComplete(item.taskId) }) { Text("Done") }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CalendarMonth, null, tint = Color(0xFF7446E0), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tomorrow", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(
                        "Wake ${TimeFormatting.formatMinutesOfDay(wakeTimeMinutes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val tomorrowTimed = tomorrow.timeline.filterNot { it.isUntimed }
                if (tomorrow.timeline.isEmpty()) {
                    Text("Nothing planned yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    tomorrowTimed.take(3).forEach { item ->
                        Row {
                            Text(
                                TimeFormatting.formatMinutesOfDay(item.startTimeMinutes),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.width(72.dp)
                            )
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val more = tomorrow.timeline.size - minOf(3, tomorrowTimed.size)
                    if (more > 0) Text("+$more more", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onSeeTomorrow) {
                    Text("See tomorrow")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ReviewStat(label: String, value: Int, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.1f))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$value", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------------------------
// Another day's agenda (from the week strip)
// ---------------------------------------------------------------------------------------------

@Composable
fun DayAgendaSection(
    title: String,
    isPast: Boolean,
    plan: TodaysPlanSummary,
    actions: HomeActions,
    onBackToToday: () -> Unit
) {
    HomeCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.CalendarMonth, Color(0xFF3E7BFA))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        plan.timeline.isEmpty() -> "Nothing planned"
                        isPast -> "What was planned"
                        else -> "${plan.timeline.size} planned · ${friendlyDuration(plan.timeline.filterNot { it.isUntimed }.sumOf { it.estimatedMinutes })}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onBackToToday) { Icon(Icons.Filled.Close, "Back to today") }
        }
        plan.timeline.filterNot { it.isUntimed }.forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(TimeFormatting.formatMinutesOfDay(item.startTimeMinutes), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(72.dp))
                Box(Modifier.width(4.dp).heightIn(min = 28.dp).clip(CircleShape).background(itemColor(item)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${itemKindLabel(item)} · ${friendlyDuration(item.estimatedMinutes)}", style = MaterialTheme.typography.bodySmall, color = itemColor(item))
                }
                if (item.isFixedCommitment) Icon(Icons.Filled.Lock, "Fixed", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val untimed = plan.timeline.filter { it.isUntimed }
        if (untimed.isNotEmpty()) {
            Text("Anytime: " + untimed.joinToString { it.title }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!isPast) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = actions.onAddTask) { Text("Add task") }
                OutlinedButton(onClick = actions.onAddEvent) { Text("Add event") }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Setup / sample-data prompt
// ---------------------------------------------------------------------------------------------

@Composable
fun SetupPrompt(hasSampleData: Boolean, sampleCount: Int, actions: HomeActions) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFFFE3D3), Color(0xFFFFF1C9))))
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (hasSampleData) "You're looking at sample items" else "Make Life yours",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF3B1F0B)
            )
            Text(
                if (hasSampleData) "$sampleCount sample item(s). Clear them when you're ready." else "2-minute setup: sleep, work or classes, meals.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF5C3A1E)
            )
        }
        if (hasSampleData) {
            TextButton(onClick = actions.onClearSample) { Text("Clear", color = Color(0xFF8A3B12)) }
        }
        Button(onClick = actions.onOpenOnboarding) { Text("Set up") }
        if (!hasSampleData) {
            IconButton(onClick = actions.onDismissSetup) {
                Icon(Icons.Filled.Close, "Dismiss", tint = Color(0xFF5C3A1E))
            }
        }
    }
}
