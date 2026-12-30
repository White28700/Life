package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.LifeDataExporter
import com.example.data.backup.LifeDataRestorer
import com.example.data.local.LifeDatabase
import com.example.data.local.LifeMigrations
import com.example.data.local.UserPreferencesStore
import com.example.data.repository.RoomDayPlanRepository
import com.example.data.repository.RoomHistoryRepository
import com.example.data.repository.RoomRoutineRepository
import com.example.data.repository.RoomTaskRepository
import com.example.domain.LifeDomainCoordinator
import com.example.domain.model.CompletionStatus
import com.example.domain.model.EpochDays
import com.example.domain.model.LifeTask
import com.example.domain.model.LocalDateInfo
import com.example.domain.model.TaskRecurrence
import com.example.domain.platform.ClockProvider
import com.example.domain.scheduling.DayAdjuster
import com.example.domain.scheduling.DayOverview
import com.example.domain.scheduling.HomeInsights
import com.example.domain.scheduling.HomeMode
import com.example.domain.scheduling.PlanTimelineItem
import com.example.domain.model.TaskCategory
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

/** Home page: today-only adjustments, skips, priorities, insights, migration 2→3, backups. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomePageTest {

    private class TestClock(var millis: Long) : ClockProvider {
        override fun currentTimeMillis(): Long = millis
        override fun currentLocalDateInfo(): LocalDateInfo {
            val day = millis.floorDiv(DAY)
            val minuteOfDay = (millis.mod(DAY) / 60_000L).toInt()
            val (_, m, d) = EpochDays.civil(day)
            return LocalDateInfo(EpochDays.weekdayIndexMonZero(day), m - 1, d, minuteOfDay / 60, minuteOfDay % 60, day)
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

    private fun newSession(): Session {
        val clock = TestClock(0).apply { at(DAY_D, 9 * 60) }
        val db = Room.inMemoryDatabaseBuilder(context, LifeDatabase::class.java).allowMainThreadQueries().build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File(context.filesDir, "h_${UUID.randomUUID().toString().take(8)}.preferences_pb")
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

    private fun item(id: Long, start: Int, minutes: Int, fixed: Boolean = false) = PlanTimelineItem(
        taskId = id, routineId = null, routineName = null, title = "T$id", description = "",
        category = TaskCategory.PERSONAL, startTimeMinutes = start, estimatedMinutes = minutes,
        xpReward = 10, isCompleted = false, isFixedCommitment = fixed, locationOrNote = "", isSampleData = false
    )

    // --- Pure rules ---

    @Test
    fun reflowMovesOnlyFlexibleItemsAndStopsAtFreeTime() {
        val timeline = listOf(
            item(1, 9 * 60, 30),               // 9:00-9:30, gets +20
            item(2, 9 * 60 + 30, 30),          // 9:30-10:00 → pushed
            item(3, 10 * 60, 30, fixed = true),// 10:00-10:30 fixed: never moves
            item(4, 10 * 60 + 30, 15),         // after fixed → must land after it
            item(5, 13 * 60, 30)               // far later: untouched (gap absorbs)
        )
        val result = DayAdjuster.reflow(timeline, 1, 9 * 60, 50)
        assertEquals(DayAdjuster.Placement(9 * 60, 50), result[1L])
        assertEquals(10 * 60 + 30, result[2L]!!.startMinutes) // 9:50 would overlap the fixed 10:00
        assertFalse(result.containsKey(3L))
        assertEquals(11 * 60, result[4L]!!.startMinutes)
        assertFalse(result.containsKey(5L))
    }

    @Test
    fun homeModeFollowsWakeAndBedtime() {
        val busy = DayOverview(1, 0, 3, 4, 120, 300)
        assertEquals(HomeMode.MORNING, HomeInsights.mode(7 * 60, 6 * 60 + 30, 22 * 60 + 30, busy))
        assertEquals(HomeMode.DAY, HomeInsights.mode(13 * 60, 6 * 60 + 30, 22 * 60 + 30, busy))
        assertEquals(HomeMode.EVENING, HomeInsights.mode(21 * 60, 6 * 60 + 30, 22 * 60 + 30, busy))
        assertEquals(HomeMode.EVENING, HomeInsights.mode(2 * 60, 6 * 60 + 30, 22 * 60 + 30, busy)) // night
        val done = DayOverview(4, 0, 0, 4, 120, 300)
        assertEquals(HomeMode.EVENING, HomeInsights.mode(16 * 60, 6 * 60 + 30, 22 * 60 + 30, done))
        // Bedtime after midnight
        assertEquals(HomeMode.DAY, HomeInsights.mode(21 * 60, 9 * 60, 60, busy))
        assertEquals(HomeMode.EVENING, HomeInsights.mode(23 * 60 + 30, 9 * 60, 60, busy))
    }

    @Test
    fun overviewIsHonestAboutEmptyAndSkippedDays() {
        val empty = HomeInsights.overview(
            com.example.domain.scheduling.TodaysPlanSummary(emptyList(), null, null, 0, 0, null),
            nowMinutes = 600, bedtimeMinutes = 22 * 60
        )
        assertFalse(empty.hasPlan)
        assertFalse(empty.isAllDone) // an empty day is never "all done"
        assertEquals(12 * 60, empty.freeMinutesLeft)
    }

    // --- Coordinator: today-only changes never touch saved times ---

    @Test
    fun extendPushAndPauseOnlyChangeToday() = runBlocking {
        val s = newSession()
        s.coordinator.runDayRolloverIfNeeded()
        val a = s.coordinator.insertTask(LifeTask(title = "Write", scheduledTimeMinutes = 9 * 60, estimatedMinutes = 30))
        val b = s.coordinator.insertTask(LifeTask(title = "Email", scheduledTimeMinutes = 9 * 60 + 30, estimatedMinutes = 15))
        val meeting = s.coordinator.insertTask(
            LifeTask(title = "Standup", scheduledTimeMinutes = 10 * 60, estimatedMinutes = 15, isFixedCommitment = true)
        )

        s.clock.at(DAY_D, 9 * 60 + 10)
        s.coordinator.extendTask(a, 15)
        var plan = s.coordinator.todaysPlan()
        assertEquals(45, plan.timeline.first { it.taskId == a }.estimatedMinutes)
        assertEquals(9 * 60 + 45, plan.timeline.first { it.taskId == b }.startTimeMinutes)
        assertEquals(10 * 60, plan.timeline.first { it.taskId == meeting }.startTimeMinutes)

        // Pause for 10 minutes, then resume: the item gets 10 more minutes.
        s.coordinator.pauseTask(a)
        assertTrue(s.coordinator.todaysPlan().timeline.first { it.taskId == a }.pausedAtMillis != null)
        s.clock.at(DAY_D, 9 * 60 + 20)
        s.coordinator.resumeTask(a)
        plan = s.coordinator.todaysPlan()
        assertEquals(55, plan.timeline.first { it.taskId == a }.estimatedMinutes)
        assertNull(plan.timeline.first { it.taskId == a }.pausedAtMillis)
        // Email can't fit before the fixed standup, so it goes after it.
        assertEquals(10 * 60 + 15, plan.timeline.first { it.taskId == b }.startTimeMinutes)

        // Saved times are untouched, and tomorrow starts clean.
        assertEquals(9 * 60, s.db.taskDao().getTaskById(a)!!.scheduledTimeMinutes)
        assertEquals(30, s.db.taskDao().getTaskById(a)!!.estimatedMinutes)
        s.clock.at(DAY_D + 1, 8 * 60)
        s.coordinator.runDayRolloverIfNeeded()
        plan = s.coordinator.todaysPlan()
        assertEquals(9 * 60, plan.timeline.first { it.taskId == a }.startTimeMinutes)
        assertEquals(30, plan.timeline.first { it.taskId == a }.estimatedMinutes)
        s.close()
    }

    @Test
    fun runningLateShiftsTodayOnly() = runBlocking {
        val s = newSession()
        s.coordinator.runDayRolloverIfNeeded()
        val a = s.coordinator.insertTask(LifeTask(title = "Gym", scheduledTimeMinutes = 10 * 60, estimatedMinutes = 60))
        s.coordinator.shiftRemainingToday(15)
        assertEquals(10 * 60 + 15, s.coordinator.todaysPlan().timeline.first { it.taskId == a }.startTimeMinutes)
        assertEquals(10 * 60, s.db.taskDao().getTaskById(a)!!.scheduledTimeMinutes)
        s.close()
    }

    @Test
    fun skipIsRecordedWithoutXpAndCanBeUndoneByDoingIt() = runBlocking {
        val s = newSession()
        s.coordinator.runDayRolloverIfNeeded()
        s.dataStore.edit { it[intPreferencesKey("total_xp")] = 0; it[intPreferencesKey("daily_xp")] = 0 }
        val t = s.coordinator.insertTask(LifeTask(title = "Run", scheduledTimeMinutes = 7 * 60, xpReward = 20))

        assertTrue(s.coordinator.skipTask(t))
        assertFalse(s.coordinator.skipTask(t)) // only once
        var plan = s.coordinator.todaysPlan()
        assertTrue(plan.timeline.single().isSkipped)
        assertEquals(1, plan.skippedCount)
        assertEquals(0, s.store.userPreferences.first().totalXp)
        val history = s.db.completionDao().forDay(DAY_D)
        assertEquals(CompletionStatus.SKIPPED, history.single().status)

        // Doing it after all replaces the skip and pays XP.
        assertEquals(20, s.coordinator.toggleTaskCompletion(t))
        plan = s.coordinator.todaysPlan()
        assertFalse(plan.timeline.single().isSkipped)
        assertEquals(listOf(CompletionStatus.DONE), s.db.completionDao().forDay(DAY_D).map { it.status })

        // The day log counts only real completions.
        s.coordinator.insertTask(LifeTask(title = "Read", scheduledTimeMinutes = 20 * 60))
        s.coordinator.skipTask(s.db.taskDao().getAllTasksOnce().first { it.title == "Read" }.id)
        s.clock.at(DAY_D + 1, 7 * 60)
        s.coordinator.runDayRolloverIfNeeded()
        assertEquals(1, s.db.dayLogDao().get(DAY_D)!!.itemsCompleted)
        s.close()
    }

    @Test
    fun moveToTomorrowReanchorsOneTimeTasksOnly() = runBlocking {
        val s = newSession()
        s.coordinator.runDayRolloverIfNeeded()
        val once = s.coordinator.insertTask(LifeTask(title = "Call bank", recurrence = TaskRecurrence.ONCE, scheduledTimeMinutes = 8 * 60))
        val daily = s.coordinator.insertTask(LifeTask(title = "Stretch", scheduledTimeMinutes = 8 * 60))

        assertTrue(s.coordinator.moveToTomorrow(once))
        assertFalse(s.coordinator.moveToTomorrow(daily)) // repeating: skipped today instead
        val today = s.coordinator.todaysPlan().timeline
        assertTrue(today.none { it.taskId == once })
        assertTrue(today.first { it.taskId == daily }.isSkipped)
        assertEquals(DAY_D + 1, s.db.taskDao().getTaskById(once)!!.anchorEpochDay)
        s.close()
    }

    @Test
    fun prioritiesAddToggleReorderAndCarryOver() = runBlocking {
        val s = newSession()
        s.coordinator.runDayRolloverIfNeeded()
        s.dataStore.edit { it[intPreferencesKey("total_xp")] = 0 }
        val task = s.coordinator.insertTask(LifeTask(title = "Report", xpReward = 25))
        val p1 = s.coordinator.addPriority("Finish report", taskId = task)!!
        val p2 = s.coordinator.addPriority("Call mom")!!
        assertNull(s.coordinator.addPriority("   "))
        assertNull(s.coordinator.addPriority("Dup", taskId = task)) // same task twice

        assertEquals(25, s.coordinator.togglePriority(p1)) // completes the linked task
        assertTrue(s.db.taskDao().getTaskById(task)!!.isCompletedToday)
        s.coordinator.movePriority(p2, up = true)
        assertEquals(listOf(p2, p1), s.db.dailyPriorityDao().forDay(DAY_D).map { it.id })

        // Next day: "Call mom" wasn't done, so it can be carried over once.
        s.clock.at(DAY_D + 1, 8 * 60)
        s.coordinator.runDayRolloverIfNeeded()
        assertEquals(1, s.coordinator.carryOverPriorities())
        assertEquals(0, s.coordinator.carryOverPriorities())
        assertEquals(listOf("Call mom"), s.db.dailyPriorityDao().forDay(DAY_D + 1).map { it.title })
        s.close()
    }

    @Test
    fun homeLayoutAndWeatherSettingsPersist() = runBlocking {
        val s = newSession()
        s.store.updateHomeLayout(listOf("now", "priorities"), setOf("alarm"), setOf("briefing"), simpleMode = false)
        s.store.setWeatherEnabled(true)
        s.store.saveWeatherCache("{\"t\":20}")
        var prefs = s.store.userPreferences.first()
        assertEquals(listOf("now", "priorities"), prefs.homeSectionOrder)
        assertEquals(setOf("alarm"), prefs.homeHiddenSections)
        assertEquals(setOf("briefing"), prefs.homeCollapsedSections)
        assertTrue(prefs.weatherEnabled)
        s.store.setWeatherEnabled(false)
        prefs = s.store.userPreferences.first()
        assertNull(prefs.weatherCacheJson) // turning weather off forgets the cached reading
        s.close()
    }

    // --- Migration & backups ---

    @Test
    fun migrationFrom2To3AddsTablesAndKeepsData() {
        val dbName = "m3_${UUID.randomUUID().toString().take(8)}.db"
        // Build a real v2 database through Room's own migration from v1.
        val schema1 = JSONObject(File("schemas/com.example.data.local.LifeDatabase/1.json").readText()).getJSONObject("database")
        val file = context.getDatabasePath(dbName).apply { parentFile?.mkdirs() }
        val raw = SQLiteDatabase.openOrCreateDatabase(file, null)
        val entities = schema1.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val e = entities.getJSONObject(i)
            raw.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", e.getString("tableName")))
            e.optJSONArray("indices")?.let { idx ->
                for (j in 0 until idx.length()) {
                    raw.execSQL(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", e.getString("tableName")))
                }
            }
        }
        val setup = schema1.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) raw.execSQL(setup.getString(i))
        raw.execSQL("INSERT INTO tasks (id, title, description, routineId, category, priority, recurrence, scheduledTimeMinutes, estimatedMinutes, sortOrder, xpReward, isFixedCommitment, isCompletedToday, completedAtMillis, locationOrNote, reminderEnabled, isSampleData) VALUES (1, 'Keep me', '', NULL, 'PERSONAL', 'MEDIUM', 'DAILY', 600, 15, 0, 10, 0, 0, NULL, '', 0, 0)")
        raw.version = 1
        raw.close()

        val db = Room.databaseBuilder(context, LifeDatabase::class.java, dbName)
            .addMigrations(*LifeMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            assertEquals("Keep me", db.taskDao().getAllTasksOnce().single().title)
            assertTrue(db.dayAdjustmentDao().all().isEmpty())
            assertTrue(db.dailyPriorityDao().all().isEmpty())
        }
        db.close()
    }

    @Test
    fun backupCarriesPrioritiesAndAdjustmentsWithRemappedIds() = runBlocking {
        val source = newSession()
        source.coordinator.runDayRolloverIfNeeded()
        repeat(2) { source.db.taskDao().deleteTaskById(source.coordinator.insertTask(LifeTask(title = "tmp"))) }
        val t = source.coordinator.insertTask(LifeTask(title = "Focus", scheduledTimeMinutes = 9 * 60, estimatedMinutes = 30))
        source.coordinator.addPriority("Focus block", taskId = t)
        source.coordinator.extendTask(t, 10)
        val out = ByteArrayOutputStream()
        LifeDataExporter(source.db, source.dataStore).exportTo(out, 1L)

        val target = newSession()
        val result = LifeDataRestorer(target.db, target.dataStore).restoreFrom(ByteArrayInputStream(out.toByteArray()))
        assertTrue(result is LifeDataRestorer.Result.Restored)
        val newId = target.db.taskDao().getAllTasksOnce().single().id
        assertEquals(newId, target.db.dailyPriorityDao().all().single().taskId)
        assertEquals(newId, target.db.dayAdjustmentDao().all().single().taskId)
        assertEquals(40, target.db.dayAdjustmentDao().all().single().durationOverrideMinutes)
        source.close()
        target.close()
    }

    private companion object {
        const val DAY = 86_400_000L
        /** 2026-12-02, a Wednesday. */
        const val DAY_D = 20789L
    }
}
