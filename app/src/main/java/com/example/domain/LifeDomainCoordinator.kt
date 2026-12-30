package com.example.domain

import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.AppThemeMode
import com.example.domain.model.ChallengeDifficulty
import com.example.domain.model.CollegeClassDraft
import com.example.domain.model.CompletionRecord
import com.example.domain.model.CompletionStatus
import com.example.domain.model.DailyPriority
import com.example.domain.model.DayAdjustment
import com.example.domain.repository.DayPlanRepository
import com.example.domain.scheduling.DayAdjuster
import com.example.domain.scheduling.PlanTimelineItem
import com.example.domain.scheduling.TodaysPlanSummary
import com.example.domain.model.DayLogRecord
import com.example.domain.model.EpochDays
import com.example.domain.repository.HistoryRepository
import com.example.domain.scheduling.DailyPlanScheduler
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.LifestyleType
import com.example.domain.model.PersonalSetupRequest
import com.example.domain.model.RoutineCategory
import com.example.domain.model.RoutineSchedule
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskRecurrence
import com.example.domain.model.UserPreferences
import com.example.domain.platform.ClockProvider
import com.example.domain.repository.RoutineRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.scheduling.SleepSchedulePolicy
import com.example.domain.scheduling.TimeFormatting
import com.example.domain.scheduling.WeekdaySchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Pure Kotlin application coordinator orchestrating tasks, routines, preferences,
 * rewards, sleep validation, and smart schedule shifting with zero Android dependencies.
 */
