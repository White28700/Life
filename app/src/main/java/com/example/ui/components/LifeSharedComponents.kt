package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.RoutineCategory
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskRecurrence
import com.example.domain.scheduling.TimeFormatting
import com.example.domain.scheduling.WeekdaySchedule
import com.example.ui.theme.HouseholdOlive
import com.example.ui.theme.MorningWarm
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.SchoolViolet
import com.example.ui.theme.SuccessMoss
import com.example.ui.theme.WorkTeal
import com.example.ui.theme.XpAmber
import com.example.ui.theme.XpGold

fun taskCategoryIcon(category: TaskCategory): ImageVector = when (category) {
    TaskCategory.ROUTINE -> Icons.Filled.SelfImprovement
    TaskCategory.WORK -> Icons.Filled.Work
    TaskCategory.SCHOOL -> Icons.Filled.School
    TaskCategory.HOUSEHOLD -> Icons.Filled.CleaningServices
    TaskCategory.PERSONAL -> Icons.Filled.Star
    TaskCategory.MEAL -> Icons.Filled.Restaurant
    TaskCategory.WELLNESS -> Icons.Filled.DirectionsRun
}

fun taskCategoryColor(category: TaskCategory): Color = when (category) {
    TaskCategory.ROUTINE -> MorningWarm
    TaskCategory.WORK -> WorkTeal
    TaskCategory.SCHOOL -> SchoolViolet
    TaskCategory.HOUSEHOLD -> HouseholdOlive
    TaskCategory.PERSONAL -> XpAmber
    TaskCategory.MEAL -> MorningWarm
    TaskCategory.WELLNESS -> SuccessMoss
}

fun routineCategoryIcon(category: RoutineCategory): ImageVector = when (category) {
    RoutineCategory.MORNING -> Icons.Filled.WbSunny
    RoutineCategory.NIGHTTIME -> Icons.Filled.Bedtime
    RoutineCategory.WORK -> Icons.Filled.Work
    RoutineCategory.SCHOOL -> Icons.Filled.School
    RoutineCategory.CUSTOM -> Icons.Filled.Home
}

fun routineCategoryColor(category: RoutineCategory): Color = when (category) {
    RoutineCategory.MORNING -> MorningWarm
    RoutineCategory.NIGHTTIME -> NightIndigo
    RoutineCategory.WORK -> WorkTeal
    RoutineCategory.SCHOOL -> SchoolViolet
    RoutineCategory.CUSTOM -> SuccessMoss
}

/**
 * Distinct, non-intrusive badge marking auto-seeded sample records vs. user-created personal items.
 */
@Composable
fun SampleBadge(
    label: String = "Sample",
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = XpGold.copy(alpha = 0.28f),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF6B4300),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

/**
 * Accessible Mon-Sun recurring weekday picker with quick preset chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeekdaySelectorRow(
    daysMask: Int,
    onDaysMaskChange: (Int) -> Unit,
    label: String = "Repeats every week on",
    showPresets: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = WeekdaySchedule.formatDaysShort(daysMask),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TimeFormatting.WEEKDAY_SHORT.forEachIndexed { idx, shortName ->
                val selected = WeekdaySchedule.isScheduledOnDay(daysMask, idx)
                FilterChip(
                    selected = selected,
                    onClick = { onDaysMaskChange(WeekdaySchedule.toggleDay(daysMask, idx)) },
                    label = { Text(shortName) }
                )
            }
        }
        if (showPresets) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(onClick = { onDaysMaskChange(WeekdaySchedule.WEEKDAYS) }) {
                    Text("Mon–Fri")
                }
                OutlinedButton(onClick = { onDaysMaskChange(WeekdaySchedule.MWF) }) {
                    Text("MWF")
                }
                OutlinedButton(onClick = { onDaysMaskChange(WeekdaySchedule.TTH) }) {
                    Text("Tue/Thu")
                }
                OutlinedButton(onClick = { onDaysMaskChange(WeekdaySchedule.ALL_DAYS) }) {
                    Text("Daily")
                }
            }
        }
    }
}

/**
 * Confirmation dialog for safely clearing ONLY sample records while protecting personal data & earned progress.
 */
