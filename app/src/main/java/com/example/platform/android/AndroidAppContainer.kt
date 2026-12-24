package com.example.platform.android

import android.content.Context
import com.example.data.local.LifeDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.repository.RoomRoutineRepository
import com.example.data.repository.RoomTaskRepository
import com.example.domain.LifeDomainCoordinator
import com.example.domain.platform.AppRestrictionGateway
import com.example.domain.platform.ClockProvider
import com.example.domain.platform.NotificationGateway
import com.example.domain.repository.RoutineRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserPreferencesRepository

/**
 * Central Android dependency container wiring Room, DataStore, and Android platform gateways
 * into the platform-independent LifeDomainCoordinator.
 */
class AndroidAppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: LifeDatabase = LifeDatabase.getInstance(appContext)

    val clockProvider: ClockProvider = AndroidClockProvider()
    val notificationGateway: NotificationGateway = AndroidNotificationGateway(appContext)
    val appRestrictionGateway: AppRestrictionGateway = AndroidAppRestrictionGateway(appContext)

    val taskRepository: TaskRepository = RoomTaskRepository(database.taskDao())
    val routineRepository: RoutineRepository = RoomRoutineRepository(database.routineDao())
    val userPreferencesRepository: UserPreferencesRepository = UserPreferencesStore(appContext)

    val coordinator: LifeDomainCoordinator = LifeDomainCoordinator(
        taskRepository = taskRepository,
        routineRepository = routineRepository,
        preferencesRepository = userPreferencesRepository,
        clockProvider = clockProvider
    )
}
