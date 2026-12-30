package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LifeDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.repository.RoomDayPlanRepository
import com.example.data.repository.RoomHistoryRepository
import com.example.data.repository.RoomRoutineRepository
import com.example.data.repository.RoomTaskRepository
import com.example.domain.LifeDomainCoordinator
import com.example.domain.model.AlarmChallengeType
import com.example.domain.model.ChallengeDifficulty
import com.example.domain.model.CollegeClassDraft
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.LifestyleType
import com.example.domain.model.LocalDateInfo
import com.example.domain.model.PersonalSetupRequest
import com.example.domain.model.RoutineCategory
import com.example.domain.model.RoutineStepDraft
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskRecurrence
import com.example.domain.platform.ClockProvider
import com.example.domain.scheduling.DailyPlanScheduler
import com.example.domain.scheduling.WeekdaySchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LifePersonalUsePersistenceTest {

    private val fixedClock = object : ClockProvider {
        override fun currentTimeMillis(): Long = 1_750_000_000_000L
        override fun currentLocalDateInfo(): LocalDateInfo = LocalDateInfo(
            weekdayIndexMonZero = 0, // Monday
            monthIndexZeroBased = 8, // September
            dayOfMonth = 15,
            hourOfDay = 8,
            minuteOfHour = 0
        )
    }

    private class TestSession(
        val db: LifeDatabase,
        val prefsScope: CoroutineScope,
        val store: UserPreferencesStore,
        val coordinator: LifeDomainCoordinator
    ) {
        suspend fun close() {
            db.close()
            prefsScope.coroutineContext.job.cancelAndJoin()
        }
    }

    private fun openSession(context: Context, dbName: String, prefsFile: File): TestSession {
        val db = Room.databaseBuilder(context, LifeDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
        val store = UserPreferencesStore(dataStore)
        val coordinator = LifeDomainCoordinator(
            taskRepository = RoomTaskRepository(db.taskDao()),
            routineRepository = RoomRoutineRepository(db.routineDao()),
            preferencesRepository = store,
            clockProvider = fixedClock,
            historyRepository = RoomHistoryRepository(db.completionDao(), db.dayLogDao()),
            dayPlanRepository = RoomDayPlanRepository(db.dayAdjustmentDao(), db.dailyPriorityDao(), db.completionDao())
        )
        return TestSession(db, scope, store, coordinator)
    }

    private fun uniqueFiles(context: Context): Pair<String, File> {
        // Keep names short: Robolectric's temp dir already includes the (long) test name, and
        // Windows paths over 260 chars make SQLite fail with SQLITE_CANTOPEN.
        val id = UUID.randomUUID().toString().take(8)
        val dbName = "t_$id.db"
        val prefsFile = File(context.filesDir, "life_prefs_test_$id.preferences_pb")
        return dbName to prefsFile
    }

    @Test
    fun existingDatabaseRecordsAndLegacyPreferencesSurviveReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (dbName, prefsFile) = uniqueFiles(context)

        // Session 1: Simulate pre-update user data written with existing Room schema & legacy DataStore keys
        val session1 = openSession(context, dbName, prefsFile)
        val existingRoutineId = session1.coordinator.insertRoutine(
            LifeRoutine(
                name = "Legacy Morning Flow",
                description = "Saved before personal-use update",
                category = RoutineCategory.MORNING,
                startTimeMinutes = 400,
                daysMask = WeekdaySchedule.WEEKDAYS,
                xpReward = 25,
                isEnabled = true,
                isSampleData = false
            )
        )
        session1.coordinator.insertTask(
            LifeTask(
                title = "Feed the cat",
                routineId = existingRoutineId,
                category = TaskCategory.ROUTINE,
                estimatedMinutes = 5,
                xpReward = 10,
                isSampleData = false
            )
        )
        // Write directly using pre-existing preference keys (simulating prior release)
        val legacyScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        session1.close()

        val rawDataStore = PreferenceDataStoreFactory.create(scope = legacyScope) { prefsFile }
        rawDataStore.edit { prefs ->
            prefs[stringPreferencesKey("user_name")] = "Jordan"
            prefs[intPreferencesKey("wake_time_minutes")] = 420 // 7:00 AM
            prefs[intPreferencesKey("bed_time_minutes")] = 1380 // 11:00 PM
            prefs[intPreferencesKey("total_xp")] = 520
            prefs[intPreferencesKey("streak_days")] = 9
        }
        legacyScope.coroutineContext.job.cancelAndJoin()

        // Session 2: Reopen with updated app code & verify all legacy records/prefs survive untouched
        val session2 = openSession(context, dbName, prefsFile)
        try {
            val prefs = session2.coordinator.userPreferences.first()
            val routines = session2.coordinator.routineSchedules.first()
            assertEquals("Jordan", prefs.userName)
            assertEquals(420, prefs.wakeTimeMinutes)
            assertEquals(1380, prefs.bedtimeMinutes)
            assertEquals(520, prefs.totalXp)
            assertEquals(9, prefs.currentStreakDays)
            assertEquals(1, routines.size)
            assertEquals("Legacy Morning Flow", routines.first().routine.name)
            assertEquals(listOf("Feed the cat"), routines.first().sortedSteps.map { it.title })
        } finally {
            session2.close()
        }
    }

    @Test
    fun newPersonalDataPersistsAcrossCloseAndReopenAndNeverReseedsSamples() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (dbName, prefsFile) = uniqueFiles(context)

        // Session 1: Initial sample seed, then user completes Personal Setup Wizard
        val session1 = openSession(context, dbName, prefsFile)
        session1.coordinator.seedSampleDataIfEmpty()
        assertTrue(session1.coordinator.allTasks.first().any { it.isSampleData })

        val setupOk = session1.coordinator.applyPersonalSetup(
            PersonalSetupRequest(
                userName = "Taylor",
                lifestyle = LifestyleType.WORKING_AND_STUDYING,
                startFreshRemoveSamples = true,
                resetDemoStatsIfUntouched = true,
                bedtimeMinutes = 1380, // 11:00 PM
                wakeTimeMinutes = 420, // 7:00 AM (8h sleep)
                createPersonalRoutines = true,
                morningStartMinutes = 425,
                morningSteps = listOf(
                    RoutineStepDraft("Stretch & hydrate", 10),
                    RoutineStepDraft("Shower & get ready", 20)
                ),
                nightStartMinutes = 1320,
                nightSteps = listOf(
                    RoutineStepDraft("Pack backpack", 10),
                    RoutineStepDraft("Read 15 minutes", 15)
                ),
                includeWorkSchedule = true,
                workplace = "North Clinic",
                jobTitle = "Lab Tech",
                shiftStartMinutes = 540, // 9:00 AM
                shiftEndMinutes = 1020, // 5:00 PM
                commuteMinutes = 25,
                workDaysMask = WeekdaySchedule.WEEKDAYS,
                includeClassSchedule = true,
                schoolName = "Metro College",
                classCommuteMinutes = 15,
                classes = listOf(
                    CollegeClassDraft("Biology 101", "Sci 202", 1080, 75, WeekdaySchedule.MWF),
                    CollegeClassDraft("Statistics 201", "Math 110", 1110, 60, WeekdaySchedule.TTH)
                ),
                mealPlanningEnabled = true,
                favoriteBreakfasts = listOf("Protein smoothie", "Avocado toast"),
                mealPreferencesNote = "High protein, quick prep",
                morningReminderEnabled = true,
                nightReminderEnabled = true,
                windDownLeadMinutes = 60,
                leaveByReminderEnabled = true,
                alarmChallengeType = AlarmChallengeType.MEMORY,
                challengeDifficulty = ChallengeDifficulty.HARD
            )
        )
        assertTrue(setupOk)
        session1.close()

        // Session 2: Simulate closing & reopening the app completely
        val session2 = openSession(context, dbName, prefsFile)
        try {
            // Re-running startup seeder must NOT re-seed samples once disabled
            session2.coordinator.seedSampleDataIfEmpty()

            val prefs = session2.coordinator.userPreferences.first()
            val routines = session2.coordinator.routineSchedules.first()
            val standalone = session2.coordinator.standaloneTasks.first()
            val allTasks = session2.coordinator.allTasks.first()

            assertEquals("Taylor", prefs.userName)
            assertEquals(LifestyleType.WORKING_AND_STUDYING, prefs.lifestyle)
            assertTrue(prefs.sampleSeedingDisabled)
            assertEquals(1380, prefs.bedtimeMinutes)
            assertEquals(420, prefs.wakeTimeMinutes)
            assertEquals("North Clinic", prefs.workplace)
            assertEquals(WeekdaySchedule.WEEKDAYS, prefs.workDaysMask)
            assertEquals("Metro College", prefs.schoolName)
            assertEquals(listOf("Protein smoothie", "Avocado toast"), prefs.favoriteBreakfasts)
            assertEquals("High protein, quick prep", prefs.mealPreferencesNote)
            assertEquals(60, prefs.windDownLeadMinutes)
            assertEquals(AlarmChallengeType.MEMORY, prefs.alarmChallengeType)
            assertEquals(ChallengeDifficulty.HARD, prefs.challengeDifficulty)
            assertEquals(0, prefs.totalXp)
            assertEquals(0, prefs.currentStreakDays)

            // Zero sample data left behind
            assertFalse(allTasks.any { it.isSampleData })
            assertFalse(routines.any { it.routine.isSampleData })

            // Personal routines persisted
            assertEquals(2, routines.size)
            val morning = routines.first { it.routine.name == "My Morning Routine" }
            assertEquals(listOf("Stretch & hydrate", "Shower & get ready"), morning.sortedSteps.map { it.title })

            // Recurring weekly work shift & classes show up on the right days automatically
            val mondayPlan = DailyPlanScheduler.buildTodaysPlan(routines, standalone, weekdayIndexMonZero = 0, taskWeekdays = prefs.taskWeekdays)
            val tuesdayPlan = DailyPlanScheduler.buildTodaysPlan(routines, standalone, weekdayIndexMonZero = 1, taskWeekdays = prefs.taskWeekdays)
            val saturdayPlan = DailyPlanScheduler.buildTodaysPlan(routines, standalone, weekdayIndexMonZero = 5, taskWeekdays = prefs.taskWeekdays)

            assertTrue(mondayPlan.timeline.any { it.title == "Work: Lab Tech" })
            assertTrue(mondayPlan.timeline.any { it.title == "Biology 101" })
            assertFalse(mondayPlan.timeline.any { it.title == "Statistics 201" })

            assertTrue(tuesdayPlan.timeline.any { it.title == "Work: Lab Tech" })
            assertTrue(tuesdayPlan.timeline.any { it.title == "Statistics 201" })
            assertFalse(tuesdayPlan.timeline.any { it.title == "Biology 101" })

            assertFalse(saturdayPlan.timeline.any { it.title == "Work: Lab Tech" })
            assertFalse(saturdayPlan.timeline.any { it.title == "Biology 101" })
            assertFalse(saturdayPlan.timeline.any { it.title == "Statistics 201" })
        } finally {
            session2.close()
        }
    }

    @Test
    fun editingSingleRoutineStepPreservesRoutineAndSiblingStepsEvenAfterClearingSamples() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (dbName, prefsFile) = uniqueFiles(context)
        val session = openSession(context, dbName, prefsFile)

        try {
            session.coordinator.seedSampleDataIfEmpty()
            val morningBefore = session.coordinator.routineSchedules.first()
                .first { it.routine.category == RoutineCategory.MORNING }
            assertEquals(3, morningBefore.sortedSteps.size)
            val middleStep = morningBefore.sortedSteps[1]

            // Edit ONLY the middle step
            val wasSample = session.coordinator.updateTask(
                middleStep.copy(
                    title = "Quick cold shower & moisturizer",
                    estimatedMinutes = 12
                )
            )
            assertTrue(wasSample)

            // Verify parent routine & ALL 3 steps are still intact and in order
            val morningAfterEdit = session.coordinator.routineSchedules.first()
                .first { it.routine.id == morningBefore.routine.id }
            assertEquals(3, morningAfterEdit.sortedSteps.size)
            assertEquals(morningBefore.sortedSteps[0].title, morningAfterEdit.sortedSteps[0].title)
            assertEquals("Quick cold shower & moisturizer", morningAfterEdit.sortedSteps[1].title)
            assertEquals(12, morningAfterEdit.sortedSteps[1].estimatedMinutes)
            assertEquals(morningBefore.sortedSteps[2].title, morningAfterEdit.sortedSteps[2].title)
            assertFalse(morningAfterEdit.routine.isSampleData)
            assertFalse(morningAfterEdit.sortedSteps[1].isSampleData)

            // Now clear sample data: parent routine & user-edited step MUST survive (no cascade delete!)
            session.coordinator.clearSampleData(resetDemoStatsIfUntouched = false)
            val remainingRoutines = session.coordinator.routineSchedules.first()
            val survivingMorning = remainingRoutines.firstOrNull { it.routine.id == morningBefore.routine.id }
            assertNotNull(survivingMorning)
            assertTrue(survivingMorning!!.sortedSteps.any { it.title == "Quick cold shower & moisturizer" })
        } finally {
            session.close()
        }
    }

    @Test
    fun resettingDemoXpIsStrictlyBlockedOncePersonalProgressIsEarned() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (dbName, prefsFile) = uniqueFiles(context)
        val session = openSession(context, dbName, prefsFile)

        try {
            session.coordinator.seedSampleDataIfEmpty()

            // Create and complete a real personal task to earn real personal progress
            val personalTaskId = session.coordinator.insertTask(
                LifeTask(
                    title = "Submit apartment lease",
                    category = TaskCategory.PERSONAL,
                    priority = TaskPriority.HIGH,
                    recurrence = TaskRecurrence.ONCE,
                    scheduledTimeMinutes = 600,
                    estimatedMinutes = 20,
                    xpReward = 45,
                    isSampleData = false
                )
            )
            val xpEarned = session.coordinator.toggleTaskCompletion(personalTaskId)
            assertEquals(45, xpEarned)

            val prefsBeforeClear = session.coordinator.userPreferences.first()
            assertTrue(prefsBeforeClear.hasPersonalProgress)
            assertFalse(prefsBeforeClear.canResetDemoStats)
            val earnedTotalXp = prefsBeforeClear.totalXp
            val earnedDailyXp = prefsBeforeClear.dailyXp
            val earnedStreak = prefsBeforeClear.currentStreakDays

            // Attempt to clear sample data WITH resetDemoStatsIfUntouched = true
            val didReset = session.coordinator.clearSampleData(resetDemoStatsIfUntouched = true)
            assertFalse(didReset)

            val prefsAfterClear = session.coordinator.userPreferences.first()
            assertEquals(earnedTotalXp, prefsAfterClear.totalXp)
            assertEquals(earnedDailyXp, prefsAfterClear.dailyXp)
            assertEquals(earnedStreak, prefsAfterClear.currentStreakDays)

            // Also verify personal task survived clearSampleData
            val remainingTasks = session.coordinator.allTasks.first()
            assertEquals(1, remainingTasks.size)
            assertEquals("Submit apartment lease", remainingTasks.first().title)
        } finally {
            session.close()
        }
    }
}
