package com.example.data.repository

import com.example.data.local.AlarmChallengeType
import com.example.data.local.AppThemeMode
import com.example.data.local.ChallengeDifficulty
import com.example.data.local.LifestyleType
import com.example.data.local.RoutineCategory
import com.example.data.local.RoutineDao
import com.example.data.local.RoutineEntity
import com.example.data.local.RoutineWithTasks
import com.example.data.local.TaskCategory
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.data.local.TaskRecurrence
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesStore
import com.example.domain.ScheduleEngine
import kotlinx.coroutines.flow.Flow

class LifeRepository(
    private val taskDao: TaskDao,
    private val routineDao: RoutineDao,
    private val preferencesStore: UserPreferencesStore
) {
    val allTasks: Flow<List<TaskEntity>> = taskDao.observeAllTasks()
    val standaloneTasks: Flow<List<TaskEntity>> = taskDao.observeStandaloneTasks()
    val routinesWithTasks: Flow<List<RoutineWithTasks>> = routineDao.observeRoutinesWithTasks()
    val userPreferences: Flow<UserPreferences> = preferencesStore.preferencesFlow

    // --- Task CRUD ---

    suspend fun insertTask(task: TaskEntity): Long = taskDao.insertTask(task)

    suspend fun updateTask(task: TaskEntity) = taskDao.updateTask(task)

    suspend fun deleteTask(taskId: Long) = taskDao.deleteTaskById(taskId)

    suspend fun toggleTaskCompletion(taskId: Long): Int {
        val task = taskDao.getTaskById(taskId) ?: return 0
        val newCompleted = !task.isCompletedToday
        taskDao.setTaskCompleted(
            id = taskId,
            completed = newCompleted,
            completedAt = if (newCompleted) System.currentTimeMillis() else null
        )

        var xpDelta = if (newCompleted) task.xpReward else -task.xpReward
        var routineDelta = 0

        // Check if completing this task finishes its parent routine for a bonus
        val parentRoutineId = task.routineId
        if (parentRoutineId != null && newCompleted) {
            val siblings = taskDao.getTasksForRoutineOnce(parentRoutineId)
            if (siblings.isNotEmpty() && siblings.all { it.isCompletedToday }) {
                val routine = routineDao.getRoutineById(parentRoutineId)
                if (routine != null) {
                    xpDelta += routine.xpReward
                    routineDelta = 1
                }
            }
        }

        preferencesStore.recordXpDelta(
            xpDelta = xpDelta,
            taskCompletedDelta = if (newCompleted) 1 else -1,
            routineCompletedDelta = routineDelta
        )
        return xpDelta
    }

    suspend fun reorderRoutineStep(routineId: Long, taskId: Long, moveUp: Boolean) {
        val steps = taskDao.getTasksForRoutineOnce(routineId).toMutableList()
        val index = steps.indexOfFirst { it.id == taskId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in steps.indices) return
        val moved = steps.removeAt(index)
        steps.add(targetIndex, moved)
        steps.forEachIndexed { idx, step ->
            taskDao.updateTaskOrder(step.id, idx)
        }
    }

    // --- Routine CRUD ---

    suspend fun insertRoutine(routine: RoutineEntity): Long = routineDao.insertRoutine(routine)

    suspend fun updateRoutine(routine: RoutineEntity) = routineDao.updateRoutine(routine)

    suspend fun deleteRoutine(routineId: Long) = routineDao.deleteRoutineById(routineId)

    suspend fun toggleRoutineEnabled(routineId: Long) {
        val routine = routineDao.getRoutineById(routineId) ?: return
        routineDao.updateRoutine(routine.copy(isEnabled = !routine.isEnabled))
    }

    // --- Intelligent Schedule Adjustment ---

    /**
     * Shifts upcoming uncompleted flexible tasks forward by [delayMinutes] while preserving
     * fixed commitments (such as work shifts or scheduled classes).
     */
    suspend fun shiftFlexibleSchedule(delayMinutes: Int): Int {
        val all = taskDao.getAllTasksOnce()
        var shiftedCount = 0
        all.forEach { task ->
            val time = task.scheduledTimeMinutes
            if (!task.isCompletedToday && !task.isFixedCommitment && time != null) {
                val updated = (time + delayMinutes).coerceAtMost(23 * 60 + 45)
                taskDao.updateTaskScheduledTime(task.id, updated)
                shiftedCount++
            }
        }
        return shiftedCount
    }

    suspend fun resetDayProgress() {
        taskDao.resetAllDailyCompletions()
        preferencesStore.resetDailyXp()
    }

    // --- Preferences & Validation ---

    suspend fun updateProfile(userName: String, lifestyle: LifestyleType, markOnboarded: Boolean = true) {
        preferencesStore.updateProfile(userName, lifestyle, markOnboarded)
    }

    suspend fun dismissOnboardingBanner() = preferencesStore.markOnboardingDismissed()

    suspend fun saveSleepScheduleIfValid(bedtimeMinutes: Int, wakeTimeMinutes: Int): Boolean {
        val assessment = ScheduleEngine.evaluateSleepSchedule(bedtimeMinutes, wakeTimeMinutes)
        if (!assessment.isValid) return false
        preferencesStore.updateSleepSchedule(bedtimeMinutes, wakeTimeMinutes)
        return true
    }

    suspend fun updateAlarmChallenge(type: AlarmChallengeType, difficulty: ChallengeDifficulty) {
        preferencesStore.updateAlarmChallenge(type, difficulty)
    }

    suspend fun completeAlarmChallenge(xpBonus: Int = 20) {
        preferencesStore.setAlarmDismissedToday(true)
        preferencesStore.recordXpDelta(xpDelta = xpBonus)
    }

    suspend fun updateWorkProfile(
        workplace: String,
        jobTitle: String,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        commuteMinutes: Int
    ) {
        preferencesStore.updateWorkProfile(
            workplace, jobTitle, shiftStartMinutes, shiftEndMinutes, commuteMinutes
        )
    }

    suspend fun updateStudentProfile(
        schoolName: String,
        nextClassName: String,
        nextClassLocation: String,
        nextClassTimeMinutes: Int,
        classCommuteMinutes: Int
    ) {
        preferencesStore.updateStudentProfile(
            schoolName, nextClassName, nextClassLocation, nextClassTimeMinutes, classCommuteMinutes
        )
    }

    suspend fun updateBreakfastForDay(dayIndex: Int, meal: String) =
        preferencesStore.updateBreakfastForDay(dayIndex, meal)

    suspend fun updateOutfitForDay(dayIndex: Int, rule: String) =
        preferencesStore.updateOutfitForDay(dayIndex, rule)

    suspend fun toggleBringItemChecked(item: String) = preferencesStore.toggleBringItemChecked(item)

    suspend fun addBringItem(item: String) = preferencesStore.addBringItem(item)

    suspend fun removeBringItem(item: String) = preferencesStore.removeBringItem(item)

    suspend fun updateRestrictedApps(apps: List<String>, emergencyOverride: Boolean) =
        preferencesStore.updateRestrictedApps(apps, emergencyOverride)

    suspend fun updateThemeMode(mode: AppThemeMode) = preferencesStore.updateThemeMode(mode)

    suspend fun updateNotificationsEnabled(enabled: Boolean) =
        preferencesStore.updateNotificationsEnabled(enabled)

    // --- Sample Daily Data Seeding ---

    suspend fun seedSampleDataIfEmpty(lifestyle: LifestyleType = LifestyleType.WORKING) {
        if (routineDao.countRoutines() == 0 && taskDao.countTasks() == 0) {
            seedSampleScheduleForLifestyle(lifestyle, replaceExistingSample = false)
        }
    }

    suspend fun clearSampleData() {
        taskDao.deleteSampleTasks()
        routineDao.deleteSampleRoutines()
    }

    suspend fun seedSampleScheduleForLifestyle(
        lifestyle: LifestyleType,
        replaceExistingSample: Boolean = true
    ) {
        if (replaceExistingSample) {
            clearSampleData()
        }

        // 1. Morning Hygiene Routine
        val morningId = routineDao.insertRoutine(
            RoutineEntity(
                name = "Morning Hygiene & Reset",
                description = "Start the day calm, fresh, and hydrated",
                category = RoutineCategory.MORNING.name,
                startTimeMinutes = 395, // 6:35 AM
                xpReward = 25,
                isEnabled = true,
                isSampleData = true
            )
        )

        val morningSteps = listOf(
            TaskEntity(
                title = "Brush teeth & wash face",
                description = "Quick refresh to wake up your mind",
                routineId = morningId,
                category = TaskCategory.ROUTINE.name,
                priority = TaskPriority.HIGH.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 395,
                estimatedMinutes = 8,
                sortOrder = 0,
                xpReward = 10,
                isCompletedToday = true,
                completedAtMillis = System.currentTimeMillis() - 3_600_000L,
                isSampleData = true
            ),
            TaskEntity(
                title = "Shower & skincare",
                description = "Warm rinse, moisturizer, and deodorant",
                routineId = morningId,
                category = TaskCategory.ROUTINE.name,
                priority = TaskPriority.HIGH.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 403,
                estimatedMinutes = 15,
                sortOrder = 1,
                xpReward = 15,
                isCompletedToday = true,
                completedAtMillis = System.currentTimeMillis() - 2_700_000L,
                isSampleData = true
            ),
            TaskEntity(
                title = "Make bed & take vitamins",
                description = "Tidy sleeping space and hydrate with a full glass of water",
                routineId = morningId,
                category = TaskCategory.WELLNESS.name,
                priority = TaskPriority.MEDIUM.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 418,
                estimatedMinutes = 7,
                sortOrder = 2,
                xpReward = 15,
                isCompletedToday = false,
                isSampleData = true
            )
        )
        taskDao.insertTasks(morningSteps)

        // 2. Lifestyle-specific Core Tasks
        val coreTasks = mutableListOf(
            TaskEntity(
                title = "Make & enjoy breakfast",
                description = "Follow today's rotating breakfast plan or pick a favorite",
                category = TaskCategory.MEAL.name,
                priority = TaskPriority.HIGH.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 425, // 7:05 AM
                estimatedMinutes = 20,
                xpReward = 20,
                isSampleData = true
            ),
            TaskEntity(
                title = "Get dressed & pack essentials",
                description = "Check today's outfit reminder, keys, wallet, and water bottle",
                category = TaskCategory.PERSONAL.name,
                priority = TaskPriority.HIGH.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 445, // 7:25 AM
                estimatedMinutes = 15,
                xpReward = 15,
                isSampleData = true
            )
        )

        when (lifestyle) {
            LifestyleType.STUDENT -> {
                coreTasks.add(
                    TaskEntity(
                        title = "Attend Discrete Mathematics",
                        description = "Leave 20 min early for campus walk",
                        category = TaskCategory.SCHOOL.name,
                        priority = TaskPriority.HIGH.name,
                        recurrence = TaskRecurrence.WEEKLY.name,
                        scheduledTimeMinutes = 600, // 10:00 AM
                        estimatedMinutes = 75,
                        xpReward = 35,
                        isFixedCommitment = true,
                        locationOrNote = "Building 2, Room 105",
                        isSampleData = true
                    )
                )
                coreTasks.add(
                    TaskEntity(
                        title = "Focused study block",
                        description = "Review lecture notes and start weekly problem set",
                        category = TaskCategory.SCHOOL.name,
                        priority = TaskPriority.HIGH.name,
                        recurrence = TaskRecurrence.DAILY.name,
                        scheduledTimeMinutes = 810, // 1:30 PM
                        estimatedMinutes = 60,
                        xpReward = 30,
                        locationOrNote = "Library quiet floor",
                        isSampleData = true
                    )
                )
            }
            LifestyleType.HOUSEHOLD -> {
                coreTasks.add(
                    TaskEntity(
                        title = "Morning kitchen reset & laundry",
                        description = "Clear dishes, wipe counters, and start one wash load",
                        category = TaskCategory.HOUSEHOLD.name,
                        priority = TaskPriority.HIGH.name,
                        recurrence = TaskRecurrence.DAILY.name,
                        scheduledTimeMinutes = 540, // 9:00 AM
                        estimatedMinutes = 40,
                        xpReward = 30,
                        isSampleData = true
                    )
                )
                coreTasks.add(
                    TaskEntity(
                        title = "Grocery run & meal prep",
                        description = "Restock fresh produce and weekly staples",
                        category = TaskCategory.HOUSEHOLD.name,
                        priority = TaskPriority.MEDIUM.name,
                        recurrence = TaskRecurrence.WEEKLY.name,
                        scheduledTimeMinutes = 780, // 1:00 PM
                        estimatedMinutes = 50,
                        xpReward = 30,
                        isSampleData = true
                    )
                )
            }
            else -> {
                coreTasks.add(
                    TaskEntity(
                        title = "Core work shift: Deep focus block",
                        description = "Review today's inbox, meetings, and top deliverable",
                        category = TaskCategory.WORK.name,
                        priority = TaskPriority.HIGH.name,
                        recurrence = TaskRecurrence.DAILY.name,
                        scheduledTimeMinutes = 480, // 8:00 AM
                        estimatedMinutes = 180,
                        xpReward = 40,
                        isFixedCommitment = true,
                        locationOrNote = "Downtown Studio (Leave by 7:40 AM)",
                        isSampleData = true
                    )
                )
                coreTasks.add(
                    TaskEntity(
                        title = "Midday lunch & screen break",
                        description = "Step away from screens, stretch, and recharge",
                        category = TaskCategory.MEAL.name,
                        priority = TaskPriority.MEDIUM.name,
                        recurrence = TaskRecurrence.DAILY.name,
                        scheduledTimeMinutes = 720, // 12:00 PM
                        estimatedMinutes = 45,
                        xpReward = 15,
                        isSampleData = true
                    )
                )
            }
        }

        coreTasks.add(
            TaskEntity(
                title = "Tidy bedroom & wash dishes",
                description = "15-minute evening home reset so tomorrow starts smooth",
                category = TaskCategory.HOUSEHOLD.name,
                priority = TaskPriority.MEDIUM.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 1050, // 5:30 PM
                estimatedMinutes = 20,
                xpReward = 25,
                isSampleData = true
            )
        )
        coreTasks.add(
            TaskEntity(
                title = "30-minute walk or stretch",
                description = "Unwind after the day with light movement",
                category = TaskCategory.WELLNESS.name,
                priority = TaskPriority.MEDIUM.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 1100, // 6:20 PM
                estimatedMinutes = 30,
                xpReward = 25,
                isSampleData = true
            )
        )
        taskDao.insertTasks(coreTasks)

        // 3. Nighttime Wind-Down Routine
        val nightId = routineDao.insertRoutine(
            RoutineEntity(
                name = "Nighttime Wind-Down",
                description = "Prepare tomorrow's essentials and protect restful sleep",
                category = RoutineCategory.NIGHTTIME.name,
                startTimeMinutes = 1290, // 9:30 PM
                xpReward = 25,
                isEnabled = true,
                isSampleData = true
            )
        )

        val nightSteps = listOf(
            TaskEntity(
                title = "Prepare tomorrow's clothes & pack bag",
                description = "Lay out outfit and check laptop/keys so morning is effortless",
                routineId = nightId,
                category = TaskCategory.ROUTINE.name,
                priority = TaskPriority.MEDIUM.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 1290,
                estimatedMinutes = 10,
                sortOrder = 0,
                xpReward = 15,
                isSampleData = true
            ),
            TaskEntity(
                title = "Brush teeth & evening skincare",
                description = "Wash away the day and wind down",
                routineId = nightId,
                category = TaskCategory.ROUTINE.name,
                priority = TaskPriority.HIGH.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 1305,
                estimatedMinutes = 10,
                sortOrder = 1,
                xpReward = 15,
                isSampleData = true
            ),
            TaskEntity(
                title = "Review tomorrow's schedule & put phone away",
                description = "Confirm alarm challenge and enter sleep sanctuary by 10:30 PM",
                routineId = nightId,
                category = TaskCategory.WELLNESS.name,
                priority = TaskPriority.HIGH.name,
                recurrence = TaskRecurrence.DAILY.name,
                scheduledTimeMinutes = 1320,
                estimatedMinutes = 15,
                sortOrder = 2,
                xpReward = 20,
                isSampleData = true
            )
        )
        taskDao.insertTasks(nightSteps)
    }
}
