package com.example.domain.repository

import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.AppThemeMode
import com.example.domain.model.ChallengeDifficulty
import com.example.domain.model.CompletionRecord
import com.example.domain.model.DailyPriority
import com.example.domain.model.DayAdjustment
import com.example.domain.model.DayLogRecord
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.LifestyleType
import com.example.domain.model.RoutineSchedule
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    val allTasks: Flow<List<LifeTask>>
    val standaloneTasks: Flow<List<LifeTask>>

    suspend fun getTaskById(id: Long): LifeTask?
    suspend fun getTasksForRoutineOnce(routineId: Long): List<LifeTask>
    suspend fun getAllTasksOnce(): List<LifeTask>
    suspend fun insertTask(task: LifeTask): Long
    suspend fun insertTasks(tasks: List<LifeTask>)
    suspend fun updateTask(task: LifeTask)
    suspend fun deleteTask(taskId: Long)
    suspend fun deleteSampleTasks()
    suspend fun setTaskCompleted(id: Long, completed: Boolean, completedAtMillis: Long?)
    suspend fun resetAllDailyCompletions()
    suspend fun updateTaskOrder(id: Long, sortOrder: Int)
    suspend fun updateTaskScheduledTime(id: Long, newTimeMinutes: Int)
    suspend fun countTasks(): Int
    /** Hides (never deletes) one-time tasks that were completed; returns how many. */
    suspend fun archiveCompletedOneTimeTasks(): Int
    /** Gives monthly / one-time tasks without a date the given day as their anchor. */
    suspend fun anchorUnanchoredTasks(epochDay: Long): Int
}

/** Permanent completion history and per-day summaries. */
interface HistoryRepository {
    suspend fun recordCompletion(record: CompletionRecord): Long
    suspend fun latestCompletion(taskId: Long, epochDay: Long): CompletionRecord?
    suspend fun routineBonusCompletion(routineId: Long, epochDay: Long): CompletionRecord?
    suspend fun setRoutineBonus(completionId: Long, bonusXp: Int)
    suspend fun deleteCompletion(completionId: Long)
    suspend fun completionsForDay(epochDay: Long): List<CompletionRecord>
    suspend fun dayLog(epochDay: Long): DayLogRecord?
    suspend fun insertDayLogIfAbsent(log: DayLogRecord)
}


/** Per-day data for Home: today-only time adjustments, daily priorities, and today's history. */
interface DayPlanRepository {
    fun observeAdjustments(epochDay: Long): Flow<List<DayAdjustment>>
    suspend fun adjustmentsForDay(epochDay: Long): List<DayAdjustment>
    suspend fun adjustment(epochDay: Long, taskId: Long): DayAdjustment?
    suspend fun saveAdjustments(adjustments: List<DayAdjustment>)

    fun observePriorities(epochDay: Long): Flow<List<DailyPriority>>
    suspend fun prioritiesForDay(epochDay: Long): List<DailyPriority>
    suspend fun priority(id: Long): DailyPriority?
    suspend fun insertPriority(priority: DailyPriority): Long
    suspend fun updatePriority(priority: DailyPriority)
    suspend fun deletePriority(id: Long)

    fun observeCompletions(epochDay: Long): Flow<List<CompletionRecord>>
    suspend fun latestCompletionWithStatus(taskId: Long, epochDay: Long, status: String): CompletionRecord?
}
interface RoutineRepository {
    val routineSchedules: Flow<List<RoutineSchedule>>

    suspend fun getRoutineById(id: Long): LifeRoutine?
    suspend fun insertRoutine(routine: LifeRoutine): Long
    suspend fun updateRoutine(routine: LifeRoutine)
    suspend fun deleteRoutine(routineId: Long)
    suspend fun deleteSampleRoutines()
    suspend fun countRoutines(): Int
}

interface UserPreferencesRepository {
    val userPreferences: Flow<UserPreferences>

    /**
     * One-time, non-destructive: writes the value the app currently shows for every setting that
     * was never explicitly saved, so later changes to built-in defaults can't alter what this
     * user already sees (XP, streaks, names, times, lists). Never overwrites a stored value.
     */
    suspend fun persistCurrentDefaultsIfNeeded()

    suspend fun updateProfile(userName: String, lifestyle: LifestyleType, markOnboarded: Boolean = true)
    suspend fun markOnboardingDismissed()
    suspend fun setSampleSeedingDisabled(disabled: Boolean)
    suspend fun resetDemoStatsIfNoPersonalProgress(): Boolean
    suspend fun updateSleepSchedule(bedtimeMinutes: Int, wakeTimeMinutes: Int)
    suspend fun updateAlarmChallenge(type: AlarmChallengeType, difficulty: ChallengeDifficulty)
    suspend fun setAlarmDismissedToday(dismissed: Boolean)
    suspend fun updateWorkProfile(
        workplace: String,
        jobTitle: String,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        commuteMinutes: Int,
        workDaysMask: Int? = null
    )
    suspend fun updateStudentProfile(
        schoolName: String,
        nextClassName: String,
        nextClassLocation: String,
        nextClassTimeMinutes: Int,
        classCommuteMinutes: Int
    )
    suspend fun updateBreakfastForDay(dayIndex: Int, meal: String)
    suspend fun updateMealSettings(
        enabled: Boolean,
        favoriteBreakfasts: List<String>? = null,
        mealPreferencesNote: String? = null
    )
    suspend fun addFavoriteBreakfast(meal: String)
    suspend fun removeFavoriteBreakfast(meal: String)
    suspend fun updateOutfitForDay(dayIndex: Int, rule: String)
    suspend fun toggleBringItemChecked(item: String)
    suspend fun addBringItem(item: String)
    suspend fun removeBringItem(item: String)
    suspend fun updateRestrictedApps(apps: List<String>, emergencyOverride: Boolean)
    /**
     * Applies an XP change for [todayEpochDay]. The streak gains +1 the first time today's XP
     * reaches the goal, and gives it back if un-checking drops today below the goal again.
     */
    suspend fun recordXpDelta(
        xpDelta: Int,
        taskCompletedDelta: Int = 0,
        routineCompletedDelta: Int = 0,
        todayEpochDay: Long
    )

    /** First-ever rollover check: remembers today without touching any stats. */
    suspend fun initializeLastActiveDay(todayEpochDay: Long)

    /**
     * Closes [closedEpochDay] and opens [todayEpochDay]: daily XP, alarm-dismissed and bring-item
     * checks reset; the streak breaks if the closed day missed its goal or whole days were skipped.
     * Returns the closed day's daily XP and goal as they stood, for the day log.
     */
    suspend fun closeDay(closedEpochDay: Long, todayEpochDay: Long): Pair<Int, Int>
    suspend fun updateDailyXpGoal(goal: Int)
    suspend fun resetDailyXp()
    suspend fun updateThemeMode(mode: AppThemeMode)
    suspend fun updateNotificationsEnabled(enabled: Boolean)
    suspend fun updateReminderSettings(
        morningReminderEnabled: Boolean,
        nightReminderEnabled: Boolean,
        windDownLeadMinutes: Int,
        leaveByReminderEnabled: Boolean
    )
    suspend fun setTaskWeekdays(taskId: Long, daysMask: Int)
    suspend fun removeTaskWeekdays(taskId: Long)

    /** Home page: section order (ids), hidden and collapsed sections, and the simple layout. */
    suspend fun updateHomeLayout(order: List<String>, hidden: Set<String>, collapsed: Set<String>, simpleMode: Boolean)
    suspend fun setWeatherEnabled(enabled: Boolean)
    suspend fun saveWeatherCache(json: String)
}
