package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.LifeTask
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskRecurrence
import com.example.domain.scheduling.DailyPlanScheduler
import com.example.domain.scheduling.TimeFormatting
import com.example.domain.scheduling.WeekdaySchedule
import com.example.ui.LifeUiState
import com.example.ui.components.SampleBadge
import com.example.ui.components.TimeAdjusterRow
import com.example.ui.components.WeekdaySelectorRow
import com.example.ui.components.taskCategoryColor

@Composable
fun TasksScreen(
    uiState: LifeUiState,
    onAddTask: () -> Unit,
    onEditTask: (LifeTask) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onToggleTask: (Long) -> Unit,
    onUpdateBreakfast: (dayIndex: Int, meal: String) -> Unit,
    onUpdateMealSettings: (enabled: Boolean, favoriteBreakfasts: List<String>?, mealPreferencesNote: String?) -> Unit,
    onAddFavoriteBreakfast: (String) -> Unit,
    onRemoveFavoriteBreakfast: (String) -> Unit,
    onUpdateOutfit: (dayIndex: Int, rule: String) -> Unit,
    onToggleBringItem: (String) -> Unit,
    onAddBringItem: (String) -> Unit,
    onRemoveBringItem: (String) -> Unit,
    onUpdateWorkProfile: (
        workplace: String,
        jobTitle: String,
        shiftStart: Int,
        shiftEnd: Int,
        commute: Int,
        workDaysMask: Int,
        syncToSchedule: Boolean
    ) -> Unit,
    onUpdateStudentProfile: (String, String, String, Int, Int) -> Unit,
    onSaveCollegeClass: (
        existingTaskId: Long,
        className: String,
        location: String,
        startTimeMinutes: Int,
        durationMinutes: Int,
        daysMask: Int,
        reminderEnabled: Boolean
    ) -> Unit,
    onDeleteCollegeClass: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    val sections = listOf("Tasks", "Meals", "Work & Outfit", "Student")

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tasks & Life Tools",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Household, meals, work shifts, and recurring classes",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedSection == 0) {
                    FilledTonalButton(
                        onClick = onAddTask,
                        modifier = Modifier.testTag("add_task_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Task")
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedSection,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                sections.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedSection == idx,
                        onClick = { selectedSection = idx },
                        text = { Text(label) }
                    )
                }
            }

            when (selectedSection) {
                0 -> TasksListSection(
                    tasks = uiState.standaloneTasks,
                    taskWeekdays = uiState.preferences.taskWeekdays,
                    onToggleTask = onToggleTask,
                    onEditTask = onEditTask,
                    onDeleteTask = onDeleteTask,
                    onAddTask = onAddTask
                )
                1 -> MealPlannerSection(
                    uiState = uiState,
                    onUpdateBreakfast = onUpdateBreakfast,
                    onUpdateMealSettings = onUpdateMealSettings,
                    onAddFavoriteBreakfast = onAddFavoriteBreakfast,
                    onRemoveFavoriteBreakfast = onRemoveFavoriteBreakfast
                )
                2 -> WorkAndOutfitSection(
                    uiState = uiState,
                    onUpdateOutfit = onUpdateOutfit,
                    onToggleBringItem = onToggleBringItem,
                    onAddBringItem = onAddBringItem,
                    onRemoveBringItem = onRemoveBringItem,
                    onUpdateWorkProfile = onUpdateWorkProfile
                )
                else -> StudentModeSection(
                    uiState = uiState,
                    onUpdateStudentProfile = onUpdateStudentProfile,
                    onSaveCollegeClass = onSaveCollegeClass,
                    onDeleteCollegeClass = onDeleteCollegeClass
                )
            }
        }
    }
}

