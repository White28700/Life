package com.example.domain.scheduling

import com.example.domain.model.DayAdjustment
import com.example.domain.model.LifeTask
import com.example.domain.model.LifestyleType
import com.example.domain.model.LocalDateInfo
import com.example.domain.model.RecurrenceRules
import com.example.domain.model.RoutineCategory
import com.example.domain.model.RoutineSchedule
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskRecurrence
import com.example.domain.model.UserPreferences
import kotlin.math.abs

data class PlanTimelineItem(
    val taskId: Long,
    val routineId: Long?,
    val routineName: String?,
    val title: String,
    val description: String,
    val category: TaskCategory,
    val recurrence: TaskRecurrence = TaskRecurrence.DAILY,
    val daysMask: Int = WeekdaySchedule.ALL_DAYS,
    val startTimeMinutes: Int,
    val estimatedMinutes: Int,
    val xpReward: Int,
    val isCompleted: Boolean,
    val isFixedCommitment: Boolean,
    val locationOrNote: String,
    val isSampleData: Boolean,
    /** Has no set time: placed in a fallback slot for the timeline, but shown as "anytime" on Home. */
    val isUntimed: Boolean = false,
    /** Skipped for today (recorded in history, no XP). */
    val isSkipped: Boolean = false,
    /** Its time was changed for today only (extended, pushed or paused). */
    val isAdjustedToday: Boolean = false,
    /** When set, the item is paused and its remaining time is frozen. */
    val pausedAtMillis: Long? = null
) {
    val endTimeMinutes: Int
        get() = (startTimeMinutes + estimatedMinutes) % 1440
}

/** How the highlighted item relates to the current time. */
enum class CurrentItemStatus {
    /** Happening now, or the next step of a routine that's under way. */
    IN_PROGRESS,
    /** Nothing is happening right now; this is the next thing on the plan. */
    UPCOMING,
    /** Its time has passed and it isn't done; shown only when nothing is current or upcoming. */
    OVERDUE
}

data class TodaysPlanSummary(
    val timeline: List<PlanTimelineItem>,
    val currentItem: PlanTimelineItem?,
    val upNextItem: PlanTimelineItem?,
    val completedCount: Int,
    val totalCount: Int,
    val gapMinutesToNext: Int?,
    val currentStatus: CurrentItemStatus = CurrentItemStatus.IN_PROGRESS,
    val overdueCount: Int = 0,
    val skippedCount: Int = 0
) {
    val completionProgress: Float
        get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
}

data class DailyBriefingSummary(
    val greeting: String,
    val dateLabel: String,
    val todayWeekdayName: String,
    val breakfastSuggestion: String?,
    val outfitReminder: String,
    val primaryCommitmentSummary: String,
    val leaveByLabel: String?,
    val topPriorityTask: String?,
    val sleepTargetLabel: String
)

object DailyPlanScheduler {

