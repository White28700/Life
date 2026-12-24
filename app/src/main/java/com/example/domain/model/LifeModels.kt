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
    val minuteOfHour: Int         // 0..59
) {
    val minutesOfDay: Int
        get() = hourOfDay * 60 + minuteOfHour
}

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
    val isSampleData: Boolean = false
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
    val taskWeekdays: Map<Long, Int> = emptyMap()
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
