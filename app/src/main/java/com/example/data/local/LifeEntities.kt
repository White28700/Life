package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class RoutineCategory(val label: String) {
    MORNING("Morning"),
    NIGHTTIME("Nighttime"),
    WORK("Work"),
    SCHOOL("School"),
    CUSTOM("Custom");

    companion object {
        fun fromName(name: String): RoutineCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CUSTOM
    }
}

enum class TaskCategory(val label: String) {
    ROUTINE("Routine"),
    WORK("Work"),
    SCHOOL("School"),
    HOUSEHOLD("Household"),
    PERSONAL("Personal"),
    MEAL("Meal"),
    WELLNESS("Wellness");

    companion object {
        fun fromName(name: String): TaskCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PERSONAL
    }
}

enum class TaskPriority(val label: String, val weight: Int) {
    HIGH("High", 3),
    MEDIUM("Medium", 2),
    LOW("Low", 1);

    companion object {
        fun fromName(name: String): TaskPriority =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TaskRecurrence(val label: String) {
    ONCE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    CUSTOM("Custom");

    companion object {
        fun fromName(name: String): TaskRecurrence =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DAILY
    }
}

enum class LifestyleType(val label: String, val subtitle: String) {
    WORKING("Working", "Traditional or shift-based workday"),
    STUDENT("Student", "Classes, study blocks, and assignments"),
    WORKING_AND_STUDYING("Working & Studying", "Balancing shifts and school deadlines"),
    HOUSEHOLD("Managing a Household", "Home routines, errands, and family flow"),
    FLEXIBLE("Flexible / Between Jobs", "Self-paced structure and personal goals"),
    OTHER("Custom Lifestyle", "Build your own daily rhythm");

    companion object {
        fun fromName(name: String): LifestyleType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: WORKING
    }
}

enum class AlarmChallengeType(val label: String, val description: String) {
    MATH("Math Problem", "Solve arithmetic equations to dismiss"),
    MEMORY("Memory Tiles", "Repeat a highlighted tile pattern"),
    SEQUENCE("Number Sequence", "Tap numbers in ascending order");

    companion object {
        fun fromName(name: String): AlarmChallengeType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MATH
    }
}

enum class ChallengeDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun fromName(name: String): ChallengeDifficulty =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
    }
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(name: String): AppThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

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
) {
    val sortedTasks: List<TaskEntity>
        get() = tasks.sortedWith(compareBy<TaskEntity> { it.sortOrder }.thenBy { it.id })

    val totalEstimatedMinutes: Int
        get() = tasks.sumOf { it.estimatedMinutes }

    val completedCount: Int
        get() = tasks.count { it.isCompletedToday }

    val isFullyCompleted: Boolean
        get() = tasks.isNotEmpty() && completedCount == tasks.size
}
