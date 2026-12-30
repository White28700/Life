package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.LifeDomainCoordinator
import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.CompletionRecord
import com.example.domain.model.CompletionStatus
import com.example.domain.model.DailyPriority
import com.example.domain.model.DayAdjustment
import com.example.domain.model.EpochDays
import com.example.domain.platform.WeatherGateway
import com.example.domain.platform.WeatherSnapshot
import com.example.domain.scheduling.DayOverview
import com.example.domain.scheduling.HomeInsights
import com.example.domain.scheduling.HomeMode
import com.example.domain.scheduling.PlanTimelineItem
import com.example.domain.model.AppThemeMode
import com.example.domain.model.ChallengeDifficulty
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.LifestyleType
import com.example.domain.model.LocalDateInfo
import com.example.domain.model.PersonalSetupRequest
import com.example.domain.model.RoutineCategory
import com.example.domain.model.RoutineSchedule
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskRecurrence
import com.example.domain.model.UserPreferences
import com.example.domain.platform.ClockProvider
import com.example.domain.rewards.AchievementBadge
import com.example.domain.rewards.LevelProgressInfo
import com.example.domain.rewards.RewardsEngine
import com.example.domain.scheduling.DailyBriefingSummary
import com.example.domain.scheduling.DailyPlanScheduler
import com.example.domain.scheduling.SleepScheduleAssessment
import com.example.domain.scheduling.SleepSchedulePolicy
import com.example.domain.scheduling.TodaysPlanSummary
import com.example.domain.scheduling.WeekdaySchedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LifeUiState(
    val isLoading: Boolean = true,
    val todayWeekdayIndex: Int = 0,
    val preferences: UserPreferences = UserPreferences(),
    val allTasks: List<LifeTask> = emptyList(),
    val standaloneTasks: List<LifeTask> = emptyList(),
    val routines: List<RoutineSchedule> = emptyList(),
    val collegeClasses: List<LifeTask> = emptyList(),
    val todaysPlan: TodaysPlanSummary = TodaysPlanSummary(
        timeline = emptyList(),
        currentItem = null,
        upNextItem = null,
        completedCount = 0,
        totalCount = 0,
        gapMinutesToNext = null
    ),
    val weeklyPlans: List<TodaysPlanSummary> = emptyList(),
    val dailyBriefing: DailyBriefingSummary = DailyPlanScheduler.buildDailyBriefing(
        prefs = UserPreferences(),
        plan = TodaysPlanSummary(emptyList(), null, null, 0, 0, null),
        now = LocalDateInfo(0, 0, 1, 9, 0)
    ),
    val levelInfo: LevelProgressInfo = RewardsEngine.computeLevelInfo(340),
    val achievements: List<AchievementBadge> = emptyList(),
    val sleepAssessment: SleepScheduleAssessment = SleepSchedulePolicy.evaluate(1350, 390),
    val hasSampleData: Boolean = false,
    val personalItemCount: Int = 0,
    val sampleItemCount: Int = 0,
    val canResetDemoStats: Boolean = true,
    // --- Home ---
    val todayEpochDay: Long = 0L,
    val nowMinutes: Int = 0,
    val nowMillis: Long = 0L,
    val homeMode: HomeMode = HomeMode.DAY,
    val overview: DayOverview = DayOverview(0, 0, 0, 0, 0, 0),
    val upcoming: List<PlanTimelineItem> = emptyList(),
    val anytime: List<PlanTimelineItem> = emptyList(),
    val missed: List<PlanTimelineItem> = emptyList(),
    val todayCompletions: List<CompletionRecord> = emptyList(),
    val priorities: List<DailyPriority> = emptyList(),
    val carryOverPriorityCount: Int = 0,
    val weather: WeatherSnapshot? = null,
    val tomorrowPlan: TodaysPlanSummary = TodaysPlanSummary(emptyList(), null, null, 0, 0, null),
    val routinesToday: List<RoutineSchedule> = emptyList()
) {
    fun planForWeekday(dayIndex: Int): TodaysPlanSummary =
        weeklyPlans.getOrElse(dayIndex.coerceIn(0, 6)) { todaysPlan }

    /** The plan for any calendar day; today's includes today's checkmarks and adjustments. */
    fun planForDay(epochDay: Long): TodaysPlanSummary =
        if (epochDay == todayEpochDay) todaysPlan
        else DailyPlanScheduler.buildTodaysPlan(
            routineSchedules = routines,
            standaloneTasks = standaloneTasks,
            weekdayIndexMonZero = EpochDays.weekdayIndexMonZero(epochDay),
            taskWeekdays = preferences.taskWeekdays,
            epochDay = epochDay,
            todayEpochDay = todayEpochDay
        )

    /** A name the user actually gave (the built-in "Alex" placeholder doesn't count). */
    val displayName: String?
        get() = preferences.userName.trim().takeIf {
            it.isNotEmpty() && (preferences.hasCompletedOnboarding || it != UserPreferences().userName)
        }
}

