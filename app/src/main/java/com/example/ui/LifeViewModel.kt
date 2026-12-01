package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlarmChallengeType
import com.example.data.local.AppThemeMode
import com.example.data.local.ChallengeDifficulty
import com.example.data.local.LifestyleType
import com.example.data.local.RoutineCategory
import com.example.data.local.RoutineEntity
import com.example.data.local.RoutineWithTasks
import com.example.data.local.TaskCategory
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.data.local.TaskRecurrence
import com.example.data.local.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.AchievementBadge
import com.example.domain.DailyBriefingSummary
import com.example.domain.LevelProgressInfo
import com.example.domain.ScheduleEngine
import com.example.domain.SleepScheduleAssessment
import com.example.domain.TodaysPlanSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LifeUiState(
    val isLoading: Boolean = true,
    val preferences: UserPreferences = UserPreferences(),
    val allTasks: List<TaskEntity> = emptyList(),
    val standaloneTasks: List<TaskEntity> = emptyList(),
    val routines: List<RoutineWithTasks> = emptyList(),
    val todaysPlan: TodaysPlanSummary = TodaysPlanSummary(
        timeline = emptyList(),
        currentItem = null,
        upNextItem = null,
        completedCount = 0,
        totalCount = 0,
        gapMinutesToNext = null
    ),
    val dailyBriefing: DailyBriefingSummary = ScheduleEngine.buildDailyBriefing(
        UserPreferences(),
        TodaysPlanSummary(emptyList(), null, null, 0, 0, null)
    ),
    val levelInfo: LevelProgressInfo = ScheduleEngine.computeLevelInfo(340),
    val achievements: List<AchievementBadge> = emptyList(),
    val sleepAssessment: SleepScheduleAssessment = ScheduleEngine.evaluateSleepSchedule(1350, 390),
    val hasSampleData: Boolean = false
)

