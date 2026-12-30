package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.model.RoutineCategory
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskRecurrence

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val category: String = RoutineCategory.MORNING.name,
    val startTimeMinutes: Int = 395, // 6:35 AM
    val daysMask: Int = 127, // All 7 days enabled
    val xpReward: Int = 25,
    val isEnabled: Boolean = true,
    val isSampleData: Boolean = false
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["routineId"])]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val routineId: Long? = null,
    val category: String = TaskCategory.PERSONAL.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val recurrence: String = TaskRecurrence.DAILY.name,
    val scheduledTimeMinutes: Int? = null,
    val estimatedMinutes: Int = 15,
    val sortOrder: Int = 0,
    val xpReward: Int = 15,
    val isFixedCommitment: Boolean = false,
    val isCompletedToday: Boolean = false,
    val completedAtMillis: Long? = null,
    val locationOrNote: String = "",
    val reminderEnabled: Boolean = false,
    val isSampleData: Boolean = false,
    // v2: completed one-time tasks are archived (kept, hidden) at day rollover instead of deleted.
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false,
    // v2: local epoch day the task is anchored to (monthly recurrence day-of-month; one-time date).
    val anchorEpochDay: Long? = null
)

/**
 * v2: permanent history — one row per completed item per day. Never deleted by day rollover.
 * Keeps a title snapshot so history survives later renames or deletion of the task.
 */
@Entity(
    tableName = "task_completions",
    indices = [Index(value = ["epochDay"]), Index(value = ["taskId", "epochDay"])]
)
data class TaskCompletionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskId: Long,
    val routineId: Long?,
    val titleSnapshot: String,
    val epochDay: Long,
    val completedAtMillis: Long,
    val xpAwarded: Int,
    @ColumnInfo(defaultValue = "0") val routineBonusXp: Int = 0,
    @ColumnInfo(defaultValue = "DONE") val status: String = "DONE",
    @ColumnInfo(defaultValue = "0") val isSampleData: Boolean = false
)

/** v2: one summary row per closed day, written at day rollover. Drives streaks and history. */
@Entity(tableName = "day_logs")
data class DayLogEntity(
    @PrimaryKey val epochDay: Long,
    val xpEarned: Int,
    val xpGoal: Int,
    val goalMet: Boolean,
    val itemsCompleted: Int,
    val itemsPlanned: Int,
    val closedAtMillis: Long
)

data class RoutineWithTasks(
    @Embedded val routine: RoutineEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "routineId"
    )
    val tasks: List<TaskEntity>
)

/**
 * v3: today-only changes to an item's time (extend, push later, pause). Keyed by day, so the
 * task's saved schedule is never touched and the next day starts clean.
 */
@Entity(tableName = "day_adjustments", primaryKeys = ["epochDay", "taskId"])
data class DayAdjustmentEntity(
    val epochDay: Long,
    val taskId: Long,
    val startOverrideMinutes: Int? = null,
    val durationOverrideMinutes: Int? = null,
    val pausedAtMillis: Long? = null
)

/** v3: the user's top priorities for a day (free text, optionally linked to a task). */
@Entity(tableName = "daily_priorities", indices = [Index(value = ["epochDay"])])
data class DailyPriorityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val epochDay: Long,
    val title: String,
    val taskId: Long? = null,
    val sortOrder: Int = 0,
    val isDone: Boolean = false,
    val createdAtMillis: Long
)
