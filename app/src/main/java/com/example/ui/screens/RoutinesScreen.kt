package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.RoutineCategory
import com.example.domain.model.RoutineSchedule
import com.example.domain.scheduling.TimeFormatting
import com.example.domain.scheduling.WeekdaySchedule
import com.example.ui.LifeUiState
import com.example.ui.components.SampleBadge
import com.example.ui.components.routineCategoryColor
import com.example.ui.components.routineCategoryIcon

@Composable
fun RoutinesScreen(
    uiState: LifeUiState,
    onCreateRoutine: () -> Unit,
    onEditRoutine: (LifeRoutine) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    onToggleRoutineEnabled: (Long) -> Unit,
    onAddStepToRoutine: (Long) -> Unit,
    onEditTask: (LifeTask) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onToggleTask: (Long) -> Unit,
    onReorderStep: (routineId: Long, taskId: Long, moveUp: Boolean) -> Unit,
    onOpenSleepSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<RoutineCategory?>(null) }
    var activeRunnerRoutineId by remember { mutableStateOf<Long?>(null) }

    val filteredRoutines = remember(uiState.routines, selectedCategory) {
        if (selectedCategory == null) uiState.routines
        else uiState.routines.filter { it.routine.category == selectedCategory }
    }

    val activeRunnerRoutine = uiState.routines.firstOrNull { it.routine.id == activeRunnerRoutineId }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Routines",
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Text(
                            text = "Step-by-step guidance saved locally",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onCreateRoutine,
                        modifier = Modifier.testTag("add_routine_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }

            // Sleep Sanctuary Banner
            item {
                Card(
                    onClick = onOpenSleepSettings,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_sleep_sanctuary),
                            contentDescription = stringResource(R.string.cd_sleep_sanctuary),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xCC131B36), Color(0x881C274B))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "SLEEP SANCTUARY",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCED8F8)
                            )
                            Text(
                                text = "${TimeFormatting.formatMinutesOfDay(uiState.preferences.bedtimeMinutes)} – ${TimeFormatting.formatMinutesOfDay(uiState.preferences.wakeTimeMinutes)} (${uiState.sleepAssessment.formattedDuration})",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = "Tap to adjust sleep hours (5h min) & focus apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Category Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") }
                        )
                    }
                    items(RoutineCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (filteredRoutines.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No routines in this view yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Create a custom routine to guide your mornings, work prep, or evening wind-down.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onCreateRoutine) {
                                Text("Create Routine")
                            }
                        }
                    }
                }
            } else {
                items(filteredRoutines, key = { it.routine.id }) { rwt ->
                    RoutineCard(
                        routineWithTasks = rwt,
                        onStartFocus = { activeRunnerRoutineId = rwt.routine.id },
                        onToggleEnabled = { onToggleRoutineEnabled(rwt.routine.id) },
                        onEditRoutine = { onEditRoutine(rwt.routine) },
                        onDeleteRoutine = { onDeleteRoutine(rwt.routine.id) },
                        onAddStep = { onAddStepToRoutine(rwt.routine.id) },
                        onToggleStep = onToggleTask,
                        onEditStep = onEditTask,
                        onDeleteStep = onDeleteTask,
                        onMoveStep = { taskId, moveUp -> onReorderStep(rwt.routine.id, taskId, moveUp) }
                    )
                }
            }
        }
    }

    // Guided One-Step-At-A-Time Routine Focus Modal
    if (activeRunnerRoutine != null) {
        GuidedRoutineFocusDialog(
            routineWithTasks = activeRunnerRoutine,
            onCompleteStep = { taskId -> onToggleTask(taskId) },
            onDismiss = { activeRunnerRoutineId = null }
        )
    }
}