    /**
     * @param nowMinutes current minute of the day; when given, current / up-next follow the clock.
     *   When null (other weekdays in the weekly view), the first unfinished item is "current".
     * @param epochDay the calendar day being planned, enabling monthly and one-time rules.
     * @param todayEpochDay today's calendar day, so unfinished one-time tasks carry forward.
     */
    fun buildTodaysPlan(
        routineSchedules: List<RoutineSchedule>,
        standaloneTasks: List<LifeTask>,
        weekdayIndexMonZero: Int? = null,
        taskWeekdays: Map<Long, Int> = emptyMap(),
        nowMinutes: Int? = null,
        epochDay: Long? = null,
        todayEpochDay: Long? = null,
        adjustments: Map<Long, DayAdjustment> = emptyMap(),
        skippedTaskIds: Set<Long> = emptySet()
    ): TodaysPlanSummary {
        val items = mutableListOf<PlanTimelineItem>()
        // Checkmarks, skips and today-only adjustments belong to today; other days start clean.
        val isOtherDay = epochDay != null && todayEpochDay != null && epochDay != todayEpochDay
        fun completed(task: LifeTask) = task.isCompletedToday && !isOtherDay
        fun skipped(task: LifeTask) = !isOtherDay && task.id in skippedTaskIds && !task.isCompletedToday
        fun adj(task: LifeTask) = if (isOtherDay) null else adjustments[task.id]

        routineSchedules
            .filter { schedule ->
                schedule.routine.isEnabled && (
                    weekdayIndexMonZero == null ||
                        WeekdaySchedule.isScheduledOnDay(schedule.routine.daysMask, weekdayIndexMonZero)
                    )
            }
            .forEach { schedule ->
                var cursor = schedule.routine.startTimeMinutes
                val routineCat = schedule.routine.category
                schedule.sortedSteps.forEach { task ->
                    val a = adj(task)
                    val resolvedStart = a?.startOverrideMinutes ?: task.scheduledTimeMinutes ?: cursor
                    val duration = a?.durationOverrideMinutes ?: task.estimatedMinutes
                    items.add(
                        PlanTimelineItem(
                            taskId = task.id,
                            routineId = schedule.routine.id,
                            routineName = schedule.routine.name,
                            title = task.title,
                            description = task.description,
                            category = when (routineCat) {
                                RoutineCategory.WORK -> TaskCategory.WORK
                                RoutineCategory.SCHOOL -> TaskCategory.SCHOOL
                                else -> task.category
                            },
                            recurrence = task.recurrence,
                            daysMask = schedule.routine.daysMask,
                            startTimeMinutes = resolvedStart,
                            estimatedMinutes = duration,
                            xpReward = task.xpReward,
                            isCompleted = completed(task),
                            isFixedCommitment = task.isFixedCommitment,
                            locationOrNote = task.locationOrNote,
                            isSampleData = task.isSampleData || schedule.routine.isSampleData,
                            isSkipped = skipped(task),
                            isAdjustedToday = a != null,
                            pausedAtMillis = a?.pausedAtMillis
                        )
                    )
                    cursor = (resolvedStart + duration) % 1440
                }
            }

        var flexibleCursor = 1050 // 5:30 PM fallback slot for unscheduled tasks
        standaloneTasks.forEach { task ->
            val taskMask = taskWeekdays[task.id] ?: WeekdaySchedule.ALL_DAYS
            val appliesToDay = RecurrenceRules.appliesOn(
                task = task,
                weekdayIndexMonZero = weekdayIndexMonZero,
                weekdayMask = taskMask,
                epochDay = epochDay,
                todayEpochDay = todayEpochDay
            )

            if (appliesToDay) {
                val a = adj(task)
                val duration = a?.durationOverrideMinutes ?: task.estimatedMinutes
                val start = a?.startOverrideMinutes ?: task.scheduledTimeMinutes ?: flexibleCursor.also {
                    flexibleCursor = (flexibleCursor + task.estimatedMinutes + 10) % 1440
                }
                items.add(
                    PlanTimelineItem(
                        taskId = task.id,
                        routineId = null,
                        routineName = null,
                        title = task.title,
                        description = task.description,
                        category = task.category,
                        recurrence = task.recurrence,
                        daysMask = taskMask,
                        startTimeMinutes = start,
                        estimatedMinutes = duration,
                        xpReward = task.xpReward,
                        isCompleted = completed(task),
                        isFixedCommitment = task.isFixedCommitment,
                        locationOrNote = task.locationOrNote,
                        isSampleData = task.isSampleData,
                        isUntimed = task.scheduledTimeMinutes == null && a?.startOverrideMinutes == null,
                        isSkipped = skipped(task),
                        isAdjustedToday = a != null,
                        pausedAtMillis = a?.pausedAtMillis
                    )
                )
            }
        }

        val sorted = items.sortedWith(
            compareBy<PlanTimelineItem> { it.startTimeMinutes }.thenBy { it.taskId }
        )

        val remaining = sorted.filterNot { it.isCompleted || it.isSkipped }
        val skippedCount = sorted.count { it.isSkipped }

        if (nowMinutes == null) {
            val currentItem = remaining.firstOrNull()
            val upNextItem = remaining.drop(1).firstOrNull()
            val gapMinutes = if (currentItem != null && upNextItem != null) {
                val diff = upNextItem.startTimeMinutes - currentItem.endTimeMinutes
                if (diff > 0) diff else abs(upNextItem.startTimeMinutes - currentItem.startTimeMinutes)
            } else {
                null
            }
            return TodaysPlanSummary(
                timeline = sorted,
                currentItem = currentItem,
                upNextItem = upNextItem,
                completedCount = sorted.count { it.isCompleted },
                totalCount = sorted.size,
                gapMinutesToNext = gapMinutes,
                skippedCount = skippedCount
            )
        }

        // Untimed items have no clock position; Home lists them separately as "anytime today".
        val timedRemaining = remaining.filterNot { it.isUntimed }
        val pick = pickCurrent(timedRemaining, sorted.filterNot { it.isUntimed }, nowMinutes)
        val current = pick?.first
        val upNext = timedRemaining.firstOrNull { item ->
            item != current && endOf(item) > nowMinutes &&
                (current == null || item.startTimeMinutes >= current.startTimeMinutes || pick.second == CurrentItemStatus.OVERDUE)
        }
        return TodaysPlanSummary(
            timeline = sorted,
            currentItem = current,
            upNextItem = upNext,
            completedCount = sorted.count { it.isCompleted },
            totalCount = sorted.size,
            gapMinutesToNext = upNext?.let { (it.startTimeMinutes - nowMinutes).coerceAtLeast(0) },
            currentStatus = pick?.second ?: CurrentItemStatus.UPCOMING,
            overdueCount = timedRemaining.count { endOf(it) <= nowMinutes && it != current },
            skippedCount = skippedCount
        )
    }

