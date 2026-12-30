package com.example.domain.scheduling

/** Which part of the day Home is tuned for. */
enum class HomeMode {
    /** Around waking up: briefing and routines first. */
    MORNING,
    /** During the day: what's happening now and next. */
    DAY,
    /** Near or after bedtime, or once the day is done: review and tomorrow. */
    EVENING
}

/** Compact numbers for the day overview. Never counts skipped items as done. */
data class DayOverview(
    val doneCount: Int,
    val skippedCount: Int,
    val remainingCount: Int,
    val totalCount: Int,
    /** Minutes of timed items planned today (skipped ones excluded). */
    val plannedMinutes: Int,
    /** Unplanned minutes left between now and bedtime. */
    val freeMinutesLeft: Int
) {
    val hasPlan: Boolean get() = totalCount > 0
    val isAllDone: Boolean get() = totalCount > 0 && remainingCount == 0
    /** Done out of what's still meant to happen (skipped items leave the denominator). */
    val progress: Float
        get() = (totalCount - skippedCount).let { if (it <= 0) 0f else doneCount.toFloat() / it }
}

/** Pure helpers behind the Home page; no Android dependencies. */
object HomeInsights {

    const val MIN_GAP_MINUTES = 10

    fun mode(nowMinutes: Int, wakeMinutes: Int, bedtimeMinutes: Int, overview: DayOverview): HomeMode {
        val eveningStart = (bedtimeMinutes - 120).mod(1440)
        return when {
            inRange(nowMinutes, eveningStart, wakeMinutes) -> HomeMode.EVENING
            overview.isAllDone && nowMinutes >= 15 * 60 -> HomeMode.EVENING
            inRange(nowMinutes, (wakeMinutes - 60).mod(1440), (wakeMinutes + 180).mod(1440)) &&
                nowMinutes < 12 * 60 -> HomeMode.MORNING
            else -> HomeMode.DAY
        }
    }

    fun greeting(nowMinutes: Int): String = when (nowMinutes / 60) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Hey, night owl"
    }

    /** Timed items still to come after [current], soonest first. */
    fun upcoming(
        plan: TodaysPlanSummary,
        nowMinutes: Int,
        limit: Int = 4
    ): List<PlanTimelineItem> = plan.timeline
        .filter { isActive(it) && !it.isUntimed && it != plan.currentItem && end(it) > nowMinutes }
        .filter { plan.currentItem == null || it.startTimeMinutes >= plan.currentItem.startTimeMinutes ||
            plan.currentStatus == CurrentItemStatus.OVERDUE }
        .sortedBy { it.startTimeMinutes }
        .take(limit)

    /** Unfinished items without a set time ("anytime today"). */
    fun anytime(plan: TodaysPlanSummary): List<PlanTimelineItem> =
        plan.timeline.filter { it.isUntimed && isActive(it) }

    /** Timed items whose time has passed without being done or skipped. */
    fun missed(plan: TodaysPlanSummary, nowMinutes: Int): List<PlanTimelineItem> =
        plan.timeline.filter { isActive(it) && !it.isUntimed && end(it) <= nowMinutes }

    /** Free minutes between the end of [previousEndMinutes] and [item], if worth showing. */
    fun gapBefore(previousEndMinutes: Int, item: PlanTimelineItem): Int? =
        (item.startTimeMinutes - previousEndMinutes).takeIf { it >= MIN_GAP_MINUTES }

    fun overview(plan: TodaysPlanSummary, nowMinutes: Int, bedtimeMinutes: Int): DayOverview {
        val items = plan.timeline
        val timedPlanned = items.filter { !it.isUntimed && !it.isSkipped }
        val bed = if (bedtimeMinutes <= nowMinutes && bedtimeMinutes < 12 * 60) bedtimeMinutes + 1440 else bedtimeMinutes
        val window = (bed - nowMinutes).coerceAtLeast(0)
        val busy = timedPlanned
            .filter { !it.isCompleted }
            .sumOf { item ->
                val s = maxOf(item.startTimeMinutes, nowMinutes)
                val e = minOf(end(item), bed)
                (e - s).coerceAtLeast(0)
            }
        return DayOverview(
            doneCount = items.count { it.isCompleted },
            skippedCount = items.count { it.isSkipped },
            remainingCount = items.count { isActive(it) },
            totalCount = items.size,
            plannedMinutes = timedPlanned.sumOf { it.estimatedMinutes },
            freeMinutesLeft = (window - busy).coerceAtLeast(0)
        )
    }

    /** Minutes from [nowMinutes] until the next time the clock shows [targetMinutes]. */
    fun minutesUntil(nowMinutes: Int, targetMinutes: Int): Int = (targetMinutes - nowMinutes).mod(1440)

    /** 0..1 progress through an item's time window, frozen while paused. */
    fun progressOf(item: PlanTimelineItem, nowMinutes: Int, pausedAtMinutes: Int? = null): Float {
        if (item.estimatedMinutes <= 0) return 0f
        val at = pausedAtMinutes ?: nowMinutes
        return ((at - item.startTimeMinutes).toFloat() / item.estimatedMinutes).coerceIn(0f, 1f)
    }

    fun end(item: PlanTimelineItem): Int = item.startTimeMinutes + item.estimatedMinutes

    private fun isActive(item: PlanTimelineItem) = !item.isCompleted && !item.isSkipped

    private fun inRange(x: Int, start: Int, endExclusive: Int): Boolean =
        if (start <= endExclusive) x in start until endExclusive else x >= start || x < endExclusive
}
