package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.LifeDatabase
import com.example.data.local.RoutineEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserPreferencesStore
import com.example.data.repository.LifeRepository
import com.example.domain.NotificationHelper
import com.example.ui.LifeViewModel
import com.example.ui.components.AlarmChallengeDialog
import com.example.ui.components.OnboardingWizardDialog
import com.example.ui.components.RoutineEditorDialog
import com.example.ui.components.TaskEditorDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.RoutinesScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.LifeTheme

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

        val database = LifeDatabase.getInstance(applicationContext)
        val prefsStore = UserPreferencesStore(applicationContext)
        val repository = LifeRepository(
            taskDao = database.taskDao(),
            routineDao = database.routineDao(),
            preferencesStore = prefsStore
        )

        setContent {
            val viewModel: LifeViewModel = viewModel(
                factory = LifeViewModel.Factory(repository)
            )
            LifeAppRoot(viewModel = viewModel)
        }
    }
}

@Composable
private fun LifeAppRoot(viewModel: LifeViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val context = LocalContext.current

    // Modal editors & interactive dialogs
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var targetRoutineIdForNewStep by remember { mutableStateOf<Long?>(null) }

    var showRoutineDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<RoutineEntity?>(null) }

    var showAlarmChallenge by remember { mutableStateOf(false) }
    var showOnboarding by remember { mutableStateOf(false) }

    val sendNotificationAction: () -> Unit = {
        val current = uiState.todaysPlan.currentItem
        val title = "Good morning! Time to get ready."
        val body = if (current != null) {
            "Current focus: ${current.title} (${current.estimatedMinutes} min)"
        } else {
            "Open Life to check your schedule and daily progress."
        }
        val sent = NotificationHelper.postRoutineCheckIn(context, title, body)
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
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.updateNotificationsEnabled(true)
            sendNotificationAction()
        }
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
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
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
                                    onCompleteTask = { viewModel.toggleTaskCompletion(it) },
                                    onShiftFlexibleTasks = { viewModel.shiftFlexibleSchedule(it) },
                                    onOpenSchedule = { navigateTo(ROUTE_SCHEDULE) },
                                    onOpenRoutines = { navigateTo(ROUTE_ROUTINES) },
                                    onOpenProfile = { navigateTo(ROUTE_PROFILE) },
                                    onOpenOnboarding = { showOnboarding = true },
                                    onDismissOnboardingBanner = { viewModel.dismissOnboardingBanner() },
                                    onLaunchAlarmChallenge = { showAlarmChallenge = true },
                                    onAddTaskClick = {
                                        editingTask = null
                                        targetRoutineIdForNewStep = null
                                        showTaskDialog = true
                                    },
                                    onSendCheckInNotification = triggerNotificationCheckIn
                                )
                            }
                            composable(ROUTE_SCHEDULE) {
                                ScheduleScreen(
                                    uiState = uiState,
                                    onToggleTask = { viewModel.toggleTaskCompletion(it) },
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
                                    onUpdateOutfit = { day, rule -> viewModel.updateOutfitForDay(day, rule) },
                                    onToggleBringItem = { viewModel.toggleBringItem(it) },
                                    onAddBringItem = { viewModel.addBringItem(it) },
                                    onRemoveBringItem = { viewModel.removeBringItem(it) },
                                    onUpdateWorkProfile = { wp, jt, s, e, c ->
                                        viewModel.updateWorkProfile(wp, jt, s, e, c)
                                    },
                                    onUpdateStudentProfile = { sc, cl, loc, t, c ->
                                        viewModel.updateStudentProfile(sc, cl, loc, t, c)
                                    }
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
                                    onSendCheckInNotification = triggerNotificationCheckIn,
                                    onResetToday = { viewModel.resetToday() },
                                    onClearSampleData = { viewModel.clearSampleData() },
                                    onReloadSampleData = { viewModel.reseedSampleData() }
                                )
                            }
                        }
                    }
                }
            }

            if (showTaskDialog) {
                TaskEditorDialog(
                    initialTask = editingTask,
                    fixedRoutineId = targetRoutineIdForNewStep,
                    onDismiss = {
                        showTaskDialog = false
                        editingTask = null
                        targetRoutineIdForNewStep = null
                    },
                    onSave = { id, title, desc, rId, cat, prio, rec, time, est, xp, fixed, loc, rem ->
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
                            reminderEnabled = rem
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
                    onSave = { id, name, desc, cat, startTime, xp ->
                        viewModel.saveRoutine(id, name, desc, cat, startTime, xp)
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
                OnboardingWizardDialog(
                    initialPrefs = uiState.preferences,
                    onDismiss = { showOnboarding = false },
                    onComplete = { name, life, bed, wake, challenge, diff, applyTemplate ->
                        viewModel.saveOnboarding(name, life, bed, wake, challenge, diff, applyTemplate)
                    }
                )
            }
        }
    }
}
