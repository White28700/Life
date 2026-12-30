package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.LifeDataExporter
import com.example.data.backup.LifeDataRestorer
import com.example.data.local.LifeDatabase
import com.example.data.local.LifeMigrations
import com.example.data.local.TaskEntity
import com.example.data.local.UserPreferencesStore
import com.example.data.repository.RoomDayPlanRepository
import com.example.data.repository.RoomHistoryRepository
import com.example.data.repository.RoomRoutineRepository
import com.example.data.repository.RoomTaskRepository
import com.example.domain.LifeDomainCoordinator
import com.example.domain.model.EpochDays
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.LocalDateInfo
import com.example.domain.model.RoutineCategory
import com.example.domain.model.TaskRecurrence
import com.example.domain.platform.ClockProvider
import com.example.domain.scheduling.CurrentItemStatus
import com.example.domain.scheduling.DailyPlanScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/** Phase 1: completion history, XP / streak correctness, day rollover, clock-aware plan, backups. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1DailyLoopTest {

    /** UTC test clock that can be moved forward. */
    private class TestClock(var millis: Long) : ClockProvider {
        override fun currentTimeMillis(): Long = millis
        override fun currentLocalDateInfo(): LocalDateInfo {
            val day = millis.floorDiv(DAY)
            val minuteOfDay = (millis.mod(DAY) / 60_000L).toInt()
            return LocalDateInfo(
                weekdayIndexMonZero = EpochDays.weekdayIndexMonZero(day),
                monthIndexZeroBased = EpochDays.civil(day).second - 1,
                dayOfMonth = EpochDays.civil(day).third,
                hourOfDay = minuteOfDay / 60,
                minuteOfHour = minuteOfDay % 60,
                epochDay = day
            )
        }
        fun at(epochDay: Long, minutes: Int) { millis = epochDay * DAY + minutes * 60_000L }
    }

    private class Session(
        val db: LifeDatabase,
        val scope: CoroutineScope,
        val dataStore: DataStore<Preferences>,
        val store: UserPreferencesStore,
        val coordinator: LifeDomainCoordinator,
        val clock: TestClock
    ) {
        suspend fun close() {
            db.close()
            scope.coroutineContext.job.cancelAndJoin()
        }
    }

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun newSession(clock: TestClock = TestClock(DAY_D * DAY + 9 * HOUR)): Session {
        val db = Room.inMemoryDatabaseBuilder(context, LifeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File(context.filesDir, "p1_${UUID.randomUUID().toString().take(8)}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
        val store = UserPreferencesStore(dataStore)
        val coordinator = LifeDomainCoordinator(
            taskRepository = RoomTaskRepository(db.taskDao()),
            routineRepository = RoomRoutineRepository(db.routineDao()),
            preferencesRepository = store,
            clockProvider = clock,
            historyRepository = RoomHistoryRepository(db.completionDao(), db.dayLogDao()),
            dayPlanRepository = RoomDayPlanRepository(db.dayAdjustmentDao(), db.dailyPriorityDao(), db.completionDao())
        )
        return Session(db, scope, dataStore, store, coordinator, clock)
    }

    private suspend fun Session.setStats(total: Int, daily: Int, goal: Int, streak: Int) {
        dataStore.edit {
            it[intPreferencesKey("total_xp")] = total
            it[intPreferencesKey("daily_xp")] = daily
            it[intPreferencesKey("daily_xp_goal")] = goal
            it[intPreferencesKey("streak_days")] = streak
        }
    }

    // --- XP & routine bonus ---

    @Test
    fun routineBonusIsPaidOnceAndTakenBackWhenAStepIsUnchecked() = runBlocking {
        val s = newSession()
        s.coordinator.runDayRolloverIfNeeded()
        s.setStats(total = 0, daily = 0, goal = 1000, streak = 0)
        val routineId = s.coordinator.insertRoutine(
            LifeRoutine(name = "Morning", category = RoutineCategory.MORNING, xpReward = 25)
        )
        val a = s.coordinator.insertTask(LifeTask(title = "Brush", routineId = routineId, xpReward = 10))
        val b = s.coordinator.insertTask(LifeTask(title = "Stretch", routineId = routineId, xpReward = 15))

        assertEquals(10, s.coordinator.toggleTaskCompletion(a))
        assertEquals(40, s.coordinator.toggleTaskCompletion(b)) // 15 + 25 routine bonus
        assertEquals(50, s.store.userPreferences.first().totalXp)

        // Unchecking the step that didn't carry the bonus still takes the bonus back.
        assertEquals(-35, s.coordinator.toggleTaskCompletion(a))
        assertEquals(15, s.store.userPreferences.first().totalXp)
        assertEquals(15, s.store.userPreferences.first().dailyXp)

        // Finishing again pays the bonus again — exactly once.
        assertEquals(35, s.coordinator.toggleTaskCompletion(a))
        val prefs = s.store.userPreferences.first()
        assertEquals(50, prefs.totalXp)
        val today = s.db.completionDao().forDay(DAY_D)
        assertEquals(2, today.size)
        assertEquals(25, today.sumOf { it.routineBonusXp })
        s.close()
    }

    @Test
    fun streakCountsOncePerDayAndIsGivenBackWhenDroppingBelowGoal() = runBlocking {
        val s = newSession()
        s.coordinator.runDayRolloverIfNeeded()
        s.setStats(total = 100, daily = 0, goal = 50, streak = 3)
        val t1 = s.coordinator.insertTask(LifeTask(title = "Gym", xpReward = 30))
        val t2 = s.coordinator.insertTask(LifeTask(title = "Read", xpReward = 30))

        s.coordinator.toggleTaskCompletion(t1)
        assertEquals(3, s.store.userPreferences.first().currentStreakDays) // 30 < 50
        s.coordinator.toggleTaskCompletion(t2)
        assertEquals(4, s.store.userPreferences.first().currentStreakDays) // 60 >= 50
        s.coordinator.toggleTaskCompletion(t1)
        assertEquals(3, s.store.userPreferences.first().currentStreakDays) // back to 30
        s.coordinator.toggleTaskCompletion(t1)
        assertEquals(4, s.store.userPreferences.first().currentStreakDays) // not 5
        assertEquals(160, s.store.userPreferences.first().totalXp)
        s.close()
    }

    // --- Day rollover ---

    @Test
    fun rolloverClosesTheDayKeepsHistoryAndBreaksStreakOnSkippedDays() = runBlocking {
        val s = newSession()
        assertFalse(s.coordinator.runDayRolloverIfNeeded()) // first run: just remembers today
        s.setStats(total = 0, daily = 0, goal = 50, streak = 2)
        val habit = s.coordinator.insertTask(LifeTask(title = "Walk", xpReward = 60))
        val errand = s.coordinator.insertTask(
            LifeTask(title = "Post letter", xpReward = 10, recurrence = TaskRecurrence.ONCE)
        )
        s.coordinator.toggleTaskCompletion(habit)
        s.coordinator.toggleTaskCompletion(errand)
        assertEquals(3, s.store.userPreferences.first().currentStreakDays)

        // Next morning
        s.clock.at(DAY_D + 1, 7 * 60)
        assertTrue(s.coordinator.runDayRolloverIfNeeded())
        assertFalse(s.coordinator.runDayRolloverIfNeeded()) // idempotent

        var prefs = s.store.userPreferences.first()
        assertEquals(0, prefs.dailyXp)
        assertEquals(70, prefs.totalXp)
        assertEquals(3, prefs.currentStreakDays) // goal was met yesterday
        val visible = s.coordinator.allTasks.first()
        assertTrue(visible.none { it.isCompletedToday })
        assertTrue(visible.none { it.title == "Post letter" }) // done one-time task: hidden...
        val stored = s.db.taskDao().getAllTasksOnce().single { it.title == "Post letter" }
        assertTrue(stored.isArchived) // ...but kept
        val log = s.db.dayLogDao().get(DAY_D)
        assertNotNull(log)
        assertTrue(log!!.goalMet)
        assertEquals(70, log.xpEarned)
        assertEquals(2, log.itemsCompleted)
        assertEquals(2, s.db.completionDao().all().size) // history survives the reset

        // Skip a whole day without opening the app: streak breaks.
        s.clock.at(DAY_D + 3, 8 * 60)
        assertTrue(s.coordinator.runDayRolloverIfNeeded())
        prefs = s.store.userPreferences.first()
        assertEquals(0, prefs.currentStreakDays)
        assertEquals(70, prefs.totalXp)
        val missed = s.db.dayLogDao().get(DAY_D + 1)
        assertNotNull(missed)
        assertFalse(missed!!.goalMet)
        s.close()
    }

    @Test
    fun firstRunAfterUpdateKeepsTodaysProgressAndClearsOnlyOldCheckmarks() = runBlocking {
        val s = newSession()
        s.setStats(total = 200, daily = 40, goal = 100, streak = 5)
        val nowMillis = s.clock.millis
        val todayTask = s.db.taskDao().insertTask(
            TaskEntity(title = "Done today", isCompletedToday = true, completedAtMillis = nowMillis - HOUR)
        )
        val oldTask = s.db.taskDao().insertTask(
            TaskEntity(title = "Done yesterday", isCompletedToday = true, completedAtMillis = nowMillis - DAY)
        )
        assertFalse(s.coordinator.runDayRolloverIfNeeded())

        assertTrue(s.db.taskDao().getTaskById(todayTask)!!.isCompletedToday)
        assertFalse(s.db.taskDao().getTaskById(oldTask)!!.isCompletedToday)
        val prefs = s.store.userPreferences.first()
        assertEquals(40, prefs.dailyXp)
        assertEquals(5, prefs.currentStreakDays)
        assertEquals(DAY_D, prefs.lastActiveEpochDay)
        s.close()
    }

    // --- Clock-aware plan & recurrence ---

    @Test
    fun currentItemFollowsTheClock() {
        val tasks = listOf(
            LifeTask(id = 1, title = "Breakfast", scheduledTimeMinutes = 8 * 60, estimatedMinutes = 30),
            LifeTask(id = 2, title = "Lunch", scheduledTimeMinutes = 12 * 60, estimatedMinutes = 30),
            LifeTask(id = 3, title = "Dinner", scheduledTimeMinutes = 18 * 60, estimatedMinutes = 30)
        )
        fun planAt(minutes: Int) = DailyPlanScheduler.buildTodaysPlan(
            emptyList(), tasks, weekdayIndexMonZero = 0, nowMinutes = minutes,
            epochDay = DAY_D, todayEpochDay = DAY_D
        )

        val lunchTime = planAt(12 * 60 + 10)
        assertEquals("Lunch", lunchTime.currentItem?.title)
        assertEquals(CurrentItemStatus.IN_PROGRESS, lunchTime.currentStatus)
        assertEquals("Dinner", lunchTime.upNextItem?.title)
        assertEquals(1, lunchTime.overdueCount)

        val afternoon = planAt(14 * 60)
        assertEquals("Dinner", afternoon.currentItem?.title)
        assertEquals(CurrentItemStatus.UPCOMING, afternoon.currentStatus)
        assertNull(afternoon.upNextItem) // Dinner is the last thing today
        assertEquals(2, afternoon.overdueCount) // breakfast and lunch

        val night = planAt(22 * 60)
        assertEquals("Breakfast", night.currentItem?.title)
        assertEquals(CurrentItemStatus.OVERDUE, night.currentStatus)

        // Without a clock (other days in the weekly view) the old behavior is kept.
        val legacy = DailyPlanScheduler.buildTodaysPlan(emptyList(), tasks, weekdayIndexMonZero = 0)
        assertEquals("Breakfast", legacy.currentItem?.title)
    }

    @Test
    fun routineInProgressStaysCurrentUntilItsStepsAreDone() {
        val routine = LifeRoutine(id = 7, name = "Morning", startTimeMinutes = 7 * 60)
        val steps = listOf(
            LifeTask(id = 1, title = "Shower", routineId = 7, estimatedMinutes = 10, sortOrder = 0, isCompletedToday = true),
            LifeTask(id = 2, title = "Dress", routineId = 7, estimatedMinutes = 10, sortOrder = 1)
        )
        val meeting = LifeTask(id = 3, title = "Meeting", scheduledTimeMinutes = 7 * 60 + 30, estimatedMinutes = 30)
        val plan = DailyPlanScheduler.buildTodaysPlan(
            listOf(com.example.domain.model.RoutineSchedule(routine, steps)), listOf(meeting),
            weekdayIndexMonZero = 0, nowMinutes = 7 * 60 + 40, epochDay = DAY_D, todayEpochDay = DAY_D
        )
        // Running late: the routine's next step stays current rather than jumping ahead.
        assertEquals("Dress", plan.currentItem?.title)
        assertEquals(CurrentItemStatus.IN_PROGRESS, plan.currentStatus)
    }

    @Test
    fun oneTimeAndMonthlyTasksAppearOnTheRightDays() {
        val once = LifeTask(id = 1, title = "Dentist", recurrence = TaskRecurrence.ONCE, anchorEpochDay = DAY_D)
        fun showsOn(task: LifeTask, day: Long, today: Long) = DailyPlanScheduler.buildTodaysPlan(
            emptyList(), listOf(task), weekdayIndexMonZero = EpochDays.weekdayIndexMonZero(day),
            epochDay = day, todayEpochDay = today
        ).totalCount == 1

        assertTrue(showsOn(once, DAY_D, DAY_D))
        assertFalse(showsOn(once, DAY_D + 1, DAY_D)) // not on tomorrow's plan
        assertTrue(showsOn(once, DAY_D + 2, DAY_D + 2)) // still not done: carried to today
        assertFalse(showsOn(once, DAY_D + 1, DAY_D + 2)) // not on past days

        // 2026-01-31 → repeats 2026-02-28 and 2026-03-31.
        val jan31 = 20484L
        assertEquals(Triple(2026, 1, 31), EpochDays.civil(jan31))
        val rent = LifeTask(id = 2, title = "Rent", recurrence = TaskRecurrence.MONTHLY, anchorEpochDay = jan31)
        assertTrue(showsOn(rent, jan31 + 28, jan31 + 28)) // Feb 28
        assertFalse(showsOn(rent, jan31 + 27, jan31 + 27))
        assertTrue(showsOn(rent, jan31 + 59, jan31 + 59)) // Mar 31
        assertFalse(showsOn(rent, jan31 + 58, jan31 + 58)) // Mar 30
    }

    // --- Database migration ---

    @Test
    fun migrationFromVersion1KeepsEveryRowAndBackfillsHistory() {
        val schema = JSONObject(File("schemas/com.example.data.local.LifeDatabase/1.json").readText())
            .getJSONObject("database")
        val dbName = "m_${UUID.randomUUID().toString().take(8)}.db"
        val file = context.getDatabasePath(dbName).apply { parentFile?.mkdirs() }
        val raw = SQLiteDatabase.openOrCreateDatabase(file, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val e = entities.getJSONObject(i)
            raw.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", e.getString("tableName")))
            e.optJSONArray("indices")?.let { idx ->
                for (j in 0 until idx.length()) {
                    raw.execSQL(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", e.getString("tableName")))
                }
            }
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) raw.execSQL(setup.getString(i))
        raw.execSQL("INSERT INTO routines (id, name, description, category, startTimeMinutes, daysMask, xpReward, isEnabled, isSampleData) VALUES (1, 'Morning', '', 'MORNING', 400, 127, 25, 1, 0)")
        raw.execSQL("INSERT INTO tasks (id, title, description, routineId, category, priority, recurrence, scheduledTimeMinutes, estimatedMinutes, sortOrder, xpReward, isFixedCommitment, isCompletedToday, completedAtMillis, locationOrNote, reminderEnabled, isSampleData) VALUES (1, 'Brush', '', 1, 'PERSONAL', 'MEDIUM', 'DAILY', NULL, 5, 0, 10, 0, 1, 1750000000000, '', 0, 0)")
        raw.execSQL("INSERT INTO tasks (id, title, description, routineId, category, priority, recurrence, scheduledTimeMinutes, estimatedMinutes, sortOrder, xpReward, isFixedCommitment, isCompletedToday, completedAtMillis, locationOrNote, reminderEnabled, isSampleData) VALUES (2, 'Pay rent', 'note', NULL, 'FINANCE', 'HIGH', 'MONTHLY', 600, 15, 0, 20, 1, 0, NULL, 'bank', 1, 0)")
        raw.version = 1
        raw.close()

        // Room validates the migrated schema against version 2 and throws on any mismatch.
        val db = Room.databaseBuilder(context, LifeDatabase::class.java, dbName)
            .addMigrations(*LifeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val tasks = db.taskDao().getAllTasksOnce().sortedBy { it.id }
            assertEquals(listOf("Brush", "Pay rent"), tasks.map { it.title })
            assertEquals("bank", tasks[1].locationOrNote)
            assertTrue(tasks.none { it.isArchived })
            assertNull(tasks[1].anchorEpochDay)
            assertEquals(1, db.routineDao().getAllRoutinesOnce().size)
            val history = db.completionDao().all()
            assertEquals(1, history.size)
            assertEquals("Brush", history[0].titleSnapshot)
            assertEquals(1L, history[0].taskId)
        }
        db.close()
    }

    // --- Backup & restore ---

    @Test
    fun exportThenRestoreOnAFreshInstallRemapsEveryReference() = runBlocking {
        val source = newSession()
        source.coordinator.runDayRolloverIfNeeded()
        source.setStats(total = 500, daily = 0, goal = 1000, streak = 9)
        val routineId = source.coordinator.insertRoutine(LifeRoutine(name = "Evening", xpReward = 20))
        // Push ids up so the restored ids differ from the originals.
        repeat(3) { source.db.taskDao().deleteTaskById(source.coordinator.insertTask(LifeTask(title = "tmp"))) }
        val step = source.coordinator.insertTask(LifeTask(title = "Journal", routineId = routineId, xpReward = 10))
        val gym = source.coordinator.insertTask(
            LifeTask(title = "Gym", recurrence = TaskRecurrence.WEEKLY, xpReward = 30), daysMask = 0b0010101
        )
        source.coordinator.toggleTaskCompletion(step)
        source.coordinator.toggleTaskCompletion(gym)
        source.store.updateProfile("Riley", com.example.domain.model.LifestyleType.WORKING)

        val out = ByteArrayOutputStream()
        LifeDataExporter(source.db, source.dataStore).exportTo(out, 1L)
        val backup = out.toByteArray()

        val target = newSession()
        target.db.taskDao().insertTask(TaskEntity(title = "Sample", isSampleData = true))
        val result = LifeDataRestorer(target.db, target.dataStore).restoreFrom(ByteArrayInputStream(backup))
        assertTrue(result is LifeDataRestorer.Result.Restored)

        val tasks = target.coordinator.allTasks.first()
        assertEquals(setOf("Journal", "Gym"), tasks.map { it.title }.toSet()) // sample removed
        val newRoutineId = target.db.routineDao().getAllRoutinesOnce().single().id
        assertEquals(newRoutineId, tasks.single { it.title == "Journal" }.routineId)
        val prefs = target.store.userPreferences.first()
        assertEquals("Riley", prefs.userName)
        assertEquals(500 + 10 + 20 + 30, prefs.totalXp)
        val newGymId = tasks.single { it.title == "Gym" }.id
        assertEquals(mapOf(newGymId to 0b0010101), prefs.taskWeekdays)
        val history = target.db.completionDao().all()
        assertEquals(tasks.map { it.id }.toSet(), history.map { it.taskId }.toSet())
        assertEquals(newRoutineId, history.single { it.titleSnapshot == "Journal" }.routineId)

        // A second restore is refused: there is personal data now.
        val again = LifeDataRestorer(target.db, target.dataStore).restoreFrom(ByteArrayInputStream(backup))
        assertTrue(again is LifeDataRestorer.Result.RefusedHasPersonalData)
        assertEquals(2, target.coordinator.allTasks.first().size)

        // Garbage is rejected without writing anything.
        val bad = LifeDataRestorer(target.db, target.dataStore).restoreFrom(ByteArrayInputStream("{}".toByteArray()))
        assertTrue(bad is LifeDataRestorer.Result.InvalidFile)
        assertEquals("Riley", target.dataStore.data.first()[stringPreferencesKey("user_name")])
        source.close()
        target.close()
    }

    private companion object {
        const val DAY = 86_400_000L
        const val HOUR = 3_600_000L
        /** 2026-12-02, a Wednesday. */
        const val DAY_D = 20789L
    }
}