    private fun endOf(item: PlanTimelineItem): Int = item.startTimeMinutes + item.estimatedMinutes

    /**
     * Clock-aware choice of the highlighted item, in priority order:
     * 1. the next step of a routine that's under way (started, not finished, within an hour of
     *    its planned end — or a step was already checked off today);
     * 2. an item whose time window contains now;
     * 3. the next upcoming item;
     * 4. the earliest missed item, if nothing else is left today.
     */
    private fun pickCurrent(
        remaining: List<PlanTimelineItem>,
        all: List<PlanTimelineItem>,
        now: Int
    ): Pair<PlanTimelineItem, CurrentItemStatus>? {
        val routineStep = remaining
            .filter { it.routineId != null }
            .groupBy { it.routineId }
            .mapNotNull { (routineId, pendingSteps) ->
                val steps = all.filter { it.routineId == routineId }
                val routineStart = steps.minOf { it.startTimeMinutes }
                val routineEnd = steps.maxOf { endOf(it) }
                val anyDone = steps.any { it.isCompleted }
                val underWay = routineStart <= now && (anyDone || now < routineEnd + ROUTINE_GRACE_MINUTES)
                if (underWay) pendingSteps.minByOrNull { it.startTimeMinutes } else null
            }
            .minByOrNull { it.startTimeMinutes }
        if (routineStep != null) return routineStep to CurrentItemStatus.IN_PROGRESS

        remaining.firstOrNull { it.startTimeMinutes <= now && now < endOf(it) }
            ?.let { return it to CurrentItemStatus.IN_PROGRESS }
        remaining.firstOrNull { it.startTimeMinutes > now }
            ?.let { return it to CurrentItemStatus.UPCOMING }
        return remaining.firstOrNull()?.let { it to CurrentItemStatus.OVERDUE }
    }

    private const val ROUTINE_GRACE_MINUTES = 60

    fun findNextClassCommitment(
        standaloneTasks: List<LifeTask>,
        taskWeekdays: Map<Long, Int>,
        weekdayIndexMonZero: Int,
        nowMinutesOfDay: Int
    ): LifeTask? {
        val classTasks = standaloneTasks
            .filter { it.category == TaskCategory.SCHOOL && it.isFixedCommitment && it.scheduledTimeMinutes != null }
            .sortedBy { it.scheduledTimeMinutes ?: Int.MAX_VALUE }

        if (classTasks.isEmpty()) return null

        val todaysClasses = classTasks.filter { task ->
            val mask = taskWeekdays[task.id] ?: WeekdaySchedule.ALL_DAYS
            task.recurrence != TaskRecurrence.WEEKLY || WeekdaySchedule.isScheduledOnDay(mask, weekdayIndexMonZero)
        }

        val upcomingToday = todaysClasses.firstOrNull { !it.isCompletedToday && (it.scheduledTimeMinutes ?: 0) >= nowMinutesOfDay - 15 }
            ?: todaysClasses.firstOrNull { !it.isCompletedToday }
            ?: todaysClasses.firstOrNull()

        return upcomingToday ?: classTasks.firstOrNull()
    }