@Composable
fun ClearSampleDataDialog(
    personalItemCount: Int,
    sampleItemCount: Int,
    canResetDemoStats: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (resetDemoStatsIfUntouched: Boolean) -> Unit
) {
    var resetDemoStats by remember(canResetDemoStats) { mutableStateOf(canResetDemoStats) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Remove Sample Data?",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Life will remove $sampleItemCount sample item(s) and stop auto-loading sample schedules on future launches. Your $personalItemCount personal item(s) will stay completely untouched.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (canResetDemoStats) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = resetDemoStats,
                                onCheckedChange = { resetDemoStats = it }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Reset starter demo XP & streak to 0",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Available only before you earn personal XP",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Your personal XP and streaks are protected and will not be reset.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(canResetDemoStats && resetDemoStats)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_clear_sample_button")
            ) {
                Text("Remove Sample Only")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun TimeAdjusterRow(
    label: String,
    minutesOfDay: Int,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    stepMinutes: Int = 15
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = TimeFormatting.formatMinutesOfDay(minutesOfDay),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onMinutesChange(((minutesOfDay - stepMinutes) % 1440 + 1440) % 1440) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Decrease $label by $stepMinutes minutes"
                    )
                }
                IconButton(
                    onClick = { onMinutesChange((minutesOfDay + stepMinutes) % 1440) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Increase $label by $stepMinutes minutes"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    initialTask: LifeTask? = null,
    fixedRoutineId: Long? = null,
    initialDaysMask: Int = WeekdaySchedule.ALL_DAYS,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        title: String,
        description: String,
        routineId: Long?,
        category: TaskCategory,
        priority: TaskPriority,
        recurrence: TaskRecurrence,
        scheduledTimeMinutes: Int?,
        estimatedMinutes: Int,
        xpReward: Int,
        isFixedCommitment: Boolean,
        locationOrNote: String,
        reminderEnabled: Boolean,
        daysMask: Int?
    ) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var description by remember { mutableStateOf(initialTask?.description ?: "") }
    var category by remember {
        mutableStateOf(
            initialTask?.category
                ?: if (fixedRoutineId != null) TaskCategory.ROUTINE else TaskCategory.PERSONAL
        )
    }
    var priority by remember {
        mutableStateOf(initialTask?.priority ?: TaskPriority.MEDIUM)
    }
    var recurrence by remember {
        mutableStateOf(initialTask?.recurrence ?: TaskRecurrence.DAILY)
    }
    var daysMask by remember { mutableIntStateOf(initialDaysMask) }
    var hasScheduledTime by remember {
        mutableStateOf(initialTask?.scheduledTimeMinutes != null || fixedRoutineId == null)
    }
    var scheduledTimeMinutes by remember {
        mutableIntStateOf(initialTask?.scheduledTimeMinutes ?: 540)
    }
    var estimatedMinutes by remember { mutableIntStateOf(initialTask?.estimatedMinutes ?: 15) }
    var xpReward by remember { mutableIntStateOf(initialTask?.xpReward ?: 15) }
    var isFixedCommitment by remember { mutableStateOf(initialTask?.isFixedCommitment ?: false) }
    var locationOrNote by remember { mutableStateOf(initialTask?.locationOrNote ?: "") }
    var reminderEnabled by remember { mutableStateOf(initialTask?.reminderEnabled ?: false) }

    val resolvedRoutineId = initialTask?.routineId ?: fixedRoutineId

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = when {
                        initialTask != null && initialTask.id == 0L && initialTask.isFixedCommitment -> "New Event"
                        initialTask != null && initialTask.id == 0L -> "New Task"
                        initialTask != null && resolvedRoutineId != null -> "Edit Routine Step"
                        initialTask != null -> "Edit Task"
                        fixedRoutineId != null -> "Add Routine Step"
                        else -> "New Task"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
                if (initialTask?.isSampleData == true) {
                    Text(
                        text = "Saving converts this sample item into your personal data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (resolvedRoutineId != null) "Step name" else "Task name") },
                    placeholder = { Text("e.g., Wash dishes, Read 20 pages") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (resolvedRoutineId == null) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaskCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }

                    Text(
                        text = "Recurrence",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaskRecurrence.entries.forEach { rec ->
                            FilterChip(
                                selected = recurrence == rec,
                                onClick = { recurrence = rec },
                                label = { Text(rec.label) }
                            )
                        }
                    }

                    if (recurrence == TaskRecurrence.WEEKLY || recurrence == TaskRecurrence.CUSTOM) {
                        WeekdaySelectorRow(
                            daysMask = daysMask,
                            onDaysMaskChange = { daysMask = it },
                            showPresets = true
                        )
                    }
                    val recurrenceHint = when (recurrence) {
                        TaskRecurrence.ONCE ->
                            "Shows until you complete it, then moves to your history."
                        TaskRecurrence.MONTHLY ->
                            "Repeats on the same date each month, starting from the day it was added."
                        else -> null
                    }
                    if (recurrenceHint != null) {
                        Text(
                            text = recurrenceHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "Priority",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { prio ->
                        FilterChip(
                            selected = priority == prio,
                            onClick = { priority = prio },
                            label = { Text(prio.label) }
                        )
                    }
                }

                // Estimated duration & XP row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { estimatedMinutes = (estimatedMinutes - 5).coerceAtLeast(5) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease duration")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Est.", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "${estimatedMinutes}m",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = { estimatedMinutes = (estimatedMinutes + 5).coerceAtMost(480) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase duration")
                            }
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { xpReward = (xpReward - 5).coerceAtLeast(5) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease XP")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Reward", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "+${xpReward} XP",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = { xpReward = (xpReward + 5).coerceAtMost(100) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase XP")
                            }
                        }
                    }
                }

                if (resolvedRoutineId == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Schedule specific time", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = hasScheduledTime,
                            onCheckedChange = { hasScheduledTime = it }
                        )
                    }

                    if (hasScheduledTime) {
                        TimeAdjusterRow(
                            label = "Scheduled time",
                            minutesOfDay = scheduledTimeMinutes,
                            onMinutesChange = { scheduledTimeMinutes = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fixed commitment", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Smart reschedule won't move this item",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = isFixedCommitment,
                            onCheckedChange = { isFixedCommitment = it }
                        )
                    }

                    OutlinedTextField(
                        value = locationOrNote,
                        onValueChange = { locationOrNote = it },
                        label = { Text("Location or bring note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Include reminder check-in", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialTask?.id ?: 0L,
                        title,
                        description,
                        resolvedRoutineId,
                        category,
                        priority,
                        recurrence,
                        if (resolvedRoutineId == null && hasScheduledTime) scheduledTimeMinutes else initialTask?.scheduledTimeMinutes,
                        estimatedMinutes,
                        xpReward,
                        isFixedCommitment,
                        locationOrNote,
                        reminderEnabled,
                        if (resolvedRoutineId == null && (recurrence == TaskRecurrence.WEEKLY || recurrence == TaskRecurrence.CUSTOM)) daysMask else null
                    )
                    onDismiss()
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_task_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineEditorDialog(
    initialRoutine: LifeRoutine? = null,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        name: String,
        description: String,
        category: RoutineCategory,
        startTimeMinutes: Int,
        xpReward: Int,
        daysMask: Int
    ) -> Unit
) {
    var name by remember { mutableStateOf(initialRoutine?.name ?: "") }
    var description by remember { mutableStateOf(initialRoutine?.description ?: "") }
    var category by remember {
        mutableStateOf(initialRoutine?.category ?: RoutineCategory.CUSTOM)
    }
    var startTimeMinutes by remember { mutableIntStateOf(initialRoutine?.startTimeMinutes ?: 420) }
    var xpReward by remember { mutableIntStateOf(initialRoutine?.xpReward ?: 25) }
    var daysMask by remember { mutableIntStateOf(initialRoutine?.daysMask ?: WeekdaySchedule.ALL_DAYS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (initialRoutine == null) "New Routine" else "Edit Routine",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (initialRoutine?.isSampleData == true) {
                    Text(
                        text = "Saving converts this sample routine into your personal routine.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine name") },
                    placeholder = { Text("e.g., After-Work Decompress") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("routine_name_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Goal or note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoutineCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                TimeAdjusterRow(
                    label = "Start time",
                    minutesOfDay = startTimeMinutes,
                    onMinutesChange = { startTimeMinutes = it }
                )

                WeekdaySelectorRow(
                    daysMask = daysMask,
                    onDaysMaskChange = { daysMask = it },
                    label = "Active days",
                    showPresets = false
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Completion bonus XP", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { xpReward = (xpReward - 5).coerceAtLeast(10) }) {
                            Text("-5")
                        }
                        Text(
                            text = "+$xpReward XP",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        OutlinedButton(onClick = { xpReward = (xpReward + 5).coerceAtMost(100) }) {
                            Text("+5")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialRoutine?.id ?: 0L,
                        name,
                        description,
                        category,
                        startTimeMinutes,
                        xpReward,
                        daysMask
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_routine_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
