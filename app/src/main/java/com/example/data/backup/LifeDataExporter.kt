package com.example.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.example.data.local.DailyPriorityEntity
import com.example.data.local.DayAdjustmentEntity
import com.example.data.local.DayLogEntity
import com.example.data.local.LifeDatabase
import com.example.data.local.RoutineEntity
import com.example.data.local.TaskCompletionEntity
import com.example.data.local.TaskEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

/**
 * Writes a complete, human-readable copy of the user's Life data (every database row, the full
 * completion history and every stored setting) as JSON. Read-only: it never changes anything it
 * exports. [LifeDataRestorer] reads the same format back.
 */
class LifeDataExporter(
    private val database: LifeDatabase,
    private val preferencesStore: DataStore<Preferences>
) {
    data class ExportSummary(
        val routineCount: Int,
        val taskCount: Int,
        val settingCount: Int,
        val completionCount: Int = 0,
        val dayLogCount: Int = 0
    )

    suspend fun exportTo(output: OutputStream, exportedAtMillis: Long): ExportSummary =
        withContext(Dispatchers.IO) {
            val routines = database.routineDao().getAllRoutinesOnce()
            val tasks = database.taskDao().getAllTasksOnce().sortedBy { it.id }
            val completions = database.completionDao().all()
            val dayLogs = database.dayLogDao().all()
            val adjustments = database.dayAdjustmentDao().all()
            val priorities = database.dailyPriorityDao().all()
            val prefs = preferencesStore.data.first().asMap()

            val root = JSONObject().apply {
                put("format", FORMAT_NAME)
                put("formatVersion", FORMAT_VERSION)
                put("databaseVersion", LifeDatabase.VERSION)
                put("exportedAtMillis", exportedAtMillis)
                put("routines", JSONArray().apply { routines.forEach { put(it.toJson()) } })
                put("tasks", JSONArray().apply { tasks.forEach { put(it.toJson()) } })
                put("completions", JSONArray().apply { completions.forEach { put(it.toJson()) } })
                put("dayLogs", JSONArray().apply { dayLogs.forEach { put(it.toJson()) } })
                put("dayAdjustments", JSONArray().apply { adjustments.forEach { put(it.toJson()) } })
                put("dailyPriorities", JSONArray().apply { priorities.forEach { put(it.toJson()) } })
                val sortedPrefs = prefs.entries.sortedBy { it.key.name }
                put("preferences", JSONObject().apply {
                    sortedPrefs.forEach { (key, value) ->
                        put(key.name, if (value is Set<*>) JSONArray(value.toList()) else value)
                    }
                })
                // Exact stored types, so a restore rebuilds each setting with the right type.
                put("preferenceTypes", JSONObject().apply {
                    sortedPrefs.forEach { (key, value) -> put(key.name, typeNameOf(value)) }
                })
            }
            output.bufferedWriter(Charsets.UTF_8).use { it.write(root.toString(2)) }
            ExportSummary(routines.size, tasks.size, prefs.size, completions.size, dayLogs.size)
        }

    private fun typeNameOf(value: Any): String = when (value) {
        is Boolean -> "boolean"
        is Int -> "int"
        is Long -> "long"
        is Float -> "float"
        is Double -> "double"
        is Set<*> -> "stringSet"
        else -> "string"
    }

    private fun RoutineEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("description", description)
        put("category", category)
        put("startTimeMinutes", startTimeMinutes)
        put("daysMask", daysMask)
        put("xpReward", xpReward)
        put("isEnabled", isEnabled)
        put("isSampleData", isSampleData)
    }

    private fun TaskEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("description", description)
        put("routineId", routineId ?: JSONObject.NULL)
        put("category", category)
        put("priority", priority)
        put("recurrence", recurrence)
        put("scheduledTimeMinutes", scheduledTimeMinutes ?: JSONObject.NULL)
        put("estimatedMinutes", estimatedMinutes)
        put("sortOrder", sortOrder)
        put("xpReward", xpReward)
        put("isFixedCommitment", isFixedCommitment)
        put("isCompletedToday", isCompletedToday)
        put("completedAtMillis", completedAtMillis ?: JSONObject.NULL)
        put("locationOrNote", locationOrNote)
        put("reminderEnabled", reminderEnabled)
        put("isSampleData", isSampleData)
        put("isArchived", isArchived)
        put("anchorEpochDay", anchorEpochDay ?: JSONObject.NULL)
    }

    private fun TaskCompletionEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("taskId", taskId)
        put("routineId", routineId ?: JSONObject.NULL)
        put("titleSnapshot", titleSnapshot)
        put("epochDay", epochDay)
        put("completedAtMillis", completedAtMillis)
        put("xpAwarded", xpAwarded)
        put("routineBonusXp", routineBonusXp)
        put("status", status)
        put("isSampleData", isSampleData)
    }

    private fun DayLogEntity.toJson() = JSONObject().apply {
        put("epochDay", epochDay)
        put("xpEarned", xpEarned)
        put("xpGoal", xpGoal)
        put("goalMet", goalMet)
        put("itemsCompleted", itemsCompleted)
        put("itemsPlanned", itemsPlanned)
        put("closedAtMillis", closedAtMillis)
    }

    private fun DayAdjustmentEntity.toJson() = JSONObject().apply {
        put("epochDay", epochDay)
        put("taskId", taskId)
        put("startOverrideMinutes", startOverrideMinutes ?: JSONObject.NULL)
        put("durationOverrideMinutes", durationOverrideMinutes ?: JSONObject.NULL)
        put("pausedAtMillis", pausedAtMillis ?: JSONObject.NULL)
    }

    private fun DailyPriorityEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("epochDay", epochDay)
        put("title", title)
        put("taskId", taskId ?: JSONObject.NULL)
        put("sortOrder", sortOrder)
        put("isDone", isDone)
        put("createdAtMillis", createdAtMillis)
    }

    companion object {
        const val FORMAT_NAME = "life-backup"
        const val FORMAT_VERSION = 3
    }
}
