package com.example.domain

import com.example.data.local.LifestyleType
import com.example.data.local.RoutineCategory
import com.example.data.local.RoutineWithTasks
import com.example.data.local.TaskCategory
import com.example.data.local.TaskEntity
import com.example.data.local.UserPreferences
import java.util.Calendar
import kotlin.math.abs

const val MIN_SLEEP_MINUTES = 300 // Strict 5-hour minimum sleep rule

data class SleepScheduleAssessment(
    val bedtimeMinutes: Int,
    val wakeTimeMinutes: Int,
    val durationMinutes: Int,
    val isValid: Boolean
) {
    val formattedDuration: String
        get() {
            val hours = durationMinutes / 60
            val mins = durationMinutes % 60
            return if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
        }
}

data class PlanTimelineItem(
    val taskId: Long,
    val routineId: Long?,
    val routineName: String?,
    val title: String,
    val description: String,
    val category: TaskCategory,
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

data class LevelProgressInfo(
    val level: Int,
    val title: String,
    val xpInCurrentLevel: Int,
    val xpNeededForNextLevel: Int,
    val progressFraction: Float
)

data class AchievementBadge(
    val id: String,
    val title: String,
    val description: String,
    val xpBonus: Int,
    val isUnlocked: Boolean,
    val progressText: String
)

data class DailyBriefingSummary(
    val greeting: String,
    val dateLabel: String,
    val todayWeekdayName: String,
    val breakfastSuggestion: String,
    val outfitReminder: String,
    val primaryCommitmentSummary: String,
    val leaveByLabel: String?,
    val topPriorityTask: String?,
    val sleepTargetLabel: String
)

object ScheduleEngine {

    val WEEKDAY_SHORT = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val WEEKDAY_FULL = listOf(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    )

    fun currentWeekdayIndexMonZero(): Int {
        val cal = Calendar.getInstance()
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun currentMinutesOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun formatMinutesOfDay(totalMinutes: Int): String {
        val normalized = ((totalMinutes % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "$hour12:${minute.toString().padStart(2, '0')} $amPm"
    }

    fun formatDurationShort(minutes: Int): String {
        if (minutes < 60) return "${minutes} min"
        val hours = minutes / 60
        val mins = minutes % 60
        return if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
    }

    /**
     * Evaluates sleep schedule duration across midnight and enforces the strict >= 5 hours rule.
     */
    fun evaluateSleepSchedule(bedtimeMinutes: Int, wakeTimeMinutes: Int): SleepScheduleAssessment {
        val bed = ((bedtimeMinutes % 1440) + 1440) % 1440
        val wake = ((wakeTimeMinutes % 1440) + 1440) % 1440
        val duration = if (wake > bed) {
            wake - bed
        } else if (wake < bed) {
            (1440 - bed) + wake
        } else {
            0
        }
        return SleepScheduleAssessment(
            bedtimeMinutes = bed,
            wakeTimeMinutes = wake,
            durationMinutes = duration,
            isValid = duration >= MIN_SLEEP_MINUTES
        )
    }

    fun calculateLeaveByMinutes(arrivalMinutes: Int, commuteMinutes: Int): Int {
        return ((arrivalMinutes - commuteMinutes) % 1440 + 1440) % 1440
    }

    fun buildTodaysPlan(
        routinesWithTasks: List<RoutineWithTasks>,
        standaloneTasks: List<TaskEntity>
    ): TodaysPlanSummary {
        val items = mutableListOf<PlanTimelineItem>()

        // Expand enabled routines into sequentially timed items
        routinesWithTasks
            .filter { it.routine.isEnabled }
            .forEach { rwt ->
                var cursor = rwt.routine.startTimeMinutes
                val routineCat = RoutineCategory.fromName(rwt.routine.category)
                rwt.sortedTasks.forEach { task ->
                    val resolvedStart = task.scheduledTimeMinutes ?: cursor
                    items.add(
                        PlanTimelineItem(
                            taskId = task.id,
                            routineId = rwt.routine.id,
                            routineName = rwt.routine.name,
                            title = task.title,
                            description = task.description,
                            category = when (routineCat) {
                                RoutineCategory.WORK -> TaskCategory.WORK
                                RoutineCategory.SCHOOL -> TaskCategory.SCHOOL
                                else -> TaskCategory.fromName(task.category)
                            },
                            startTimeMinutes = resolvedStart,
                            estimatedMinutes = task.estimatedMinutes,
                            xpReward = task.xpReward,
                            isCompleted = task.isCompletedToday,
                            isFixedCommitment = task.isFixedCommitment,
                            locationOrNote = task.locationOrNote,
                            isSampleData = task.isSampleData || rwt.routine.isSampleData
                        )
                    )
                    cursor = (resolvedStart + task.estimatedMinutes) % 1440
                }
            }

        // Add scheduled standalone tasks (and place unscheduled ones gently in the afternoon)
        var flexibleCursor = 1050 // 5:30 PM fallback slot for unscheduled tasks
        standaloneTasks.forEach { task ->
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
                    category = TaskCategory.fromName(task.category),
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

    fun buildDailyBriefing(
        prefs: UserPreferences,
        plan: TodaysPlanSummary
    ): DailyBriefingSummary {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val greeting = when {
            hour < 12 -> "Good morning, ${prefs.userName}"
            hour < 17 -> "Good afternoon, ${prefs.userName}"
            else -> "Good evening, ${prefs.userName}"
        }
        val dayIdx = currentWeekdayIndexMonZero()
        val monthNames = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        val dateLabel = "${WEEKDAY_FULL[dayIdx]}, ${monthNames[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.DAY_OF_MONTH)}"

        val breakfast = prefs.breakfastPlan.getOrElse(dayIdx) { "Flexible breakfast" }
        val outfit = prefs.outfitRules.getOrElse(dayIdx) { "Comfortable outfit" }

        val (commitmentSummary, leaveBy) = when (prefs.lifestyle) {
            LifestyleType.STUDENT -> {
                val leave = calculateLeaveByMinutes(prefs.nextClassTimeMinutes, prefs.classCommuteMinutes)
                val summary = "${prefs.nextClassName} at ${formatMinutesOfDay(prefs.nextClassTimeMinutes)} (${prefs.nextClassLocation})"
                summary to "Leave by ${formatMinutesOfDay(leave)}"
            }
            LifestyleType.WORKING, LifestyleType.WORKING_AND_STUDYING -> {
                val leave = calculateLeaveByMinutes(prefs.shiftStartMinutes, prefs.commuteMinutes)
                val shiftLen = ((prefs.shiftEndMinutes - prefs.shiftStartMinutes) + 1440) % 1440
                val summary = "${prefs.workplace}: ${formatMinutesOfDay(prefs.shiftStartMinutes)} – ${formatMinutesOfDay(prefs.shiftEndMinutes)} (${formatDurationShort(shiftLen)})"
                summary to "Leave by ${formatMinutesOfDay(leave)}"
            }
            LifestyleType.HOUSEHOLD -> {
                "Household & personal rhythm day" to null
            }
            else -> {
                "Flexible self-paced schedule" to null
            }
        }

        val sleepInfo = evaluateSleepSchedule(prefs.bedtimeMinutes, prefs.wakeTimeMinutes)
        val sleepLabel = "${formatMinutesOfDay(prefs.bedtimeMinutes)} – ${formatMinutesOfDay(prefs.wakeTimeMinutes)} (${sleepInfo.formattedDuration})"

        val topPriority = plan.timeline
            .firstOrNull { !it.isCompleted && it.routineId == null }
            ?.title
            ?: plan.currentItem?.title

        return DailyBriefingSummary(
            greeting = greeting,
            dateLabel = dateLabel,
            todayWeekdayName = WEEKDAY_FULL[dayIdx],
            breakfastSuggestion = breakfast,
            outfitReminder = outfit,
            primaryCommitmentSummary = commitmentSummary,
            leaveByLabel = leaveBy,
            topPriorityTask = topPriority,
            sleepTargetLabel = sleepLabel
        )
    }

    fun computeLevelInfo(totalXp: Int): LevelProgressInfo {
        val xpPerLevel = 200
        val level = (totalXp / xpPerLevel) + 1
        val xpInLevel = totalXp % xpPerLevel
        val title = when {
            level >= 10 -> "Master of Rhythm"
            level >= 7 -> "Steady Architect"
            level >= 4 -> "Momentum Builder"
            level >= 2 -> "Daily Explorer"
            else -> "Fresh Starter"
        }
        return LevelProgressInfo(
            level = level,
            title = title,
            xpInCurrentLevel = xpInLevel,
            xpNeededForNextLevel = xpPerLevel,
            progressFraction = xpInLevel.toFloat() / xpPerLevel.toFloat()
        )
    }

    fun computeAchievements(
        prefs: UserPreferences,
        routines: List<RoutineWithTasks>,
        allTasks: List<TaskEntity>
    ): List<AchievementBadge> {
        val morningDone = routines.any {
            RoutineCategory.fromName(it.routine.category) == RoutineCategory.MORNING && it.isFullyCompleted
        }
        val householdTasks = allTasks.filter { TaskCategory.fromName(it.category) == TaskCategory.HOUSEHOLD }
        val householdAllDone = householdTasks.isNotEmpty() && householdTasks.all { it.isCompletedToday }
        val sleepInfo = evaluateSleepSchedule(prefs.bedtimeMinutes, prefs.wakeTimeMinutes)

        return listOf(
            AchievementBadge(
                id = "early_riser",
                title = "Morning Momentum",
                description = "Complete your full morning routine or alarm check-in",
                xpBonus = 25,
                isUnlocked = morningDone || prefs.alarmDismissedToday,
                progressText = if (morningDone || prefs.alarmDismissedToday) "Unlocked" else "Finish morning flow"
            ),
            AchievementBadge(
                id = "daily_goal",
                title = "Daily XP Goal",
                description = "Earn ${prefs.dailyXpGoal} XP in a single day",
                xpBonus = 50,
                isUnlocked = prefs.dailyXp >= prefs.dailyXpGoal,
                progressText = "${prefs.dailyXp.coerceAtMost(prefs.dailyXpGoal)} / ${prefs.dailyXpGoal} XP"
            ),
            AchievementBadge(
                id = "seven_day_streak",
                title = "7-Day Rhythm",
                description = "Stay consistent across 7 days at your own pace",
                xpBonus = 100,
                isUnlocked = prefs.longestStreakDays >= 7,
                progressText = "${prefs.longestStreakDays.coerceAtMost(7)} / 7 days"
            ),
            AchievementBadge(
                id = "household_harmony",
                title = "Home Harmony",
                description = "Complete all scheduled household tasks",
                xpBonus = 40,
                isUnlocked = householdAllDone,
                progressText = "${householdTasks.count { it.isCompletedToday }} / ${householdTasks.size} done"
            ),
            AchievementBadge(
                id = "healthy_rest",
                title = "Rest Guardian",
                description = "Maintain a healthy 7+ hour sleep window",
                xpBonus = 30,
                isUnlocked = sleepInfo.durationMinutes >= 420,
                progressText = sleepInfo.formattedDuration
            ),
            AchievementBadge(
                id = "xp_collector",
                title = "Steady Progress",
                description = "Complete 25 total tasks or routine steps",
                xpBonus = 60,
                isUnlocked = prefs.totalTasksCompleted >= 25,
                progressText = "${prefs.totalTasksCompleted.coerceAtMost(25)} / 25 tasks"
            )
        )
    }
}
