package com.example.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import java.io.File

/**
 * Last line of defense for personal data: before Room upgrades the database to a newer
 * schema version, copy the existing database files somewhere Room never touches.
 * If a migration ever misbehaves, the pre-upgrade copy can be restored by hand.
 */
internal object DatabaseSafety {
    private const val TAG = "LifeDatabaseSafety"
    private const val BACKUP_DIR = "db_backups"
    private const val MAX_BACKUPS = 5

    fun backupBeforeUpgradeIfNeeded(context: Context, dbName: String, targetVersion: Int) {
        val dbFile = context.getDatabasePath(dbName)
        if (!dbFile.exists()) return

        val onDiskVersion = readUserVersion(dbFile)
        // Unknown version (couldn't read) is treated as "back it up" — copying is cheap, loss is not.
        if (onDiskVersion != null && onDiskVersion >= targetVersion) return

        runCatching {
            val dir = File(context.filesDir, BACKUP_DIR).apply { mkdirs() }
            val stamp = System.currentTimeMillis()
            val label = onDiskVersion?.toString() ?: "unknown"
            val base = "${dbFile.nameWithoutExtension}_v${label}_$stamp"
            dbFile.copyTo(File(dir, "$base.db"), overwrite = true)
            // WAL / shared-memory sidecars hold recent writes that may not be in the main file yet.
            listOf("-wal", "-shm").forEach { suffix ->
                val sidecar = File(dbFile.path + suffix)
                if (sidecar.exists()) sidecar.copyTo(File(dir, "$base.db$suffix"), overwrite = true)
            }
            pruneOldBackups(dir)
            Log.i(TAG, "Backed up database v$label before upgrade to v$targetVersion")
        }.onFailure { Log.e(TAG, "Pre-upgrade database backup failed", it) }
    }

    private fun readUserVersion(dbFile: File): Int? = runCatching {
        SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { it.version }
    }.getOrNull()

    private fun pruneOldBackups(dir: File) {
        val mains = dir.listFiles { f -> f.name.endsWith(".db") }?.sortedByDescending { it.lastModified() } ?: return
        mains.drop(MAX_BACKUPS).forEach { old ->
            old.delete()
            File(old.path + "-wal").delete()
            File(old.path + "-shm").delete()
        }
    }
}
