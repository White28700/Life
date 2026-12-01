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
    @Query("SELECT * FROM tasks ORDER BY COALESCE(scheduledTimeMinutes, 1440) ASC, sortOrder ASC, id ASC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE routineId IS NULL ORDER BY isCompletedToday ASC, COALESCE(scheduledTimeMinutes, 1440) ASC, id ASC")
    fun observeStandaloneTasks(): Flow<List<TaskEntity>>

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
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY startTimeMinutes ASC, id ASC")
    fun observeAllRoutines(): Flow<List<RoutineEntity>>

    @Transaction
    @Query("SELECT * FROM routines ORDER BY startTimeMinutes ASC, id ASC")
    fun observeRoutinesWithTasks(): Flow<List<RoutineWithTasks>>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutineById(id: Long): RoutineEntity?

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
