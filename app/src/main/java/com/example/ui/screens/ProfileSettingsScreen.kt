package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.AppThemeMode
import com.example.domain.model.ChallengeDifficulty
import com.example.domain.model.LifestyleType
import com.example.domain.scheduling.SleepSchedulePolicy
import com.example.ui.LifeUiState
import com.example.ui.components.TimeAdjusterRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    uiState: LifeUiState,
    onBack: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onUpdateProfile: (String, LifestyleType) -> Unit,
    onUpdateTheme: (AppThemeMode) -> Unit,
    onSaveSleepSchedule: (bedtime: Int, wakeTime: Int) -> Boolean,
    onUpdateRestrictedApps: (List<String>, Boolean) -> Unit,
    onOpenSleepFocusSettings: () -> Unit,
    onUpdateAlarmChallenge: (AlarmChallengeType, ChallengeDifficulty) -> Unit,
    onLaunchAlarmChallenge: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onUpdateReminderSettings: (
        morningReminderEnabled: Boolean,
        nightReminderEnabled: Boolean,
        windDownLeadMinutes: Int,
        leaveByReminderEnabled: Boolean
    ) -> Unit,
    onUpdateDailyXpGoal: (Int) -> Unit,
    onSendCheckInNotification: () -> Unit,
    onResetToday: () -> Unit,
    onClearSampleData: () -> Unit,
    onReloadSampleData: () -> Unit,
    onExportData: () -> Unit,
    onRestoreData: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences

    var nameInput by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var selectedLifestyle by remember(prefs.lifestyle) { mutableStateOf(prefs.lifestyle) }

    var bedtimeDraft by remember(prefs.bedtimeMinutes) { mutableIntStateOf(prefs.bedtimeMinutes) }
    var wakeTimeDraft by remember(prefs.wakeTimeMinutes) { mutableIntStateOf(prefs.wakeTimeMinutes) }
    val sleepDraftAssessment = SleepSchedulePolicy.evaluate(bedtimeDraft, wakeTimeDraft)

    var newRestrictedApp by remember { mutableStateOf("") }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Profile & Settings", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Personalize Life, sleep health, reminders, and local data",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Profile & Lifestyle
            item {
                SettingsSectionCard(
                    title = "Personal Profile & Lifestyle",
                    icon = Icons.Filled.Tune
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LifestyleType.entries.forEach { option ->
                            FilterChip(
                                selected = selectedLifestyle == option,
                                onClick = { selectedLifestyle = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onUpdateProfile(nameInput, selectedLifestyle) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Profile")
                        }
                        OutlinedButton(
                            onClick = onOpenOnboarding,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_setup_wizard_button")
                        ) {
                            Text("Personal Setup")
                        }
                    }
                }
            }

            // 2. Appearance Theme
            item {
                SettingsSectionCard(
                    title = "Appearance",
                    icon = Icons.Filled.Palette
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onUpdateTheme(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }

            // 3. Sleep Schedule (Strict >= 5 Hours Rule)
            item {
                SettingsSectionCard(
                    title = "Sleep Schedule (5-Hour Minimum)",
                    icon = Icons.Filled.Bedtime
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Planned sleep duration", style = MaterialTheme.typography.bodyMedium)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (sleepDraftAssessment.isValid) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = sleepDraftAssessment.formattedDuration,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (sleepDraftAssessment.isValid) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    TimeAdjusterRow(
                        label = "Bedtime",
                        minutesOfDay = bedtimeDraft,
                        onMinutesChange = { bedtimeDraft = it }
                    )
                    TimeAdjusterRow(
                        label = "Wake-up time",
                        minutesOfDay = wakeTimeDraft,
                        onMinutesChange = { wakeTimeDraft = it }
                    )

                    if (!sleepDraftAssessment.isValid) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sleep_validation_error")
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
                    }

                    Button(
                        onClick = { onSaveSleepSchedule(bedtimeDraft, wakeTimeDraft) },
                        enabled = sleepDraftAssessment.isValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_sleep_schedule_button")
                    ) {
                        Text(if (sleepDraftAssessment.isValid) "Save Sleep Schedule" else "Minimum 5 Hours Required")
                    }
                }
            }

            // 4. Sleep Focus & Distraction Blocking (Play-Compliant Android Settings Flow)
            item {
                SettingsSectionCard(
                    title = "Sleep Focus & App Distractions",
                    icon = Icons.Filled.DoNotDisturbOn
                ) {
                    Text(
                        text = "Track distracting apps to avoid during bedtime. Android requires system Digital Wellbeing / Bedtime Mode or Do Not Disturb to pause other apps — Life does not use invasive accessibility permissions to force-close apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        prefs.restrictedApps.forEach { appName ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    onUpdateRestrictedApps(
                                        prefs.restrictedApps.filterNot { it == appName },
                                        prefs.emergencyOverrideEnabled
                                    )
                                },
                                label = { Text(appName) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove $appName",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newRestrictedApp,
                            onValueChange = { newRestrictedApp = it },
                            placeholder = { Text("Add distracting app") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                val updated = prefs.restrictedApps + newRestrictedApp.trim()
                                onUpdateRestrictedApps(updated, prefs.emergencyOverrideEnabled)
                                newRestrictedApp = ""
                            },
                            enabled = newRestrictedApp.isNotBlank()
                        ) {
                            Text("Add")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow emergency override", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Always allow urgent calls & contacts during sleep focus",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.emergencyOverrideEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateRestrictedApps(prefs.restrictedApps, enabled)
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenSleepFocusSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Android Do Not Disturb Settings")
                    }
                }
            }

            // 5. Wake-Up Alarm Challenge
            item {
                SettingsSectionCard(
                    title = "Wake-Up Alarm Challenge",
                    icon = Icons.Filled.Alarm
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AlarmChallengeType.entries.forEach { type ->
                            FilterChip(
                                selected = prefs.alarmChallengeType == type,
                                onClick = { onUpdateAlarmChallenge(type, prefs.challengeDifficulty) },
                                label = { Text(type.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChallengeDifficulty.entries.forEach { diff ->
                            FilterChip(
                                selected = prefs.challengeDifficulty == diff,
                                onClick = { onUpdateAlarmChallenge(prefs.alarmChallengeType, diff) },
                                label = { Text(diff.label) }
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = onLaunchAlarmChallenge,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Preview ${prefs.alarmChallengeType.label} Challenge")
                    }
                }
            }

            // 6. Reminders & Notifications
            item {
                SettingsSectionCard(
                    title = "Reminders & Notifications",
                    icon = Icons.Filled.NotificationsActive
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable routine notifications", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Requests notification permission only when enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.notificationsEnabled,
                            onCheckedChange = onToggleNotifications
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Morning routine check-in", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Cue to begin your morning steps after wake-up",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.morningReminderEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateReminderSettings(
                                    enabled,
                                    prefs.nightReminderEnabled,
                                    prefs.windDownLeadMinutes,
                                    prefs.leaveByReminderEnabled
                                )
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Nighttime wind-down cue", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Remind me ${prefs.windDownLeadMinutes} min before bedtime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.nightReminderEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateReminderSettings(
                                    prefs.morningReminderEnabled,
                                    enabled,
                                    prefs.windDownLeadMinutes,
                                    prefs.leaveByReminderEnabled
                                )
                            }
                        )
                    }

                    if (prefs.nightReminderEnabled) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lead time:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf(30, 45, 60).forEach { mins ->
                                FilterChip(
                                    selected = prefs.windDownLeadMinutes == mins,
                                    onClick = {
                                        onUpdateReminderSettings(
                                            prefs.morningReminderEnabled,
                                            prefs.nightReminderEnabled,
                                            mins,
                                            prefs.leaveByReminderEnabled
                                        )
                                    },
                                    label = { Text("${mins}m") }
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
                            Text("Leave-by work & class alerts", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Include commute countdowns in check-ins & Home briefing",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.leaveByReminderEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateReminderSettings(
                                    prefs.morningReminderEnabled,
                                    prefs.nightReminderEnabled,
                                    prefs.windDownLeadMinutes,
                                    enabled
                                )
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = onSendCheckInNotification,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send Routine Check-In Now")
                    }
                }
            }

            // 7. Daily Progress Goal
            item {
                SettingsSectionCard(
                    title = "Daily XP Goal",
                    icon = Icons.Filled.EmojiEvents
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${prefs.dailyXpGoal} XP / day",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Personalize your daily momentum bar target",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { onUpdateDailyXpGoal((prefs.dailyXpGoal - 25).coerceAtLeast(50)) }
                            ) { Text("-25") }
                            FilledTonalButton(
                                onClick = { onUpdateDailyXpGoal((prefs.dailyXpGoal + 25).coerceAtMost(1000)) }
                            ) { Text("+25") }
                        }
                    }
                }
            }

            // 8. Honest Integration Architecture Status
            item {
                SettingsSectionCard(
                    title = "External Integrations",
                    icon = Icons.Filled.CloudOff
                ) {
                    IntegrationStatusRow(
                        name = "Google Calendar",
                        status = "Not connected",
                        note = "Requires Google OAuth consent in Phase 3 to import real calendar events."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    IntegrationStatusRow(
                        name = "Canvas LMS",
                        status = "Not connected",
                        note = "Requires institution OAuth/API token in Phase 3 to sync real courses & due dates."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    IntegrationStatusRow(
                        name = "Local Weather",
                        status = "Not connected",
                        note = "Optional location permission & weather service planned for Phase 3."
                    )
                }
            }

            // 9. Local Data Management
            item {
                SettingsSectionCard(
                    title = "Local Room Data & Sample Schedule",
                    icon = Icons.Filled.Refresh
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${uiState.personalItemCount} personal item(s) • ${uiState.sampleItemCount} sample item(s)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (!uiState.canResetDemoStats) {
                                    "Your personal XP and streaks are active and protected from demo resets."
                                } else {
                                    "All personal routines, tasks, and preferences persist locally across restarts."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onResetToday,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reset Today")
                        }
                        OutlinedButton(
                            onClick = if (uiState.hasSampleData) onClearSampleData else onReloadSampleData,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_sample_data_button")
                        ) {
                            Text(if (uiState.hasSampleData) "Remove Sample" else "Load Sample")
                        }
                    }
                    OutlinedButton(
                        onClick = onExportData,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_export_data_button")
                    ) {
                        Text("Export My Data (JSON)")
                    }
                    if (uiState.personalItemCount == 0) {
                        // Only offered on a fresh install, so a restore can never mix into or
                        // overwrite anything created here.
                        OutlinedButton(
                            onClick = onRestoreData,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_restore_data_button")
                        ) {
                            Text("Restore From Backup")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun IntegrationStatusRow(
    name: String,
    status: String,
    note: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = name, style = MaterialTheme.typography.titleSmall)
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