@Composable
private fun RoutineCard(
    routineWithTasks: RoutineSchedule,
    onStartFocus: () -> Unit,
    onToggleEnabled: () -> Unit,
    onEditRoutine: () -> Unit,
    onDeleteRoutine: () -> Unit,
    onAddStep: () -> Unit,
    onToggleStep: (Long) -> Unit,
    onEditStep: (LifeTask) -> Unit,
    onDeleteStep: (Long) -> Unit,
    onMoveStep: (taskId: Long, moveUp: Boolean) -> Unit
) {
    val routine = routineWithTasks.routine
    val steps = routineWithTasks.sortedSteps
    val category = routine.category
    val accent = routineCategoryColor(category)
    val progress = if (steps.isEmpty()) 0f else routineWithTasks.completedCount.toFloat() / steps.size.toFloat()

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("routine_card_${routine.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = routineCategoryIcon(category),
                            contentDescription = null,
                            tint = accent
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = routine.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (routine.isSampleData) {
                            SampleBadge()
                        }
                    }
                    Text(
                        text = "${TimeFormatting.formatMinutesOfDay(routine.startTimeMinutes)} • ${WeekdaySchedule.formatDaysShort(routine.daysMask)} • ${TimeFormatting.formatDurationShort(routineWithTasks.totalEstimatedMinutes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = routine.isEnabled,
                    onCheckedChange = { onToggleEnabled() }
                )
            }

            if (routine.description.isNotBlank()) {
                Text(
                    text = routine.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (steps.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onStartFocus,
                    enabled = steps.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("focus_routine_${routine.id}")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Guide Me")
                }
                OutlinedButton(
                    onClick = onAddStep,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Step")
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEditRoutine, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.cd_edit_item))
                }
                IconButton(onClick = onDeleteRoutine, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (steps.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEachIndexed { idx, step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onToggleStep(step.id) },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = if (step.isCompletedToday) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = stringResource(R.string.cd_complete_task),
                                    tint = if (step.isCompletedToday) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = step.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (step.isCompletedToday) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (step.isCompletedToday) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (step.isSampleData) {
                                        SampleBadge()
                                    }
                                }
                                Text(
                                    text = "${step.estimatedMinutes} min • +${step.xpReward} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (idx > 0) {
                                IconButton(
                                    onClick = { onMoveStep(step.id, true) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ArrowUpward,
                                        contentDescription = stringResource(R.string.cd_move_up),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (idx < steps.lastIndex) {
                                IconButton(
                                    onClick = { onMoveStep(step.id, false) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ArrowDownward,
                                        contentDescription = stringResource(R.string.cd_move_down),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onEditStep(step) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_item),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteStep(step.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.cd_delete_item),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Guided Focus Mode: shows ONE active step at a time with subtle "Coming up next" preview,
 * automatically advancing when completed.
 */
@Composable
internal fun GuidedRoutineFocusDialog(
    routineWithTasks: RoutineSchedule,
    onCompleteStep: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val steps = routineWithTasks.sortedSteps
    val remaining = steps.filterNot { it.isCompletedToday }
    val current = remaining.firstOrNull()
    val next = remaining.drop(1).firstOrNull()
    val completedCount = steps.size - remaining.size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = routineWithTasks.routine.name,
                    style = MaterialTheme.typography.headlineSmall
                )
                LinearProgressIndicator(
                    progress = { if (steps.isEmpty()) 1f else completedCount.toFloat() / steps.size.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "$completedCount of ${steps.size} steps completed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            if (current == null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Routine complete!",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Great follow-through. You earned your routine bonus XP.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "DOING NOW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (current.description.isNotBlank()) {
                                Text(
                                    text = current.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Text(
                                text = "Estimated ${current.estimatedMinutes} min • +${current.xpReward} XP",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    if (next != null) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "COMING UP NEXT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${next.title} (${next.estimatedMinutes} min)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (current != null) {
                Button(
                    onClick = { onCompleteStep(current.id) },
                    modifier = Modifier.testTag("complete_routine_step_button")
                ) {
                    Text("Done — Next Step")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Finish")
                }
            }
        },
        dismissButton = {
            if (current != null) {
                TextButton(onClick = onDismiss) {
                    Text("Pause")
                }
            }
        }
    )
}
