package com.example.domain.scheduling

/**
 * Pure Kotlin helper for recurring weekly schedules using a 7-bit mask.
 * Bit 0 = Monday (1), Bit 1 = Tuesday (2), ..., Bit 6 = Sunday (64).
 */
object WeekdaySchedule {
    const val MONDAY = 1 shl 0     // 1
    const val TUESDAY = 1 shl 1    // 2
    const val WEDNESDAY = 1 shl 2  // 4
    const val THURSDAY = 1 shl 3   // 8
    const val FRIDAY = 1 shl 4     // 16
    const val SATURDAY = 1 shl 5   // 32
    const val SUNDAY = 1 shl 6     // 64

    const val WEEKDAYS = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY // 31
    const val WEEKENDS = SATURDAY or SUNDAY                                   // 96
    const val ALL_DAYS = 127
    const val MWF = MONDAY or WEDNESDAY or FRIDAY                             // 21
    const val TTH = TUESDAY or THURSDAY                                       // 10

    fun bitForDay(weekdayIndexMonZero: Int): Int {
        val clamped = weekdayIndexMonZero.coerceIn(0, 6)
        return 1 shl clamped
    }

    fun isScheduledOnDay(daysMask: Int, weekdayIndexMonZero: Int): Boolean {
        val effectiveMask = if (daysMask <= 0) ALL_DAYS else daysMask
        return (effectiveMask and bitForDay(weekdayIndexMonZero)) != 0
    }

    fun toggleDay(daysMask: Int, weekdayIndexMonZero: Int): Int {
        val bit = bitForDay(weekdayIndexMonZero)
        val toggled = daysMask xor bit
        // Always keep at least one active day on a recurring weekly schedule
        return if (toggled == 0) daysMask else toggled
    }

    fun formatDaysShort(daysMask: Int): String {
        val effective = if (daysMask <= 0) ALL_DAYS else (daysMask and ALL_DAYS)
        return when (effective) {
            ALL_DAYS -> "Every day"
            WEEKDAYS -> "Mon–Fri"
            WEEKENDS -> "Sat–Sun"
            MWF -> "Mon, Wed, Fri"
            TTH -> "Tue, Thu"
            else -> {
                val labels = mutableListOf<String>()
                for (dayIdx in 0..6) {
                    if ((effective and (1 shl dayIdx)) != 0) {
                        labels.add(TimeFormatting.WEEKDAY_SHORT[dayIdx])
                    }
                }
                labels.joinToString(", ")
            }
        }
    }

    fun encodeTaskDaysMap(map: Map<Long, Int>): String {
        return map.entries
            .filter { it.key > 0L && it.value > 0 }
            .joinToString(";") { "${it.key}=${it.value}" }
    }

    fun decodeTaskDaysMap(raw: String?): Map<Long, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<Long, Int>()
        raw.split(";").forEach { entry ->
            val parts = entry.split("=")
            if (parts.size == 2) {
                val id = parts[0].toLongOrNull()
                val mask = parts[1].toIntOrNull()
                if (id != null && id > 0L && mask != null && mask > 0) {
                    result[id] = mask and ALL_DAYS
                }
            }
        }
        return result
    }
}
