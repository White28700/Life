package com.example.domain.scheduling

/**
 * Works out today-only time changes when one item runs longer, starts later or is paused.
 *
 * Rules:
 * - Only flexible items move. Fixed commitments never move.
 * - A flexible item that would overlap a fixed commitment is placed after that commitment.
 * - Moving stops at the first gap big enough to absorb the change, so items later in the day
 *   keep their times when there's free time in between.
 * - Done, skipped and untimed items are never touched.
 */
object DayAdjuster {

    /** New (start, duration) for each item that changes, keyed by task id. */
    data class Placement(val startMinutes: Int, val durationMinutes: Int)

    fun reflow(
        timeline: List<PlanTimelineItem>,
        changedTaskId: Long,
        newStartMinutes: Int,
        newDurationMinutes: Int
    ): Map<Long, Placement> {
        val changed = timeline.firstOrNull { it.taskId == changedTaskId } ?: return emptyMap()
        val result = linkedMapOf(changedTaskId to Placement(newStartMinutes, newDurationMinutes))

        val active = timeline.filter { !it.isCompleted && !it.isSkipped && !it.isUntimed && it.taskId != changedTaskId }
        val fixed = active.filter { it.isFixedCommitment }
        var cursor = newStartMinutes + newDurationMinutes

        val later = active
            .filter { !it.isFixedCommitment && it.startTimeMinutes >= changed.startTimeMinutes }
            .sortedWith(compareBy<PlanTimelineItem> { it.startTimeMinutes }.thenBy { it.taskId })

        for (item in later) {
            if (item.startTimeMinutes >= cursor) break // free time absorbs the change
            val start = firstFreeStart(cursor, item.estimatedMinutes, fixed)
            result[item.taskId] = Placement(start, item.estimatedMinutes)
            cursor = start + item.estimatedMinutes
        }
        return result
    }

    /** Earliest start at or after [from] where [duration] fits without overlapping a fixed item. */
    fun firstFreeStart(from: Int, duration: Int, fixed: List<PlanTimelineItem>): Int {
        var start = from
        var moved = true
        while (moved) {
            moved = false
            for (f in fixed) {
                val fEnd = f.startTimeMinutes + f.estimatedMinutes
                if (f.startTimeMinutes < start + duration && fEnd > start) {
                    start = fEnd
                    moved = true
                }
            }
        }
        return start
    }
}
