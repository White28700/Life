package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.LifeDomainCoordinator
import com.example.domain.model.AlarmChallengeType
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
import kotlinx.coroutines.flow.combine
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
    val canResetDemoStats: Boolean = true
) {
    fun planForWeekday(dayIndex: Int): TodaysPlanSummary =
        weeklyPlans.getOrElse(dayIndex.coerceIn(0, 6)) { todaysPlan }
}

class LifeViewModel(
    private val coordinator: LifeDomainCoordinator,
    private val clockProvider: ClockProvider
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val uiState: StateFlow<LifeUiState> = combine(
        coordinator.userPreferences,
        coordinator.allTasks,
        coordinator.standaloneTasks,
        coordinator.routineSchedules
    ) { prefs, allTasks, standaloneTasks, routines ->
        val now = clockProvider.currentLocalDateInfo()
        val weeklyPlans = List(7) { dayIdx ->
            DailyPlanScheduler.buildTodaysPlan(
                routineSchedules = routines,
                standaloneTasks = standaloneTasks,
                weekdayIndexMonZero = dayIdx,
                taskWeekdays = prefs.taskWeekdays
            )
        }
        val plan = weeklyPlans.getOrElse(now.weekdayIndexMonZero) {
            DailyPlanScheduler.buildTodaysPlan(routines, standaloneTasks)
        }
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
            canResetDemoStats = prefs.canResetDemoStats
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
            coordinator.seedSampleDataIfEmpty()
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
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
            val resolvedMask = if (routineId == null && recurrence == TaskRecurrence.WEEKLY) {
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

    fun shiftFlexibleSchedule(delayMinutes: Int) {
        viewModelScope.launch {
            val shifted = coordinator.shiftFlexibleSchedule(delayMinutes)
            _snackbarMessage.value = if (shifted > 0) {
                "Adjusted $shifted flexible item(s) by +$delayMinutes min (fixed commitments kept)"
            } else {
                "No upcoming flexible items needed shifting"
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
        private val clockProvider: ClockProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LifeViewModel::class.java)) {
                return LifeViewModel(coordinator, clockProvider) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
