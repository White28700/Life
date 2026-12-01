package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lifeDataStore: DataStore<Preferences> by preferencesDataStore(name = "life_user_prefs")

data class UserPreferences(
    val userName: String = "Alex",
    val lifestyle: LifestyleType = LifestyleType.WORKING,
    val hasCompletedOnboarding: Boolean = false,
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
    val schoolName: String = "State University",
    val nextClassName: String = "Discrete Mathematics",
    val nextClassLocation: String = "Building 2, Room 105",
    val nextClassTimeMinutes: Int = 600, // 10:00 AM
    val classCommuteMinutes: Int = 20,
    val breakfastPlan: List<String> = DEFAULT_BREAKFAST_PLAN,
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
    val notificationsEnabled: Boolean = false
) {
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

class UserPreferencesStore(private val context: Context) {

    private object Keys {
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
    }

    val preferencesFlow: Flow<UserPreferences> = context.lifeDataStore.data.map { prefs ->
        UserPreferences(
            userName = prefs[Keys.USER_NAME] ?: "Alex",
            lifestyle = LifestyleType.fromName(prefs[Keys.LIFESTYLE] ?: LifestyleType.WORKING.name),
            hasCompletedOnboarding = prefs[Keys.HAS_ONBOARDED] ?: false,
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
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "State University",
            nextClassName = prefs[Keys.NEXT_CLASS_NAME] ?: "Discrete Mathematics",
            nextClassLocation = prefs[Keys.NEXT_CLASS_LOC] ?: "Building 2, Room 105",
            nextClassTimeMinutes = prefs[Keys.NEXT_CLASS_TIME] ?: 600,
            classCommuteMinutes = prefs[Keys.CLASS_COMMUTE] ?: 20,
            breakfastPlan = prefs[Keys.BREAKFAST_PLAN]
                ?.split("|")
                ?.takeIf { it.size == 7 }
                ?: UserPreferences.DEFAULT_BREAKFAST_PLAN,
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
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false
        )
    }

    suspend fun updateProfile(userName: String, lifestyle: LifestyleType, markOnboarded: Boolean = true) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.trim().ifBlank { "Friend" }
            prefs[Keys.LIFESTYLE] = lifestyle.name
            if (markOnboarded) {
                prefs[Keys.HAS_ONBOARDED] = true
            }
        }
    }

    suspend fun markOnboardingDismissed() {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.HAS_ONBOARDED] = true
        }
    }

    suspend fun updateSleepSchedule(bedtimeMinutes: Int, wakeTimeMinutes: Int) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.BED_TIME] = bedtimeMinutes
            prefs[Keys.WAKE_TIME] = wakeTimeMinutes
        }
    }

    suspend fun updateAlarmChallenge(type: AlarmChallengeType, difficulty: ChallengeDifficulty) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.ALARM_CHALLENGE] = type.name
            prefs[Keys.ALARM_DIFFICULTY] = difficulty.name
        }
    }

    suspend fun setAlarmDismissedToday(dismissed: Boolean) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.ALARM_DISMISSED] = dismissed
        }
    }

    suspend fun updateWorkProfile(
        workplace: String,
        jobTitle: String,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        commuteMinutes: Int
    ) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.WORKPLACE] = workplace.trim()
            prefs[Keys.JOB_TITLE] = jobTitle.trim()
            prefs[Keys.SHIFT_START] = shiftStartMinutes
            prefs[Keys.SHIFT_END] = shiftEndMinutes
            prefs[Keys.COMMUTE_MINUTES] = commuteMinutes.coerceIn(0, 240)
        }
    }

    suspend fun updateStudentProfile(
        schoolName: String,
        nextClassName: String,
        nextClassLocation: String,
        nextClassTimeMinutes: Int,
        classCommuteMinutes: Int
    ) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.SCHOOL_NAME] = schoolName.trim()
            prefs[Keys.NEXT_CLASS_NAME] = nextClassName.trim()
            prefs[Keys.NEXT_CLASS_LOC] = nextClassLocation.trim()
            prefs[Keys.NEXT_CLASS_TIME] = nextClassTimeMinutes
            prefs[Keys.CLASS_COMMUTE] = classCommuteMinutes.coerceIn(0, 180)
        }
    }

    suspend fun updateBreakfastForDay(dayIndex: Int, meal: String) {
        context.lifeDataStore.edit { prefs ->
            val current = (prefs[Keys.BREAKFAST_PLAN]
                ?.split("|")
                ?.takeIf { it.size == 7 }
                ?: UserPreferences.DEFAULT_BREAKFAST_PLAN).toMutableList()
            if (dayIndex in 0..6) {
                current[dayIndex] = meal.trim().ifBlank { "Flexible breakfast" }
                prefs[Keys.BREAKFAST_PLAN] = current.joinToString("|")
            }
        }
    }

    suspend fun updateOutfitForDay(dayIndex: Int, rule: String) {
        context.lifeDataStore.edit { prefs ->
            val current = (prefs[Keys.OUTFIT_RULES]
                ?.split("|")
                ?.takeIf { it.size == 7 }
                ?: UserPreferences.DEFAULT_OUTFIT_RULES).toMutableList()
            if (dayIndex in 0..6) {
                current[dayIndex] = rule.trim().ifBlank { "Comfortable outfit" }
                prefs[Keys.OUTFIT_RULES] = current.joinToString("|")
            }
        }
    }

    suspend fun toggleBringItemChecked(item: String) {
        context.lifeDataStore.edit { prefs ->
            val checked = (prefs[Keys.CHECKED_BRING]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: emptyList()).toMutableSet()
            if (item in checked) checked.remove(item) else checked.add(item)
            prefs[Keys.CHECKED_BRING] = checked.joinToString("|")
        }
    }

    suspend fun addBringItem(item: String) {
        val clean = item.trim().replace("|", "")
        if (clean.isEmpty()) return
        context.lifeDataStore.edit { prefs ->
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

    suspend fun removeBringItem(item: String) {
        context.lifeDataStore.edit { prefs ->
            val items = (prefs[Keys.BRING_ITEMS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_BRING_ITEMS).filterNot { it == item }
            prefs[Keys.BRING_ITEMS] = items.joinToString("|")
        }
    }

    suspend fun updateRestrictedApps(apps: List<String>, emergencyOverride: Boolean) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.RESTRICTED_APPS] = apps.map { it.trim().replace("|", "") }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("|")
            prefs[Keys.EMERGENCY_OVERRIDE] = emergencyOverride
        }
    }

    suspend fun recordXpDelta(xpDelta: Int, taskCompletedDelta: Int = 0, routineCompletedDelta: Int = 0) {
        context.lifeDataStore.edit { prefs ->
            val currentTotal = prefs[Keys.TOTAL_XP] ?: 340
            val currentDaily = prefs[Keys.DAILY_XP] ?: 65
            val currentTasks = prefs[Keys.TASKS_COMPLETED] ?: 28
            val currentRoutines = prefs[Keys.ROUTINES_COMPLETED] ?: 9
            val currentStreak = prefs[Keys.STREAK_DAYS] ?: 5
            val longestStreak = prefs[Keys.LONGEST_STREAK] ?: 7

            val newDaily = (currentDaily + xpDelta).coerceAtLeast(0)
            prefs[Keys.TOTAL_XP] = (currentTotal + xpDelta).coerceAtLeast(0)
            prefs[Keys.DAILY_XP] = newDaily
            prefs[Keys.TASKS_COMPLETED] = (currentTasks + taskCompletedDelta).coerceAtLeast(0)
            prefs[Keys.ROUTINES_COMPLETED] = (currentRoutines + routineCompletedDelta).coerceAtLeast(0)
            if (newDaily >= (prefs[Keys.DAILY_XP_GOAL] ?: 200) && currentStreak < 6) {
                val updatedStreak = currentStreak + 1
                prefs[Keys.STREAK_DAYS] = updatedStreak
                prefs[Keys.LONGEST_STREAK] = maxOf(longestStreak, updatedStreak)
            }
        }
    }

    suspend fun resetDailyXp() {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.DAILY_XP] = 0
            prefs[Keys.ALARM_DISMISSED] = false
            prefs[Keys.CHECKED_BRING] = ""
        }
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.lifeDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }
}
