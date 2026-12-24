package com.example.data.local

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
    val isSampleData: Boolean = false
)

data class RoutineWithTasks(
    @Embedded val routine: RoutineEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "routineId"
    )
    val tasks: List<TaskEntity>
)
