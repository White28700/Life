package com.example.domain.repository

import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.AppThemeMode
import com.example.domain.model.ChallengeDifficulty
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
    suspend fun recordXpDelta(xpDelta: Int, taskCompletedDelta: Int = 0, routineCompletedDelta: Int = 0)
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
}
