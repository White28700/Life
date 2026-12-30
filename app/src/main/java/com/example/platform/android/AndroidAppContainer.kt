package com.example.platform.android

import android.content.Context
import com.example.data.backup.LifeDataExporter
import com.example.data.backup.LifeDataRestorer
import com.example.data.local.LifeDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.local.lifeDataStore
import com.example.data.repository.RoomDayPlanRepository
import com.example.data.repository.RoomHistoryRepository
import com.example.data.repository.RoomRoutineRepository
import com.example.data.repository.RoomTaskRepository
import com.example.domain.LifeDomainCoordinator
import com.example.domain.platform.AppRestrictionGateway
import com.example.domain.platform.ClockProvider
import com.example.domain.platform.NotificationGateway
import com.example.domain.platform.WeatherGateway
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
    val weatherGateway: WeatherGateway = AndroidWeatherService(appContext, clockProvider)

    val taskRepository: TaskRepository = RoomTaskRepository(database.taskDao())
    val routineRepository: RoutineRepository = RoomRoutineRepository(database.routineDao())
    val userPreferencesRepository: UserPreferencesRepository = UserPreferencesStore(appContext)

    val dataExporter: LifeDataExporter = LifeDataExporter(database, appContext.lifeDataStore)
    val dataRestorer: LifeDataRestorer = LifeDataRestorer(database, appContext.lifeDataStore)

    val coordinator: LifeDomainCoordinator = LifeDomainCoordinator(
        taskRepository = taskRepository,
        routineRepository = routineRepository,
        preferencesRepository = userPreferencesRepository,
        clockProvider = clockProvider,
        historyRepository = RoomHistoryRepository(database.completionDao(), database.dayLogDao()),
        dayPlanRepository = RoomDayPlanRepository(
            database.dayAdjustmentDao(), database.dailyPriorityDao(), database.completionDao()
        )
    )
}
