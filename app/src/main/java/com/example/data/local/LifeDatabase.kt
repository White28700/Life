package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Life's local database.
 *
 * DATA SAFETY RULES — read before changing anything here:
 * - Never add fallbackToDestructiveMigration(). A missing migration must crash loudly,
 *   never silently delete the user's routines and tasks.
 * - Every version bump needs an explicit Migration in [LifeMigrations.ALL] that only adds
 *   (ALTER TABLE ... ADD COLUMN / CREATE TABLE). Never drop or rebuild a table that holds user data.
 * - Exported schemas live in app/schemas/. Commit them; they are how migrations get verified.
 * - Before any upgrade runs, [DatabaseSafety] copies the existing database file to a backup.
 */
@Database(
    entities = [
        RoutineEntity::class,
        TaskEntity::class,
        TaskCompletionEntity::class,
        DayLogEntity::class,
        DayAdjustmentEntity::class,
        DailyPriorityEntity::class
    ],
    version = LifeDatabase.VERSION,
    exportSchema = true
)
abstract class LifeDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun routineDao(): RoutineDao
    abstract fun completionDao(): CompletionDao
    abstract fun dayAdjustmentDao(): DayAdjustmentDao
    abstract fun dailyPriorityDao(): DailyPriorityDao
    abstract fun dayLogDao(): DayLogDao

    companion object {
        const val VERSION = 3
        const val DATABASE_NAME = "life_app_database.db"

        @Volatile
        private var INSTANCE: LifeDatabase? = null

        fun getInstance(context: Context): LifeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    DatabaseSafety.backupBeforeUpgradeIfNeeded(appContext, DATABASE_NAME, VERSION)
                    Room.databaseBuilder(appContext, LifeDatabase::class.java, DATABASE_NAME)
                        .addMigrations(*LifeMigrations.ALL)
                        .build()
                        .also { INSTANCE = it }
                }
            }
        }
    }
}
