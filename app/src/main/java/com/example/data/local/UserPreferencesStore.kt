package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.AppThemeMode
import com.example.domain.model.ChallengeDifficulty
import com.example.domain.model.LifestyleType
import com.example.domain.model.UserPreferences
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.scheduling.WeekdaySchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.lifeDataStore: DataStore<Preferences> by preferencesDataStore(name = "life_user_prefs")

class UserPreferencesStore(
    private val dataStore: DataStore<Preferences>
) : UserPreferencesRepository {

    constructor(context: Context) : this(context.lifeDataStore)

    private object Keys {
        // Existing keys (preserved verbatim for backward compatibility)
        val USER_NAME = stringPreferencesKey("user_name")
        val LIFESTYLE = stringPreferencesKey("lifestyle")
        val HAS_ONBOARDED = booleanPreferencesKey("has_onboarded")
        val WAKE_TIME = intPreferencesKey("wake_time_minutes")
        val BED_TIME = intPreferencesKey("bed_time_minutes")
        val ALARM_CHALLENGE = stringPreferencesKey("alarm_challenge")
        val ALARM_DIFFICULTY = stringPreferencesKey("alarm_difficulty")
        val ALARM_DISMISSED = booleanPreferencesKey("alarm_dismissed_today")
        val WORKPLACE = stringPreferencesKey("workplace")
        val JOB_TITLE = stringPreferencesKey("job_title")
        val SHIFT_START = intPreferencesKey("shift_start_minutes")
        val SHIFT_END = intPreferencesKey("shift_end_minutes")
        val COMMUTE_MINUTES = intPreferencesKey("commute_minutes")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val NEXT_CLASS_NAME = stringPreferencesKey("next_class_name")
        val NEXT_CLASS_LOC = stringPreferencesKey("next_class_loc")
        val NEXT_CLASS_TIME = intPreferencesKey("next_class_time")
        val CLASS_COMMUTE = intPreferencesKey("class_commute")
        val BREAKFAST_PLAN = stringPreferencesKey("breakfast_plan_pipe")
        val OUTFIT_RULES = stringPreferencesKey("outfit_rules_pipe")
        val BRING_ITEMS = stringPreferencesKey("bring_items_pipe")
        val CHECKED_BRING = stringPreferencesKey("checked_bring_pipe")
        val RESTRICTED_APPS = stringPreferencesKey("restricted_apps_pipe")
        val EMERGENCY_OVERRIDE = booleanPreferencesKey("emergency_override")
        val TOTAL_XP = intPreferencesKey("total_xp")
        val DAILY_XP = intPreferencesKey("daily_xp")
        val DAILY_XP_GOAL = intPreferencesKey("daily_xp_goal")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val LONGEST_STREAK = intPreferencesKey("longest_streak")
        val TASKS_COMPLETED = intPreferencesKey("tasks_completed")
        val ROUTINES_COMPLETED = intPreferencesKey("routines_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")

        // Additive personal-use keys
        val SAMPLE_SEEDING_DISABLED = booleanPreferencesKey("sample_seeding_disabled")
        val HAS_PERSONAL_PROGRESS = booleanPreferencesKey("has_personal_progress")
        val DEMO_STATS_CLEARED = booleanPreferencesKey("demo_stats_cleared")
        val WORK_DAYS_MASK = intPreferencesKey("work_days_mask")
        val MEAL_PLANNING_ENABLED = booleanPreferencesKey("meal_planning_enabled")
        val FAVORITE_BREAKFASTS = stringPreferencesKey("favorite_breakfasts_pipe")
        val MEAL_PREFERENCES_NOTE = stringPreferencesKey("meal_preferences_note")
        val MORNING_REMINDER_ENABLED = booleanPreferencesKey("morning_reminder_enabled")
        val NIGHT_REMINDER_ENABLED = booleanPreferencesKey("night_reminder_enabled")
        val WIND_DOWN_LEAD_MINUTES = intPreferencesKey("wind_down_lead_minutes")
        val LEAVE_BY_REMINDER_ENABLED = booleanPreferencesKey("leave_by_reminder_enabled")
        val TASK_WEEKDAYS_MAP = stringPreferencesKey("task_weekdays_map")

        // Data-safety bookkeeping
        val DEFAULTS_PERSISTED_V1 = booleanPreferencesKey("defaults_persisted_v1")

        // Day rollover & honest streaks (Phase 1)
        val LAST_ACTIVE_EPOCH_DAY = longPreferencesKey("last_active_epoch_day")
        val STREAK_COUNTED_EPOCH_DAY = longPreferencesKey("streak_counted_epoch_day")
        val LONGEST_BEFORE_COUNT = intPreferencesKey("longest_streak_before_count")

        // Home page layout & weather
        val HOME_SECTION_ORDER = stringPreferencesKey("home_section_order")
        val HOME_HIDDEN_SECTIONS = stringPreferencesKey("home_hidden_sections")
        val HOME_COLLAPSED_SECTIONS = stringPreferencesKey("home_collapsed_sections")
        val HOME_SIMPLE_MODE = booleanPreferencesKey("home_simple_mode")
        val WEATHER_ENABLED = booleanPreferencesKey("weather_enabled")
        val WEATHER_CACHE = stringPreferencesKey("weather_cache_json")
    }

    override suspend fun initializeLastActiveDay(todayEpochDay: Long) {
        dataStore.edit { prefs ->
            if (prefs[Keys.LAST_ACTIVE_EPOCH_DAY] == null) prefs[Keys.LAST_ACTIVE_EPOCH_DAY] = todayEpochDay
        }
    }

    override suspend fun closeDay(closedEpochDay: Long, todayEpochDay: Long): Pair<Int, Int> {
        var closedXp = 0
        var closedGoal = 0
        dataStore.edit { prefs ->
            closedXp = prefs[Keys.DAILY_XP] ?: 0
            closedGoal = prefs[Keys.DAILY_XP_GOAL] ?: 200
            val goalMetOnClosedDay = prefs[Keys.STREAK_COUNTED_EPOCH_DAY] == closedEpochDay
            val skippedWholeDays = todayEpochDay - closedEpochDay > 1
            if (!goalMetOnClosedDay || skippedWholeDays) {
                prefs[Keys.STREAK_DAYS] = 0
            }
            prefs[Keys.DAILY_XP] = 0
            prefs[Keys.ALARM_DISMISSED] = false
            prefs[Keys.CHECKED_BRING] = ""
            prefs[Keys.LAST_ACTIVE_EPOCH_DAY] = todayEpochDay
        }
        return closedXp to closedGoal
    }

    override suspend fun persistCurrentDefaultsIfNeeded() {
        dataStore.edit { prefs ->
            if (prefs[Keys.DEFAULTS_PERSISTED_V1] == true) return@edit
            // Built-in defaults as of schema v1. Values here must match the fallbacks used in
            // [userPreferences] at the time this ran; they are frozen on purpose.
            val d = UserPreferences()
            fun <T> keep(key: Preferences.Key<T>, value: T) {
                if (prefs[key] == null) prefs[key] = value
            }
            keep(Keys.USER_NAME, d.userName)
            keep(Keys.LIFESTYLE, d.lifestyle.name)
            keep(Keys.WAKE_TIME, d.wakeTimeMinutes)
            keep(Keys.BED_TIME, d.bedtimeMinutes)
            keep(Keys.ALARM_CHALLENGE, d.alarmChallengeType.name)
            keep(Keys.ALARM_DIFFICULTY, d.challengeDifficulty.name)
            keep(Keys.WORKPLACE, d.workplace)
            keep(Keys.JOB_TITLE, d.jobTitle)
            keep(Keys.SHIFT_START, d.shiftStartMinutes)
            keep(Keys.SHIFT_END, d.shiftEndMinutes)
            keep(Keys.COMMUTE_MINUTES, d.commuteMinutes)
            keep(Keys.WORK_DAYS_MASK, d.workDaysMask)
            keep(Keys.SCHOOL_NAME, d.schoolName)
            keep(Keys.NEXT_CLASS_NAME, d.nextClassName)
            keep(Keys.NEXT_CLASS_LOC, d.nextClassLocation)
            keep(Keys.NEXT_CLASS_TIME, d.nextClassTimeMinutes)
            keep(Keys.CLASS_COMMUTE, d.classCommuteMinutes)
            keep(Keys.MEAL_PLANNING_ENABLED, d.mealPlanningEnabled)
            keep(Keys.BREAKFAST_PLAN, d.breakfastPlan.joinToString("|"))
            keep(Keys.FAVORITE_BREAKFASTS, d.favoriteBreakfasts.joinToString("|"))
            keep(Keys.OUTFIT_RULES, d.outfitRules.joinToString("|"))
            keep(Keys.BRING_ITEMS, d.bringChecklist.joinToString("|"))
            keep(Keys.RESTRICTED_APPS, d.restrictedApps.joinToString("|"))
            keep(Keys.EMERGENCY_OVERRIDE, d.emergencyOverrideEnabled)
            keep(Keys.TOTAL_XP, d.totalXp)
            keep(Keys.DAILY_XP, d.dailyXp)
            keep(Keys.DAILY_XP_GOAL, d.dailyXpGoal)
            keep(Keys.STREAK_DAYS, d.currentStreakDays)
            keep(Keys.LONGEST_STREAK, d.longestStreakDays)
            keep(Keys.TASKS_COMPLETED, d.totalTasksCompleted)
            keep(Keys.ROUTINES_COMPLETED, d.totalRoutinesCompleted)
            keep(Keys.THEME_MODE, d.themeMode.name)
            keep(Keys.MORNING_REMINDER_ENABLED, d.morningReminderEnabled)
            keep(Keys.NIGHT_REMINDER_ENABLED, d.nightReminderEnabled)
            keep(Keys.WIND_DOWN_LEAD_MINUTES, d.windDownLeadMinutes)
            keep(Keys.LEAVE_BY_REMINDER_ENABLED, d.leaveByReminderEnabled)
            prefs[Keys.DEFAULTS_PERSISTED_V1] = true
        }
    }

    override val userPreferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            userName = prefs[Keys.USER_NAME] ?: "Alex",
            lifestyle = LifestyleType.fromName(prefs[Keys.LIFESTYLE] ?: LifestyleType.WORKING.name),
            hasCompletedOnboarding = prefs[Keys.HAS_ONBOARDED] ?: false,
            sampleSeedingDisabled = prefs[Keys.SAMPLE_SEEDING_DISABLED] ?: false,
            hasPersonalProgress = prefs[Keys.HAS_PERSONAL_PROGRESS] ?: false,
            demoStatsCleared = prefs[Keys.DEMO_STATS_CLEARED] ?: false,
            wakeTimeMinutes = prefs[Keys.WAKE_TIME] ?: 390,
            bedtimeMinutes = prefs[Keys.BED_TIME] ?: 1350,
            alarmChallengeType = AlarmChallengeType.fromName(
                prefs[Keys.ALARM_CHALLENGE] ?: AlarmChallengeType.MATH.name
            ),
            challengeDifficulty = ChallengeDifficulty.fromName(
                prefs[Keys.ALARM_DIFFICULTY] ?: ChallengeDifficulty.MEDIUM.name
            ),
            alarmDismissedToday = prefs[Keys.ALARM_DISMISSED] ?: false,
            workplace = prefs[Keys.WORKPLACE] ?: "Downtown Studio",
            jobTitle = prefs[Keys.JOB_TITLE] ?: "Product Coordinator",
            shiftStartMinutes = prefs[Keys.SHIFT_START] ?: 480,
            shiftEndMinutes = prefs[Keys.SHIFT_END] ?: 1020,
            commuteMinutes = prefs[Keys.COMMUTE_MINUTES] ?: 20,
            workDaysMask = prefs[Keys.WORK_DAYS_MASK] ?: WeekdaySchedule.WEEKDAYS,
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "State University",
            nextClassName = prefs[Keys.NEXT_CLASS_NAME] ?: "Discrete Mathematics",
            nextClassLocation = prefs[Keys.NEXT_CLASS_LOC] ?: "Building 2, Room 105",
            nextClassTimeMinutes = prefs[Keys.NEXT_CLASS_TIME] ?: 600,
            classCommuteMinutes = prefs[Keys.CLASS_COMMUTE] ?: 20,
            mealPlanningEnabled = prefs[Keys.MEAL_PLANNING_ENABLED] ?: true,
            breakfastPlan = prefs[Keys.BREAKFAST_PLAN]
                ?.split("|")
                ?.takeIf { it.size == 7 }
                ?: UserPreferences.DEFAULT_BREAKFAST_PLAN,
            favoriteBreakfasts = prefs[Keys.FAVORITE_BREAKFASTS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_FAVORITE_BREAKFASTS,
            mealPreferencesNote = prefs[Keys.MEAL_PREFERENCES_NOTE] ?: "",
            outfitRules = prefs[Keys.OUTFIT_RULES]
                ?.split("|")
                ?.takeIf { it.size == 7 }
                ?: UserPreferences.DEFAULT_OUTFIT_RULES,
            bringChecklist = prefs[Keys.BRING_ITEMS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_BRING_ITEMS,
            checkedBringItems = prefs[Keys.CHECKED_BRING]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: emptySet(),
            restrictedApps = prefs[Keys.RESTRICTED_APPS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_RESTRICTED_APPS,
            emergencyOverrideEnabled = prefs[Keys.EMERGENCY_OVERRIDE] ?: true,
            totalXp = prefs[Keys.TOTAL_XP] ?: 340,
            dailyXp = prefs[Keys.DAILY_XP] ?: 65,
            dailyXpGoal = prefs[Keys.DAILY_XP_GOAL] ?: 200,
            currentStreakDays = prefs[Keys.STREAK_DAYS] ?: 5,
            longestStreakDays = prefs[Keys.LONGEST_STREAK] ?: 7,
            totalTasksCompleted = prefs[Keys.TASKS_COMPLETED] ?: 28,
            totalRoutinesCompleted = prefs[Keys.ROUTINES_COMPLETED] ?: 9,
            themeMode = AppThemeMode.fromName(prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            morningReminderEnabled = prefs[Keys.MORNING_REMINDER_ENABLED] ?: true,
            nightReminderEnabled = prefs[Keys.NIGHT_REMINDER_ENABLED] ?: true,
            windDownLeadMinutes = prefs[Keys.WIND_DOWN_LEAD_MINUTES] ?: 45,
            leaveByReminderEnabled = prefs[Keys.LEAVE_BY_REMINDER_ENABLED] ?: true,
            taskWeekdays = WeekdaySchedule.decodeTaskDaysMap(prefs[Keys.TASK_WEEKDAYS_MAP]),
            lastActiveEpochDay = prefs[Keys.LAST_ACTIVE_EPOCH_DAY],
            streakCountedEpochDay = prefs[Keys.STREAK_COUNTED_EPOCH_DAY],
            homeSectionOrder = splitList(prefs[Keys.HOME_SECTION_ORDER]),
            homeHiddenSections = splitList(prefs[Keys.HOME_HIDDEN_SECTIONS]).toSet(),
            homeCollapsedSections = splitList(prefs[Keys.HOME_COLLAPSED_SECTIONS]).toSet(),
            homeSimpleMode = prefs[Keys.HOME_SIMPLE_MODE] ?: false,
            weatherEnabled = prefs[Keys.WEATHER_ENABLED] ?: false,
            weatherCacheJson = prefs[Keys.WEATHER_CACHE]
        )
    }

    override suspend fun updateProfile(userName: String, lifestyle: LifestyleType, markOnboarded: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.trim().ifBlank { "Friend" }
            prefs[Keys.LIFESTYLE] = lifestyle.name
            if (markOnboarded) {
                prefs[Keys.HAS_ONBOARDED] = true
            }
        }
    }

    override suspend fun markOnboardingDismissed() {
        dataStore.edit { prefs ->
            prefs[Keys.HAS_ONBOARDED] = true
        }
    }

    override suspend fun setSampleSeedingDisabled(disabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SAMPLE_SEEDING_DISABLED] = disabled
        }
    }

    override suspend fun resetDemoStatsIfNoPersonalProgress(): Boolean {
        var didReset = false
        dataStore.edit { prefs ->
            val hasPersonal = prefs[Keys.HAS_PERSONAL_PROGRESS] ?: false
            val alreadyCleared = prefs[Keys.DEMO_STATS_CLEARED] ?: false
            if (!hasPersonal && !alreadyCleared) {
                prefs[Keys.TOTAL_XP] = 0
                prefs[Keys.DAILY_XP] = 0
                prefs[Keys.STREAK_DAYS] = 0
                prefs[Keys.LONGEST_STREAK] = 0
                prefs[Keys.TASKS_COMPLETED] = 0
                prefs[Keys.ROUTINES_COMPLETED] = 0
                prefs[Keys.DEMO_STATS_CLEARED] = true
                didReset = true
            }
        }
        return didReset
    }

    override suspend fun updateSleepSchedule(bedtimeMinutes: Int, wakeTimeMinutes: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.BED_TIME] = bedtimeMinutes
            prefs[Keys.WAKE_TIME] = wakeTimeMinutes
        }
    }

    override suspend fun updateAlarmChallenge(type: AlarmChallengeType, difficulty: ChallengeDifficulty) {
        dataStore.edit { prefs ->
            prefs[Keys.ALARM_CHALLENGE] = type.name
            prefs[Keys.ALARM_DIFFICULTY] = difficulty.name
        }
    }

    override suspend fun setAlarmDismissedToday(dismissed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ALARM_DISMISSED] = dismissed
        }
    }

    override suspend fun updateWorkProfile(
        workplace: String,
        jobTitle: String,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        commuteMinutes: Int,
        workDaysMask: Int?
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.WORKPLACE] = workplace.trim()
            prefs[Keys.JOB_TITLE] = jobTitle.trim()
            prefs[Keys.SHIFT_START] = shiftStartMinutes
            prefs[Keys.SHIFT_END] = shiftEndMinutes
            prefs[Keys.COMMUTE_MINUTES] = commuteMinutes.coerceIn(0, 240)
            if (workDaysMask != null && workDaysMask > 0) {
                prefs[Keys.WORK_DAYS_MASK] = workDaysMask and WeekdaySchedule.ALL_DAYS
            }
        }
    }

    override suspend fun updateStudentProfile(
        schoolName: String,
        nextClassName: String,
        nextClassLocation: String,
        nextClassTimeMinutes: Int,
        classCommuteMinutes: Int
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.SCHOOL_NAME] = schoolName.trim()
            prefs[Keys.NEXT_CLASS_NAME] = nextClassName.trim()
            prefs[Keys.NEXT_CLASS_LOC] = nextClassLocation.trim()
            prefs[Keys.NEXT_CLASS_TIME] = nextClassTimeMinutes
            prefs[Keys.CLASS_COMMUTE] = classCommuteMinutes.coerceIn(0, 180)
        }
    }

    override suspend fun updateBreakfastForDay(dayIndex: Int, meal: String) {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.BREAKFAST_PLAN]
                ?.split("|")
                ?.takeIf { it.size == 7 }
                ?: UserPreferences.DEFAULT_BREAKFAST_PLAN).toMutableList()
            if (dayIndex in 0..6) {
                current[dayIndex] = meal.trim().replace("|", "").ifBlank { "Flexible breakfast" }
                prefs[Keys.BREAKFAST_PLAN] = current.joinToString("|")
            }
        }
    }

    override suspend fun updateMealSettings(
        enabled: Boolean,
        favoriteBreakfasts: List<String>?,
        mealPreferencesNote: String?
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.MEAL_PLANNING_ENABLED] = enabled
            if (favoriteBreakfasts != null) {
                val cleaned = favoriteBreakfasts.map { it.trim().replace("|", "") }
                    .filter { it.isNotBlank() }
                    .distinct()
                prefs[Keys.FAVORITE_BREAKFASTS] = cleaned.joinToString("|")
                if (cleaned.isNotEmpty() && prefs[Keys.BREAKFAST_PLAN] == null) {
                    val rotated = List(7) { idx -> cleaned[idx % cleaned.size] }
                    prefs[Keys.BREAKFAST_PLAN] = rotated.joinToString("|")
                }
            }
            if (mealPreferencesNote != null) {
                prefs[Keys.MEAL_PREFERENCES_NOTE] = mealPreferencesNote.trim()
            }
        }
    }

    override suspend fun addFavoriteBreakfast(meal: String) {
        val clean = meal.trim().replace("|", "")
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_BREAKFASTS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_FAVORITE_BREAKFASTS).toMutableList()
            if (current.none { it.equals(clean, ignoreCase = true) }) {
                current.add(clean)
                prefs[Keys.FAVORITE_BREAKFASTS] = current.joinToString("|")
            }
        }
    }

    override suspend fun removeFavoriteBreakfast(meal: String) {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_BREAKFASTS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_FAVORITE_BREAKFASTS).filterNot { it == meal }
            prefs[Keys.FAVORITE_BREAKFASTS] = current.joinToString("|")
        }
    }

    override suspend fun updateOutfitForDay(dayIndex: Int, rule: String) {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.OUTFIT_RULES]
                ?.split("|")
                ?.takeIf { it.size == 7 }
                ?: UserPreferences.DEFAULT_OUTFIT_RULES).toMutableList()
            if (dayIndex in 0..6) {
                current[dayIndex] = rule.trim().replace("|", "").ifBlank { "Comfortable outfit" }
                prefs[Keys.OUTFIT_RULES] = current.joinToString("|")
            }
        }
    }

    override suspend fun toggleBringItemChecked(item: String) {
        dataStore.edit { prefs ->
            val checked = (prefs[Keys.CHECKED_BRING]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: emptyList()).toMutableSet()
            if (item in checked) checked.remove(item) else checked.add(item)
            prefs[Keys.CHECKED_BRING] = checked.joinToString("|")
        }
    }

    override suspend fun addBringItem(item: String) {
        val clean = item.trim().replace("|", "")
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val items = (prefs[Keys.BRING_ITEMS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_BRING_ITEMS).toMutableList()
            if (items.none { it.equals(clean, ignoreCase = true) }) {
                items.add(clean)
                prefs[Keys.BRING_ITEMS] = items.joinToString("|")
            }
        }
    }

    override suspend fun removeBringItem(item: String) {
        dataStore.edit { prefs ->
            val items = (prefs[Keys.BRING_ITEMS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_BRING_ITEMS).filterNot { it == item }
            prefs[Keys.BRING_ITEMS] = items.joinToString("|")
        }
    }

    override suspend fun updateRestrictedApps(apps: List<String>, emergencyOverride: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.RESTRICTED_APPS] = apps.map { it.trim().replace("|", "") }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("|")
            prefs[Keys.EMERGENCY_OVERRIDE] = emergencyOverride
        }
    }

    override suspend fun recordXpDelta(
        xpDelta: Int,
        taskCompletedDelta: Int,
        routineCompletedDelta: Int,
        todayEpochDay: Long
    ) {
        dataStore.edit { prefs ->
            val currentTotal = prefs[Keys.TOTAL_XP] ?: 340
            val currentDaily = prefs[Keys.DAILY_XP] ?: 65
            val currentTasks = prefs[Keys.TASKS_COMPLETED] ?: 28
            val currentRoutines = prefs[Keys.ROUTINES_COMPLETED] ?: 9
            val currentStreak = prefs[Keys.STREAK_DAYS] ?: 5
            val longestStreak = prefs[Keys.LONGEST_STREAK] ?: 7

            if (xpDelta > 0 || taskCompletedDelta > 0 || routineCompletedDelta > 0) {
                prefs[Keys.HAS_PERSONAL_PROGRESS] = true
            }

            val newDaily = (currentDaily + xpDelta).coerceAtLeast(0)
            val dailyGoal = prefs[Keys.DAILY_XP_GOAL] ?: 200
            prefs[Keys.TOTAL_XP] = (currentTotal + xpDelta).coerceAtLeast(0)
            prefs[Keys.DAILY_XP] = newDaily
            prefs[Keys.TASKS_COMPLETED] = (currentTasks + taskCompletedDelta).coerceAtLeast(0)
            prefs[Keys.ROUTINES_COMPLETED] = (currentRoutines + routineCompletedDelta).coerceAtLeast(0)
            // Streak: +1 once per day when today's XP first reaches the goal; given back if
            // un-checking drops today below the goal again (no farming by toggling).
            val countedToday = prefs[Keys.STREAK_COUNTED_EPOCH_DAY] == todayEpochDay
            if (!countedToday && xpDelta > 0 && newDaily >= dailyGoal) {
                val updatedStreak = currentStreak + 1
                prefs[Keys.LONGEST_BEFORE_COUNT] = longestStreak
                prefs[Keys.STREAK_DAYS] = updatedStreak
                prefs[Keys.LONGEST_STREAK] = maxOf(longestStreak, updatedStreak)
                prefs[Keys.STREAK_COUNTED_EPOCH_DAY] = todayEpochDay
            } else if (countedToday && xpDelta < 0 && newDaily < dailyGoal) {
                prefs[Keys.STREAK_DAYS] = (currentStreak - 1).coerceAtLeast(0)
                prefs[Keys.LONGEST_STREAK] = prefs[Keys.LONGEST_BEFORE_COUNT] ?: longestStreak
                prefs.remove(Keys.STREAK_COUNTED_EPOCH_DAY)
            }
        }
    }

    override suspend fun updateDailyXpGoal(goal: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_XP_GOAL] = goal.coerceIn(50, 1000)
        }
    }

    override suspend fun resetDailyXp() {
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_XP] = 0
            prefs[Keys.ALARM_DISMISSED] = false
            prefs[Keys.CHECKED_BRING] = ""
        }
    }

    override suspend fun updateThemeMode(mode: AppThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun updateNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    override suspend fun updateReminderSettings(
        morningReminderEnabled: Boolean,
        nightReminderEnabled: Boolean,
        windDownLeadMinutes: Int,
        leaveByReminderEnabled: Boolean
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.MORNING_REMINDER_ENABLED] = morningReminderEnabled
            prefs[Keys.NIGHT_REMINDER_ENABLED] = nightReminderEnabled
            prefs[Keys.WIND_DOWN_LEAD_MINUTES] = windDownLeadMinutes.coerceIn(15, 120)
            prefs[Keys.LEAVE_BY_REMINDER_ENABLED] = leaveByReminderEnabled
        }
    }

    override suspend fun setTaskWeekdays(taskId: Long, daysMask: Int) {
        if (taskId <= 0L) return
        dataStore.edit { prefs ->
            val current = WeekdaySchedule.decodeTaskDaysMap(prefs[Keys.TASK_WEEKDAYS_MAP]).toMutableMap()
            current[taskId] = (if (daysMask <= 0) WeekdaySchedule.ALL_DAYS else daysMask) and WeekdaySchedule.ALL_DAYS
            prefs[Keys.TASK_WEEKDAYS_MAP] = WeekdaySchedule.encodeTaskDaysMap(current)
        }
    }

    override suspend fun removeTaskWeekdays(taskId: Long) {
        dataStore.edit { prefs ->
            val current = WeekdaySchedule.decodeTaskDaysMap(prefs[Keys.TASK_WEEKDAYS_MAP]).toMutableMap()
            if (current.remove(taskId) != null) {
                prefs[Keys.TASK_WEEKDAYS_MAP] = WeekdaySchedule.encodeTaskDaysMap(current)
            }
        }
    }

    override suspend fun updateHomeLayout(
        order: List<String>,
        hidden: Set<String>,
        collapsed: Set<String>,
        simpleMode: Boolean
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.HOME_SECTION_ORDER] = order.joinToString(",")
            prefs[Keys.HOME_HIDDEN_SECTIONS] = hidden.sorted().joinToString(",")
            prefs[Keys.HOME_COLLAPSED_SECTIONS] = collapsed.sorted().joinToString(",")
            prefs[Keys.HOME_SIMPLE_MODE] = simpleMode
        }
    }

    override suspend fun setWeatherEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.WEATHER_ENABLED] = enabled
            if (!enabled) prefs.remove(Keys.WEATHER_CACHE)
        }
    }

    override suspend fun saveWeatherCache(json: String) {
        dataStore.edit { prefs -> prefs[Keys.WEATHER_CACHE] = json }
    }

    private fun splitList(raw: String?): List<String> =
        raw?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
}