class LifeViewModel(
    private val repository: LifeRepository
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val uiState: StateFlow<LifeUiState> = combine(
        repository.userPreferences,
        repository.allTasks,
        repository.standaloneTasks,
        repository.routinesWithTasks
    ) { prefs, allTasks, standaloneTasks, routines ->
        val plan = ScheduleEngine.buildTodaysPlan(routines, standaloneTasks)
        val briefing = ScheduleEngine.buildDailyBriefing(prefs, plan)
        val levelInfo = ScheduleEngine.computeLevelInfo(prefs.totalXp)
        val achievements = ScheduleEngine.computeAchievements(prefs, routines, allTasks)
        val sleepInfo = ScheduleEngine.evaluateSleepSchedule(prefs.bedtimeMinutes, prefs.wakeTimeMinutes)
        val hasSample = allTasks.any { it.isSampleData } || routines.any { it.routine.isSampleData }

        LifeUiState(
            isLoading = false,
            preferences = prefs,
            allTasks = allTasks,
            standaloneTasks = standaloneTasks,
            routines = routines,
            todaysPlan = plan,
            dailyBriefing = briefing,
            levelInfo = levelInfo,
            achievements = achievements,
            sleepAssessment = sleepInfo,
            hasSampleData = hasSample
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LifeUiState()
    )

    init {
        viewModelScope.launch {
            repository.seedSampleDataIfEmpty()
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
            val delta = repository.toggleTaskCompletion(taskId)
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
        reminderEnabled: Boolean
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val entity = TaskEntity(
                id = existingId,
                title = cleanTitle,
                description = description.trim(),
                routineId = routineId,
                category = category.name,
                priority = priority.name,
                recurrence = recurrence.name,
                scheduledTimeMinutes = scheduledTimeMinutes,
                estimatedMinutes = estimatedMinutes.coerceIn(5, 480),
                xpReward = xpReward.coerceIn(5, 100),
                isFixedCommitment = isFixedCommitment,
                locationOrNote = locationOrNote.trim(),
                reminderEnabled = reminderEnabled,
                isSampleData = false
            )
            if (existingId == 0L) {
                repository.insertTask(entity)
                _snackbarMessage.value = "Saved \"$cleanTitle\""
            } else {
                val old = uiState.value.allTasks.firstOrNull { it.id == existingId }
                repository.updateTask(
                    entity.copy(
                        sortOrder = old?.sortOrder ?: 0,
                        isCompletedToday = old?.isCompletedToday ?: false,
                        completedAtMillis = old?.completedAtMillis
                    )
                )
                _snackbarMessage.value = "Updated \"$cleanTitle\""
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
            _snackbarMessage.value = "Task deleted"
        }
    }

    fun reorderRoutineStep(routineId: Long, taskId: Long, moveUp: Boolean) {
        viewModelScope.launch {
            repository.reorderRoutineStep(routineId, taskId, moveUp)
        }
    }

    // --- Routine Actions ---

    fun saveRoutine(
        existingId: Long = 0L,
        name: String,
        description: String,
        category: RoutineCategory,
        startTimeMinutes: Int,
        xpReward: Int
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val entity = RoutineEntity(
                id = existingId,
                name = cleanName,
                description = description.trim(),
                category = category.name,
                startTimeMinutes = startTimeMinutes,
                xpReward = xpReward.coerceIn(10, 100),
                isEnabled = true,
                isSampleData = false
            )
            if (existingId == 0L) {
                repository.insertRoutine(entity)
                _snackbarMessage.value = "Created routine \"$cleanName\""
            } else {
                val old = uiState.value.routines.firstOrNull { it.routine.id == existingId }?.routine
                repository.updateRoutine(entity.copy(isEnabled = old?.isEnabled ?: true))
                _snackbarMessage.value = "Updated routine \"$cleanName\""
            }
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            repository.deleteRoutine(routineId)
            _snackbarMessage.value = "Routine removed"
        }
    }

    fun toggleRoutineEnabled(routineId: Long) {
        viewModelScope.launch {
            repository.toggleRoutineEnabled(routineId)
        }
    }

    // --- Intelligent Rescheduling ---

    fun shiftFlexibleSchedule(delayMinutes: Int) {
        viewModelScope.launch {
            val shifted = repository.shiftFlexibleSchedule(delayMinutes)
            _snackbarMessage.value = if (shifted > 0) {
                "Adjusted $shifted flexible item(s) by +$delayMinutes min (fixed commitments kept)"
            } else {
                "No upcoming flexible items needed shifting"
            }
        }
    }

    fun resetToday() {
        viewModelScope.launch {
            repository.resetDayProgress()
            _snackbarMessage.value = "Started a fresh day"
        }
    }

    // --- Onboarding, Sleep & Preferences ---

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
            val sleepOk = repository.saveSleepScheduleIfValid(bedtimeMinutes, wakeTimeMinutes)
            if (!sleepOk) {
                _snackbarMessage.value = "Sleep duration must be at least 5 hours."
                return@launch
            }
            repository.updateProfile(userName, lifestyle, markOnboarded = true)
            repository.updateAlarmChallenge(challengeType, difficulty)
            if (applyLifestyleTemplate) {
                repository.seedSampleScheduleForLifestyle(lifestyle, replaceExistingSample = true)
            }
            _snackbarMessage.value = "Your Life setup is saved"
        }
    }

    fun dismissOnboardingBanner() {
        viewModelScope.launch {
            repository.dismissOnboardingBanner()
        }
    }

    fun updateProfileBasics(userName: String, lifestyle: LifestyleType) {
        viewModelScope.launch {
            repository.updateProfile(userName, lifestyle, markOnboarded = true)
            _snackbarMessage.value = "Profile updated"
        }
    }

    fun updateSleepSchedule(bedtimeMinutes: Int, wakeTimeMinutes: Int): Boolean {
        val assessment = ScheduleEngine.evaluateSleepSchedule(bedtimeMinutes, wakeTimeMinutes)
        if (!assessment.isValid) {
            return false
        }
        viewModelScope.launch {
            repository.saveSleepScheduleIfValid(bedtimeMinutes, wakeTimeMinutes)
            _snackbarMessage.value = "Sleep schedule saved (${assessment.formattedDuration})"
        }
        return true
    }

    fun updateAlarmChallenge(type: AlarmChallengeType, difficulty: ChallengeDifficulty) {
        viewModelScope.launch {
            repository.updateAlarmChallenge(type, difficulty)
            _snackbarMessage.value = "Alarm challenge updated to ${type.label}"
        }
    }

    fun completeAlarmChallenge() {
        viewModelScope.launch {
            repository.completeAlarmChallenge(20)
            _snackbarMessage.value = "Good morning! Alarm dismissed (+20 XP)"
        }
    }

    fun updateWorkProfile(
        workplace: String,
        jobTitle: String,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        commuteMinutes: Int
    ) {
        viewModelScope.launch {
            repository.updateWorkProfile(
                workplace, jobTitle, shiftStartMinutes, shiftEndMinutes, commuteMinutes
            )
            _snackbarMessage.value = "Work schedule saved"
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
            repository.updateStudentProfile(
                schoolName, nextClassName, nextClassLocation, nextClassTimeMinutes, classCommuteMinutes
            )
            _snackbarMessage.value = "Student schedule saved"
        }
    }

    fun updateBreakfastForDay(dayIndex: Int, meal: String) {
        viewModelScope.launch {
            repository.updateBreakfastForDay(dayIndex, meal)
            _snackbarMessage.value = "Breakfast plan updated"
        }
    }

    fun updateOutfitForDay(dayIndex: Int, rule: String) {
        viewModelScope.launch {
            repository.updateOutfitForDay(dayIndex, rule)
            _snackbarMessage.value = "Outfit reminder saved"
        }
    }

    fun toggleBringItem(item: String) {
        viewModelScope.launch {
            repository.toggleBringItemChecked(item)
        }
    }

    fun addBringItem(item: String) {
        viewModelScope.launch {
            repository.addBringItem(item)
        }
    }

    fun removeBringItem(item: String) {
        viewModelScope.launch {
            repository.removeBringItem(item)
        }
    }

    fun updateRestrictedApps(apps: List<String>, emergencyOverride: Boolean) {
        viewModelScope.launch {
            repository.updateRestrictedApps(apps, emergencyOverride)
            _snackbarMessage.value = "Sleep focus preferences saved"
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.updateThemeMode(mode)
        }
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateNotificationsEnabled(enabled)
        }
    }

    fun clearSampleData() {
        viewModelScope.launch {
            repository.clearSampleData()
            _snackbarMessage.value = "Sample items cleared"
        }
    }

    fun reseedSampleData() {
        viewModelScope.launch {
            repository.seedSampleScheduleForLifestyle(
                lifestyle = uiState.value.preferences.lifestyle,
                replaceExistingSample = true
            )
            _snackbarMessage.value = "Loaded sample day for ${uiState.value.preferences.lifestyle.label}"
        }
    }

    class Factory(private val repository: LifeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LifeViewModel::class.java)) {
                return LifeViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
