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

    /** Today's local calendar day (days since 1970-01-01 in the user's time zone). */
    fun currentEpochDay(): Long = currentLocalDateInfo().epochDay

    /** The local calendar day a timestamp falls on. Platform clocks override with time-zone rules. */
    fun epochDayOf(millis: Long): Long = millis.floorDiv(86_400_000L)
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

/** Current conditions and today's range at the user's approximate location. */
data class WeatherSnapshot(
    val temperatureNow: Int,
    val high: Int,
    val low: Int,
    /** WMO weather code (0 clear … 99 thunderstorm). */
    val weatherCode: Int,
    val isDay: Boolean,
    val precipitationChance: Int?,
    /** "F" or "C". */
    val unit: String,
    val fetchedAtMillis: Long
)

/** Opt-in weather. Implementations must only use location the user granted. */
interface WeatherGateway {
    fun hasLocationPermission(): Boolean
    suspend fun fetchCurrent(): WeatherSnapshot?
    fun encode(snapshot: WeatherSnapshot): String
    fun decode(json: String?): WeatherSnapshot?
}
