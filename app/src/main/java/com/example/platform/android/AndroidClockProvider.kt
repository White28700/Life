package com.example.platform.android

import com.example.domain.model.LocalDateInfo
import com.example.domain.platform.ClockProvider
import java.util.Calendar

class AndroidClockProvider : ClockProvider {

    override fun currentTimeMillis(): Long = System.currentTimeMillis()

    override fun currentLocalDateInfo(): LocalDateInfo {
        val cal = Calendar.getInstance()
        val weekdayIndex = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
        return LocalDateInfo(
            weekdayIndexMonZero = weekdayIndex,
            monthIndexZeroBased = cal.get(Calendar.MONTH),
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
            minuteOfHour = cal.get(Calendar.MINUTE)
        )
    }
}
