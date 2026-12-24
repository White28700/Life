package com.example.data.repository

import com.example.data.local.RoutineDao
import com.example.data.local.TaskDao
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
