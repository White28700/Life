package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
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
import com.example.data.local.TaskCategory
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.data.local.TaskRecurrence
import com.example.domain.ScheduleEngine
import com.example.ui.LifeUiState
import com.example.ui.components.TimeAdjusterRow
import com.example.ui.components.taskCategoryColor
import com.example.ui.components.taskCategoryIcon

@Composable
fun TasksScreen(
    uiState: LifeUiState,
    onAddTask: () -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onToggleTask: (Long) -> Unit,
    onUpdateBreakfast: (dayIndex: Int, meal: String) -> Unit,
    onUpdateOutfit: (dayIndex: Int, rule: String) -> Unit,
    onToggleBringItem: (String) -> Unit,
    onAddBringItem: (String) -> Unit,
    onRemoveBringItem: (String) -> Unit,
    onUpdateWorkProfile: (String, String, Int, Int, Int) -> Unit,
    onUpdateStudentProfile: (String, String, String, Int, Int) -> Unit,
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
                        text = "Household, meals, work prep, and classes",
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
                    onToggleTask = onToggleTask,
                    onEditTask = onEditTask,
                    onDeleteTask = onDeleteTask,
                    onAddTask = onAddTask
                )
                1 -> MealPlannerSection(
                    breakfastPlan = uiState.preferences.breakfastPlan,
                    onUpdateBreakfast = onUpdateBreakfast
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
                    onUpdateStudentProfile = onUpdateStudentProfile
                )
            }
        }
    }
}

@Composable
private fun TasksListSection(
    tasks: List<TaskEntity>,
    onToggleTask: (Long) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onAddTask: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<TaskCategory?>(null) }

    val filtered = remember(tasks, selectedCategory) {
        if (selectedCategory == null) tasks
        else tasks.filter { TaskCategory.fromName(it.category) == selectedCategory }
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
                            "Add household chores, personal goals, errands, or work deliverables.",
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
                val cat = TaskCategory.fromName(task.category)
                val accent = taskCategoryColor(cat)
                val prio = TaskPriority.fromName(task.priority)
                val rec = TaskRecurrence.fromName(task.recurrence)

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
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall,
                                textDecoration = if (task.isCompletedToday) TextDecoration.LineThrough else TextDecoration.None
                            )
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
                                        append(rec.label)
                                        append(" • ")
                                        append(prio.label)
                                        task.scheduledTimeMinutes?.let {
                                            append(" • ${ScheduleEngine.formatMinutesOfDay(it)}")
                                        }
                                        append(" • +${task.xpReward} XP")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onEditTask(task) }, modifier = Modifier.size(40.dp)) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.cd_edit_item),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(onClick = { onDeleteTask(task.id) }, modifier = Modifier.size(40.dp)) {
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

@Composable
private fun MealPlannerSection(
    breakfastPlan: List<String>,
    onUpdateBreakfast: (dayIndex: Int, meal: String) -> Unit
) {
    var editingDay by remember { mutableStateOf<Int?>(null) }
    var draftMeal by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Column {
                        Text(
                            text = "Rotating Breakfast Schedule",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Optional & completely customizable — tap any weekday to set your favorite meal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        items(7) { dayIdx ->
            val meal = breakfastPlan.getOrElse(dayIdx) { "Flexible breakfast" }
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
                            text = ScheduleEngine.WEEKDAY_FULL[dayIdx],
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
                        contentDescription = "Edit ${ScheduleEngine.WEEKDAY_FULL[dayIdx]} meal",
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
            title = { Text("${ScheduleEngine.WEEKDAY_FULL[activeDay]} Breakfast") },
            text = {
                OutlinedTextField(
                    value = draftMeal,
                    onValueChange = { draftMeal = it },
                    label = { Text("Meal idea") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
    onUpdateWorkProfile: (String, String, Int, Int, Int) -> Unit
) {
    val prefs = uiState.preferences
    var workplace by remember(prefs.workplace) { mutableStateOf(prefs.workplace) }
    var jobTitle by remember(prefs.jobTitle) { mutableStateOf(prefs.jobTitle) }
    var shiftStart by remember(prefs.shiftStartMinutes) { mutableIntStateOf(prefs.shiftStartMinutes) }
    var shiftEnd by remember(prefs.shiftEndMinutes) { mutableIntStateOf(prefs.shiftEndMinutes) }
    var commute by remember(prefs.commuteMinutes) { mutableIntStateOf(prefs.commuteMinutes) }
    var newBringItem by remember { mutableStateOf("") }
    var editingOutfitDay by remember { mutableStateOf<Int?>(null) }
    var draftOutfit by remember { mutableStateOf("") }

    val leaveBy = ScheduleEngine.calculateLeaveByMinutes(shiftStart, commute)
    val shiftLength = ((shiftEnd - shiftStart) + 1440) % 1440

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Work Shift & Commute Calculator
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
                        Text("Work Shift & Commute", style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Leave by ${ScheduleEngine.formatMinutesOfDay(leaveBy)} • Shift duration: ${ScheduleEngine.formatDurationShort(shiftLength)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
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
                    Button(
                        onClick = { onUpdateWorkProfile(workplace, jobTitle, shiftStart, shiftEnd, commute) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Work Schedule")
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
                                    text = ScheduleEngine.WEEKDAY_FULL[idx],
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
                                modifier = Modifier.size(40.dp)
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
            title = { Text("${ScheduleEngine.WEEKDAY_FULL[activeDay]} Outfit Rule") },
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
    onUpdateStudentProfile: (String, String, String, Int, Int) -> Unit
) {
    val prefs = uiState.preferences
    var schoolName by remember(prefs.schoolName) { mutableStateOf(prefs.schoolName) }
    var className by remember(prefs.nextClassName) { mutableStateOf(prefs.nextClassName) }
    var classLoc by remember(prefs.nextClassLocation) { mutableStateOf(prefs.nextClassLocation) }
    var classTime by remember(prefs.nextClassTimeMinutes) { mutableIntStateOf(prefs.nextClassTimeMinutes) }
    var commute by remember(prefs.classCommuteMinutes) { mutableIntStateOf(prefs.classCommuteMinutes) }

    val leaveBy = ScheduleEngine.calculateLeaveByMinutes(classTime, commute)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                            text = "Your next class starts at ${ScheduleEngine.formatMinutesOfDay(classTime)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Text(
                        text = "Class: $className",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "Location: $classLoc",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "Leave by: ${ScheduleEngine.formatMinutesOfDay(leaveBy)} ($commute min travel)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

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
                    Text("Edit Class Details", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = schoolName,
                        onValueChange = { schoolName = it },
                        label = { Text("School or university") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = className,
                        onValueChange = { className = it },
                        label = { Text("Class name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = classLoc,
                        onValueChange = { classLoc = it },
                        label = { Text("Building & room") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TimeAdjusterRow(
                        label = "Class start time",
                        minutesOfDay = classTime,
                        onMinutesChange = { classTime = it }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Travel time: $commute min", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { commute = (commute - 5).coerceAtLeast(0) }) { Text("-5m") }
                            FilledTonalButton(onClick = { commute = (commute + 5).coerceAtMost(120) }) { Text("+5m") }
                        }
                    }
                    Button(
                        onClick = { onUpdateStudentProfile(schoolName, className, classLoc, classTime, commute) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Class Reminder")
                    }
                }
            }
        }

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
                        text = "Canvas LMS and Google Calendar are not connected yet. Life never fabricates external assignments — enter your own classes and deadlines above until OAuth integrations are added in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
