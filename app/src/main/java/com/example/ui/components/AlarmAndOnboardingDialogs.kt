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
import com.example.data.local.AlarmChallengeType
import com.example.data.local.ChallengeDifficulty
import com.example.data.local.LifestyleType
import com.example.data.local.UserPreferences
import com.example.domain.ScheduleEngine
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
                    text = "${ScheduleEngine.formatMinutesOfDay(wakeTimeMinutes)} • ${challengeType.label} (${difficulty.label})",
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
 * Optional 3-step Life Onboarding & Lifestyle Customization Wizard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingWizardDialog(
    initialPrefs: UserPreferences,
    onDismiss: () -> Unit,
    onComplete: (
        userName: String,
        lifestyle: LifestyleType,
        bedtimeMinutes: Int,
        wakeTimeMinutes: Int,
        challengeType: AlarmChallengeType,
        difficulty: ChallengeDifficulty,
        applyTemplate: Boolean
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var userName by remember { mutableStateOf(initialPrefs.userName) }
    var lifestyle by remember { mutableStateOf(initialPrefs.lifestyle) }
    var bedtimeMinutes by remember { mutableIntStateOf(initialPrefs.bedtimeMinutes) }
    var wakeTimeMinutes by remember { mutableIntStateOf(initialPrefs.wakeTimeMinutes) }
    var challengeType by remember { mutableStateOf(initialPrefs.alarmChallengeType) }
    var difficulty by remember { mutableStateOf(initialPrefs.challengeDifficulty) }
    var applyTemplate by remember { mutableStateOf(false) }

    val sleepAssessment = ScheduleEngine.evaluateSleepSchedule(bedtimeMinutes, wakeTimeMinutes)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = when (step) {
                        0 -> "Welcome to Life"
                        1 -> "Protect Your Sleep"
                        else -> "Wake-Up & Rhythm"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
                LinearProgressIndicator(
                    progress = { (step + 1) / 3f },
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
                            text = "Tell Life a little about your day. Every detail stays editable anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = userName,
                            onValueChange = { userName = it },
                            label = { Text("What should Life call you?") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Choose your lifestyle",
                            style = MaterialTheme.typography.labelLarge
                        )
                        LifestyleType.entries.forEach { option ->
                            val selected = lifestyle == option
                            Card(
                                onClick = { lifestyle = option },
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
                            onMinutesChange = { bedtimeMinutes = it }
                        )
                        TimeAdjusterRow(
                            label = "Wake-up time",
                            minutesOfDay = wakeTimeMinutes,
                            onMinutesChange = { wakeTimeMinutes = it }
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
                                text = "Healthy sleep window confirmed. Life will cue your nighttime routine 60 minutes before bedtime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = "Preferred alarm dismissal challenge",
                            style = MaterialTheme.typography.labelLarge
                        )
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
                        Text(
                            text = "Challenge difficulty",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChallengeDifficulty.entries.forEach { diff ->
                                FilterChip(
                                    selected = difficulty == diff,
                                    onClick = { difficulty = diff },
                                    label = { Text(diff.label) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Load ${lifestyle.label} starter schedule",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Replaces sample items with tasks tailored to your lifestyle",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = applyTemplate,
                                onCheckedChange = { applyTemplate = it }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step < 2) {
                Button(
                    onClick = { step++ },
                    enabled = step != 1 || sleepAssessment.isValid
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = {
                        onComplete(
                            userName,
                            lifestyle,
                            bedtimeMinutes,
                            wakeTimeMinutes,
                            challengeType,
                            difficulty,
                            applyTemplate
                        )
                        onDismiss()
                    },
                    enabled = sleepAssessment.isValid
                ) {
                    Text("Save Setup")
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
