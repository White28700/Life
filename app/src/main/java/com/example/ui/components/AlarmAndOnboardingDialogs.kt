package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.ChallengeDifficulty
import com.example.domain.model.CollegeClassDraft
import com.example.domain.model.LifestyleType
import com.example.domain.model.PersonalSetupRequest
import com.example.domain.model.RoutineStepDraft
import com.example.domain.model.UserPreferences
import com.example.domain.scheduling.SleepSchedulePolicy
import com.example.domain.scheduling.TimeFormatting
import com.example.domain.scheduling.WeekdaySchedule
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Interactive Wake-Up Alarm Challenge supporting Math, Memory Tiles, and Number Sequence.
 */
@Composable
fun AlarmChallengeDialog(
    challengeType: AlarmChallengeType,
    difficulty: ChallengeDifficulty,
    wakeTimeMinutes: Int,
    onDismiss: () -> Unit,
    onSolved: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Alarm,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Wake-Up Challenge",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${TimeFormatting.formatMinutesOfDay(wakeTimeMinutes)} • ${challengeType.label} (${difficulty.label})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            when (challengeType) {
                AlarmChallengeType.MATH -> MathChallengeBody(
                    difficulty = difficulty,
                    onSolved = onSolved
                )
                AlarmChallengeType.MEMORY -> MemoryTileChallengeBody(
                    difficulty = difficulty,
                    onSolved = onSolved
                )
                AlarmChallengeType.SEQUENCE -> NumberSequenceChallengeBody(
                    difficulty = difficulty,
                    onSolved = onSolved
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close Preview")
            }
        }
    )
}

