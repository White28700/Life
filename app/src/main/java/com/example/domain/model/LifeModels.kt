package com.example.domain.model

enum class RoutineCategory(val label: String) {
    MORNING("Morning"),
    NIGHTTIME("Nighttime"),
    WORK("Work"),
    SCHOOL("School"),
    CUSTOM("Custom");

    companion object {
        fun fromName(name: String): RoutineCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CUSTOM
    }
}

enum class TaskCategory(val label: String) {
    ROUTINE("Routine"),
    WORK("Work"),
    SCHOOL("School"),
    HOUSEHOLD("Household"),
    PERSONAL("Personal"),
    MEAL("Meal"),
    WELLNESS("Wellness");

    companion object {
        fun fromName(name: String): TaskCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PERSONAL
    }
}

enum class TaskPriority(val label: String, val weight: Int) {
    HIGH("High", 3),
    MEDIUM("Medium", 2),
    LOW("Low", 1);

    companion object {
        fun fromName(name: String): TaskPriority =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TaskRecurrence(val label: String) {
    ONCE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    CUSTOM("Custom");

    companion object {
        fun fromName(name: String): TaskRecurrence =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DAILY
    }
}

enum class LifestyleType(val label: String, val subtitle: String) {
    WORKING("Working", "Traditional or shift-based workday"),
    STUDENT("Student", "Classes, study blocks, and assignments"),
    WORKING_AND_STUDYING("Working & Studying", "Balancing shifts and school deadlines"),
    HOUSEHOLD("Managing a Household", "Home routines, errands, and family flow"),
    FLEXIBLE("Flexible / Between Jobs", "Self-paced structure and personal goals"),
    OTHER("Custom Lifestyle", "Build your own daily rhythm");

    companion object {
        fun fromName(name: String): LifestyleType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: WORKING
    }
}

enum class AlarmChallengeType(val label: String, val description: String) {
    MATH("Math Problem", "Solve arithmetic equations to dismiss"),
    MEMORY("Memory Tiles", "Repeat a highlighted tile pattern"),
    SEQUENCE("Number Sequence", "Tap numbers in ascending order");

    companion object {
        fun fromName(name: String): AlarmChallengeType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MATH
    }
}

enum class ChallengeDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun fromName(name: String): ChallengeDifficulty =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
    }
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(name: String): AppThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

/**
 * Platform-independent representation of the current local date and time.
 */
data class LocalDateInfo(
    val weekdayIndexMonZero: Int, // 0 = Monday .. 6 = Sunday
    val monthIndexZeroBased: Int, // 0 = Jan .. 11 = Dec
    val dayOfMonth: Int,
    val hourOfDay: Int,           // 0..23
    val minuteOfHour: Int,        // 0..59
    val epochDay: Long = 0L       // local calendar day: days since 1970-01-01
) {
    val minutesOfDay: Int
        get() = hourOfDay * 60 + minuteOfHour
}

/** Calendar math on local epoch days, kept pure Kotlin (minSdk 24 has no java.time). */
object EpochDays {
    /** 0 = Monday .. 6 = Sunday. 1970-01-01 was a Thursday. */
    fun weekdayIndexMonZero(epochDay: Long): Int = (epochDay.mod(7L).toInt() + 3) % 7