class LifeDomainCoordinator(
    private val taskRepository: TaskRepository,
    private val routineRepository: RoutineRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
    private val historyRepository: HistoryRepository,
    private val dayPlanRepository: DayPlanRepository
) {
    val allTasks: Flow<List<LifeTask>> = taskRepository.allTasks
    val standaloneTasks: Flow<List<LifeTask>> = taskRepository.standaloneTasks
    val routineSchedules: Flow<List<RoutineSchedule>> = routineRepository.routineSchedules
    val userPreferences: Flow<UserPreferences> = preferencesRepository.userPreferences

    fun observeAdjustments(epochDay: Long): Flow<List<DayAdjustment>> = dayPlanRepository.observeAdjustments(epochDay)
    fun observeCompletions(epochDay: Long): Flow<List<CompletionRecord>> = dayPlanRepository.observeCompletions(epochDay)
    fun observePriorities(epochDay: Long): Flow<List<DailyPriority>> = dayPlanRepository.observePriorities(epochDay)

    suspend fun updateHomeLayout(order: List<String>, hidden: Set<String>, collapsed: Set<String>, simpleMode: Boolean) =
        preferencesRepository.updateHomeLayout(order, hidden, collapsed, simpleMode)

    suspend fun setWeatherEnabled(enabled: Boolean) = preferencesRepository.setWeatherEnabled(enabled)

    suspend fun saveWeatherCache(json: String) = preferencesRepository.saveWeatherCache(json)

    // --- Task CRUD & Completion ---

    suspend fun insertTask(task: LifeTask, daysMask: Int? = null): Long {
        val dated = withDateAnchor(task)
        val safeTask = if (dated.routineId != null) {
            val existingSteps = taskRepository.getTasksForRoutineOnce(dated.routineId)
            val nextOrder = (existingSteps.maxOfOrNull { it.sortOrder } ?: -1) + 1
            dated.copy(sortOrder = if (dated.sortOrder > 0) dated.sortOrder else nextOrder, isSampleData = false)
        } else {
            dated.copy(isSampleData = false)
        }
        val newId = taskRepository.insertTask(safeTask)
        if (daysMask != null) {
            preferencesRepository.setTaskWeekdays(newId, daysMask)
        }
        // Adding a personal step to a sample routine promotes the parent routine safely via UPDATE
        safeTask.routineId?.let { parentId ->
            promoteRoutineIfSample(parentId)
        }
        return newId
    }

    /**
     * Updates ONLY the single target task row (never deletes or overwrites the parent routine or sibling steps).
     * Automatically promotes an edited sample item (and its parent routine if applicable) to personal data.
     */
    suspend fun updateTask(task: LifeTask, daysMask: Int? = null): Boolean {
        val existing = taskRepository.getTaskById(task.id)
        val wasSample = existing?.isSampleData == true
        val safeUpdated = withDateAnchor(
            task.copy(
                routineId = task.routineId ?: existing?.routineId,
                sortOrder = existing?.sortOrder ?: task.sortOrder,
                isCompletedToday = existing?.isCompletedToday ?: task.isCompletedToday,
                completedAtMillis = existing?.completedAtMillis ?: task.completedAtMillis,
                isArchived = existing?.isArchived ?: task.isArchived,
                anchorEpochDay = task.anchorEpochDay ?: existing?.anchorEpochDay,
                isSampleData = false
            )
        )
        taskRepository.updateTask(safeUpdated)
        if (daysMask != null) {
            preferencesRepository.setTaskWeekdays(safeUpdated.id, daysMask)
        }
        safeUpdated.routineId?.let { parentId ->
            promoteRoutineIfSample(parentId)
        }
        return wasSample
    }

    suspend fun deleteTask(taskId: Long) {
        taskRepository.deleteTask(taskId)
        preferencesRepository.removeTaskWeekdays(taskId)
    }

    /** Monthly and one-time tasks need a date; give them today's if they don't have one. */
    private fun withDateAnchor(task: LifeTask): LifeTask =
        if (task.anchorEpochDay == null &&
            (task.recurrence == TaskRecurrence.MONTHLY || task.recurrence == TaskRecurrence.ONCE)
        ) task.copy(anchorEpochDay = clockProvider.currentEpochDay()) else task

    /**
     * Checks or un-checks an item for today and records it in permanent history.
     * Un-checking removes exactly the XP that checking awarded — including a routine-completion
     * bonus — so toggling can never farm XP or streaks. Returns the XP change.
     */
    suspend fun toggleTaskCompletion(taskId: Long): Int {
        val task = taskRepository.getTaskById(taskId) ?: return 0
        val today = clockProvider.currentEpochDay()
        val now = clockProvider.currentTimeMillis()
        val parentRoutineId = task.routineId

        if (!task.isCompletedToday) {
            // Doing something that was skipped earlier today replaces the skip.
            dayPlanRepository.latestCompletionWithStatus(taskId, today, CompletionStatus.SKIPPED)
                ?.let { historyRepository.deleteCompletion(it.id) }
            taskRepository.setTaskCompleted(taskId, completed = true, completedAtMillis = now)
            var bonus = 0
            if (parentRoutineId != null) {
                val siblings = taskRepository.getTasksForRoutineOnce(parentRoutineId)
                val routineDone = siblings.isNotEmpty() && siblings.all { it.isCompletedToday }
                val bonusAlreadyGiven = historyRepository.routineBonusCompletion(parentRoutineId, today) != null
                if (routineDone && !bonusAlreadyGiven) {
                    bonus = routineRepository.getRoutineById(parentRoutineId)?.xpReward ?: 0
                }
            }
            historyRepository.recordCompletion(
                CompletionRecord(
                    taskId = task.id,
                    routineId = parentRoutineId,
                    titleSnapshot = task.title,
                    epochDay = today,
                    completedAtMillis = now,
                    xpAwarded = task.xpReward,
                    routineBonusXp = bonus,
                    isSampleData = task.isSampleData
                )
            )
            val delta = task.xpReward + bonus
            preferencesRepository.recordXpDelta(
                xpDelta = delta,
                taskCompletedDelta = 1,
                routineCompletedDelta = if (bonus > 0) 1 else 0,
                todayEpochDay = today
            )
            return delta
        }

        taskRepository.setTaskCompleted(taskId, completed = false, completedAtMillis = null)
        val record = historyRepository.latestCompletion(taskId, today)
        val refund = record?.xpAwarded ?: task.xpReward
        var bonusRefund = record?.routineBonusXp ?: 0
        record?.let { historyRepository.deleteCompletion(it.id) }
        if (parentRoutineId != null && bonusRefund == 0) {
            // The routine is no longer complete: take back a bonus another step carried.
            historyRepository.routineBonusCompletion(parentRoutineId, today)?.let { bonusRow ->
                historyRepository.setRoutineBonus(bonusRow.id, 0)
                bonusRefund = bonusRow.routineBonusXp
            }
        }
        val delta = -(refund + bonusRefund)
        preferencesRepository.recordXpDelta(
            xpDelta = delta,
            taskCompletedDelta = -1,
            routineCompletedDelta = if (bonusRefund > 0) -1 else 0,
            todayEpochDay = today
        )
        return delta
    }

    // --- Day rollover ---

    /**
     * Closes the previous day if the calendar day changed since the app last ran: writes its
     * history summary, archives finished one-time tasks, clears today's checkmarks, resets daily
     * XP and breaks the streak if the goal was missed. Safe to call any time; repeated calls on
     * the same day do nothing, and an interrupted run finishes correctly on the next call.
     * Returns true if a day was closed.
     */
    private val rolloverLock = Mutex()

    suspend fun runDayRolloverIfNeeded(): Boolean = rolloverLock.withLock { rolloverLocked() }

    private suspend fun rolloverLocked(): Boolean {
        val today = clockProvider.currentEpochDay()
        taskRepository.anchorUnanchoredTasks(today)
        val prefs = preferencesRepository.userPreferences.first()
        val lastActive = prefs.lastActiveEpochDay

        if (lastActive == null) {
            // First run with day tracking (e.g. right after this update): keep today's progress,
            // only clear checkmarks that provably belong to earlier days.
            clearStaleCheckmarks(today)
            preferencesRepository.initializeLastActiveDay(today)
            return false
        }
        if (lastActive >= today) return false

        val closedCompletions = historyRepository.completionsForDay(lastActive)
        val routines = routineRepository.routineSchedules.first()
        val standalone = taskRepository.standaloneTasks.first()
        val closedPlan = DailyPlanScheduler.buildTodaysPlan(
            routineSchedules = routines,
            standaloneTasks = standalone,
            weekdayIndexMonZero = EpochDays.weekdayIndexMonZero(lastActive),
            taskWeekdays = prefs.taskWeekdays,
            epochDay = lastActive,
            todayEpochDay = lastActive
        )

        taskRepository.archiveCompletedOneTimeTasks()
        taskRepository.resetAllDailyCompletions()
        val (closedXp, closedGoal) = preferencesRepository.closeDay(lastActive, today)

        historyRepository.insertDayLogIfAbsent(
            DayLogRecord(
                epochDay = lastActive,
                xpEarned = closedXp,
                xpGoal = closedGoal,
                goalMet = prefs.streakCountedEpochDay == lastActive,
                itemsCompleted = closedCompletions.count { it.status == CompletionStatus.DONE },
                itemsPlanned = closedPlan.totalCount,
                closedAtMillis = clockProvider.currentTimeMillis()
            )
        )
        return true
    }

    private suspend fun clearStaleCheckmarks(today: Long) {
        taskRepository.getAllTasksOnce()
            .filter { it.isCompletedToday }
            .filter { task -> task.completedAtMillis?.let { clockProvider.epochDayOf(it) < today } ?: false }
            .forEach { task ->
                if (task.recurrence == TaskRecurrence.ONCE && task.routineId == null) {
                    taskRepository.updateTask(task.copy(isArchived = true)) // done for good: keep, hide
                } else {
                    taskRepository.setTaskCompleted(task.id, completed = false, completedAtMillis = null)
                }
            }
    }

    suspend fun reorderRoutineStep(routineId: Long, taskId: Long, moveUp: Boolean) {
        val steps = taskRepository.getTasksForRoutineOnce(routineId).toMutableList()
        val index = steps.indexOfFirst { it.id == taskId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in steps.indices) return
        val moved = steps.removeAt(index)
        steps.add(targetIndex, moved)
        steps.forEachIndexed { idx, step ->
            taskRepository.updateTaskOrder(step.id, idx)
        }
    }

    // --- Routine CRUD ---

    suspend fun insertRoutine(routine: LifeRoutine): Long =
        routineRepository.insertRoutine(routine.copy(isSampleData = false))

    suspend fun updateRoutine(routine: LifeRoutine): Boolean {
        val existing = routineRepository.getRoutineById(routine.id)
        val wasSample = existing?.isSampleData == true
        routineRepository.updateRoutine(
            routine.copy(
                isEnabled = routine.isEnabled,
                isSampleData = false
            )
        )
        return wasSample
    }

    suspend fun deleteRoutine(routineId: Long) = routineRepository.deleteRoutine(routineId)

    suspend fun toggleRoutineEnabled(routineId: Long) {
        val routine = routineRepository.getRoutineById(routineId) ?: return
        routineRepository.updateRoutine(routine.copy(isEnabled = !routine.isEnabled))
    }

    private suspend fun promoteRoutineIfSample(routineId: Long) {
        val parent = routineRepository.getRoutineById(routineId) ?: return
        if (parent.isSampleData) {
            routineRepository.updateRoutine(parent.copy(isSampleData = false))
        }
    }

    // --- Recurring Work Shifts & College Classes ---

    suspend fun saveWorkScheduleAndSyncShift(
        workplace: String,
        jobTitle: String,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        commuteMinutes: Int,
        workDaysMask: Int,
        syncToSchedule: Boolean = true
    ) {
        val safeMask = if (workDaysMask <= 0) WeekdaySchedule.WEEKDAYS else workDaysMask
        preferencesRepository.updateWorkProfile(
            workplace = workplace,
            jobTitle = jobTitle,
            shiftStartMinutes = shiftStartMinutes,
            shiftEndMinutes = shiftEndMinutes,
            commuteMinutes = commuteMinutes,
            workDaysMask = safeMask
        )
        if (!syncToSchedule || workplace.isBlank()) return

        val shiftDuration = (((shiftEndMinutes - shiftStartMinutes) + 1440) % 1440).coerceIn(30, 960)
        val leaveBy = TimeFormatting.calculateLeaveByMinutes(shiftStartMinutes, commuteMinutes)
        val title = if (jobTitle.isNotBlank()) "Work: $jobTitle" else "Work shift at ${workplace.trim()}"
        val location = "${workplace.trim()} • Leave by ${TimeFormatting.formatMinutesOfDay(leaveBy)}"

        val existingPersonalShift = taskRepository.getAllTasksOnce().firstOrNull {
            it.routineId == null && it.category == TaskCategory.WORK && it.isFixedCommitment && !it.isSampleData
        }
        if (existingPersonalShift != null) {
            updateTask(
                existingPersonalShift.copy(
                    title = title,
                    description = "Recurring work schedule (${WeekdaySchedule.formatDaysShort(safeMask)})",
                    recurrence = TaskRecurrence.WEEKLY,
                    scheduledTimeMinutes = shiftStartMinutes,
                    estimatedMinutes = shiftDuration,
                    isFixedCommitment = true,
                    locationOrNote = location,
                    reminderEnabled = true,
                    isSampleData = false
                ),
                daysMask = safeMask
            )
        } else {
            insertTask(
                LifeTask(
                    title = title,
                    description = "Recurring work schedule (${WeekdaySchedule.formatDaysShort(safeMask)})",
                    category = TaskCategory.WORK,
                    priority = TaskPriority.HIGH,
                    recurrence = TaskRecurrence.WEEKLY,
                    scheduledTimeMinutes = shiftStartMinutes,
                    estimatedMinutes = shiftDuration,
                    xpReward = 40,
                    isFixedCommitment = true,
                    locationOrNote = location,
                    reminderEnabled = true,
                    isSampleData = false
                ),
                daysMask = safeMask
            )
        }
    }

    suspend fun saveRecurringCollegeClass(
        existingTaskId: Long = 0L,
        className: String,
        location: String,
        startTimeMinutes: Int,
        durationMinutes: Int,
        daysMask: Int,
        reminderEnabled: Boolean = true
    ): Long {
        val cleanName = className.trim()
        if (cleanName.isEmpty()) return 0L
        val safeMask = if (daysMask <= 0) WeekdaySchedule.MWF else daysMask
        val desc = "Recurring weekly class (${WeekdaySchedule.formatDaysShort(safeMask)})"
        val taskId = if (existingTaskId == 0L) {
            insertTask(
                LifeTask(
                    title = cleanName,
                    description = desc,
                    category = TaskCategory.SCHOOL,
                    priority = TaskPriority.HIGH,
                    recurrence = TaskRecurrence.WEEKLY,
                    scheduledTimeMinutes = startTimeMinutes,
                    estimatedMinutes = durationMinutes.coerceIn(15, 360),
                    xpReward = 35,
                    isFixedCommitment = true,
                    locationOrNote = location.trim(),
                    reminderEnabled = reminderEnabled,
                    isSampleData = false
                ),
                daysMask = safeMask
            )
        } else {
            val old = taskRepository.getTaskById(existingTaskId)
            updateTask(
                (old ?: LifeTask(id = existingTaskId, title = cleanName)).copy(
                    title = cleanName,
                    description = desc,
                    category = TaskCategory.SCHOOL,
                    priority = TaskPriority.HIGH,
                    recurrence = TaskRecurrence.WEEKLY,
                    scheduledTimeMinutes = startTimeMinutes,
                    estimatedMinutes = durationMinutes.coerceIn(15, 360),
                    isFixedCommitment = true,
                    locationOrNote = location.trim(),
                    reminderEnabled = reminderEnabled,
                    isSampleData = false
                ),
                daysMask = safeMask
            )
            existingTaskId
        }
        // Keep student summary preference synced to this class as a helpful default
        val prefs = preferencesRepository.userPreferences.first()
        preferencesRepository.updateStudentProfile(
            schoolName = prefs.schoolName,
            nextClassName = cleanName,
            nextClassLocation = location.trim(),
            nextClassTimeMinutes = startTimeMinutes,
            classCommuteMinutes = prefs.classCommuteMinutes
        )
        return taskId
    }

    // --- Smart Scheduling ---

    suspend fun shiftFlexibleSchedule(delayMinutes: Int): Int {
        val all = taskRepository.getAllTasksOnce()
        var shiftedCount = 0
        all.forEach { task ->
            val time = task.scheduledTimeMinutes
            if (!task.isCompletedToday && !task.isFixedCommitment && time != null) {
                val updated = (time + delayMinutes).coerceAtMost(23 * 60 + 45)
                taskRepository.updateTaskScheduledTime(task.id, updated)
                shiftedCount++
            }
        }
        return shiftedCount
    }

    // --- Today-only changes (Home): skip, extend, push, pause. Saved schedules never change. ---

    private fun nowMinutesOfDay(): Int = clockProvider.currentLocalDateInfo().minutesOfDay

    /** Today's plan exactly as Home shows it, including today's adjustments and skips. */
    suspend fun todaysPlan(): TodaysPlanSummary {
        val today = clockProvider.currentEpochDay()
        val prefs = preferencesRepository.userPreferences.first()
        val skipped = historyRepository.completionsForDay(today)
            .filter { it.status == CompletionStatus.SKIPPED }
            .map { it.taskId }
            .toSet()
        return DailyPlanScheduler.buildTodaysPlan(
            routineSchedules = routineRepository.routineSchedules.first(),
            standaloneTasks = taskRepository.standaloneTasks.first(),
            weekdayIndexMonZero = EpochDays.weekdayIndexMonZero(today),
            taskWeekdays = prefs.taskWeekdays,
            nowMinutes = nowMinutesOfDay(),
            epochDay = today,
            todayEpochDay = today,
            adjustments = dayPlanRepository.adjustmentsForDay(today).associateBy { it.taskId },
            skippedTaskIds = skipped
        )
    }

    /** Skips [taskId] for today: kept in history as skipped, earns no XP. */
    suspend fun skipTask(taskId: Long): Boolean {
        val task = taskRepository.getTaskById(taskId) ?: return false
        if (task.isCompletedToday) return false
        val today = clockProvider.currentEpochDay()
        if (dayPlanRepository.latestCompletionWithStatus(taskId, today, CompletionStatus.SKIPPED) != null) return false
        historyRepository.recordCompletion(
            CompletionRecord(
                taskId = task.id,
                routineId = task.routineId,
                titleSnapshot = task.title,
                epochDay = today,
                completedAtMillis = clockProvider.currentTimeMillis(),
                xpAwarded = 0,
                status = CompletionStatus.SKIPPED,
                isSampleData = task.isSampleData
            )
        )
        return true
    }

    suspend fun unskipTask(taskId: Long) {
        val today = clockProvider.currentEpochDay()
        dayPlanRepository.latestCompletionWithStatus(taskId, today, CompletionStatus.SKIPPED)
            ?.let { historyRepository.deleteCompletion(it.id) }
    }

    /** Gives [taskId] [minutes] more today; flexible items after it slide later as needed. */
    suspend fun extendTask(taskId: Long, minutes: Int): Int {
        val plan = todaysPlan()
        val item = plan.timeline.firstOrNull { it.taskId == taskId } ?: return 0
        return applyPlacements(
            DayAdjuster.reflow(plan.timeline, taskId, item.startTimeMinutes, item.estimatedMinutes + minutes)
        )
    }

    /** Starts [taskId] [minutes] later today (from now if it's already under way or missed). */
    suspend fun pushTask(taskId: Long, minutes: Int): Int {
        val plan = todaysPlan()
        val item = plan.timeline.firstOrNull { it.taskId == taskId } ?: return 0
        val base = maxOf(item.startTimeMinutes, nowMinutesOfDay()) + minutes
        val fixed = plan.timeline.filter {
            it.isFixedCommitment && it.taskId != taskId && !it.isCompleted && !it.isSkipped && !it.isUntimed
        }
        val start = DayAdjuster.firstFreeStart(base, item.estimatedMinutes, fixed)
        val others = plan.timeline.filter { it.taskId == taskId || it.startTimeMinutes >= start }
        return applyPlacements(DayAdjuster.reflow(others, taskId, start, item.estimatedMinutes))
    }

    /**
     * "Running late": moves today's remaining flexible items [delayMinutes] later, for today only.
     * Fixed commitments stay put; nothing scheduled for other days changes.
     */
    suspend fun shiftRemainingToday(delayMinutes: Int): Int {
        val plan = todaysPlan()
        val now = nowMinutesOfDay()
        val active = plan.timeline.filter { !it.isCompleted && !it.isSkipped && !it.isUntimed }
        val fixed = active.filter { it.isFixedCommitment }
        var cursor = 0
        val placements = linkedMapOf<Long, DayAdjuster.Placement>()
        active
            .filter { !it.isFixedCommitment && it.startTimeMinutes + it.estimatedMinutes > now }
            .sortedBy { it.startTimeMinutes }
            .forEach { item ->
                val wanted = maxOf(item.startTimeMinutes + delayMinutes, cursor)
                val start = DayAdjuster.firstFreeStart(wanted, item.estimatedMinutes, fixed)
                placements[item.taskId] = DayAdjuster.Placement(start, item.estimatedMinutes)
                cursor = start + item.estimatedMinutes
            }
        return applyPlacements(placements)
    }

    suspend fun pauseTask(taskId: Long) {
        val today = clockProvider.currentEpochDay()
        val existing = dayPlanRepository.adjustment(today, taskId) ?: DayAdjustment(today, taskId)
        if (existing.pausedAtMillis != null) return
        dayPlanRepository.saveAdjustments(listOf(existing.copy(pausedAtMillis = clockProvider.currentTimeMillis())))
    }

    /** Resumes [taskId]: the paused time is added to its length, and later items reflow. */
    suspend fun resumeTask(taskId: Long) {
        val today = clockProvider.currentEpochDay()
        val existing = dayPlanRepository.adjustment(today, taskId) ?: return
        val pausedAt = existing.pausedAtMillis ?: return
        val pausedMinutes = ((clockProvider.currentTimeMillis() - pausedAt + 59_999L) / 60_000L).toInt()
        dayPlanRepository.saveAdjustments(listOf(existing.copy(pausedAtMillis = null)))
        if (pausedMinutes > 0) extendTask(taskId, pausedMinutes)
    }

    /**
     * Moves an unfinished one-time task to tomorrow. Repeating items come back tomorrow anyway,
     * so for those this just skips today. Returns true if the task was moved.
     */
    suspend fun moveToTomorrow(taskId: Long): Boolean {
        val task = taskRepository.getTaskById(taskId) ?: return false
        if (task.recurrence == TaskRecurrence.ONCE && task.routineId == null && !task.isCompletedToday) {
            taskRepository.updateTask(task.copy(anchorEpochDay = clockProvider.currentEpochDay() + 1))
            return true
        }
        skipTask(taskId)
        return false
    }

    private suspend fun applyPlacements(placements: Map<Long, DayAdjuster.Placement>): Int {
        if (placements.isEmpty()) return 0
        val today = clockProvider.currentEpochDay()
        val updated = placements.map { (id, p) ->
            (dayPlanRepository.adjustment(today, id) ?: DayAdjustment(today, id))
                .copy(startOverrideMinutes = p.startMinutes, durationOverrideMinutes = p.durationMinutes)
        }
        dayPlanRepository.saveAdjustments(updated)
        return updated.size
    }

    // --- Daily priorities ---

    suspend fun addPriority(title: String, taskId: Long? = null): Long? {
        val clean = title.trim()
        if (clean.isEmpty()) return null
        val today = clockProvider.currentEpochDay()
        val existing = dayPlanRepository.prioritiesForDay(today)
        if (taskId != null && existing.any { it.taskId == taskId }) return null
        return dayPlanRepository.insertPriority(
            DailyPriority(
                epochDay = today,
                title = clean,
                taskId = taskId,
                sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                createdAtMillis = clockProvider.currentTimeMillis()
            )
        )
    }

    /** Checks a priority off (or back on). A priority linked to a task completes that task. */
    suspend fun togglePriority(id: Long): Int {
        val priority = dayPlanRepository.priority(id) ?: return 0
        val linked = priority.taskId?.let { taskRepository.getTaskById(it) }
        if (linked != null) {
            val delta = toggleTaskCompletion(linked.id)
            dayPlanRepository.updatePriority(priority.copy(isDone = !linked.isCompletedToday))
            return delta
        }
        dayPlanRepository.updatePriority(priority.copy(isDone = !priority.isDone))
        return 0
    }

    suspend fun renamePriority(id: Long, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        dayPlanRepository.priority(id)?.let { dayPlanRepository.updatePriority(it.copy(title = clean)) }
    }

    suspend fun deletePriority(id: Long) = dayPlanRepository.deletePriority(id)

    suspend fun movePriority(id: Long, up: Boolean) {
        val today = clockProvider.currentEpochDay()
        val list = dayPlanRepository.prioritiesForDay(today).toMutableList()
        val index = list.indexOfFirst { it.id == id }
        val target = if (up) index - 1 else index + 1
        if (index == -1 || target !in list.indices) return
        list.add(target, list.removeAt(index))
        list.forEachIndexed { i, p -> if (p.sortOrder != i) dayPlanRepository.updatePriority(p.copy(sortOrder = i)) }
    }

    /** Copies yesterday's unfinished priorities to today. Returns how many were brought over. */
    suspend fun carryOverPriorities(): Int {
        val today = clockProvider.currentEpochDay()
        val current = dayPlanRepository.prioritiesForDay(today)
        val unfinished = dayPlanRepository.prioritiesForDay(today - 1).filter { !it.isDone }
        var order = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var count = 0
        unfinished.forEach { p ->
            if (current.none { it.title.equals(p.title, ignoreCase = true) }) {
                dayPlanRepository.insertPriority(
                    p.copy(id = 0L, epochDay = today, sortOrder = order++, createdAtMillis = clockProvider.currentTimeMillis())
                )
                count++
            }
        }
        return count
    }

    suspend fun resetDayProgress() {
        taskRepository.resetAllDailyCompletions()
        preferencesRepository.resetDailyXp()
    }

    // --- Personal Setup Wizard ---

    suspend fun applyPersonalSetup(request: PersonalSetupRequest): Boolean {
        val sleepOk = saveSleepScheduleIfValid(request.bedtimeMinutes, request.wakeTimeMinutes)
        if (!sleepOk) return false

        preferencesRepository.updateProfile(request.userName, request.lifestyle, markOnboarded = true)
        preferencesRepository.setSampleSeedingDisabled(true)
        preferencesRepository.updateAlarmChallenge(request.alarmChallengeType, request.challengeDifficulty)
        preferencesRepository.updateReminderSettings(
            morningReminderEnabled = request.morningReminderEnabled,
            nightReminderEnabled = request.nightReminderEnabled,
            windDownLeadMinutes = request.windDownLeadMinutes,
            leaveByReminderEnabled = request.leaveByReminderEnabled
        )
        preferencesRepository.updateMealSettings(
            enabled = request.mealPlanningEnabled,
            favoriteBreakfasts = request.favoriteBreakfasts,
            mealPreferencesNote = request.mealPreferencesNote
        )

        if (request.startFreshRemoveSamples) {
            clearSampleData(resetDemoStatsIfUntouched = request.resetDemoStatsIfUntouched)
        } else if (request.resetDemoStatsIfUntouched) {
            preferencesRepository.resetDemoStatsIfNoPersonalProgress()
        }

        if (request.createPersonalRoutines) {
            val cleanMorningSteps = request.morningSteps.filter { it.title.isNotBlank() }
            if (cleanMorningSteps.isNotEmpty()) {
                val morningId = routineRepository.insertRoutine(
                    LifeRoutine(
                        name = "My Morning Routine",
                        description = "Personal morning start",
                        category = RoutineCategory.MORNING,
                        startTimeMinutes = request.morningStartMinutes,
                        daysMask = WeekdaySchedule.ALL_DAYS,
                        xpReward = 25,
                        isEnabled = true,
                        isSampleData = false
                    )
                )
                var cursor = request.morningStartMinutes
                val stepTasks = cleanMorningSteps.mapIndexed { idx, draft ->
                    val start = cursor
                    cursor = (cursor + draft.estimatedMinutes.coerceIn(5, 180)) % 1440
                    LifeTask(
                        title = draft.title.trim(),
                        routineId = morningId,
                        category = TaskCategory.ROUTINE,
                        priority = TaskPriority.HIGH,
                        recurrence = TaskRecurrence.DAILY,
                        scheduledTimeMinutes = start,
                        estimatedMinutes = draft.estimatedMinutes.coerceIn(5, 180),
                        sortOrder = idx,
                        xpReward = 15,
                        reminderEnabled = request.morningReminderEnabled,
                        isSampleData = false
                    )
                }
                taskRepository.insertTasks(stepTasks)
            }

            val cleanNightSteps = request.nightSteps.filter { it.title.isNotBlank() }
            if (cleanNightSteps.isNotEmpty()) {
                val nightId = routineRepository.insertRoutine(
                    LifeRoutine(
                        name = "My Nighttime Routine",
                        description = "Evening wind-down before sleep",
                        category = RoutineCategory.NIGHTTIME,
                        startTimeMinutes = request.nightStartMinutes,
                        daysMask = WeekdaySchedule.ALL_DAYS,
                        xpReward = 25,
                        isEnabled = true,
                        isSampleData = false
                    )
                )
                var cursor = request.nightStartMinutes
                val stepTasks = cleanNightSteps.mapIndexed { idx, draft ->
                    val start = cursor
                    cursor = (cursor + draft.estimatedMinutes.coerceIn(5, 180)) % 1440
                    LifeTask(
                        title = draft.title.trim(),
                        routineId = nightId,
                        category = TaskCategory.ROUTINE,
                        priority = TaskPriority.MEDIUM,
                        recurrence = TaskRecurrence.DAILY,
                        scheduledTimeMinutes = start,
                        estimatedMinutes = draft.estimatedMinutes.coerceIn(5, 180),
                        sortOrder = idx,
                        xpReward = 15,
                        reminderEnabled = request.nightReminderEnabled,
                        isSampleData = false
                    )
                }
                taskRepository.insertTasks(stepTasks)
            }
        }

        if (request.includeWorkSchedule && request.workplace.isNotBlank()) {
            saveWorkScheduleAndSyncShift(
                workplace = request.workplace,
                jobTitle = request.jobTitle,
                shiftStartMinutes = request.shiftStartMinutes,
                shiftEndMinutes = request.shiftEndMinutes,
                commuteMinutes = request.commuteMinutes,
                workDaysMask = request.workDaysMask,
                syncToSchedule = true
            )
        }

        if (request.includeClassSchedule) {
            val validClasses = request.classes.filter { it.name.isNotBlank() }
            val firstClass: CollegeClassDraft? = validClasses.firstOrNull()
            preferencesRepository.updateStudentProfile(
                schoolName = request.schoolName.ifBlank { "My School" },
                nextClassName = firstClass?.name ?: "",
                nextClassLocation = firstClass?.location ?: "",
                nextClassTimeMinutes = firstClass?.startTimeMinutes ?: 600,
                classCommuteMinutes = request.classCommuteMinutes
            )
            validClasses.forEach { draft ->
                saveRecurringCollegeClass(
                    className = draft.name,
                    location = draft.location,
                    startTimeMinutes = draft.startTimeMinutes,
                    durationMinutes = draft.durationMinutes,
                    daysMask = draft.daysMask,
                    reminderEnabled = request.leaveByReminderEnabled
                )
            }
        }

        return true
    }

    // --- Preferences & Sleep Validation ---

    suspend fun updateProfile(userName: String, lifestyle: LifestyleType, markOnboarded: Boolean = true) {
        preferencesRepository.updateProfile(userName, lifestyle, markOnboarded)
    }

    suspend fun dismissOnboardingBanner() = preferencesRepository.markOnboardingDismissed()

    suspend fun saveSleepScheduleIfValid(bedtimeMinutes: Int, wakeTimeMinutes: Int): Boolean {
        val assessment = SleepSchedulePolicy.evaluate(bedtimeMinutes, wakeTimeMinutes)
        if (!assessment.isValid) return false
        preferencesRepository.updateSleepSchedule(bedtimeMinutes, wakeTimeMinutes)
        return true
    }

    suspend fun updateAlarmChallenge(type: AlarmChallengeType, difficulty: ChallengeDifficulty) {
        preferencesRepository.updateAlarmChallenge(type, difficulty)
    }

    suspend fun completeAlarmChallenge(xpBonus: Int = 20) {
        preferencesRepository.setAlarmDismissedToday(true)
        preferencesRepository.recordXpDelta(xpDelta = xpBonus, todayEpochDay = clockProvider.currentEpochDay())
    }

    suspend fun updateWorkProfile(
        workplace: String,
        jobTitle: String,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        commuteMinutes: Int,
        workDaysMask: Int? = null
    ) {
        preferencesRepository.updateWorkProfile(
            workplace, jobTitle, shiftStartMinutes, shiftEndMinutes, commuteMinutes, workDaysMask
        )
    }

    suspend fun updateStudentProfile(
        schoolName: String,
        nextClassName: String,
        nextClassLocation: String,
        nextClassTimeMinutes: Int,
        classCommuteMinutes: Int
    ) {
        preferencesRepository.updateStudentProfile(
            schoolName, nextClassName, nextClassLocation, nextClassTimeMinutes, classCommuteMinutes
        )
    }

    suspend fun updateBreakfastForDay(dayIndex: Int, meal: String) =
        preferencesRepository.updateBreakfastForDay(dayIndex, meal)

    suspend fun updateMealSettings(
        enabled: Boolean,
        favoriteBreakfasts: List<String>? = null,
        mealPreferencesNote: String? = null
    ) = preferencesRepository.updateMealSettings(enabled, favoriteBreakfasts, mealPreferencesNote)

    suspend fun addFavoriteBreakfast(meal: String) = preferencesRepository.addFavoriteBreakfast(meal)

    suspend fun removeFavoriteBreakfast(meal: String) = preferencesRepository.removeFavoriteBreakfast(meal)

    suspend fun updateOutfitForDay(dayIndex: Int, rule: String) =
        preferencesRepository.updateOutfitForDay(dayIndex, rule)

    suspend fun toggleBringItemChecked(item: String) = preferencesRepository.toggleBringItemChecked(item)

    suspend fun addBringItem(item: String) = preferencesRepository.addBringItem(item)

    suspend fun removeBringItem(item: String) = preferencesRepository.removeBringItem(item)

    suspend fun updateRestrictedApps(apps: List<String>, emergencyOverride: Boolean) =
        preferencesRepository.updateRestrictedApps(apps, emergencyOverride)

    suspend fun updateThemeMode(mode: AppThemeMode) = preferencesRepository.updateThemeMode(mode)

    suspend fun updateNotificationsEnabled(enabled: Boolean) =
        preferencesRepository.updateNotificationsEnabled(enabled)

    suspend fun updateReminderSettings(
        morningReminderEnabled: Boolean,
        nightReminderEnabled: Boolean,
        windDownLeadMinutes: Int,
        leaveByReminderEnabled: Boolean
    ) = preferencesRepository.updateReminderSettings(
        morningReminderEnabled, nightReminderEnabled, windDownLeadMinutes, leaveByReminderEnabled
    )

    suspend fun updateDailyXpGoal(goal: Int) = preferencesRepository.updateDailyXpGoal(goal)

    // --- Startup ---

    /** Runs once per app launch, before anything reads or changes user data. */
    suspend fun runStartupMaintenance() {
        preferencesRepository.persistCurrentDefaultsIfNeeded()
        seedSampleDataIfEmpty()
        runDayRolloverIfNeeded()
    }

    // --- Sample Daily Data Seeding ---

    suspend fun seedSampleDataIfEmpty(lifestyle: LifestyleType = LifestyleType.WORKING) {
        val prefs = preferencesRepository.userPreferences.first()
        if (prefs.sampleSeedingDisabled) return
        if (routineRepository.countRoutines() == 0 && taskRepository.countTasks() == 0) {
            seedSampleScheduleForLifestyle(lifestyle, replaceExistingSample = false)
        }
    }

    suspend fun clearSampleData(resetDemoStatsIfUntouched: Boolean = false): Boolean {
        val sampleTaskIds = taskRepository.getAllTasksOnce().filter { it.isSampleData }.map { it.id }
        taskRepository.deleteSampleTasks()
        routineRepository.deleteSampleRoutines()
        sampleTaskIds.forEach { preferencesRepository.removeTaskWeekdays(it) }
        preferencesRepository.setSampleSeedingDisabled(true)
        return if (resetDemoStatsIfUntouched) {
            preferencesRepository.resetDemoStatsIfNoPersonalProgress()
        } else {
            false
        }
    }

    suspend fun seedSampleScheduleForLifestyle(
        lifestyle: LifestyleType,
        replaceExistingSample: Boolean = true
    ) {
        if (replaceExistingSample) {
            val sampleTaskIds = taskRepository.getAllTasksOnce().filter { it.isSampleData }.map { it.id }
            taskRepository.deleteSampleTasks()
            routineRepository.deleteSampleRoutines()
            sampleTaskIds.forEach { preferencesRepository.removeTaskWeekdays(it) }
        }

        val nowMillis = clockProvider.currentTimeMillis()

        val morningId = routineRepository.insertRoutine(
            LifeRoutine(
                name = "Morning Hygiene & Reset",
                description = "Start the day calm, fresh, and hydrated",
                category = RoutineCategory.MORNING,
                startTimeMinutes = 395, // 6:35 AM
                xpReward = 25,
                isEnabled = true,
                isSampleData = true
            )
        )

        val morningSteps = listOf(
            LifeTask(
                title = "Brush teeth & wash face",
                description = "Quick refresh to wake up your mind",
                routineId = morningId,
                category = TaskCategory.ROUTINE,
                priority = TaskPriority.HIGH,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 395,
                estimatedMinutes = 8,
                sortOrder = 0,
                xpReward = 10,
                isCompletedToday = true,
                completedAtMillis = nowMillis - 3_600_000L,
                isSampleData = true
            ),
            LifeTask(
                title = "Shower & skincare",
                description = "Warm rinse, moisturizer, and deodorant",
                routineId = morningId,
                category = TaskCategory.ROUTINE,
                priority = TaskPriority.HIGH,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 403,
                estimatedMinutes = 15,
                sortOrder = 1,
                xpReward = 15,
                isCompletedToday = true,
                completedAtMillis = nowMillis - 2_700_000L,
                isSampleData = true
            ),
            LifeTask(
                title = "Make bed & take vitamins",
                description = "Tidy sleeping space and hydrate with a full glass of water",
                routineId = morningId,
                category = TaskCategory.WELLNESS,
                priority = TaskPriority.MEDIUM,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 418,
                estimatedMinutes = 7,
                sortOrder = 2,
                xpReward = 15,
                isCompletedToday = false,
                isSampleData = true
            )
        )
        taskRepository.insertTasks(morningSteps)

        val coreTasks = mutableListOf(
            LifeTask(
                title = "Make & enjoy breakfast",
                description = "Follow today's rotating breakfast plan or pick a favorite",
                category = TaskCategory.MEAL,
                priority = TaskPriority.HIGH,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 425,
                estimatedMinutes = 20,
                xpReward = 20,
                isSampleData = true
            ),
            LifeTask(
                title = "Get dressed & pack essentials",
                description = "Check today's outfit reminder, keys, wallet, and water bottle",
                category = TaskCategory.PERSONAL,
                priority = TaskPriority.HIGH,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 445,
                estimatedMinutes = 15,
                xpReward = 15,
                isSampleData = true
            )
        )

        when (lifestyle) {
            LifestyleType.STUDENT -> {
                coreTasks.add(
                    LifeTask(
                        title = "Attend Discrete Mathematics",
                        description = "Leave 20 min early for campus walk",
                        category = TaskCategory.SCHOOL,
                        priority = TaskPriority.HIGH,
                        recurrence = TaskRecurrence.WEEKLY,
                        scheduledTimeMinutes = 600,
                        estimatedMinutes = 75,
                        xpReward = 35,
                        isFixedCommitment = true,
                        locationOrNote = "Building 2, Room 105",
                        isSampleData = true
                    )
                )
                coreTasks.add(
                    LifeTask(
                        title = "Focused study block",
                        description = "Review lecture notes and start weekly problem set",
                        category = TaskCategory.SCHOOL,
                        priority = TaskPriority.HIGH,
                        recurrence = TaskRecurrence.DAILY,
                        scheduledTimeMinutes = 810,
                        estimatedMinutes = 60,
                        xpReward = 30,
                        locationOrNote = "Library quiet floor",
                        isSampleData = true
                    )
                )
            }
            LifestyleType.HOUSEHOLD -> {
                coreTasks.add(
                    LifeTask(
                        title = "Morning kitchen reset & laundry",
                        description = "Clear dishes, wipe counters, and start one wash load",
                        category = TaskCategory.HOUSEHOLD,
                        priority = TaskPriority.HIGH,
                        recurrence = TaskRecurrence.DAILY,
                        scheduledTimeMinutes = 540,
                        estimatedMinutes = 40,
                        xpReward = 30,
                        isSampleData = true
                    )
                )
                coreTasks.add(
                    LifeTask(
                        title = "Grocery run & meal prep",
                        description = "Restock fresh produce and weekly staples",
                        category = TaskCategory.HOUSEHOLD,
                        priority = TaskPriority.MEDIUM,
                        recurrence = TaskRecurrence.WEEKLY,
                        scheduledTimeMinutes = 780,
                        estimatedMinutes = 50,
                        xpReward = 30,
                        isSampleData = true
                    )
                )
            }
            else -> {
                coreTasks.add(
                    LifeTask(
                        title = "Core work shift: Deep focus block",
                        description = "Review today's inbox, meetings, and top deliverable",
                        category = TaskCategory.WORK,
                        priority = TaskPriority.HIGH,
                        recurrence = TaskRecurrence.DAILY,
                        scheduledTimeMinutes = 480,
                        estimatedMinutes = 180,
                        xpReward = 40,
                        isFixedCommitment = true,
                        locationOrNote = "Downtown Studio (Leave by 7:40 AM)",
                        isSampleData = true
                    )
                )
                coreTasks.add(
                    LifeTask(
                        title = "Midday lunch & screen break",
                        description = "Step away from screens, stretch, and recharge",
                        category = TaskCategory.MEAL,
                        priority = TaskPriority.MEDIUM,
                        recurrence = TaskRecurrence.DAILY,
                        scheduledTimeMinutes = 720,
                        estimatedMinutes = 45,
                        xpReward = 15,
                        isSampleData = true
                    )
                )
            }
        }

        coreTasks.add(
            LifeTask(
                title = "Tidy bedroom & wash dishes",
                description = "15-minute evening home reset so tomorrow starts smooth",
                category = TaskCategory.HOUSEHOLD,
                priority = TaskPriority.MEDIUM,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 1050,
                estimatedMinutes = 20,
                xpReward = 25,
                isSampleData = true
            )
        )
        coreTasks.add(
            LifeTask(
                title = "30-minute walk or stretch",
                description = "Unwind after the day with light movement",
                category = TaskCategory.WELLNESS,
                priority = TaskPriority.MEDIUM,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 1100,
                estimatedMinutes = 30,
                xpReward = 25,
                isSampleData = true
            )
        )
        taskRepository.insertTasks(coreTasks)

        val nightId = routineRepository.insertRoutine(
            LifeRoutine(
                name = "Nighttime Wind-Down",
                description = "Prepare tomorrow's essentials and protect restful sleep",
                category = RoutineCategory.NIGHTTIME,
                startTimeMinutes = 1290,
                xpReward = 25,
                isEnabled = true,
                isSampleData = true
            )
        )

        val nightSteps = listOf(
            LifeTask(
                title = "Prepare tomorrow's clothes & pack bag",
                description = "Lay out outfit and check laptop/keys so morning is effortless",
                routineId = nightId,
                category = TaskCategory.ROUTINE,
                priority = TaskPriority.MEDIUM,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 1290,
                estimatedMinutes = 10,
                sortOrder = 0,
                xpReward = 15,
                isSampleData = true
            ),
            LifeTask(
                title = "Brush teeth & evening skincare",
                description = "Wash away the day and wind down",
                routineId = nightId,
                category = TaskCategory.ROUTINE,
                priority = TaskPriority.HIGH,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 1305,
                estimatedMinutes = 10,
                sortOrder = 1,
                xpReward = 15,
                isSampleData = true
            ),
            LifeTask(
                title = "Review tomorrow's schedule & put phone away",
                description = "Confirm alarm challenge and enter sleep sanctuary by 10:30 PM",
                routineId = nightId,
                category = TaskCategory.WELLNESS,
                priority = TaskPriority.HIGH,
                recurrence = TaskRecurrence.DAILY,
                scheduledTimeMinutes = 1320,
                estimatedMinutes = 15,
                sortOrder = 2,
                xpReward = 20,
                isSampleData = true
            )
        )
        taskRepository.insertTasks(nightSteps)
    }
}
