package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit, additive schema migrations for [LifeDatabase].
 *
 * Version history:
 * - 1: routines, tasks (original AI Studio schema; app/schemas/.../1.json).
 * - 2: + tasks.isArchived, tasks.anchorEpochDay, + task_completions (history), + day_logs.
 * - 3: + day_adjustments (today-only time changes), + daily_priorities.
 *
 * Add each new Migration(n, n + 1) here and to [ALL]. Migrations may only ADD tables or
 * columns (with defaults that reproduce current behavior) and backfill them from existing data.
 * SQL must match the exported schema JSON for the target version exactly.
 */
object LifeMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `anchorEpochDay` INTEGER")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `task_completions` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `taskId` INTEGER NOT NULL, " +
                    "`routineId` INTEGER, `titleSnapshot` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                    "`completedAtMillis` INTEGER NOT NULL, `xpAwarded` INTEGER NOT NULL, " +
                    "`routineBonusXp` INTEGER NOT NULL DEFAULT 0, `status` TEXT NOT NULL DEFAULT 'DONE', " +
                    "`isSampleData` INTEGER NOT NULL DEFAULT 0)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_completions_epochDay` ON `task_completions` (`epochDay`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_task_completions_taskId_epochDay` " +
                    "ON `task_completions` (`taskId`, `epochDay`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `day_logs` (`epochDay` INTEGER NOT NULL, `xpEarned` INTEGER NOT NULL, " +
                    "`xpGoal` INTEGER NOT NULL, `goalMet` INTEGER NOT NULL, `itemsCompleted` INTEGER NOT NULL, " +
                    "`itemsPlanned` INTEGER NOT NULL, `closedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`epochDay`))"
            )

            // Backfill: items already checked off become history rows on the (local) day they were
            // completed, so un-checking them later removes exactly the XP they earned.
            db.execSQL(
                "INSERT INTO `task_completions` " +
                    "(`taskId`, `routineId`, `titleSnapshot`, `epochDay`, `completedAtMillis`, `xpAwarded`, `isSampleData`) " +
                    "SELECT `id`, `routineId`, `title`, " +
                    "CAST(julianday(`completedAtMillis` / 1000, 'unixepoch', 'localtime') - 2440587.5 AS INTEGER), " +
                    "`completedAtMillis`, `xpReward`, `isSampleData` " +
                    "FROM `tasks` WHERE `isCompletedToday` = 1 AND `completedAtMillis` IS NOT NULL"
            )
        }
    }

    /** v3: today-only time adjustments and daily priorities. Two new tables; nothing else changes. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `day_adjustments` (" +
                    "`epochDay` INTEGER NOT NULL, `taskId` INTEGER NOT NULL, " +
                    "`startOverrideMinutes` INTEGER, `durationOverrideMinutes` INTEGER, " +
                    "`pausedAtMillis` INTEGER, PRIMARY KEY(`epochDay`, `taskId`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `daily_priorities` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                    "`title` TEXT NOT NULL, `taskId` INTEGER, `sortOrder` INTEGER NOT NULL, " +
                    "`isDone` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_daily_priorities_epochDay` ON `daily_priorities` (`epochDay`)"
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