    /** Returns (year, month 1..12, day 1..31) for an epoch day (proleptic Gregorian). */
    fun civil(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468
        val era = z.floorDiv(146097L)
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
        val y = (yoe + era * 400 + if (m <= 2) 1 else 0).toInt()
        return Triple(y, m, d)
    }

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    /** True when [epochDay] is the monthly repeat of [anchorEpochDay] (31st → last day of short months). */
    fun isMonthlyRepeat(anchorEpochDay: Long, epochDay: Long): Boolean {
        if (epochDay < anchorEpochDay) return false
        val anchorDom = civil(anchorEpochDay).third
        val (y, m, d) = civil(epochDay)
        return d == minOf(anchorDom, daysInMonth(y, m))
    }
}

/** Whether a task recurs on a given day; one place for every recurrence rule. */
object RecurrenceRules {
    /**
     * @param epochDay the day being planned, or null for legacy callers (no date-based rules).
     * @param todayEpochDay today's local day, used so unfinished one-time tasks roll forward.
     */
    fun appliesOn(
        task: LifeTask,
        weekdayIndexMonZero: Int?,
        weekdayMask: Int,
        epochDay: Long?,
        todayEpochDay: Long?
    ): Boolean = when (task.recurrence) {
        TaskRecurrence.DAILY -> true
        TaskRecurrence.WEEKLY, TaskRecurrence.CUSTOM ->
            weekdayIndexMonZero == null ||
                com.example.domain.scheduling.WeekdaySchedule.isScheduledOnDay(weekdayMask, weekdayIndexMonZero)
        TaskRecurrence.MONTHLY -> {
            val anchor = task.anchorEpochDay
            epochDay == null || anchor == null || EpochDays.isMonthlyRepeat(anchor, epochDay)
        }
        TaskRecurrence.ONCE -> {
            // A one-time task shows on its day; if not done yet it stays on "today" until finished.
            if (epochDay == null || todayEpochDay == null) true
            else epochDay == maxOf(task.anchorEpochDay ?: todayEpochDay, todayEpochDay)
        }
    }
}

/** v2 history: one completed item on one day. */
data class CompletionRecord(
    val id: Long = 0L,
    val taskId: Long,
    val routineId: Long?,
    val titleSnapshot: String,
    val epochDay: Long,
    val completedAtMillis: Long,
    val xpAwarded: Int,
    val routineBonusXp: Int = 0,
    val status: String = CompletionStatus.DONE,
    val isSampleData: Boolean = false
)

/** v2 history: summary of one closed day. */
data class DayLogRecord(
    val epochDay: Long,
    val xpEarned: Int,
    val xpGoal: Int,
    val goalMet: Boolean,
    val itemsCompleted: Int,
    val itemsPlanned: Int,
    val closedAtMillis: Long
)

/**
 * Pure Kotlin domain model for a Life routine.
 */
data class LifeRoutine(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val category: RoutineCategory = RoutineCategory.MORNING,
    val startTimeMinutes: Int = 395, // 6:35 AM
    val daysMask: Int = 127,
    val xpReward: Int = 25,
    val isEnabled: Boolean = true,
    val isSampleData: Boolean = false
)

/**
 * Pure Kotlin domain model for a standalone task or routine step.
 */
data class LifeTask(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val routineId: Long? = null,
    val category: TaskCategory = TaskCategory.PERSONAL,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val recurrence: TaskRecurrence = TaskRecurrence.DAILY,
    val scheduledTimeMinutes: Int? = null,
    val estimatedMinutes: Int = 15,
    val sortOrder: Int = 0,
    val xpReward: Int = 15,
    val isFixedCommitment: Boolean = false,
    val isCompletedToday: Boolean = false,
    val completedAtMillis: Long? = null,
    val locationOrNote: String = "",
    val reminderEnabled: Boolean = false,
    val isSampleData: Boolean = false,
    val isArchived: Boolean = false,
    val anchorEpochDay: Long? = null
)

/**
 * Pure Kotlin domain aggregate combining a routine and its ordered steps.
 */
data class RoutineSchedule(
    val routine: LifeRoutine,
    val steps: List<LifeTask>
) {
    val sortedSteps: List<LifeTask>
        get() = steps.sortedWith(compareBy<LifeTask> { it.sortOrder }.thenBy { it.id })

    val totalEstimatedMinutes: Int
        get() = steps.sumOf { it.estimatedMinutes }

    val completedCount: Int
        get() = steps.count { it.isCompletedToday }

    val isFullyCompleted: Boolean
        get() = steps.isNotEmpty() && completedCount == steps.size
}

/**
 * Pure Kotlin model for persisted user preferences and profile configuration.
 */
data class UserPreferences(
    val userName: String = "Alex",
    val lifestyle: LifestyleType = LifestyleType.WORKING,
    val hasCompletedOnboarding: Boolean = false,
    val sampleSeedingDisabled: Boolean = false,
    val hasPersonalProgress: Boolean = false,
    val demoStatsCleared: Boolean = false,
    val wakeTimeMinutes: Int = 390, // 6:30 AM
    val bedtimeMinutes: Int = 1350, // 10:30 PM
    val alarmChallengeType: AlarmChallengeType = AlarmChallengeType.MATH,
    val challengeDifficulty: ChallengeDifficulty = ChallengeDifficulty.MEDIUM,
    val alarmDismissedToday: Boolean = false,
    val workplace: String = "Downtown Studio",
    val jobTitle: String = "Product Coordinator",
    val shiftStartMinutes: Int = 480, // 8:00 AM
    val shiftEndMinutes: Int = 1020, // 5:00 PM
    val commuteMinutes: Int = 20,
    val workDaysMask: Int = 31, // Mon-Fri
    val schoolName: String = "State University",
    val nextClassName: String = "Discrete Mathematics",
    val nextClassLocation: String = "Building 2, Room 105",
    val nextClassTimeMinutes: Int = 600, // 10:00 AM
    val classCommuteMinutes: Int = 20,
    val mealPlanningEnabled: Boolean = true,
    val breakfastPlan: List<String> = DEFAULT_BREAKFAST_PLAN,
    val favoriteBreakfasts: List<String> = DEFAULT_FAVORITE_BREAKFASTS,
    val mealPreferencesNote: String = "",
    val outfitRules: List<String> = DEFAULT_OUTFIT_RULES,
    val bringChecklist: List<String> = DEFAULT_BRING_ITEMS,
    val checkedBringItems: Set<String> = emptySet(),
    val restrictedApps: List<String> = DEFAULT_RESTRICTED_APPS,
    val emergencyOverrideEnabled: Boolean = true,
    val totalXp: Int = 340,
    val dailyXp: Int = 65,
    val dailyXpGoal: Int = 200,
    val currentStreakDays: Int = 5,
    val longestStreakDays: Int = 7,
    val totalTasksCompleted: Int = 28,
    val totalRoutinesCompleted: Int = 9,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = false,
    val morningReminderEnabled: Boolean = true,
    val nightReminderEnabled: Boolean = true,
    val windDownLeadMinutes: Int = 45,
    val leaveByReminderEnabled: Boolean = true,
    val taskWeekdays: Map<Long, Int> = emptyMap(),
    /** Local day the app last opened a day on; null until the first rollover check ever runs. */
    val lastActiveEpochDay: Long? = null,
    /** Day whose XP goal already added +1 to the streak (so re-checking can't add it twice). */
    val streakCountedEpochDay: Long? = null,
    /** Home section ids in display order; empty = the default layout. */
    val homeSectionOrder: List<String> = emptyList(),
    val homeHiddenSections: Set<String> = emptySet(),
    val homeCollapsedSections: Set<String> = emptySet(),
    val homeSimpleMode: Boolean = false,
    /** Opt-in: weather uses the device location and the free Open-Meteo service. */
    val weatherEnabled: Boolean = false,
    val weatherCacheJson: String? = null
) {
    val canResetDemoStats: Boolean
        get() = !hasPersonalProgress && !demoStatsCleared

    companion object {
        val DEFAULT_BREAKFAST_PLAN = listOf(
            "Eggs & sourdough toast",
            "Greek yogurt, granola & berries",
            "Protein berry smoothie",
            "Avocado breakfast sandwich",
            "Oatmeal with banana & walnuts",
            "Warm pancakes & fruit",
            "Veggie omelet & coffee"
        )
        val DEFAULT_FAVORITE_BREAKFASTS = listOf(
            "Eggs & toast",
            "Greek yogurt & berries",
            "Oatmeal & fruit",
            "Protein smoothie",
            "Avocado toast",
            "Coffee & bagel"
        )
        val DEFAULT_OUTFIT_RULES = listOf(
            "Business casual",
            "Smart polished",
            "Wear a bright accent",
            "Relaxed layers",
            "Casual Friday / team shirt",
            "Weekend comfortable",
            "Cozy reset day"
        )
        val DEFAULT_BRING_ITEMS = listOf(
            "Keys",
            "Wallet",
            "Water bottle",
            "Laptop & charger",
            "Work / student badge",
            "Lunch container"
        )
        val DEFAULT_RESTRICTED_APPS = listOf(
            "TikTok",
            "Instagram",
            "YouTube",
            "Mobile Games"
        )
    }
}

/**
 * Pure Kotlin draft models used by the Personal Setup Wizard to create permanent user routines & schedules.
 */
data class RoutineStepDraft(
    val title: String,
    val estimatedMinutes: Int = 10
)

data class CollegeClassDraft(
    val name: String,
    val location: String,
    val startTimeMinutes: Int,
    val durationMinutes: Int = 60,
    val daysMask: Int = 21 // Mon, Wed, Fri
)

data class PersonalSetupRequest(
    val userName: String,
    val lifestyle: LifestyleType,
    val startFreshRemoveSamples: Boolean,
    val resetDemoStatsIfUntouched: Boolean,
    val bedtimeMinutes: Int,
    val wakeTimeMinutes: Int,
    val createPersonalRoutines: Boolean,
    val morningStartMinutes: Int,
    val morningSteps: List<RoutineStepDraft>,
    val nightStartMinutes: Int,
    val nightSteps: List<RoutineStepDraft>,
    val includeWorkSchedule: Boolean,
    val workplace: String,
    val jobTitle: String,
    val shiftStartMinutes: Int,
    val shiftEndMinutes: Int,
    val commuteMinutes: Int,
    val workDaysMask: Int,
    val includeClassSchedule: Boolean,
    val schoolName: String,
    val classCommuteMinutes: Int,
    val classes: List<CollegeClassDraft>,
    val mealPlanningEnabled: Boolean,
    val favoriteBreakfasts: List<String>,
    val mealPreferencesNote: String,
    val alarmChallengeType: AlarmChallengeType,
    val challengeDifficulty: ChallengeDifficulty,
    val morningReminderEnabled: Boolean,
    val nightReminderEnabled: Boolean,
    val windDownLeadMinutes: Int,
    val leaveByReminderEnabled: Boolean
)

/** Values of [CompletionRecord.status]. */
object CompletionStatus {
    const val DONE = "DONE"
    /** The user chose not to do it today: kept in history, earns no XP, never counted as done. */
    const val SKIPPED = "SKIPPED"
}

/** Today-only change to one item's timing; the task's saved schedule is never modified. */
data class DayAdjustment(
    val epochDay: Long,
    val taskId: Long,
    val startOverrideMinutes: Int? = null,
    val durationOverrideMinutes: Int? = null,
    val pausedAtMillis: Long? = null
)

/** One of the user's top priorities for a day. */
data class DailyPriority(
    val id: Long = 0L,
    val epochDay: Long,
    val title: String,
    val taskId: Long? = null,
    val sortOrder: Int = 0,
    val isDone: Boolean = false,
    val createdAtMillis: Long = 0L
)
