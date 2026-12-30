package com.example.data.repository

import com.example.data.local.CompletionDao
import com.example.data.local.DailyPriorityDao
import com.example.data.local.DayAdjustmentDao
import com.example.data.local.DayLogDao
import com.example.data.local.RoutineDao
import com.example.data.local.TaskDao
import com.example.domain.model.CompletionRecord
import com.example.domain.model.DailyPriority
import com.example.domain.model.DayAdjustment
import com.example.domain.model.DayLogRecord
import com.example.domain.repository.DayPlanRepository
import com.example.domain.repository.HistoryRepository
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.RoutineSchedule
import com.example.domain.repository.RoutineRepository
import com.example.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomTaskRepository(
    private val taskDao: TaskDao
) : TaskRepository {

    override val allTasks: Flow<List<LifeTask>> =
        taskDao.observeAllTasks().map { list -> list.map { it.toDomain() } }

    override val standaloneTasks: Flow<List<LifeTask>> =
        taskDao.observeStandaloneTasks().map { list -> list.map { it.toDomain() } }

    override suspend fun getTaskById(id: Long): LifeTask? =
        taskDao.getTaskById(id)?.toDomain()

    override suspend fun getTasksForRoutineOnce(routineId: Long): List<LifeTask> =
        taskDao.getTasksForRoutineOnce(routineId).map { it.toDomain() }

    override suspend fun getAllTasksOnce(): List<LifeTask> =
        taskDao.getAllTasksOnce().map { it.toDomain() }

    override suspend fun insertTask(task: LifeTask): Long =
        taskDao.insertTask(task.toEntity())

    override suspend fun insertTasks(tasks: List<LifeTask>) =
        taskDao.insertTasks(tasks.map { it.toEntity() })

    override suspend fun updateTask(task: LifeTask) =
        taskDao.updateTask(task.toEntity())

    override suspend fun deleteTask(taskId: Long) =
        taskDao.deleteTaskById(taskId)

    override suspend fun deleteSampleTasks() =
        taskDao.deleteSampleTasks()

    override suspend fun setTaskCompleted(id: Long, completed: Boolean, completedAtMillis: Long?) =
        taskDao.setTaskCompleted(id, completed, completedAtMillis)

    override suspend fun resetAllDailyCompletions() =
        taskDao.resetAllDailyCompletions()

    override suspend fun updateTaskOrder(id: Long, sortOrder: Int) =
        taskDao.updateTaskOrder(id, sortOrder)

    override suspend fun updateTaskScheduledTime(id: Long, newTimeMinutes: Int) =
        taskDao.updateTaskScheduledTime(id, newTimeMinutes)

    override suspend fun countTasks(): Int =
        taskDao.countTasks()

    override suspend fun archiveCompletedOneTimeTasks(): Int =
        taskDao.archiveCompletedOneTimeTasks()

    override suspend fun anchorUnanchoredTasks(epochDay: Long): Int =
        taskDao.anchorUnanchoredTasks(epochDay)
}

class RoomHistoryRepository(
    private val completionDao: CompletionDao,
    private val dayLogDao: DayLogDao
) : HistoryRepository {

    override suspend fun recordCompletion(record: CompletionRecord): Long =
        completionDao.insert(record.toEntity())

    override suspend fun latestCompletion(taskId: Long, epochDay: Long): CompletionRecord? =
        completionDao.latestForTaskOnDay(taskId, epochDay)?.toDomain()

    override suspend fun routineBonusCompletion(routineId: Long, epochDay: Long): CompletionRecord? =
        completionDao.routineBonusRowOnDay(routineId, epochDay)?.toDomain()

    override suspend fun setRoutineBonus(completionId: Long, bonusXp: Int) =
        completionDao.setRoutineBonus(completionId, bonusXp)

    override suspend fun deleteCompletion(completionId: Long) =
        completionDao.deleteById(completionId)

    override suspend fun completionsForDay(epochDay: Long): List<CompletionRecord> =
        completionDao.forDay(epochDay).map { it.toDomain() }

    override suspend fun dayLog(epochDay: Long): DayLogRecord? =
        dayLogDao.get(epochDay)?.toDomain()

    override suspend fun insertDayLogIfAbsent(log: DayLogRecord) {
        dayLogDao.insertIfAbsent(log.toEntity())
    }
}

class RoomRoutineRepository(
    private val routineDao: RoutineDao
) : RoutineRepository {

    override val routineSchedules: Flow<List<RoutineSchedule>> =
        routineDao.observeRoutinesWithTasks().map { list -> list.map { it.toDomain() } }

    override suspend fun getRoutineById(id: Long): LifeRoutine? =
        routineDao.getRoutineById(id)?.toDomain()

    override suspend fun insertRoutine(routine: LifeRoutine): Long =
        routineDao.insertRoutine(routine.toEntity())

    override suspend fun updateRoutine(routine: LifeRoutine) =
        routineDao.updateRoutine(routine.toEntity())

    override suspend fun deleteRoutine(routineId: Long) =
        routineDao.deleteRoutineById(routineId)

    override suspend fun deleteSampleRoutines() =
        routineDao.deleteSampleRoutines()

    override suspend fun countRoutines(): Int =
        routineDao.countRoutines()
}

class RoomDayPlanRepository(
    private val adjustmentDao: DayAdjustmentDao,
    private val priorityDao: DailyPriorityDao,
    private val completionDao: CompletionDao
) : DayPlanRepository {

    override fun observeAdjustments(epochDay: Long): Flow<List<DayAdjustment>> =
        adjustmentDao.observeForDay(epochDay).map { list -> list.map { it.toDomain() } }

    override suspend fun adjustmentsForDay(epochDay: Long): List<DayAdjustment> =
        adjustmentDao.forDay(epochDay).map { it.toDomain() }

    override suspend fun adjustment(epochDay: Long, taskId: Long): DayAdjustment? =
        adjustmentDao.get(epochDay, taskId)?.toDomain()

    override suspend fun saveAdjustments(adjustments: List<DayAdjustment>) =
        adjustmentDao.upsertAll(adjustments.map { it.toEntity() })

    override fun observePriorities(epochDay: Long): Flow<List<DailyPriority>> =
        priorityDao.observeForDay(epochDay).map { list -> list.map { it.toDomain() } }

    override suspend fun prioritiesForDay(epochDay: Long): List<DailyPriority> =
        priorityDao.forDay(epochDay).map { it.toDomain() }

    override suspend fun priority(id: Long): DailyPriority? = priorityDao.get(id)?.toDomain()

    override suspend fun insertPriority(priority: DailyPriority): Long =
        priorityDao.insert(priority.toEntity())

    override suspend fun updatePriority(priority: DailyPriority) =
        priorityDao.update(priority.toEntity())

    override suspend fun deletePriority(id: Long) = priorityDao.deleteById(id)

    override fun observeCompletions(epochDay: Long): Flow<List<CompletionRecord>> =
        completionDao.observeForDay(epochDay).map { list -> list.map { it.toDomain() } }

    override suspend fun latestCompletionWithStatus(taskId: Long, epochDay: Long, status: String): CompletionRecord? =
        completionDao.latestWithStatus(taskId, epochDay, status)?.toDomain()
}
