package com.example.domain.scheduling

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

object SleepSchedulePolicy {
    /**
     * Evaluates sleep schedule duration across midnight and enforces the strict >= 5 hours rule.
     */
    fun evaluate(bedtimeMinutes: Int, wakeTimeMinutes: Int): SleepScheduleAssessment {
        val bed = ((bedtimeMinutes % 1440) + 1440) % 1440
        val wake = ((wakeTimeMinutes % 1440) + 1440) % 1440
        val duration = when {
            wake > bed -> wake - bed
            wake < bed -> (1440 - bed) + wake
            else -> 0
        }
        return SleepScheduleAssessment(
            bedtimeMinutes = bed,
            wakeTimeMinutes = wake,
            durationMinutes = duration,
            isValid = duration >= MIN_SLEEP_MINUTES
        )
    }
}
