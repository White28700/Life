package com.example.domain.scheduling

import com.example.domain.model.LifeTask
import com.example.domain.model.LifestyleType
import com.example.domain.model.LocalDateInfo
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
    val isSampleData: Boolean
) {
    val endTimeMinutes: Int
        get() = (startTimeMinutes + estimatedMinutes) % 1440
}

data class TodaysPlanSummary(
    val timeline: List<PlanTimelineItem>,
    val currentItem: PlanTimelineItem?,
    val upNextItem: PlanTimelineItem?,
    val completedCount: Int,
    val totalCount: Int,
    val gapMinutesToNext: Int?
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

    fun buildTodaysPlan(
        routineSchedules: List<RoutineSchedule>,
        standaloneTasks: List<LifeTask>,
        weekdayIndexMonZero: Int? = null,
        taskWeekdays: Map<Long, Int> = emptyMap()
    ): TodaysPlanSummary {
        val items = mutableListOf<PlanTimelineItem>()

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
                    val resolvedStart = task.scheduledTimeMinutes ?: cursor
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
                            estimatedMinutes = task.estimatedMinutes,
                            xpReward = task.xpReward,
                            isCompleted = task.isCompletedToday,
                            isFixedCommitment = task.isFixedCommitment,
                            locationOrNote = task.locationOrNote,
                            isSampleData = task.isSampleData || schedule.routine.isSampleData
                        )
                    )
                    cursor = (resolvedStart + task.estimatedMinutes) % 1440
                }
            }

        var flexibleCursor = 1050 // 5:30 PM fallback slot for unscheduled tasks
        standaloneTasks.forEach { task ->
            val taskMask = taskWeekdays[task.id] ?: WeekdaySchedule.ALL_DAYS
            val appliesToDay = weekdayIndexMonZero == null ||
                task.recurrence != TaskRecurrence.WEEKLY ||
                WeekdaySchedule.isScheduledOnDay(taskMask, weekdayIndexMonZero)

            if (appliesToDay) {
                val start = task.scheduledTimeMinutes ?: flexibleCursor.also {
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
                        estimatedMinutes = task.estimatedMinutes,
                        xpReward = task.xpReward,
                        isCompleted = task.isCompletedToday,
                        isFixedCommitment = task.isFixedCommitment,
                        locationOrNote = task.locationOrNote,
                        isSampleData = task.isSampleData
                    )
                )
            }
        }

        val sorted = items.sortedWith(
            compareBy<PlanTimelineItem> { it.startTimeMinutes }.thenBy { it.taskId }
        )

        val remaining = sorted.filterNot { it.isCompleted }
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
            gapMinutesToNext = gapMinutes
        )
    }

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
