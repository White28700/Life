package com.example.domain.platform

import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.ChallengeDifficulty
import com.example.domain.model.LocalDateInfo

/**
 * Pure Kotlin clock abstraction replacing direct JVM Calendar / System.currentTimeMillis() calls.
 */
interface ClockProvider {
    fun currentTimeMillis(): Long
    fun currentLocalDateInfo(): LocalDateInfo
}

/**
 * Platform abstraction for local routine check-in notifications.
 */
interface NotificationGateway {
    fun hasNotificationPermission(): Boolean
    fun postRoutineCheckIn(title: String, body: String): Boolean
}

/**
 * Platform abstraction for OS-supported sleep focus / Do Not Disturb settings.
 */
interface AppRestrictionGateway {
    fun openSleepFocusSettings(): Boolean
}

/**
 * Platform contract reserved for native OS wake-up alarm scheduling (Phase 2).
 */
interface AlarmGateway {
    fun scheduleWakeUpAlarm(
        wakeTimeMinutes: Int,
        challengeType: AlarmChallengeType,
        difficulty: ChallengeDifficulty
    ): Boolean

    fun cancelWakeUpAlarm()
}

/**
 * Platform contract reserved for home-screen widget refresh synchronization (Phase 2).
 */
interface WidgetGateway {
    fun notifyScheduleUpdated()
}
