package com.example.data.local

import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.RoutineCategory
import com.example.domain.model.RoutineSchedule
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskRecurrence

fun RoutineEntity.toDomain(): LifeRoutine = LifeRoutine(
    id = id,
    name = name,
    description = description,
    category = RoutineCategory.fromName(category),
    startTimeMinutes = startTimeMinutes,
    daysMask = daysMask,
    xpReward = xpReward,
    isEnabled = isEnabled,
    isSampleData = isSampleData
)

fun LifeRoutine.toEntity(): RoutineEntity = RoutineEntity(
    id = id,
    name = name,
    description = description,
    category = category.name,
    startTimeMinutes = startTimeMinutes,
    daysMask = daysMask,
    xpReward = xpReward,
    isEnabled = isEnabled,
    isSampleData = isSampleData
)

fun TaskEntity.toDomain(): LifeTask = LifeTask(
    id = id,
    title = title,
    description = description,
    routineId = routineId,
    category = TaskCategory.fromName(category),
    priority = TaskPriority.fromName(priority),
    recurrence = TaskRecurrence.fromName(recurrence),
    scheduledTimeMinutes = scheduledTimeMinutes,
    estimatedMinutes = estimatedMinutes,
    sortOrder = sortOrder,
    xpReward = xpReward,
    isFixedCommitment = isFixedCommitment,
    isCompletedToday = isCompletedToday,
    completedAtMillis = completedAtMillis,
    locationOrNote = locationOrNote,
    reminderEnabled = reminderEnabled,
    isSampleData = isSampleData
)

fun LifeTask.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    description = description,
    routineId = routineId,
    category = category.name,
    priority = priority.name,
    recurrence = recurrence.name,
    scheduledTimeMinutes = scheduledTimeMinutes,
    estimatedMinutes = estimatedMinutes,
    sortOrder = sortOrder,
    xpReward = xpReward,
    isFixedCommitment = isFixedCommitment,
    isCompletedToday = isCompletedToday,
    completedAtMillis = completedAtMillis,
    locationOrNote = locationOrNote,
    reminderEnabled = reminderEnabled,
    isSampleData = isSampleData
)

fun RoutineWithTasks.toDomain(): RoutineSchedule = RoutineSchedule(
    routine = routine.toDomain(),
    steps = tasks.map { it.toDomain() }
)
