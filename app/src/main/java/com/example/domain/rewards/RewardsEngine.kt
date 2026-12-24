package com.example.domain.rewards

import com.example.domain.model.LifeTask
import com.example.domain.model.RoutineCategory
import com.example.domain.model.RoutineSchedule
import com.example.domain.model.TaskCategory
import com.example.domain.model.UserPreferences
import com.example.domain.scheduling.SleepSchedulePolicy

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

object RewardsEngine {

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
        routineSchedules: List<RoutineSchedule>,
        allTasks: List<LifeTask>
    ): List<AchievementBadge> {
        val morningDone = routineSchedules.any {
            it.routine.category == RoutineCategory.MORNING && it.isFullyCompleted
        }
        val householdTasks = allTasks.filter { it.category == TaskCategory.HOUSEHOLD }
        val householdAllDone = householdTasks.isNotEmpty() && householdTasks.all { it.isCompletedToday }
        val sleepInfo = SleepSchedulePolicy.evaluate(prefs.bedtimeMinutes, prefs.wakeTimeMinutes)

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