@Composable
private fun MathChallengeBody(
    difficulty: ChallengeDifficulty,
    onSolved: () -> Unit
) {
    val pair = remember(difficulty) {
        when (difficulty) {
            ChallengeDifficulty.EASY -> Random.nextInt(4, 15) to Random.nextInt(3, 12)
            ChallengeDifficulty.MEDIUM -> Random.nextInt(14, 45) to Random.nextInt(12, 35)
            ChallengeDifficulty.HARD -> Random.nextInt(25, 85) to Random.nextInt(18, 65)
        }
    }
    val expected = pair.first + pair.second
    var answerInput by remember { mutableStateOf("") }
    var wrongAttempt by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Solve to dismiss alarm & start your morning routine:",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = "${pair.first} + ${pair.second} = ?",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
            )
        }
        OutlinedTextField(
            value = answerInput,
            onValueChange = {
                answerInput = it.filter { ch -> ch.isDigit() }
                wrongAttempt = false
            },
            label = { Text("Your answer") },
            singleLine = true,
            isError = wrongAttempt,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("alarm_math_input")
        )
        if (wrongAttempt) {
            Text(
                text = "Not quite — try again!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Button(
            onClick = {
                if (answerInput.toIntOrNull() == expected) {
                    onSolved()
                } else {
                    wrongAttempt = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("alarm_submit_button")
        ) {
            Text("Dismiss Alarm (+20 XP)")
        }
    }
}

@Composable
private fun MemoryTileChallengeBody(
    difficulty: ChallengeDifficulty,
    onSolved: () -> Unit
) {
    val targetCount = when (difficulty) {
        ChallengeDifficulty.EASY -> 3
        ChallengeDifficulty.MEDIUM -> 4
        ChallengeDifficulty.HARD -> 5
    }
    val pattern = remember(difficulty) {
        (0..8).shuffled().take(targetCount).toSet()
    }
    var showingPattern by remember { mutableStateOf(true) }
    val selected = remember { mutableStateListOf<Int>() }
    var mistake by remember { mutableStateOf(false) }

    LaunchedEffect(pattern) {
        showingPattern = true
        delay(2_200L)
        showingPattern = false
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (showingPattern) "Memorize the highlighted tiles..."
            else "Tap the $targetCount tiles you saw!",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0..2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0..2) {
                        val idx = row * 3 + col
                        val isHighlighted = (showingPattern && idx in pattern) || idx in selected
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isHighlighted) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .clickable(enabled = !showingPattern && idx !in selected) {
                                    if (idx in pattern) {
                                        selected.add(idx)
                                        mistake = false
                                        if (selected.size == pattern.size) {
                                            onSolved()
                                        }
                                    } else {
                                        mistake = true
                                        selected.clear()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (idx in selected) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Matched tile",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (mistake) {
            Text(
                text = "Oops! Tap the pattern again.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun NumberSequenceChallengeBody(
    difficulty: ChallengeDifficulty,
    onSolved: () -> Unit
) {
    val count = when (difficulty) {
        ChallengeDifficulty.EASY -> 4
        ChallengeDifficulty.MEDIUM -> 6
        ChallengeDifficulty.HARD -> 9
    }
    val numbers = remember(difficulty) { (1..count).shuffled() }
    var nextExpected by remember { mutableIntStateOf(1) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Tap numbers in order from 1 to $count (next: $nextExpected)",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        val cols = 3
        val rows = (count + cols - 1) / cols
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0 until rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        if (idx < numbers.size) {
                            val num = numbers[idx]
                            val done = num < nextExpected
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (done) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clickable(enabled = !done) {
                                        if (num == nextExpected) {
                                            if (nextExpected == count) {
                                                onSolved()
                                            } else {
                                                nextExpected++
                                            }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = num.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (done) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 5-Step Personal Setup Wizard: lets users replace sample data with their own real sleep schedule,
 * morning/nighttime routines, recurring work shifts & college classes, meal preferences, reminders,
 * and wake-up alarm challenge. Every step is skippable and editable anytime afterward.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalSetupWizardDialog(
    initialPrefs: UserPreferences,
    canResetDemoStats: Boolean,
    onDismiss: () -> Unit,
    onComplete: (PersonalSetupRequest) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 5

    // Step 0: Profile & Starting Mode
    var userName by remember {
        mutableStateOf(if (!initialPrefs.hasCompletedOnboarding && initialPrefs.userName == "Alex") "" else initialPrefs.userName)
    }
    var lifestyle by remember { mutableStateOf(initialPrefs.lifestyle) }
    var startFresh by remember { mutableStateOf(true) }
    var resetDemoStats by remember { mutableStateOf(canResetDemoStats) }

    // Step 1: Sleep Schedule
    var bedtimeMinutes by remember { mutableIntStateOf(initialPrefs.bedtimeMinutes) }
    var wakeTimeMinutes by remember { mutableIntStateOf(initialPrefs.wakeTimeMinutes) }
    val sleepAssessment = SleepSchedulePolicy.evaluate(bedtimeMinutes, wakeTimeMinutes)

    // Step 2: Morning & Nighttime Routines
    var createRoutines by remember { mutableStateOf(true) }
    var morningStartMinutes by remember { mutableIntStateOf((initialPrefs.wakeTimeMinutes + 5) % 1440) }
    val morningSteps = remember {
        mutableStateListOf(
            RoutineStepDraft("Brush teeth & wash face", 10),
            RoutineStepDraft("Shower & get dressed", 20),
            RoutineStepDraft("Hydrate & review day", 10)
        )
    }
    var newMorningStep by remember { mutableStateOf("") }

    var nightStartMinutes by remember {
        mutableIntStateOf(((initialPrefs.bedtimeMinutes - initialPrefs.windDownLeadMinutes) + 1440) % 1440)
    }
    val nightSteps = remember {
        mutableStateListOf(
            RoutineStepDraft("Prepare clothes & pack bag", 10),
            RoutineStepDraft("Brush teeth & evening skincare", 10),
            RoutineStepDraft("Put phone away & wind down", 15)
        )
    }
    var newNightStep by remember { mutableStateOf("") }

    // Step 3: Recurring Work & College Class Schedules
    var includeWork by remember {
        mutableStateOf(lifestyle == LifestyleType.WORKING || lifestyle == LifestyleType.WORKING_AND_STUDYING)
    }
    var workplace by remember {
        mutableStateOf(if (!initialPrefs.hasCompletedOnboarding && initialPrefs.workplace == "Downtown Studio") "" else initialPrefs.workplace)
    }
    var jobTitle by remember {
        mutableStateOf(if (!initialPrefs.hasCompletedOnboarding && initialPrefs.jobTitle == "Product Coordinator") "" else initialPrefs.jobTitle)
    }
    var shiftStart by remember { mutableIntStateOf(initialPrefs.shiftStartMinutes) }
    var shiftEnd by remember { mutableIntStateOf(initialPrefs.shiftEndMinutes) }
    var commute by remember { mutableIntStateOf(initialPrefs.commuteMinutes) }
    var workDaysMask by remember { mutableIntStateOf(initialPrefs.workDaysMask) }

    var includeClasses by remember {
        mutableStateOf(lifestyle == LifestyleType.STUDENT || lifestyle == LifestyleType.WORKING_AND_STUDYING)
    }
    var schoolName by remember {
        mutableStateOf(if (!initialPrefs.hasCompletedOnboarding && initialPrefs.schoolName == "State University") "" else initialPrefs.schoolName)
    }
    var classCommute by remember { mutableIntStateOf(initialPrefs.classCommuteMinutes) }
    val draftClasses = remember { mutableStateListOf<CollegeClassDraft>() }
    var newClassName by remember { mutableStateOf("") }
    var newClassLoc by remember { mutableStateOf("") }
    var newClassStart by remember { mutableIntStateOf(600) } // 10:00 AM
    var newClassDuration by remember { mutableIntStateOf(60) }
    var newClassDays by remember { mutableIntStateOf(WeekdaySchedule.MWF) }

    // Step 4: Meals, Reminders & Alarm
    var mealPlanningEnabled by remember { mutableStateOf(initialPrefs.mealPlanningEnabled) }
    val favoriteBreakfasts = remember {
        mutableStateListOf<String>().apply { addAll(initialPrefs.favoriteBreakfasts) }
    }
    var newFavoriteMeal by remember { mutableStateOf("") }
    var mealNote by remember { mutableStateOf(initialPrefs.mealPreferencesNote) }

    var morningReminder by remember { mutableStateOf(initialPrefs.morningReminderEnabled) }
    var nightReminder by remember { mutableStateOf(initialPrefs.nightReminderEnabled) }
    var windDownLead by remember { mutableIntStateOf(initialPrefs.windDownLeadMinutes) }
    var leaveByReminder by remember { mutableStateOf(initialPrefs.leaveByReminderEnabled) }

    var challengeType by remember { mutableStateOf(initialPrefs.alarmChallengeType) }
    var difficulty by remember { mutableStateOf(initialPrefs.challengeDifficulty) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = when (step) {
                        0 -> "1/5 • Welcome to Life"
                        1 -> "2/5 • Your Sleep Schedule"
                        2 -> "3/5 • Morning & Night Routines"
                        3 -> "4/5 • Work & Class Schedules"
                        else -> "5/5 • Meals, Reminders & Alarm"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
                LinearProgressIndicator(
                    progress = { (step + 1) / totalSteps.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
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
                when (step) {
                    0 -> {
                        Text(
                            text = "Make Life yours. Everything you save is stored permanently on your device and stays editable anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = userName,
                            onValueChange = { userName = it },
                            label = { Text("Your name") },
                            placeholder = { Text("Enter your name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_name_input")
                        )
                        Text(
                            text = "Choose your lifestyle",
                            style = MaterialTheme.typography.labelLarge
                        )
                        LifestyleType.entries.forEach { option ->
                            val selected = lifestyle == option
                            Card(
                                onClick = {
                                    lifestyle = option
                                    includeWork = option == LifestyleType.WORKING || option == LifestyleType.WORKING_AND_STUDYING
                                    includeClasses = option == LifestyleType.STUDENT || option == LifestyleType.WORKING_AND_STUDYING
                                },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer
                                ),
                                border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Start fresh (remove sample data)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Removes demo items only; keeps anything you already created",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = startFresh, onCheckedChange = { startFresh = it })
                        }

                        if (canResetDemoStats) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Reset starter demo XP & streak to 0",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "Start tracking real XP from 0",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = resetDemoStats, onCheckedChange = { resetDemoStats = it })
                            }
                        }
                    }

                    1 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Scheduled sleep: ${sleepAssessment.formattedDuration}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (sleepAssessment.isValid) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error
                            )
                        }
                        TimeAdjusterRow(
                            label = "Bedtime",
                            minutesOfDay = bedtimeMinutes,
                            onMinutesChange = {
                                bedtimeMinutes = it
                                nightStartMinutes = ((it - windDownLead) + 1440) % 1440
                            }
                        )
                        TimeAdjusterRow(
                            label = "Wake-up time",
                            minutesOfDay = wakeTimeMinutes,
                            onMinutesChange = {
                                wakeTimeMinutes = it
                                morningStartMinutes = (it + 5) % 1440
                            }
                        )
                        if (!sleepAssessment.isValid) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = stringResource(R.string.sleep_min_error),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Healthy sleep window confirmed. Life enforces at least 5 hours of sleep.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    2 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Create Morning & Nighttime routines", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Customize steps now — you can edit individual steps anytime later",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = createRoutines, onCheckedChange = { createRoutines = it })
                        }

                        if (createRoutines) {
                            Text("Morning Routine", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            TimeAdjusterRow(
                                label = "Morning start",
                                minutesOfDay = morningStartMinutes,
                                onMinutesChange = { morningStartMinutes = it }
                            )
                            morningSteps.forEachIndexed { idx, s ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${s.title} (${s.estimatedMinutes}m)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { morningSteps.removeAt(idx) }) {
                                        Text("Remove")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newMorningStep,
                                    onValueChange = { newMorningStep = it },
                                    placeholder = { Text("Add morning step") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (newMorningStep.isNotBlank()) {
                                            morningSteps.add(RoutineStepDraft(newMorningStep.trim(), 10))
                                            newMorningStep = ""
                                        }
                                    },
                                    enabled = newMorningStep.isNotBlank()
                                ) { Text("Add") }
                            }

                            Spacer(Modifier.height(4.dp))
                            Text("Nighttime Routine", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                            TimeAdjusterRow(
                                label = "Nighttime start",
                                minutesOfDay = nightStartMinutes,
                                onMinutesChange = { nightStartMinutes = it }
                            )
                            nightSteps.forEachIndexed { idx, s ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${s.title} (${s.estimatedMinutes}m)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { nightSteps.removeAt(idx) }) {
                                        Text("Remove")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newNightStep,
                                    onValueChange = { newNightStep = it },
                                    placeholder = { Text("Add nighttime step") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (newNightStep.isNotBlank()) {
                                            nightSteps.add(RoutineStepDraft(newNightStep.trim(), 10))
                                            newNightStep = ""
                                        }
                                    },
                                    enabled = newNightStep.isNotBlank()
                                ) { Text("Add") }
                            }
                        }
                    }

                    3 -> {
                        Text(
                            text = "Work shifts and college classes repeat automatically every week on the days you choose.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Include recurring work schedule", style = MaterialTheme.typography.titleSmall)
                            Switch(checked = includeWork, onCheckedChange = { includeWork = it })
                        }

                        if (includeWork) {
                            OutlinedTextField(
                                value = workplace,
                                onValueChange = { workplace = it },
                                label = { Text("Workplace") },
                                placeholder = { Text("e.g., Central Hospital, Home Office") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = jobTitle,
                                onValueChange = { jobTitle = it },
                                label = { Text("Job title (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            WeekdaySelectorRow(
                                daysMask = workDaysMask,
                                onDaysMaskChange = { workDaysMask = it },
                                label = "Workdays",
                                showPresets = false
                            )
                            TimeAdjusterRow(label = "Shift start", minutesOfDay = shiftStart, onMinutesChange = { shiftStart = it })
                            TimeAdjusterRow(label = "Shift end", minutesOfDay = shiftEnd, onMinutesChange = { shiftEnd = it })
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Commute: $commute min", style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { commute = (commute - 5).coerceAtLeast(0) }) { Text("-5m") }
                                    OutlinedButton(onClick = { commute = (commute + 5).coerceAtMost(180) }) { Text("+5m") }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Include recurring college classes", style = MaterialTheme.typography.titleSmall)
                            Switch(checked = includeClasses, onCheckedChange = { includeClasses = it })
                        }

                        if (includeClasses) {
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
                                Text("Travel to class: $classCommute min", style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { classCommute = (classCommute - 5).coerceAtLeast(0) }) { Text("-5m") }
                                    OutlinedButton(onClick = { classCommute = (classCommute + 5).coerceAtMost(120) }) { Text("+5m") }
                                }
                            }

                            draftClasses.forEachIndexed { idx, cls ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cls.name, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${TimeFormatting.formatMinutesOfDay(cls.startTimeMinutes)} • ${WeekdaySchedule.formatDaysShort(cls.daysMask)} ${if (cls.location.isNotBlank()) "• ${cls.location}" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = { draftClasses.removeAt(idx) }) { Text("Remove") }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = newClassName,
                                onValueChange = { newClassName = it },
                                label = { Text("Add a class") },
                                placeholder = { Text("e.g., Biology 101") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newClassLoc,
                                onValueChange = { newClassLoc = it },
                                label = { Text("Building & room") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            TimeAdjusterRow(label = "Class start", minutesOfDay = newClassStart, onMinutesChange = { newClassStart = it })
                            WeekdaySelectorRow(
                                daysMask = newClassDays,
                                onDaysMaskChange = { newClassDays = it },
                                label = "Class days",
                                showPresets = false
                            )
                            OutlinedButton(
                                onClick = {
                                    if (newClassName.isNotBlank()) {
                                        draftClasses.add(
                                            CollegeClassDraft(
                                                name = newClassName.trim(),
                                                location = newClassLoc.trim(),
                                                startTimeMinutes = newClassStart,
                                                durationMinutes = newClassDuration,
                                                daysMask = newClassDays
                                            )
                                        )
                                        newClassName = ""
                                        newClassLoc = ""
                                    }
                                },
                                enabled = newClassName.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Add Class to Weekly Schedule")
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Breakfast & meal planning", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Optional daily breakfast ideas on Home & Schedule",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = mealPlanningEnabled, onCheckedChange = { mealPlanningEnabled = it })
                        }

                        if (mealPlanningEnabled) {
                            Text("Favorite breakfast options", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                favoriteBreakfasts.forEach { meal ->
                                    FilterChip(
                                        selected = true,
                                        onClick = { favoriteBreakfasts.remove(meal) },
                                        label = { Text("$meal ×") }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newFavoriteMeal,
                                    onValueChange = { newFavoriteMeal = it },
                                    placeholder = { Text("Add favorite breakfast") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clean = newFavoriteMeal.trim()
                                        if (clean.isNotEmpty() && favoriteBreakfasts.none { it.equals(clean, ignoreCase = true) }) {
                                            favoriteBreakfasts.add(clean)
                                            newFavoriteMeal = ""
                                        }
                                    },
                                    enabled = newFavoriteMeal.isNotBlank()
                                ) { Text("Add") }
                            }
                            OutlinedTextField(
                                value = mealNote,
                                onValueChange = { mealNote = it },
                                label = { Text("Meal or dietary preference (optional)") },
                                placeholder = { Text("e.g., High protein, dairy-free, quick 10m meals") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text("Reminders & Check-Ins", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Morning routine check-in", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = morningReminder, onCheckedChange = { morningReminder = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Nighttime wind-down cue", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = nightReminder, onCheckedChange = { nightReminder = it })
                        }
                        if (nightReminder) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(30, 45, 60).forEach { lead ->
                                    FilterChip(
                                        selected = windDownLead == lead,
                                        onClick = { windDownLead = lead },
                                        label = { Text("${lead}m before bed") }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Leave-by work & class alerts", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = leaveByReminder, onCheckedChange = { leaveByReminder = it })
                        }

                        Text("Wake-up alarm challenge", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AlarmChallengeType.entries.forEach { type ->
                                FilterChip(
                                    selected = challengeType == type,
                                    onClick = { challengeType = type },
                                    label = { Text(type.label) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChallengeDifficulty.entries.forEach { diff ->
                                FilterChip(
                                    selected = difficulty == diff,
                                    onClick = { difficulty = diff },
                                    label = { Text(diff.label) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step < totalSteps - 1) {
                Button(
                    onClick = { step++ },
                    enabled = step != 1 || sleepAssessment.isValid
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = {
                        // Include any typed-but-not-yet-added class seamlessly
                        val finalClasses = draftClasses.toMutableList()
                        if (includeClasses && newClassName.isNotBlank()) {
                            finalClasses.add(
                                CollegeClassDraft(
                                    name = newClassName.trim(),
                                    location = newClassLoc.trim(),
                                    startTimeMinutes = newClassStart,
                                    durationMinutes = newClassDuration,
                                    daysMask = newClassDays
                                )
                            )
                        }
                        onComplete(
                            PersonalSetupRequest(
                                userName = userName.trim().ifBlank { "Friend" },
                                lifestyle = lifestyle,
                                startFreshRemoveSamples = startFresh,
                                resetDemoStatsIfUntouched = canResetDemoStats && resetDemoStats,
                                bedtimeMinutes = bedtimeMinutes,
                                wakeTimeMinutes = wakeTimeMinutes,
                                createPersonalRoutines = createRoutines,
                                morningStartMinutes = morningStartMinutes,
                                morningSteps = morningSteps.toList(),
                                nightStartMinutes = nightStartMinutes,
                                nightSteps = nightSteps.toList(),
                                includeWorkSchedule = includeWork,
                                workplace = workplace,
                                jobTitle = jobTitle,
                                shiftStartMinutes = shiftStart,
                                shiftEndMinutes = shiftEnd,
                                commuteMinutes = commute,
                                workDaysMask = workDaysMask,
                                includeClassSchedule = includeClasses,
                                schoolName = schoolName,
                                classCommuteMinutes = classCommute,
                                classes = finalClasses,
                                mealPlanningEnabled = mealPlanningEnabled,
                                favoriteBreakfasts = favoriteBreakfasts.toList(),
                                mealPreferencesNote = mealNote,
                                alarmChallengeType = challengeType,
                                challengeDifficulty = difficulty,
                                morningReminderEnabled = morningReminder,
                                nightReminderEnabled = nightReminder,
                                windDownLeadMinutes = windDownLead,
                                leaveByReminderEnabled = leaveByReminder
                            )
                        )
                        onDismiss()
                    },
                    enabled = sleepAssessment.isValid,
                    modifier = Modifier.testTag("save_personal_setup_button")
                ) {
                    Text("Save My Setup")
                }
            }
        },
        dismissButton = {
            Row {
                if (step > 0) {
                    TextButton(onClick = { step-- }) {
                        Text("Back")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Skip")
                }
            }
        }
    )
}