    fun buildDailyBriefing(
        prefs: UserPreferences,
        plan: TodaysPlanSummary,
        now: LocalDateInfo,
        standaloneTasks: List<LifeTask> = emptyList()
    ): DailyBriefingSummary {
        val greeting = when {
            now.hourOfDay < 12 -> "Good morning, ${prefs.userName}"
            now.hourOfDay < 17 -> "Good afternoon, ${prefs.userName}"
            else -> "Good evening, ${prefs.userName}"
        }
        val dayIdx = now.weekdayIndexMonZero.coerceIn(0, 6)
        val monthLabel = TimeFormatting.MONTH_SHORT.getOrElse(now.monthIndexZeroBased) { "Jan" }
        val weekdayFull = TimeFormatting.WEEKDAY_FULL[dayIdx]
        val dateLabel = "$weekdayFull, $monthLabel ${now.dayOfMonth}"

        val breakfast = if (prefs.mealPlanningEnabled) {
            prefs.breakfastPlan.getOrElse(dayIdx) { "Flexible breakfast" }
        } else {
            null
        }
        val outfit = prefs.outfitRules.getOrElse(dayIdx) { "Comfortable outfit" }

        val (commitmentSummary, leaveBy) = when (prefs.lifestyle) {
            LifestyleType.STUDENT -> {
                val nextClass = findNextClassCommitment(
                    standaloneTasks = standaloneTasks,
                    taskWeekdays = prefs.taskWeekdays,
                    weekdayIndexMonZero = dayIdx,
                    nowMinutesOfDay = now.minutesOfDay
                )
                if (nextClass != null && nextClass.scheduledTimeMinutes != null) {
                    val leave = TimeFormatting.calculateLeaveByMinutes(
                        nextClass.scheduledTimeMinutes,
                        prefs.classCommuteMinutes
                    )
                    val locPart = if (nextClass.locationOrNote.isNotBlank()) " (${nextClass.locationOrNote})" else ""
                    val summary = "${nextClass.title} at ${TimeFormatting.formatMinutesOfDay(nextClass.scheduledTimeMinutes)}$locPart"
                    summary to "Leave by ${TimeFormatting.formatMinutesOfDay(leave)}"
                } else if (prefs.nextClassName.isNotBlank()) {
                    val leave = TimeFormatting.calculateLeaveByMinutes(
                        prefs.nextClassTimeMinutes,
                        prefs.classCommuteMinutes
                    )
                    val summary = "${prefs.nextClassName} at ${TimeFormatting.formatMinutesOfDay(prefs.nextClassTimeMinutes)} (${prefs.nextClassLocation})"
                    summary to "Leave by ${TimeFormatting.formatMinutesOfDay(leave)}"
                } else {
                    "No classes scheduled today" to null
                }
            }
            LifestyleType.WORKING, LifestyleType.WORKING_AND_STUDYING -> {
                val isWorkday = WeekdaySchedule.isScheduledOnDay(prefs.workDaysMask, dayIdx)
                if (isWorkday && prefs.workplace.isNotBlank()) {
                    val leave = TimeFormatting.calculateLeaveByMinutes(
                        prefs.shiftStartMinutes,
                        prefs.commuteMinutes
                    )
                    val shiftLen = ((prefs.shiftEndMinutes - prefs.shiftStartMinutes) + 1440) % 1440
                    val summary = "${prefs.workplace}: ${TimeFormatting.formatMinutesOfDay(prefs.shiftStartMinutes)} – ${TimeFormatting.formatMinutesOfDay(prefs.shiftEndMinutes)} (${TimeFormatting.formatDurationShort(shiftLen)})"
                    summary to "Leave by ${TimeFormatting.formatMinutesOfDay(leave)}"
                } else if (prefs.lifestyle == LifestyleType.WORKING_AND_STUDYING) {
                    val nextClass = findNextClassCommitment(
                        standaloneTasks = standaloneTasks,
                        taskWeekdays = prefs.taskWeekdays,
                        weekdayIndexMonZero = dayIdx,
                        nowMinutesOfDay = now.minutesOfDay
                    )
                    if (nextClass != null && nextClass.scheduledTimeMinutes != null) {
                        val leave = TimeFormatting.calculateLeaveByMinutes(
                            nextClass.scheduledTimeMinutes,
                            prefs.classCommuteMinutes
                        )
                        "${nextClass.title} at ${TimeFormatting.formatMinutesOfDay(nextClass.scheduledTimeMinutes)}" to
                            "Leave by ${TimeFormatting.formatMinutesOfDay(leave)}"
                    } else {
                        "Day off from work (${WeekdaySchedule.formatDaysShort(prefs.workDaysMask)})" to null
                    }
                } else {
                    "Day off from work (${WeekdaySchedule.formatDaysShort(prefs.workDaysMask)})" to null
                }
            }
            LifestyleType.HOUSEHOLD -> {
                "Household & personal rhythm day" to null
            }
            else -> {
                "Flexible self-paced schedule" to null
            }
        }

        val sleepInfo = SleepSchedulePolicy.evaluate(prefs.bedtimeMinutes, prefs.wakeTimeMinutes)
        val sleepLabel = "${TimeFormatting.formatMinutesOfDay(prefs.bedtimeMinutes)} – ${TimeFormatting.formatMinutesOfDay(prefs.wakeTimeMinutes)} (${sleepInfo.formattedDuration})"

        val topPriority = plan.timeline
            .firstOrNull { !it.isCompleted && it.routineId == null }
            ?.title
            ?: plan.currentItem?.title

        return DailyBriefingSummary(
            greeting = greeting,
            dateLabel = dateLabel,
            todayWeekdayName = weekdayFull,
            breakfastSuggestion = breakfast,
            outfitReminder = outfit,
            primaryCommitmentSummary = commitmentSummary,
            leaveByLabel = leaveBy,
            topPriorityTask = topPriority,
            sleepTargetLabel = sleepLabel
        )
    }
}
