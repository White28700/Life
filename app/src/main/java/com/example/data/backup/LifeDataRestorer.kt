package com.example.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.room.withTransaction
import com.example.data.local.DailyPriorityEntity
import com.example.data.local.DayAdjustmentEntity
import com.example.data.local.DayLogEntity
import com.example.data.local.LifeDatabase
import com.example.data.local.RoutineEntity
import com.example.data.local.TaskCompletionEntity
import com.example.data.local.TaskEntity
import com.example.domain.scheduling.WeekdaySchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream

/**
 * Reads a file written by [LifeDataExporter] back into the app, e.g. after moving to a new phone.
 *
 * Deliberately conservative: it only runs when this install holds no personal data yet, so it
 * can never overwrite or mix into anything the user created here. Sample/demo rows are cleared
 * first. Database rows get new ids; every reference (routine steps, completion history, weekday
 * settings) is remapped to them. Nothing is written unless the whole file parses.
 */
class LifeDataRestorer(
    private val database: LifeDatabase,
    private val preferencesStore: DataStore<Preferences>
) {
    sealed class Result {
        data class Restored(
            val routineCount: Int,
            val taskCount: Int,
            val completionCount: Int,
            val settingCount: Int
        ) : Result()
        data object RefusedHasPersonalData : Result()
        data class InvalidFile(val reason: String) : Result()
    }

    suspend fun restoreFrom(input: InputStream): Result = withContext(Dispatchers.IO) {
        val root = try {
            JSONObject(input.bufferedReader(Charsets.UTF_8).use { it.readText() })
        } catch (e: Exception) {
            return@withContext Result.InvalidFile("Not a readable JSON file")
        }
        if (root.optString("format") != LifeDataExporter.FORMAT_NAME) {
            return@withContext Result.InvalidFile("Not a Life backup file")
        }
        if (root.optInt("formatVersion", 0) > LifeDataExporter.FORMAT_VERSION) {
            return@withContext Result.InvalidFile("Backup is from a newer version of Life")
        }

        val parsed = try {
            Parsed(
                routines = root.optJSONArray("routines").objects().map { it.toRoutine() },
                tasks = root.optJSONArray("tasks").objects().map { it.toTask() },
                completions = root.optJSONArray("completions").objects().map { it.toCompletion() },
                dayLogs = root.optJSONArray("dayLogs").objects().map { it.toDayLog() },
                adjustments = root.optJSONArray("dayAdjustments").objects().map { it.toAdjustment() },
                priorities = root.optJSONArray("dailyPriorities").objects().map { it.toPriority() },
                preferences = root.optJSONObject("preferences") ?: JSONObject(),
                preferenceTypes = root.optJSONObject("preferenceTypes")
            )
        } catch (e: Exception) {
            return@withContext Result.InvalidFile("Backup is damaged: ${e.message}")
        }

        if (hasPersonalData()) return@withContext Result.RefusedHasPersonalData

        val routineIdMap = HashMap<Long, Long>()
        val taskIdMap = HashMap<Long, Long>()
        database.withTransaction {
            database.taskDao().deleteSampleTasks()
            database.routineDao().deleteSampleRoutines()
            parsed.routines.forEach { routine ->
                routineIdMap[routine.id] = database.routineDao().insertRoutine(routine.copy(id = 0L))
            }
            parsed.tasks.forEach { task ->
                val newRoutineId = task.routineId?.let { routineIdMap[it] }
                if (task.routineId != null && newRoutineId == null) return@forEach // orphan step
                taskIdMap[task.id] = database.taskDao().insertTask(task.copy(id = 0L, routineId = newRoutineId))
            }
            parsed.completions.forEach { c ->
                database.completionDao().insert(
                    c.copy(
                        id = 0L,
                        // 0 marks history of a task that no longer exists; real ids start at 1.
                        taskId = taskIdMap[c.taskId] ?: 0L,
                        routineId = c.routineId?.let { routineIdMap[it] }
                    )
                )
            }
            parsed.dayLogs.forEach { database.dayLogDao().insertIfAbsent(it) }
            database.dayAdjustmentDao().upsertAll(
                parsed.adjustments.mapNotNull { a -> taskIdMap[a.taskId]?.let { a.copy(taskId = it) } }
            )
            parsed.priorities.forEach { p ->
                database.dailyPriorityDao().insert(p.copy(id = 0L, taskId = p.taskId?.let { taskIdMap[it] }))
            }
        }

        val settingCount = restorePreferences(parsed.preferences, parsed.preferenceTypes, taskIdMap)
        Result.Restored(routineIdMap.size, taskIdMap.size, parsed.completions.size, settingCount)
    }

    private suspend fun hasPersonalData(): Boolean =
        database.routineDao().getAllRoutinesOnce().any { !it.isSampleData } ||
            database.taskDao().getAllTasksOnce().any { !it.isSampleData } ||
            database.completionDao().all().any { !it.isSampleData }

    private suspend fun restorePreferences(
        values: JSONObject,
        types: JSONObject?,
        taskIdMap: Map<Long, Long>
    ): Int {
        var count = 0
        preferencesStore.edit { prefs ->
            values.keys().forEach { name ->
                val raw = values.get(name)
                if (raw == JSONObject.NULL) return@forEach
                val type = types?.optString(name)?.takeIf { it.isNotEmpty() } ?: guessType(raw)
                when (type) {
                    "boolean" -> prefs[booleanPreferencesKey(name)] = values.getBoolean(name)
                    "int" -> prefs[intPreferencesKey(name)] = values.getInt(name)
                    "long" -> prefs[longPreferencesKey(name)] = values.getLong(name)
                    "float" -> prefs[floatPreferencesKey(name)] = values.getDouble(name).toFloat()
                    "double" -> prefs[doublePreferencesKey(name)] = values.getDouble(name)
                    "stringSet" -> prefs[stringSetPreferencesKey(name)] =
                        (raw as JSONArray).let { arr -> (0 until arr.length()).map { arr.getString(it) }.toSet() }
                    else -> prefs[stringPreferencesKey(name)] =
                        if (name == TASK_WEEKDAYS_KEY) remapTaskDays(values.getString(name), taskIdMap)
                        else values.getString(name)
                }
                count++
            }
        }
        return count
    }

    private fun remapTaskDays(raw: String, taskIdMap: Map<Long, Long>): String =
        WeekdaySchedule.encodeTaskDaysMap(
            WeekdaySchedule.decodeTaskDaysMap(raw)
                .mapNotNull { (oldId, mask) -> taskIdMap[oldId]?.let { it to mask } }
                .toMap()
        )

    /** For version-1 backups, which didn't record types. All their numeric settings were ints. */
    private fun guessType(raw: Any): String = when (raw) {
        is Boolean -> "boolean"
        is Int -> "int"
        is Long -> if (raw in Int.MIN_VALUE..Int.MAX_VALUE) "int" else "long"
        is Number -> "double"
        is JSONArray -> "stringSet"
        else -> "string"
    }

    private class Parsed(
        val routines: List<RoutineEntity>,
        val tasks: List<TaskEntity>,
        val completions: List<TaskCompletionEntity>,
        val dayLogs: List<DayLogEntity>,
        val adjustments: List<DayAdjustmentEntity>,
        val priorities: List<DailyPriorityEntity>,
        val preferences: JSONObject,
        val preferenceTypes: JSONObject?
    )

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.optLongOrNull(name: String): Long? =
        if (isNull(name)) null else getLong(name)

    private fun JSONObject.optIntOrNull(name: String): Int? =
        if (isNull(name)) null else getInt(name)

    private fun JSONObject.toRoutine() = RoutineEntity(
        id = getLong("id"),
        name = getString("name"),
        description = optString("description", ""),
        category = getString("category"),
        startTimeMinutes = getInt("startTimeMinutes"),
        daysMask = getInt("daysMask"),
        xpReward = getInt("xpReward"),
        isEnabled = getBoolean("isEnabled"),
        isSampleData = optBoolean("isSampleData", false)
    )

    private fun JSONObject.toTask() = TaskEntity(
        id = getLong("id"),
        title = getString("title"),
        description = optString("description", ""),
        routineId = optLongOrNull("routineId"),
        category = getString("category"),
        priority = getString("priority"),
        recurrence = getString("recurrence"),
        scheduledTimeMinutes = optIntOrNull("scheduledTimeMinutes"),
        estimatedMinutes = getInt("estimatedMinutes"),
        sortOrder = optInt("sortOrder", 0),
        xpReward = getInt("xpReward"),
        isFixedCommitment = optBoolean("isFixedCommitment", false),
        isCompletedToday = optBoolean("isCompletedToday", false),
        completedAtMillis = optLongOrNull("completedAtMillis"),
        locationOrNote = optString("locationOrNote", ""),
        reminderEnabled = optBoolean("reminderEnabled", false),
        isSampleData = optBoolean("isSampleData", false),
        isArchived = optBoolean("isArchived", false),
        anchorEpochDay = if (has("anchorEpochDay")) optLongOrNull("anchorEpochDay") else null
    )

    private fun JSONObject.toCompletion() = TaskCompletionEntity(
        id = getLong("id"),
        taskId = getLong("taskId"),
        routineId = optLongOrNull("routineId"),
        titleSnapshot = getString("titleSnapshot"),
        epochDay = getLong("epochDay"),
        completedAtMillis = getLong("completedAtMillis"),
        xpAwarded = getInt("xpAwarded"),
        routineBonusXp = optInt("routineBonusXp", 0),
        status = optString("status", "DONE"),
        isSampleData = optBoolean("isSampleData", false)
    )

    private fun JSONObject.toDayLog() = DayLogEntity(
        epochDay = getLong("epochDay"),
        xpEarned = getInt("xpEarned"),
        xpGoal = getInt("xpGoal"),
        goalMet = getBoolean("goalMet"),
        itemsCompleted = getInt("itemsCompleted"),
        itemsPlanned = getInt("itemsPlanned"),
        closedAtMillis = getLong("closedAtMillis")
    )

    private fun JSONObject.toAdjustment() = DayAdjustmentEntity(
        epochDay = getLong("epochDay"),
        taskId = getLong("taskId"),
        startOverrideMinutes = optIntOrNull("startOverrideMinutes"),
        durationOverrideMinutes = optIntOrNull("durationOverrideMinutes"),
        pausedAtMillis = optLongOrNull("pausedAtMillis")
    )

    private fun JSONObject.toPriority() = DailyPriorityEntity(
        id = getLong("id"),
        epochDay = getLong("epochDay"),
        title = getString("title"),
        taskId = optLongOrNull("taskId"),
        sortOrder = optInt("sortOrder", 0),
        isDone = optBoolean("isDone", false),
        createdAtMillis = optLong("createdAtMillis", 0L)
    )

    private companion object {
        const val TASK_WEEKDAYS_KEY = "task_weekdays_map"
    }
}