@Composable
private fun TasksListSection(
    tasks: List<LifeTask>,
    taskWeekdays: Map<Long, Int>,
    onToggleTask: (Long) -> Unit,
    onEditTask: (LifeTask) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onAddTask: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<TaskCategory?>(null) }

    val filtered = remember(tasks, selectedCategory) {
        if (selectedCategory == null) tasks
        else tasks.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${tasks.size})") }
                    )
                }
                items(TaskCategory.entries.filter { it != TaskCategory.ROUTINE }) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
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
                        Text("No tasks here yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Add household chores, personal goals, errands, recurring shifts, or classes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onAddTask) {
                            Text("Create Task")
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { task ->
                val cat = task.category
                val accent = taskCategoryColor(cat)
                val prio = task.priority
                val rec = task.recurrence
                val recurringDaysLabel = if (rec == TaskRecurrence.WEEKLY) {
                    WeekdaySchedule.formatDaysShort(taskWeekdays[task.id] ?: WeekdaySchedule.ALL_DAYS)
                } else {
                    null
                }

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (task.isCompletedToday) MaterialTheme.colorScheme.surfaceContainerLow
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_item_card_${task.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onToggleTask(task.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (task.isCompletedToday) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = stringResource(R.string.cd_complete_task),
                                tint = if (task.isCompletedToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    textDecoration = if (task.isCompletedToday) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (task.isSampleData) {
                                    SampleBadge()
                                }
                            }
                            if (task.description.isNotBlank()) {
                                Text(
                                    text = task.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accent.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = buildString {
                                        if (recurringDaysLabel != null) {
                                            append(recurringDaysLabel)
                                        } else {
                                            append(rec.label)
                                        }
                                        append(" • ")
                                        append(prio.label)
                                        task.scheduledTimeMinutes?.let {
                                            append(" • ${TimeFormatting.formatMinutesOfDay(it)}")
                                        }
                                        append(" • +${task.xpReward} XP")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onEditTask(task) }, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.cd_edit_item),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(onClick = { onDeleteTask(task.id) }, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.cd_delete_item),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealPlannerSection(
    uiState: LifeUiState,
    onUpdateBreakfast: (dayIndex: Int, meal: String) -> Unit,
    onUpdateMealSettings: (enabled: Boolean, favoriteBreakfasts: List<String>?, mealPreferencesNote: String?) -> Unit,
    onAddFavoriteBreakfast: (String) -> Unit,
    onRemoveFavoriteBreakfast: (String) -> Unit
) {
    val prefs = uiState.preferences
    var editingDay by remember { mutableStateOf<Int?>(null) }
    var draftMeal by remember { mutableStateOf("") }
    var newFavorite by remember { mutableStateOf("") }
    var mealNoteDraft by remember(prefs.mealPreferencesNote) { mutableStateOf(prefs.mealPreferencesNote) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Master Meal Planning Toggle
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Meal & Breakfast Suggestions",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (prefs.mealPlanningEnabled) {
                                "Shown on Home and Schedule. Customize favorites and daily meals below."
                            } else {
                                "Paused — hidden from Home and Schedule until you turn it back on."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Switch(
                        checked = prefs.mealPlanningEnabled,
                        onCheckedChange = { enabled -> onUpdateMealSettings(enabled, null, null) },
                        modifier = Modifier.testTag("meal_planning_toggle")
                    )
                }
            }
        }

        // Favorite Breakfast Options & Dietary Note
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Favorite Breakfast Options", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Save your go-to breakfasts for one-tap picking when planning your week.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (prefs.favoriteBreakfasts.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            prefs.favoriteBreakfasts.forEach { fav ->
                                InputChip(
                                    selected = true,
                                    onClick = { onRemoveFavoriteBreakfast(fav) },
                                    label = { Text(fav) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove $fav",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newFavorite,
                            onValueChange = { newFavorite = it },
                            placeholder = { Text("Add favorite (e.g., Overnight oats)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                onAddFavoriteBreakfast(newFavorite)
                                newFavorite = ""
                            },
                            enabled = newFavorite.isNotBlank()
                        ) {
                            Text("Add")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    OutlinedTextField(
                        value = mealNoteDraft,
                        onValueChange = { mealNoteDraft = it },
                        label = { Text("Dietary or meal preference note") },
                        placeholder = { Text("e.g., High protein, dairy-free, quick 10-min prep") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilledTonalButton(
                        onClick = {
                            onUpdateMealSettings(prefs.mealPlanningEnabled, null, mealNoteDraft)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Meal Preferences")
                    }
                }
            }
        }

        // Weekly Mon-Sun Breakfast Rotation
        item {
            Text(
                text = "Weekly Breakfast Schedule",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(7) { dayIdx ->
            val meal = prefs.breakfastPlan.getOrElse(dayIdx) { "Flexible breakfast" }
            Card(
                onClick = {
                    editingDay = dayIdx
                    draftMeal = meal
                },
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = TimeFormatting.WEEKDAY_FULL[dayIdx],
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = meal,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Edit ${TimeFormatting.WEEKDAY_FULL[dayIdx]} meal",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    val activeDay = editingDay
    if (activeDay != null) {
        AlertDialog(
            onDismissRequest = { editingDay = null },
            title = { Text("${TimeFormatting.WEEKDAY_FULL[activeDay]} Breakfast") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftMeal,
                        onValueChange = { draftMeal = it },
                        label = { Text("Meal idea") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (prefs.favoriteBreakfasts.isNotEmpty()) {
                        Text(
                            text = "Quick pick from favorites",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            prefs.favoriteBreakfasts.forEach { fav ->
                                FilterChip(
                                    selected = draftMeal.equals(fav, ignoreCase = true),
                                    onClick = { draftMeal = fav },
                                    label = { Text(fav) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateBreakfast(activeDay, draftMeal)
                    editingDay = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingDay = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun WorkAndOutfitSection(
    uiState: LifeUiState,
    onUpdateOutfit: (dayIndex: Int, rule: String) -> Unit,
    onToggleBringItem: (String) -> Unit,
    onAddBringItem: (String) -> Unit,
    onRemoveBringItem: (String) -> Unit,
    onUpdateWorkProfile: (String, String, Int, Int, Int, Int, Boolean) -> Unit
) {
    val prefs = uiState.preferences
    var workplace by remember(prefs.workplace) { mutableStateOf(prefs.workplace) }
    var jobTitle by remember(prefs.jobTitle) { mutableStateOf(prefs.jobTitle) }
    var shiftStart by remember(prefs.shiftStartMinutes) { mutableIntStateOf(prefs.shiftStartMinutes) }
    var shiftEnd by remember(prefs.shiftEndMinutes) { mutableIntStateOf(prefs.shiftEndMinutes) }
    var commute by remember(prefs.commuteMinutes) { mutableIntStateOf(prefs.commuteMinutes) }
    var workDaysMask by remember(prefs.workDaysMask) { mutableIntStateOf(prefs.workDaysMask) }
    var syncToSchedule by remember { mutableStateOf(true) }

    var newBringItem by remember { mutableStateOf("") }
    var editingOutfitDay by remember { mutableStateOf<Int?>(null) }
    var draftOutfit by remember { mutableStateOf("") }

    val leaveBy = TimeFormatting.calculateLeaveByMinutes(shiftStart, commute)
    val shiftLength = ((shiftEnd - shiftStart) + 1440) % 1440

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Work Shift & Recurring Weekly Schedule
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Work, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Recurring Work Schedule & Commute", style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Leave by ${TimeFormatting.formatMinutesOfDay(leaveBy)} • Shift: ${TimeFormatting.formatDurationShort(shiftLength)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Repeats every week on ${WeekdaySchedule.formatDaysShort(workDaysMask)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = workplace,
                        onValueChange = { workplace = it },
                        label = { Text("Workplace") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = jobTitle,
                        onValueChange = { jobTitle = it },
                        label = { Text("Job title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TimeAdjusterRow(label = "Shift start", minutesOfDay = shiftStart, onMinutesChange = { shiftStart = it })
                    TimeAdjusterRow(label = "Shift end", minutesOfDay = shiftEnd, onMinutesChange = { shiftEnd = it })
                    WeekdaySelectorRow(
                        daysMask = workDaysMask,
                        onDaysMaskChange = { workDaysMask = it },
                        label = "Workdays (repeats weekly)",
                        showPresets = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Commute: $commute min", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { commute = (commute - 5).coerceAtLeast(0) }) { Text("-5m") }
                            FilledTonalButton(onClick = { commute = (commute + 5).coerceAtMost(180) }) { Text("+5m") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sync recurring shift to Schedule", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Automatically shows on your selected weekdays every week",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = syncToSchedule,
                            onCheckedChange = { syncToSchedule = it }
                        )
                    }
                    Button(
                        onClick = {
                            onUpdateWorkProfile(
                                workplace,
                                jobTitle,
                                shiftStart,
                                shiftEnd,
                                commute,
                                workDaysMask,
                                syncToSchedule
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_work_schedule_button")
                    ) {
                        Text("Save Recurring Work Schedule")
                    }
                }
            }
        }

        // Daily Bring Checklist
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Don't Forget to Bring", style = MaterialTheme.typography.titleMedium)
                    prefs.bringChecklist.forEach { item ->
                        val checked = item in prefs.checkedBringItems
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onToggleBringItem(item) }, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = if (checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                    contentDescription = "Toggle $item",
                                    tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onRemoveBringItem(item) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove $item", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newBringItem,
                            onValueChange = { newBringItem = it },
                            placeholder = { Text("Add item (e.g., Umbrella)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                onAddBringItem(newBringItem)
                                newBringItem = ""
                            },
                            enabled = newBringItem.isNotBlank()
                        ) {
                            Text("Add")
                        }
                    }
                }
            }
        }

        // Weekly Dress Code & Outfit Reminders
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Checkroom, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Daily Outfit Reminders", style = MaterialTheme.typography.titleMedium)
                    }
                    prefs.outfitRules.forEachIndexed { idx, rule ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = TimeFormatting.WEEKDAY_FULL[idx],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(text = rule, style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(
                                onClick = {
                                    editingOutfitDay = idx
                                    draftOutfit = rule
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit outfit", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    val activeDay = editingOutfitDay
    if (activeDay != null) {
        AlertDialog(
            onDismissRequest = { editingOutfitDay = null },
            title = { Text("${TimeFormatting.WEEKDAY_FULL[activeDay]} Outfit Rule") },
            text = {
                OutlinedTextField(
                    value = draftOutfit,
                    onValueChange = { draftOutfit = it },
                    label = { Text("Dress code or theme") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateOutfit(activeDay, draftOutfit)
                    editingOutfitDay = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingOutfitDay = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StudentModeSection(
    uiState: LifeUiState,
    onUpdateStudentProfile: (String, String, String, Int, Int) -> Unit,
    onSaveCollegeClass: (
        existingTaskId: Long,
        className: String,
        location: String,
        startTimeMinutes: Int,
        durationMinutes: Int,
        daysMask: Int,
        reminderEnabled: Boolean
    ) -> Unit,
    onDeleteCollegeClass: (Long) -> Unit
) {
    val prefs = uiState.preferences
    var schoolName by remember(prefs.schoolName) { mutableStateOf(prefs.schoolName) }
    var commute by remember(prefs.classCommuteMinutes) { mutableIntStateOf(prefs.classCommuteMinutes) }

    var showClassDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<LifeTask?>(null) }

    val nextClass = remember(uiState.standaloneTasks, prefs.taskWeekdays, uiState.todayWeekdayIndex) {
        DailyPlanScheduler.findNextClassCommitment(
            standaloneTasks = uiState.standaloneTasks,
            taskWeekdays = prefs.taskWeekdays,
            weekdayIndexMonZero = uiState.todayWeekdayIndex,
            nowMinutesOfDay = 0
        )
    }

    val heroClassName = nextClass?.title ?: prefs.nextClassName.ifBlank { "No classes scheduled yet" }
    val heroClassLoc = nextClass?.locationOrNote?.ifBlank { prefs.schoolName } ?: prefs.nextClassLocation
    val heroClassTime = nextClass?.scheduledTimeMinutes ?: prefs.nextClassTimeMinutes
    val heroDaysMask = nextClass?.let { prefs.taskWeekdays[it.id] ?: WeekdaySchedule.MWF }
    val leaveBy = TimeFormatting.calculateLeaveByMinutes(heroClassTime, commute)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Next Class Hero Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Filled.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = if (nextClass != null || prefs.nextClassName.isNotBlank()) {
                                "Next class starts at ${TimeFormatting.formatMinutesOfDay(heroClassTime)}"
                            } else {
                                "College Class Schedule"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Text(
                        text = heroClassName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    if (heroClassLoc.isNotBlank()) {
                        Text(
                            text = "Location: $heroClassLoc",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    if (heroDaysMask != null) {
                        Text(
                            text = "Repeats weekly: ${WeekdaySchedule.formatDaysShort(heroDaysMask)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.88f)
                        )
                    }
                    if (nextClass != null || prefs.nextClassName.isNotBlank()) {
                        Text(
                            text = "Leave by: ${TimeFormatting.formatMinutesOfDay(leaveBy)} ($commute min travel)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        // Recurring College Classes List
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("My Recurring College Classes", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Automatically repeat every week on your chosen days",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                editingClass = null
                                showClassDialog = true
                            },
                            modifier = Modifier.testTag("add_college_class_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Class")
                        }
                    }

                    if (uiState.collegeClasses.isEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No recurring classes added yet. Tap \"Add Class\" to schedule lectures or labs (e.g., Mon/Wed/Fri or Tue/Thu).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        uiState.collegeClasses.forEachIndexed { idx, cls ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val clsDays = prefs.taskWeekdays[cls.id] ?: WeekdaySchedule.MWF
                            val clsStart = cls.scheduledTimeMinutes ?: 570
                            val clsLeave = TimeFormatting.calculateLeaveByMinutes(clsStart, commute)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = cls.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (cls.isSampleData) {
                                            SampleBadge()
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(TimeFormatting.formatMinutesOfDay(clsStart))
                                            append(" • ")
                                            append("${cls.estimatedMinutes} min")
                                            if (cls.locationOrNote.isNotBlank()) {
                                                append(" • ${cls.locationOrNote}")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Repeat,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${WeekdaySchedule.formatDaysShort(clsDays)} • Leave by ${TimeFormatting.formatMinutesOfDay(clsLeave)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingClass = cls
                                        showClassDialog = true
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "Edit ${cls.title}",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteCollegeClass(cls.id) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete ${cls.title}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // School & Travel Time Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Campus & Travel Settings", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = schoolName,
                        onValueChange = { schoolName = it },
                        label = { Text("School or university") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Campus travel time: $commute min", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { commute = (commute - 5).coerceAtLeast(0) }) { Text("-5m") }
                            FilledTonalButton(onClick = { commute = (commute + 5).coerceAtMost(120) }) { Text("+5m") }
                        }
                    }
                    Button(
                        onClick = {
                            onUpdateStudentProfile(
                                schoolName,
                                heroClassName,
                                heroClassLoc,
                                heroClassTime,
                                commute
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Campus Settings")
                    }
                }
            }
        }

        // Honest Integrations Note
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "External School Integrations",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Canvas LMS and Google Calendar are not connected yet. Life never fabricates external assignments — enter your own recurring classes and deadlines above until OAuth integrations are added in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showClassDialog) {
        val currentCls = editingClass
        CollegeClassEditorDialog(
            initialClass = currentCls,
            initialDaysMask = currentCls?.let { prefs.taskWeekdays[it.id] } ?: WeekdaySchedule.MWF,
            onDismiss = {
                showClassDialog = false
                editingClass = null
            },
            onSave = { id, name, loc, startTime, duration, mask, reminder ->
                onSaveCollegeClass(id, name, loc, startTime, duration, mask, reminder)
                showClassDialog = false
                editingClass = null
            }
        )
    }
}

@Composable
private fun CollegeClassEditorDialog(
    initialClass: LifeTask?,
    initialDaysMask: Int,
    onDismiss: () -> Unit,
    onSave: (
        existingTaskId: Long,
        className: String,
        location: String,
        startTimeMinutes: Int,
        durationMinutes: Int,
        daysMask: Int,
        reminderEnabled: Boolean
    ) -> Unit
) {
    var className by remember { mutableStateOf(initialClass?.title ?: "") }
    var location by remember { mutableStateOf(initialClass?.locationOrNote ?: "") }
    var startTime by remember { mutableIntStateOf(initialClass?.scheduledTimeMinutes ?: 570) }
    var duration by remember { mutableIntStateOf(initialClass?.estimatedMinutes ?: 60) }
    var daysMask by remember { mutableIntStateOf(initialDaysMask) }
    var reminderEnabled by remember { mutableStateOf(initialClass?.reminderEnabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (initialClass == null) "Add Recurring Class" else "Edit Recurring Class",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Repeats automatically every week on selected days.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    value = className,
                    onValueChange = { className = it },
                    label = { Text("Class or course name") },
                    placeholder = { Text("e.g., Biology 101, Calculus II") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("class_name_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Building & room (optional)") },
                    placeholder = { Text("e.g., Science Hall 204") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TimeAdjusterRow(
                    label = "Class start time",
                    minutesOfDay = startTime,
                    onMinutesChange = { startTime = it }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Length: $duration min", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { duration = (duration - 15).coerceAtLeast(30) }) { Text("-15m") }
                        OutlinedButton(onClick = { duration = (duration + 15).coerceAtMost(240) }) { Text("+15m") }
                    }
                }
                WeekdaySelectorRow(
                    daysMask = daysMask,
                    onDaysMaskChange = { daysMask = it },
                    label = "Class days (repeats weekly)",
                    showPresets = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Leave-by reminder check-in", style = MaterialTheme.typography.bodyMedium)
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
                        initialClass?.id ?: 0L,
                        className,
                        location,
                        startTime,
                        duration,
                        daysMask,
                        reminderEnabled
                    )
                },
                enabled = className.isNotBlank(),
                modifier = Modifier.testTag("save_college_class_button")
            ) {
                Text("Save Class")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
