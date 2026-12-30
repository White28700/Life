package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE isArchived = 0 ORDER BY COALESCE(scheduledTimeMinutes, 1440) ASC, sortOrder ASC, id ASC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE routineId IS NULL AND isArchived = 0 ORDER BY isCompletedToday ASC, COALESCE(scheduledTimeMinutes, 1440) ASC, id ASC")
    fun observeStandaloneTasks(): Flow<List<TaskEntity>>

    /** Day rollover: completed one-time tasks are kept for history but hidden from daily lists. */
    @Query("UPDATE tasks SET isArchived = 1 WHERE recurrence = 'ONCE' AND routineId IS NULL AND isCompletedToday = 1 AND isArchived = 0")
    suspend fun archiveCompletedOneTimeTasks(): Int

    @Query("UPDATE tasks SET anchorEpochDay = :epochDay WHERE anchorEpochDay IS NULL AND recurrence IN ('MONTHLY', 'ONCE')")
    suspend fun anchorUnanchoredTasks(epochDay: Long): Int

    @Query("SELECT * FROM tasks WHERE routineId = :routineId ORDER BY sortOrder ASC, id ASC")
    fun observeTasksForRoutine(routineId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE routineId = :routineId ORDER BY sortOrder ASC, id ASC")
    suspend fun getTasksForRoutineOnce(routineId: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks WHERE isSampleData = 1")
    suspend fun deleteSampleTasks()

    @Query("UPDATE tasks SET isCompletedToday = :completed, completedAtMillis = :completedAt WHERE id = :id")
    suspend fun setTaskCompleted(id: Long, completed: Boolean, completedAt: Long?)

    @Query("UPDATE tasks SET isCompletedToday = 0, completedAtMillis = NULL")
    suspend fun resetAllDailyCompletions()

    @Query("UPDATE tasks SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateTaskOrder(id: Long, sortOrder: Int)

    @Query("UPDATE tasks SET scheduledTimeMinutes = :newTimeMinutes WHERE id = :id")
    suspend fun updateTaskScheduledTime(id: Long, newTimeMinutes: Int)

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun countTasks(): Int
}

@Dao
interface CompletionDao {
    @Insert
    suspend fun insert(completion: TaskCompletionEntity): Long

    @Query("SELECT * FROM task_completions WHERE taskId = :taskId AND epochDay = :epochDay AND status = 'DONE' ORDER BY completedAtMillis DESC, id DESC LIMIT 1")
    suspend fun latestForTaskOnDay(taskId: Long, epochDay: Long): TaskCompletionEntity?

    @Query("SELECT * FROM task_completions WHERE routineId = :routineId AND epochDay = :epochDay AND routineBonusXp > 0 LIMIT 1")
    suspend fun routineBonusRowOnDay(routineId: Long, epochDay: Long): TaskCompletionEntity?

    @Query("UPDATE task_completions SET routineBonusXp = :bonus WHERE id = :id")
    suspend fun setRoutineBonus(id: Long, bonus: Int)

    @Query("DELETE FROM task_completions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM task_completions WHERE epochDay = :epochDay ORDER BY completedAtMillis ASC")
    suspend fun forDay(epochDay: Long): List<TaskCompletionEntity>

    @Query("SELECT * FROM task_completions ORDER BY epochDay ASC, completedAtMillis ASC")
    suspend fun all(): List<TaskCompletionEntity>

    @Query("SELECT COUNT(*) FROM task_completions WHERE isSampleData = 0")
    fun observePersonalCompletionCount(): Flow<Int>

    @Query("SELECT * FROM task_completions WHERE taskId = :taskId AND epochDay = :epochDay AND status = :status ORDER BY id DESC LIMIT 1")
    suspend fun latestWithStatus(taskId: Long, epochDay: Long, status: String): TaskCompletionEntity?

    @Query("SELECT * FROM task_completions WHERE epochDay = :epochDay ORDER BY completedAtMillis ASC")
    fun observeForDay(epochDay: Long): Flow<List<TaskCompletionEntity>>
}

@Dao
interface DayLogDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(log: DayLogEntity): Long

    @Query("SELECT * FROM day_logs WHERE epochDay = :epochDay")
    suspend fun get(epochDay: Long): DayLogEntity?

    @Query("SELECT * FROM day_logs ORDER BY epochDay ASC")
    suspend fun all(): List<DayLogEntity>

    @Query("SELECT * FROM day_logs ORDER BY epochDay DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DayLogEntity>>
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY startTimeMinutes ASC, id ASC")
    fun observeAllRoutines(): Flow<List<RoutineEntity>>

    @Transaction
    @Query("SELECT * FROM routines ORDER BY startTimeMinutes ASC, id ASC")
    fun observeRoutinesWithTasks(): Flow<List<RoutineWithTasks>>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutineById(id: Long): RoutineEntity?

    @Query("SELECT * FROM routines ORDER BY id ASC")
    suspend fun getAllRoutinesOnce(): List<RoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: RoutineEntity): Long

    @Update
    suspend fun updateRoutine(routine: RoutineEntity)

    @Delete
    suspend fun deleteRoutine(routine: RoutineEntity)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutineById(id: Long)

    @Query("DELETE FROM routines WHERE isSampleData = 1")
    suspend fun deleteSampleRoutines()

    @Query("SELECT COUNT(*) FROM routines")
    suspend fun countRoutines(): Int
}

@Dao
interface DayAdjustmentDao {
    @Query("SELECT * FROM day_adjustments WHERE epochDay = :epochDay")
    fun observeForDay(epochDay: Long): Flow<List<DayAdjustmentEntity>>

    @Query("SELECT * FROM day_adjustments WHERE epochDay = :epochDay")
    suspend fun forDay(epochDay: Long): List<DayAdjustmentEntity>

    @Query("SELECT * FROM day_adjustments WHERE epochDay = :epochDay AND taskId = :taskId")
    suspend fun get(epochDay: Long, taskId: Long): DayAdjustmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(adjustment: DayAdjustmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(adjustments: List<DayAdjustmentEntity>)

    @Query("SELECT * FROM day_adjustments ORDER BY epochDay ASC, taskId ASC")
    suspend fun all(): List<DayAdjustmentEntity>
}

@Dao
interface DailyPriorityDao {
    @Query("SELECT * FROM daily_priorities WHERE epochDay = :epochDay ORDER BY sortOrder ASC, id ASC")
    fun observeForDay(epochDay: Long): Flow<List<DailyPriorityEntity>>

    @Query("SELECT * FROM daily_priorities WHERE epochDay = :epochDay ORDER BY sortOrder ASC, id ASC")
    suspend fun forDay(epochDay: Long): List<DailyPriorityEntity>

    @Query("SELECT * FROM daily_priorities WHERE id = :id")
    suspend fun get(id: Long): DailyPriorityEntity?

    @Insert
    suspend fun insert(priority: DailyPriorityEntity): Long

    @Update
    suspend fun update(priority: DailyPriorityEntity)

    @Query("DELETE FROM daily_priorities WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM daily_priorities ORDER BY epochDay ASC, sortOrder ASC")
    suspend fun all(): List<DailyPriorityEntity>
}