/** One-off Home feedback (celebrations), separate from the snackbar. */
sealed interface HomeEvent {
    data class Celebrate(val xp: Int, val big: Boolean, val message: String) : HomeEvent
}

class LifeViewModel(
    private val coordinator: LifeDomainCoordinator,
    private val clockProvider: ClockProvider,
    private val weatherGateway: WeatherGateway? = null
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _homeEvents = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 8)
    val homeEvents: SharedFlow<HomeEvent> = _homeEvents.asSharedFlow()

    /** Today's calendar day; the per-day Home data below follows it across midnight. */
    private val currentDay = MutableStateFlow(clockProvider.currentEpochDay())

    private data class DayData(
        val day: Long,
        val adjustments: List<DayAdjustment>,
        val completions: List<CompletionRecord>,
        val priorities: List<DailyPriority>,
        val yesterdayPriorities: List<DailyPriority>
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dayData = currentDay.flatMapLatest { day ->
        combine(
            coordinator.observeAdjustments(day),
            coordinator.observeCompletions(day),
            coordinator.observePriorities(day),
            coordinator.observePriorities(day - 1)
        ) { adjustments, completions, priorities, yesterday ->
            DayData(day, adjustments, completions, priorities, yesterday)
        }
    }

    private data class Inputs(
        val prefs: UserPreferences,
        val allTasks: List<LifeTask>,
        val standaloneTasks: List<LifeTask>,
        val routines: List<RoutineSchedule>,
        val tick: Long
    )

    /**
     * Emits once right away and then at the start of every minute, so "current task" follows the
     * clock. When the calendar day changes while the app is open, it also runs the day rollover.
     */
    private val minuteTicker = flow {
        // Restarts whenever the screen comes back into view; the rollover is idempotent, so
        // calling it here catches a new day that began while the app was in the background.
        coordinator.runDayRolloverIfNeeded()
        var lastEpochDay = clockProvider.currentEpochDay()
        while (true) {
            currentDay.value = clockProvider.currentEpochDay()
            emit(clockProvider.currentTimeMillis())
            maybeRefreshWeather()
            val millis = clockProvider.currentTimeMillis()
            delay(60_000L - (millis % 60_000L) + 50L)
            val today = clockProvider.currentEpochDay()
            if (today != lastEpochDay) {
                lastEpochDay = today
                coordinator.runDayRolloverIfNeeded()
            }
        }
    }

    val uiState: StateFlow<LifeUiState> = combine(
        combine(
            coordinator.userPreferences,
            coordinator.allTasks,
            coordinator.standaloneTasks,
            coordinator.routineSchedules,
            minuteTicker,
            ::Inputs
        ),
        dayData
    ) { inputs, day ->
        val prefs = inputs.prefs
        val allTasks = inputs.allTasks
        val standaloneTasks = inputs.standaloneTasks
        val routines = inputs.routines
        val now = clockProvider.currentLocalDateInfo()
        val todayEpochDay = now.epochDay
        val nowMinutes = now.minutesOfDay
        val isTodayData = day.day == todayEpochDay
        val todayCompletions = if (isTodayData) day.completions else emptyList()
        val adjustments = if (isTodayData) day.adjustments.associateBy { it.taskId } else emptyMap()
        val skipped = todayCompletions
            .filter { it.status == CompletionStatus.SKIPPED }
            .map { it.taskId }
            .toSet()
        val weeklyPlans = List(7) { dayIdx ->
            val isToday = dayIdx == now.weekdayIndexMonZero
            DailyPlanScheduler.buildTodaysPlan(
                routineSchedules = routines,
                standaloneTasks = standaloneTasks,
                weekdayIndexMonZero = dayIdx,
                taskWeekdays = prefs.taskWeekdays,
                nowMinutes = if (isToday) nowMinutes else null,
                epochDay = todayEpochDay + (dayIdx - now.weekdayIndexMonZero),
                todayEpochDay = todayEpochDay,
                adjustments = if (isToday) adjustments else emptyMap(),
                skippedTaskIds = if (isToday) skipped else emptySet()
            )
        }
        val plan = weeklyPlans[now.weekdayIndexMonZero.coerceIn(0, 6)]
        val briefing = DailyPlanScheduler.buildDailyBriefing(
            prefs = prefs,
            plan = plan,
            now = now,
            standaloneTasks = standaloneTasks
        )
        val levelInfo = RewardsEngine.computeLevelInfo(prefs.totalXp)
        val achievements = RewardsEngine.computeAchievements(prefs, routines, allTasks)
        val sleepInfo = SleepSchedulePolicy.evaluate(prefs.bedtimeMinutes, prefs.wakeTimeMinutes)

        val personalRoutines = routines.count { !it.routine.isSampleData }
        val sampleRoutines = routines.count { it.routine.isSampleData }
        val personalStandalone = standaloneTasks.count { !it.isSampleData }
        val sampleStandalone = standaloneTasks.count { it.isSampleData }
        val hasSample = allTasks.any { it.isSampleData } || sampleRoutines > 0

        val classes = standaloneTasks
            .filter { it.category == TaskCategory.SCHOOL && it.isFixedCommitment }
            .sortedBy { it.scheduledTimeMinutes ?: Int.MAX_VALUE }

        val overview = HomeInsights.overview(plan, nowMinutes, prefs.bedtimeMinutes)
        val tasksById = allTasks.associateBy { it.id }
        // A priority linked to a task is done exactly when that task is done today.
        val priorities = (if (isTodayData) day.priorities else emptyList()).map { p ->
            p.taskId?.let { tasksById[it] }?.let { p.copy(isDone = it.isCompletedToday) } ?: p
        }

        LifeUiState(
            isLoading = false,
            todayWeekdayIndex = now.weekdayIndexMonZero,
            preferences = prefs,
            allTasks = allTasks,
            standaloneTasks = standaloneTasks,
            routines = routines,
            collegeClasses = classes,
            todaysPlan = plan,
            weeklyPlans = weeklyPlans,
            dailyBriefing = briefing,
            levelInfo = levelInfo,
            achievements = achievements,
            sleepAssessment = sleepInfo,
            hasSampleData = hasSample,
            personalItemCount = personalRoutines + personalStandalone,
            sampleItemCount = sampleRoutines + sampleStandalone,
            canResetDemoStats = prefs.canResetDemoStats,
            todayEpochDay = todayEpochDay,
            nowMinutes = nowMinutes,
            nowMillis = clockProvider.currentTimeMillis(),
            homeMode = HomeInsights.mode(nowMinutes, prefs.wakeTimeMinutes, prefs.bedtimeMinutes, overview),
            overview = overview,
            upcoming = HomeInsights.upcoming(plan, nowMinutes),
            anytime = HomeInsights.anytime(plan),
            missed = HomeInsights.missed(plan, nowMinutes),
            todayCompletions = todayCompletions,
            priorities = priorities,
            carryOverPriorityCount = if (isTodayData) {
                day.yesterdayPriorities.count { y ->
                    !y.isDone && priorities.none { it.title.equals(y.title, ignoreCase = true) }
                }
            } else 0,
            weather = if (prefs.weatherEnabled) weatherGateway?.decode(prefs.weatherCacheJson) else null,
            tomorrowPlan = DailyPlanScheduler.buildTodaysPlan(
                routineSchedules = routines,
                standaloneTasks = standaloneTasks,
                weekdayIndexMonZero = EpochDays.weekdayIndexMonZero(todayEpochDay + 1),
                taskWeekdays = prefs.taskWeekdays,
                epochDay = todayEpochDay + 1,
                todayEpochDay = todayEpochDay
            ),
            routinesToday = routines.filter {
                it.routine.isEnabled && it.steps.isNotEmpty() &&
                    WeekdaySchedule.isScheduledOnDay(it.routine.daysMask, now.weekdayIndexMonZero)
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LifeUiState(
            todayWeekdayIndex = clockProvider.currentLocalDateInfo().weekdayIndexMonZero
        )
    )

    init {
        viewModelScope.launch {
            coordinator.runStartupMaintenance()
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    /** A restored backup may come from an earlier day: close that day the normal way. */
    fun onDataRestored() {
        viewModelScope.launch { coordinator.runDayRolloverIfNeeded() }
    }

    // --- Task Actions ---

    fun toggleTaskCompletion(taskId: Long) {
        viewModelScope.launch {
            val delta = coordinator.toggleTaskCompletion(taskId)
            if (delta > 0) {
                _snackbarMessage.value = "Nice work! +$delta XP earned"
            }
        }
    }

    fun saveTask(
        existingId: Long = 0L,
        title: String,
        description: String,
        routineId: Long? = null,
        category: TaskCategory,
        priority: TaskPriority,
        recurrence: TaskRecurrence,
        scheduledTimeMinutes: Int?,
        estimatedMinutes: Int,
        xpReward: Int,
        isFixedCommitment: Boolean,
        locationOrNote: String,
        reminderEnabled: Boolean,
        daysMask: Int? = null
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val task = LifeTask(
                id = existingId,
                title = cleanTitle,
                description = description.trim(),
                routineId = routineId,
                category = category,
                priority = priority,
                recurrence = recurrence,
                scheduledTimeMinutes = scheduledTimeMinutes,
                estimatedMinutes = estimatedMinutes.coerceIn(5, 960),
                xpReward = xpReward.coerceIn(5, 100),
                isFixedCommitment = isFixedCommitment,
                locationOrNote = locationOrNote.trim(),
                reminderEnabled = reminderEnabled,
                isSampleData = false
            )
            val resolvedMask = if (routineId == null &&
                (recurrence == TaskRecurrence.WEEKLY || recurrence == TaskRecurrence.CUSTOM)
            ) {
                daysMask ?: WeekdaySchedule.ALL_DAYS
            } else {
                daysMask
            }
            if (existingId == 0L) {
                coordinator.insertTask(task, daysMask = resolvedMask)
                _snackbarMessage.value = "Saved \"$cleanTitle\""
            } else {
                val wasSample = coordinator.updateTask(task, daysMask = resolvedMask)
                _snackbarMessage.value = if (wasSample) {
                    "Saved \"$cleanTitle\" as your personal item"
                } else {
                    "Updated \"$cleanTitle\""
                }
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            coordinator.deleteTask(taskId)
            _snackbarMessage.value = "Task deleted"
        }
    }

    fun reorderRoutineStep(routineId: Long, taskId: Long, moveUp: Boolean) {
        viewModelScope.launch {
            coordinator.reorderRoutineStep(routineId, taskId, moveUp)
        }
    }

    // --- Routine Actions ---

    fun saveRoutine(
        existingId: Long = 0L,
        name: String,
        description: String,
        category: RoutineCategory,
        startTimeMinutes: Int,
        xpReward: Int,
        daysMask: Int = WeekdaySchedule.ALL_DAYS
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val routine = LifeRoutine(
                id = existingId,
                name = cleanName,
                description = description.trim(),
                category = category,
                startTimeMinutes = startTimeMinutes,
                daysMask = if (daysMask <= 0) WeekdaySchedule.ALL_DAYS else daysMask,
                xpReward = xpReward.coerceIn(10, 100),
                isEnabled = true,
                isSampleData = false
            )
            if (existingId == 0L) {
                coordinator.insertRoutine(routine)
                _snackbarMessage.value = "Created routine \"$cleanName\""
            } else {
                val old = uiState.value.routines.firstOrNull { it.routine.id == existingId }?.routine
                val wasSample = coordinator.updateRoutine(routine.copy(isEnabled = old?.isEnabled ?: true))
                _snackbarMessage.value = if (wasSample) {
                    "Saved \"$cleanName\" as your personal routine"
                } else {
                    "Updated routine \"$cleanName\""
                }
            }
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            coordinator.deleteRoutine(routineId)
            _snackbarMessage.value = "Routine removed"
        }
    }

    fun toggleRoutineEnabled(routineId: Long) {
        viewModelScope.launch {
            coordinator.toggleRoutineEnabled(routineId)
        }
    }

    // --- Intelligent Rescheduling ---

    /** "Running late": shifts today's remaining flexible items. Saved times never change. */
    fun shiftFlexibleSchedule(delayMinutes: Int) {
        viewModelScope.launch {
            val shifted = coordinator.shiftRemainingToday(delayMinutes)
            _snackbarMessage.value = if (shifted > 0) {
                "Moved $shifted flexible item(s) +$delayMinutes min for today (fixed commitments kept)"
            } else {
                "No upcoming flexible items needed shifting"
            }
        }
    }

    // --- Home actions (today only) ---

    /** Completes (or un-completes) from Home, with a celebration instead of a snackbar. */
    fun completeFromHome(taskId: Long) {
        viewModelScope.launch {
            val before = uiState.value.preferences
            val taskXp = uiState.value.allTasks.firstOrNull { it.id == taskId }?.xpReward ?: 0
            val delta = coordinator.toggleTaskCompletion(taskId)
            when {
                delta > 0 -> {
                    val goalHit = before.dailyXp < before.dailyXpGoal && before.dailyXp + delta >= before.dailyXpGoal
                    val routineDone = delta > taskXp
                    _homeEvents.tryEmit(
                        HomeEvent.Celebrate(
                            xp = delta,
                            big = goalHit || routineDone,
                            message = when {
                                goalHit -> "Daily goal reached!"
                                routineDone -> "Routine complete!"
                                else -> "Nice work"
                            }
                        )
                    )
                }
                delta < 0 -> _snackbarMessage.value = "Marked not done · ${-delta} XP returned"
            }
        }
    }

    private fun titleOf(taskId: Long): String =
        uiState.value.allTasks.firstOrNull { it.id == taskId }?.title ?: "Item"

    fun skipTask(taskId: Long) {
        viewModelScope.launch {
            if (coordinator.skipTask(taskId)) _snackbarMessage.value = "Skipped \"${titleOf(taskId)}\" for today"
        }
    }

    fun unskipTask(taskId: Long) {
        viewModelScope.launch { coordinator.unskipTask(taskId) }
    }

    fun extendTask(taskId: Long, minutes: Int) {
        viewModelScope.launch {
            val moved = coordinator.extendTask(taskId, minutes)
            _snackbarMessage.value = if (moved > 1) {
                "+$minutes min · ${moved - 1} later item(s) moved for today"
            } else {
                "+$minutes min added"
            }
        }
    }

    fun pushTask(taskId: Long, minutes: Int) {
        viewModelScope.launch {
            coordinator.pushTask(taskId, minutes)
            _snackbarMessage.value = if (minutes < 0) {
                "Started \"${titleOf(taskId)}\" now"
            } else {
                "Moved \"${titleOf(taskId)}\" later today"
            }
        }
    }

    fun pauseTask(taskId: Long) {
        viewModelScope.launch { coordinator.pauseTask(taskId) }
    }

    fun resumeTask(taskId: Long) {
        viewModelScope.launch { coordinator.resumeTask(taskId) }
    }

    fun moveToTomorrow(taskId: Long) {
        viewModelScope.launch {
            val title = titleOf(taskId)
            _snackbarMessage.value = if (coordinator.moveToTomorrow(taskId)) {
                "Moved \"$title\" to tomorrow"
            } else {
                "\"$title\" repeats, so it's skipped today and back tomorrow"
            }
        }
    }

    // --- Daily priorities ---

    fun addPriority(title: String, taskId: Long? = null) {
        viewModelScope.launch { coordinator.addPriority(title, taskId) }
    }

    fun togglePriority(id: Long) {
        viewModelScope.launch {
            val delta = coordinator.togglePriority(id)
            if (delta > 0) _homeEvents.tryEmit(HomeEvent.Celebrate(delta, big = false, message = "Priority done"))
        }
    }

    fun renamePriority(id: Long, title: String) {
        viewModelScope.launch { coordinator.renamePriority(id, title) }
    }

    fun deletePriority(id: Long) {
        viewModelScope.launch { coordinator.deletePriority(id) }
    }

    fun movePriority(id: Long, up: Boolean) {
        viewModelScope.launch { coordinator.movePriority(id, up) }
    }

    fun carryOverPriorities() {
        viewModelScope.launch {
            val count = coordinator.carryOverPriorities()
            if (count > 0) _snackbarMessage.value = "Brought over $count priorit${if (count == 1) "y" else "ies"} from yesterday"
        }
    }

    // --- Home layout & weather ---

    fun updateHomeLayout(order: List<String>, hidden: Set<String>, collapsed: Set<String>, simpleMode: Boolean) {
        viewModelScope.launch { coordinator.updateHomeLayout(order, hidden, collapsed, simpleMode) }
    }

    fun setWeatherEnabled(enabled: Boolean) {
        viewModelScope.launch {
            coordinator.setWeatherEnabled(enabled)
            if (enabled) refreshWeather(force = true)
        }
    }

    private var weatherJob: Job? = null

    private fun maybeRefreshWeather() {
        val prefs = uiState.value.preferences
        if (!prefs.weatherEnabled) return
        val cached = weatherGateway?.decode(prefs.weatherCacheJson)
        val stale = cached == null || clockProvider.currentTimeMillis() - cached.fetchedAtMillis > WEATHER_MAX_AGE_MS
        if (stale) refreshWeather(force = false)
    }

    fun refreshWeather(force: Boolean = true) {
        val gateway = weatherGateway ?: return
        if (weatherJob?.isActive == true) return
        weatherJob = viewModelScope.launch {
            if (!gateway.hasLocationPermission()) return@launch
            val snapshot = gateway.fetchCurrent()
            if (snapshot != null) {
                coordinator.saveWeatherCache(gateway.encode(snapshot))
            } else if (force) {
                _snackbarMessage.value = "Couldn't get the weather right now"
            }
        }
    }

    fun resetToday() {
        viewModelScope.launch {
            coordinator.resetDayProgress()
            _snackbarMessage.value = "Started a fresh day"
        }
    }

    // --- Onboarding, Personal Setup, Sleep & Preferences ---

    fun completePersonalSetup(request: PersonalSetupRequest) {
        viewModelScope.launch {
            val ok = coordinator.applyPersonalSetup(request)
            _snackbarMessage.value = if (ok) {
                "Your personal Life setup is saved"
            } else {
                "Sleep duration must be at least 5 hours."
            }
        }
    }

    fun saveOnboarding(
        userName: String,
        lifestyle: LifestyleType,
        bedtimeMinutes: Int,
        wakeTimeMinutes: Int,
        challengeType: AlarmChallengeType,
        difficulty: ChallengeDifficulty,
        applyLifestyleTemplate: Boolean
    ) {
        viewModelScope.launch {
            val sleepOk = coordinator.saveSleepScheduleIfValid(bedtimeMinutes, wakeTimeMinutes)
            if (!sleepOk) {
                _snackbarMessage.value = "Sleep duration must be at least 5 hours."
                return@launch
            }
            coordinator.updateProfile(userName, lifestyle, markOnboarded = true)
            coordinator.updateAlarmChallenge(challengeType, difficulty)
            if (applyLifestyleTemplate) {
                coordinator.seedSampleScheduleForLifestyle(lifestyle, replaceExistingSample = true)
            }
            _snackbarMessage.value = "Your Life setup is saved"
        }
    }

    fun dismissOnboardingBanner() {
        viewModelScope.launch {
            coordinator.dismissOnboardingBanner()
        }
    }

    fun updateProfileBasics(userName: String, lifestyle: LifestyleType) {
        viewModelScope.launch {
            coordinator.updateProfile(userName, lifestyle, markOnboarded = true)
            _snackbarMessage.value = "Profile updated"
        }
    }

    fun updateSleepSchedule(bedtimeMinutes: Int, wakeTimeMinutes: Int): Boolean {
        val assessment = SleepSchedulePolicy.evaluate(bedtimeMinutes, wakeTimeMinutes)
        if (!assessment.isValid) {
            return false
        }
        viewModelScope.launch {
            coordinator.saveSleepScheduleIfValid(bedtimeMinutes, wakeTimeMinutes)
            _snackbarMessage.value = "Sleep schedule saved (${assessment.formattedDuration})"
        }
        return true
    }

    fun updateAlarmChallenge(type: AlarmChallengeType, difficulty: ChallengeDifficulty) {
        viewModelScope.launch {
            coordinator.updateAlarmChallenge(type, difficulty)
            _snackbarMessage.value = "Alarm challenge updated to ${type.label}"
        }
    }

    fun completeAlarmChallenge() {
        viewModelScope.launch {
            coordinator.completeAlarmChallenge(20)
            _snackbarMessage.value = "Good morning! Alarm dismissed (+20 XP)"
        }
    }

    fun updateWorkProfile(
        workplace: String,
        jobTitle: String,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        commuteMinutes: Int,
        workDaysMask: Int = uiState.value.preferences.workDaysMask,
        syncToSchedule: Boolean = true
    ) {
        viewModelScope.launch {
            coordinator.saveWorkScheduleAndSyncShift(
                workplace = workplace,
                jobTitle = jobTitle,
                shiftStartMinutes = shiftStartMinutes,
                shiftEndMinutes = shiftEndMinutes,
                commuteMinutes = commuteMinutes,
                workDaysMask = workDaysMask,
                syncToSchedule = syncToSchedule
            )
            _snackbarMessage.value = if (syncToSchedule) {
                "Recurring work schedule saved (${WeekdaySchedule.formatDaysShort(workDaysMask)})"
            } else {
                "Work profile saved"
            }
        }
    }

    fun updateStudentProfile(
        schoolName: String,
        nextClassName: String,
        nextClassLocation: String,
        nextClassTimeMinutes: Int,
        classCommuteMinutes: Int
    ) {
        viewModelScope.launch {
            coordinator.updateStudentProfile(
                schoolName, nextClassName, nextClassLocation, nextClassTimeMinutes, classCommuteMinutes
            )
            _snackbarMessage.value = "School profile saved"
        }
    }

    fun saveCollegeClass(
        existingTaskId: Long = 0L,
        className: String,
        location: String,
        startTimeMinutes: Int,
        durationMinutes: Int,
        daysMask: Int,
        reminderEnabled: Boolean = true
    ) {
        val clean = className.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            coordinator.saveRecurringCollegeClass(
                existingTaskId = existingTaskId,
                className = clean,
                location = location,
                startTimeMinutes = startTimeMinutes,
                durationMinutes = durationMinutes,
                daysMask = daysMask,
                reminderEnabled = reminderEnabled
            )
            _snackbarMessage.value = "Saved recurring class \"$clean\" (${WeekdaySchedule.formatDaysShort(daysMask)})"
        }
    }

    fun updateBreakfastForDay(dayIndex: Int, meal: String) {
        viewModelScope.launch {
            coordinator.updateBreakfastForDay(dayIndex, meal)
            _snackbarMessage.value = "Breakfast plan updated"
        }
    }

    fun updateMealSettings(
        enabled: Boolean,
        favoriteBreakfasts: List<String>? = null,
        mealPreferencesNote: String? = null
    ) {
        viewModelScope.launch {
            coordinator.updateMealSettings(enabled, favoriteBreakfasts, mealPreferencesNote)
            _snackbarMessage.value = "Meal preferences saved"
        }
    }

    fun addFavoriteBreakfast(meal: String) {
        viewModelScope.launch {
            coordinator.addFavoriteBreakfast(meal)
        }
    }

    fun removeFavoriteBreakfast(meal: String) {
        viewModelScope.launch {
            coordinator.removeFavoriteBreakfast(meal)
        }
    }

    fun updateOutfitForDay(dayIndex: Int, rule: String) {
        viewModelScope.launch {
            coordinator.updateOutfitForDay(dayIndex, rule)
            _snackbarMessage.value = "Outfit reminder saved"
        }
    }

    fun toggleBringItem(item: String) {
        viewModelScope.launch {
            coordinator.toggleBringItemChecked(item)
        }
    }

    fun addBringItem(item: String) {
        viewModelScope.launch {
            coordinator.addBringItem(item)
        }
    }

    fun removeBringItem(item: String) {
        viewModelScope.launch {
            coordinator.removeBringItem(item)
        }
    }

    fun updateRestrictedApps(apps: List<String>, emergencyOverride: Boolean) {
        viewModelScope.launch {
            coordinator.updateRestrictedApps(apps, emergencyOverride)
            _snackbarMessage.value = "Sleep focus preferences saved"
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            coordinator.updateThemeMode(mode)
        }
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            coordinator.updateNotificationsEnabled(enabled)
        }
    }

    fun updateReminderSettings(
        morningReminderEnabled: Boolean,
        nightReminderEnabled: Boolean,
        windDownLeadMinutes: Int,
        leaveByReminderEnabled: Boolean
    ) {
        viewModelScope.launch {
            coordinator.updateReminderSettings(
                morningReminderEnabled = morningReminderEnabled,
                nightReminderEnabled = nightReminderEnabled,
                windDownLeadMinutes = windDownLeadMinutes,
                leaveByReminderEnabled = leaveByReminderEnabled
            )
            _snackbarMessage.value = "Reminder preferences saved"
        }
    }

    fun updateDailyXpGoal(goal: Int) {
        viewModelScope.launch {
            coordinator.updateDailyXpGoal(goal)
            _snackbarMessage.value = "Daily XP goal updated to $goal XP"
        }
    }

    fun clearSampleData(resetDemoStatsIfUntouched: Boolean = false) {
        viewModelScope.launch {
            val statsReset = coordinator.clearSampleData(resetDemoStatsIfUntouched)
            _snackbarMessage.value = if (statsReset) {
                "Sample data removed & demo XP reset to 0"
            } else {
                "Sample items removed — your personal data is untouched"
            }
        }
    }

    fun reseedSampleData() {
        viewModelScope.launch {
            coordinator.seedSampleScheduleForLifestyle(
                lifestyle = uiState.value.preferences.lifestyle,
                replaceExistingSample = true
            )
            _snackbarMessage.value = "Loaded sample day for ${uiState.value.preferences.lifestyle.label}"
        }
    }

    class Factory(
        private val coordinator: LifeDomainCoordinator,
        private val clockProvider: ClockProvider,
        private val weatherGateway: WeatherGateway? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LifeViewModel::class.java)) {
                return LifeViewModel(coordinator, clockProvider, weatherGateway) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    private companion object {
        const val WEATHER_MAX_AGE_MS = 30 * 60 * 1000L
    }
}
