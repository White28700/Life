package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.backup.LifeDataExporter
import com.example.data.backup.LifeDataRestorer
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskRecurrence
import com.example.ui.home.HomeActions
import androidx.core.content.ContextCompat
import com.example.domain.platform.AppRestrictionGateway
import com.example.domain.platform.NotificationGateway
import com.example.domain.scheduling.WeekdaySchedule
import com.example.platform.android.AndroidAppContainer
import com.example.ui.LifeViewModel
import com.example.ui.components.AlarmChallengeDialog
import com.example.ui.components.ClearSampleDataDialog
import com.example.ui.components.PersonalSetupWizardDialog
import com.example.ui.components.RoutineEditorDialog
import com.example.ui.components.TaskEditorDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.RoutinesScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.LifeTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val ROUTE_HOME = "home"
const val ROUTE_SCHEDULE = "schedule"
const val ROUTE_ROUTINES = "routines"
const val ROUTE_TASKS = "tasks"
const val ROUTE_REWARDS = "rewards"
const val ROUTE_PROFILE = "profile"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomDestinations = listOf(
    NavDestination(ROUTE_HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavDestination(ROUTE_SCHEDULE, "Schedule", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavDestination(ROUTE_ROUTINES, "Routines", Icons.Filled.Loop, Icons.Outlined.Loop),
    NavDestination(ROUTE_TASKS, "Tasks", Icons.Filled.Checklist, Icons.Outlined.Checklist),
    NavDestination(ROUTE_REWARDS, "Rewards", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)
)

private val railDestinations = bottomDestinations + NavDestination(
    ROUTE_PROFILE, "Settings", Icons.Filled.Person, Icons.Outlined.Person
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = AndroidAppContainer(applicationContext)

        setContent {
            val viewModel: LifeViewModel = viewModel(
                factory = LifeViewModel.Factory(
                    coordinator = appContainer.coordinator,
                    clockProvider = appContainer.clockProvider,
                    weatherGateway = appContainer.weatherGateway
                )
            )
            LifeAppRoot(
                viewModel = viewModel,
                notificationGateway = appContainer.notificationGateway,
                appRestrictionGateway = appContainer.appRestrictionGateway,
                dataExporter = appContainer.dataExporter,
                dataRestorer = appContainer.dataRestorer
            )
        }
    }
}

@Composable
private fun LifeAppRoot(
    viewModel: LifeViewModel,
    notificationGateway: NotificationGateway,
    appRestrictionGateway: AppRestrictionGateway,
    dataExporter: LifeDataExporter,
    dataRestorer: LifeDataRestorer
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    // Modal editors & interactive dialogs
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<LifeTask?>(null) }
    var targetRoutineIdForNewStep by remember { mutableStateOf<Long?>(null) }

    var showRoutineDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<LifeRoutine?>(null) }

    var showAlarmChallenge by remember { mutableStateOf(false) }
    var showOnboarding by remember { mutableStateOf(false) }
    var showClearSampleDialog by remember { mutableStateOf(false) }

    val sendNotificationAction: () -> Unit = {
        val prefs = uiState.preferences
        val current = uiState.todaysPlan.currentItem
        val leaveBy = uiState.dailyBriefing.leaveByLabel
        val title = if (prefs.morningReminderEnabled) {
            "Life check-in for ${prefs.userName}"
        } else {
            "Life schedule update"
        }
        val body = buildString {
            if (current != null) {
                append("Current focus: ${current.title} (${current.estimatedMinutes} min)")
            } else {
                append("Open Life to check your schedule and daily progress.")
            }
            if (prefs.leaveByReminderEnabled && !leaveBy.isNullOrBlank()) {
                append(" • $leaveBy")
            }
        }
        val sent = notificationGateway.postRoutineCheckIn(title, body)
        viewModel.showMessage(
            if (sent) "Routine check-in notification sent"
            else "Enable notification permission in Settings to receive check-ins"
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateNotificationsEnabled(granted)
        if (granted) {
            sendNotificationAction()
        } else {
            viewModel.showMessage("Notification permission not granted")
        }
    }

    val triggerNotificationCheckIn: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationGateway.hasNotificationPermission()
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.updateNotificationsEnabled(true)
            sendNotificationAction()
        }
    }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = runCatching {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("Could not open the chosen file")
                stream.use { dataExporter.exportTo(it, System.currentTimeMillis()) }
            }
            viewModel.showMessage(
                result.fold(
                    onSuccess = { "Exported ${it.routineCount} routines, ${it.taskCount} tasks & ${it.settingCount} settings" },
                    onFailure = { "Export failed: ${it.message ?: "unknown error"}" }
                )
            )
        }
    }
    val startDataExport: () -> Unit = {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        exportLauncher.launch("life-backup-$stamp.json")
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = runCatching {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: error("Could not open the chosen file")
                stream.use { dataRestorer.restoreFrom(it) }
            }
            val outcome = result.getOrNull()
            if (outcome is LifeDataRestorer.Result.Restored) viewModel.onDataRestored()
            viewModel.showMessage(
                when (outcome) {
                    is LifeDataRestorer.Result.Restored ->
                        "Restored ${outcome.routineCount} routines, ${outcome.taskCount} tasks, " +
                            "${outcome.completionCount} history entries & ${outcome.settingCount} settings"
                    LifeDataRestorer.Result.RefusedHasPersonalData ->
                        "Restore is only available before you add your own items"
                    is LifeDataRestorer.Result.InvalidFile -> "Restore failed: ${outcome.reason}"
                    null -> "Restore failed: ${result.exceptionOrNull()?.message ?: "unknown error"}"
                }
            )
        }
    }
    val startDataRestore: () -> Unit = {
        restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Weather is opt-in: asking for approximate location happens only when the user turns it on.
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setWeatherEnabled(true)
        } else {
            viewModel.showMessage("Weather needs your approximate location. You can allow it anytime.")
        }
    }
    val enableWeather: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.setWeatherEnabled(true)
        else locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    val homeActions = remember(viewModel, navController) {
        HomeActions(
            onComplete = { viewModel.completeFromHome(it) },
            onSkip = { viewModel.skipTask(it) },
            onUnskip = { viewModel.unskipTask(it) },
            onExtend = { id, minutes -> viewModel.extendTask(id, minutes) },
            onPush = { id, minutes -> viewModel.pushTask(id, minutes) },
            onPause = { viewModel.pauseTask(it) },
            onResume = { viewModel.resumeTask(it) },
            onMoveToTomorrow = { viewModel.moveToTomorrow(it) },
            onEditTask = { id ->
                viewModel.uiState.value.allTasks.firstOrNull { it.id == id }?.let { task ->
                    editingTask = task
                    targetRoutineIdForNewStep = task.routineId
                    showTaskDialog = true
                }
            },
            onAddTask = {
                editingTask = null
                targetRoutineIdForNewStep = null
                showTaskDialog = true
            },
            onAddEvent = {
                // A one-time, fixed commitment at the next half hour: the editor's "New Event".
                val now = viewModel.uiState.value.nowMinutes
                editingTask = LifeTask(
                    title = "",
                    recurrence = TaskRecurrence.ONCE,
                    scheduledTimeMinutes = ((now / 30) + 1) * 30 % 1440,
                    estimatedMinutes = 60,
                    isFixedCommitment = true,
                    category = TaskCategory.PERSONAL
                )
                targetRoutineIdForNewStep = null
                showTaskDialog = true
            },
            onAddRoutine = {
                editingRoutine = null
                showRoutineDialog = true
            },
            onOpenSchedule = { navigateTo(ROUTE_SCHEDULE) },
            onOpenRoutines = { navigateTo(ROUTE_ROUTINES) },
            onOpenRewards = { navigateTo(ROUTE_REWARDS) },
            onOpenProfile = { navigateTo(ROUTE_PROFILE) },
            onOpenOnboarding = { showOnboarding = true },
            onClearSample = { showClearSampleDialog = true },
            onDismissSetup = { viewModel.dismissOnboardingBanner() },
            onTryAlarmChallenge = { showAlarmChallenge = true },
            onSendCheckIn = triggerNotificationCheckIn,
            onAddPriority = { title, taskId -> viewModel.addPriority(title, taskId) },
            onTogglePriority = { viewModel.togglePriority(it) },
            onRenamePriority = { id, title -> viewModel.renamePriority(id, title) },
            onDeletePriority = { viewModel.deletePriority(it) },
            onMovePriority = { id, up -> viewModel.movePriority(id, up) },
            onCarryOverPriorities = { viewModel.carryOverPriorities() },
            onUpdateBreakfast = { day, meal -> viewModel.updateBreakfastForDay(day, meal) },
            onUpdateOutfit = { day, rule -> viewModel.updateOutfitForDay(day, rule) },
            onToggleBringItem = { viewModel.toggleBringItem(it) },
            onAddBringItem = { viewModel.addBringItem(it) },
            onUpdateLayout = { order, hidden, collapsed, simple ->
                viewModel.updateHomeLayout(order, hidden, collapsed, simple)
            },
            onEnableWeather = enableWeather,
            onDisableWeather = { viewModel.setWeatherEnabled(false) },
            onRefreshWeather = { viewModel.refreshWeather(force = true) }
        )
    }

    LifeTheme(themeMode = uiState.preferences.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .testTag("bottom_navigation_bar")
                        ) {
                            bottomDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                // Home draws its colorful header behind the status bar; other pages keep the
                // standard padding.
                val layoutDirection = LocalLayoutDirection.current
                val contentPadding = if (currentRoute == ROUTE_HOME) {
                    PaddingValues(
                        start = innerPadding.calculateStartPadding(layoutDirection),
                        end = innerPadding.calculateEndPadding(layoutDirection),
                        bottom = innerPadding.calculateBottomPadding()
                    )
                } else {
                    innerPadding
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            railDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    uiState = uiState,
                                    homeEvents = viewModel.homeEvents,
                                    actions = homeActions
                                )
                            }
                            composable(ROUTE_SCHEDULE) {
                                ScheduleScreen(
                                    uiState = uiState,
                                    onToggleTask = { viewModel.toggleTaskCompletion(it) },
                                    onEditTask = { task ->
                                        editingTask = task
                                        targetRoutineIdForNewStep = task.routineId
                                        showTaskDialog = true
                                    },
                                    onShiftFlexibleTasks = { viewModel.shiftFlexibleSchedule(it) },
                                    onAddScheduledTask = {
                                        editingTask = null
                                        targetRoutineIdForNewStep = null
                                        showTaskDialog = true
                                    }
                                )
                            }
                            composable(ROUTE_ROUTINES) {
                                RoutinesScreen(
                                    uiState = uiState,
                                    onCreateRoutine = {
                                        editingRoutine = null
                                        showRoutineDialog = true
                                    },
                                    onEditRoutine = {
                                        editingRoutine = it
                                        showRoutineDialog = true
                                    },
                                    onDeleteRoutine = { viewModel.deleteRoutine(it) },
                                    onToggleRoutineEnabled = { viewModel.toggleRoutineEnabled(it) },
                                    onAddStepToRoutine = { routineId ->
                                        editingTask = null
                                        targetRoutineIdForNewStep = routineId
                                        showTaskDialog = true
                                    },
                                    onEditTask = {
                                        editingTask = it
                                        targetRoutineIdForNewStep = it.routineId
                                        showTaskDialog = true
                                    },
                                    onDeleteTask = { viewModel.deleteTask(it) },
                                    onToggleTask = { viewModel.toggleTaskCompletion(it) },
                                    onReorderStep = { routineId, taskId, moveUp ->
                                        viewModel.reorderRoutineStep(routineId, taskId, moveUp)
                                    },
                                    onOpenSleepSettings = { navigateTo(ROUTE_PROFILE) }
                                )
                            }
                            composable(ROUTE_TASKS) {
                                TasksScreen(
                                    uiState = uiState,
                                    onAddTask = {
                                        editingTask = null
                                        targetRoutineIdForNewStep = null
                                        showTaskDialog = true
                                    },
                                    onEditTask = {
                                        editingTask = it
                                        targetRoutineIdForNewStep = it.routineId
                                        showTaskDialog = true
                                    },
                                    onDeleteTask = { viewModel.deleteTask(it) },
                                    onToggleTask = { viewModel.toggleTaskCompletion(it) },
                                    onUpdateBreakfast = { day, meal -> viewModel.updateBreakfastForDay(day, meal) },
                                    onUpdateMealSettings = { enabled, favs, note ->
                                        viewModel.updateMealSettings(enabled, favs, note)
                                    },
                                    onAddFavoriteBreakfast = { viewModel.addFavoriteBreakfast(it) },
                                    onRemoveFavoriteBreakfast = { viewModel.removeFavoriteBreakfast(it) },
                                    onUpdateOutfit = { day, rule -> viewModel.updateOutfitForDay(day, rule) },
                                    onToggleBringItem = { viewModel.toggleBringItem(it) },
                                    onAddBringItem = { viewModel.addBringItem(it) },
                                    onRemoveBringItem = { viewModel.removeBringItem(it) },
                                    onUpdateWorkProfile = { wp, jt, s, e, c, daysMask, sync ->
                                        viewModel.updateWorkProfile(wp, jt, s, e, c, daysMask, sync)
                                    },
                                    onUpdateStudentProfile = { sc, cl, loc, t, c ->
                                        viewModel.updateStudentProfile(sc, cl, loc, t, c)
                                    },
                                    onSaveCollegeClass = { id, name, loc, start, dur, mask, rem ->
                                        viewModel.saveCollegeClass(id, name, loc, start, dur, mask, rem)
                                    },
                                    onDeleteCollegeClass = { viewModel.deleteTask(it) }
                                )
                            }
                            composable(ROUTE_REWARDS) {
                                RewardsScreen(uiState = uiState)
                            }
                            composable(ROUTE_PROFILE) {
                                ProfileSettingsScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onOpenOnboarding = { showOnboarding = true },
                                    onUpdateProfile = { name, life -> viewModel.updateProfileBasics(name, life) },
                                    onUpdateTheme = { viewModel.updateThemeMode(it) },
                                    onSaveSleepSchedule = { bed, wake -> viewModel.updateSleepSchedule(bed, wake) },
                                    onUpdateRestrictedApps = { apps, override ->
                                        viewModel.updateRestrictedApps(apps, override)
                                    },
                                    onOpenSleepFocusSettings = {
                                        appRestrictionGateway.openSleepFocusSettings()
                                    },
                                    onUpdateAlarmChallenge = { type, diff ->
                                        viewModel.updateAlarmChallenge(type, diff)
                                    },
                                    onLaunchAlarmChallenge = { showAlarmChallenge = true },
                                    onToggleNotifications = { enabled ->
                                        if (enabled) {
                                            triggerNotificationCheckIn()
                                        } else {
                                            viewModel.updateNotificationsEnabled(false)
                                        }
                                    },
                                    onUpdateReminderSettings = { morning, night, lead, leaveBy ->
                                        viewModel.updateReminderSettings(morning, night, lead, leaveBy)
                                    },
                                    onUpdateDailyXpGoal = { viewModel.updateDailyXpGoal(it) },
                                    onSendCheckInNotification = triggerNotificationCheckIn,
                                    onResetToday = { viewModel.resetToday() },
                                    onClearSampleData = { showClearSampleDialog = true },
                                    onReloadSampleData = { viewModel.reseedSampleData() },
                                    onExportData = startDataExport,
                                    onRestoreData = startDataRestore
                                )
                            }
                        }
                    }
                }
            }

            if (showClearSampleDialog) {
                ClearSampleDataDialog(
                    personalItemCount = uiState.personalItemCount,
                    sampleItemCount = uiState.sampleItemCount,
                    canResetDemoStats = uiState.canResetDemoStats,
                    onDismiss = { showClearSampleDialog = false },
                    onConfirm = { resetDemoStats ->
                        viewModel.clearSampleData(resetDemoStats)
                    }
                )
            }

            if (showTaskDialog) {
                val initialDaysMask = editingTask?.let { uiState.preferences.taskWeekdays[it.id] }
                    ?: WeekdaySchedule.ALL_DAYS
                TaskEditorDialog(
                    initialTask = editingTask,
                    fixedRoutineId = targetRoutineIdForNewStep,
                    initialDaysMask = initialDaysMask,
                    onDismiss = {
                        showTaskDialog = false
                        editingTask = null
                        targetRoutineIdForNewStep = null
                    },
                    onSave = { id, title, desc, rId, cat, prio, rec, time, est, xp, fixed, loc, rem, daysMask ->
                        viewModel.saveTask(
                            existingId = id,
                            title = title,
                            description = desc,
                            routineId = rId,
                            category = cat,
                            priority = prio,
                            recurrence = rec,
                            scheduledTimeMinutes = time,
                            estimatedMinutes = est,
                            xpReward = xp,
                            isFixedCommitment = fixed,
                            locationOrNote = loc,
                            reminderEnabled = rem,
                            daysMask = daysMask
                        )
                    }
                )
            }

            if (showRoutineDialog) {
                RoutineEditorDialog(
                    initialRoutine = editingRoutine,
                    onDismiss = {
                        showRoutineDialog = false
                        editingRoutine = null
                    },
                    onSave = { id, name, desc, cat, startTime, xp, daysMask ->
                        viewModel.saveRoutine(id, name, desc, cat, startTime, xp, daysMask)
                    }
                )
            }

            if (showAlarmChallenge) {
                AlarmChallengeDialog(
                    challengeType = uiState.preferences.alarmChallengeType,
                    difficulty = uiState.preferences.challengeDifficulty,
                    wakeTimeMinutes = uiState.preferences.wakeTimeMinutes,
                    onDismiss = { showAlarmChallenge = false },
                    onSolved = {
                        showAlarmChallenge = false
                        viewModel.completeAlarmChallenge()
                        navigateTo(ROUTE_ROUTINES)
                    }
                )
            }

            if (showOnboarding) {
                PersonalSetupWizardDialog(
                    initialPrefs = uiState.preferences,
                    canResetDemoStats = uiState.canResetDemoStats,
                    onDismiss = { showOnboarding = false },
                    onComplete = { request ->
                        viewModel.completePersonalSetup(request)
                    }
                )
            }
        }
    }
}
