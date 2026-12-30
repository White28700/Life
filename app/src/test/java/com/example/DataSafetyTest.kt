package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.LifeDataExporter
import com.example.data.local.LifeDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.repository.RoomDayPlanRepository
import com.example.data.repository.RoomHistoryRepository
import com.example.data.repository.RoomRoutineRepository
import com.example.data.repository.RoomTaskRepository
import com.example.domain.LifeDomainCoordinator
import com.example.domain.model.LifeRoutine
import com.example.domain.model.LifeTask
import com.example.domain.model.LocalDateInfo
import com.example.domain.model.RoutineCategory
import com.example.domain.platform.ClockProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataSafetyTest {

    private val clock = object : ClockProvider {
        override fun currentTimeMillis(): Long = 1_750_000_000_000L
        override fun currentLocalDateInfo() = LocalDateInfo(0, 8, 15, 8, 0)
    }

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun prefsFile() = File(context.filesDir, "safety_${UUID.randomUUID()}.preferences_pb")

    @Test
    fun persistingDefaultsNeverOverwritesSavedValuesAndFreezesTheRest() = runBlocking {
        val file = prefsFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
        dataStore.edit {
            it[stringPreferencesKey("user_name")] = "Jordan"
            it[intPreferencesKey("total_xp")] = 520
        }
        val store = UserPreferencesStore(dataStore)

        store.persistCurrentDefaultsIfNeeded()
        store.persistCurrentDefaultsIfNeeded() // second run must be a no-op

        val raw = dataStore.data.first()
        // Saved values untouched
        assertEquals("Jordan", raw[stringPreferencesKey("user_name")])
        assertEquals(520, raw[intPreferencesKey("total_xp")])
        // Previously-implicit values are now stored explicitly, equal to what the user saw
        assertEquals(5, raw[intPreferencesKey("streak_days")])
        assertEquals(390, raw[intPreferencesKey("wake_time_minutes")])
        assertEquals("Downtown Studio", raw[stringPreferencesKey("workplace")])

        val prefs = store.userPreferences.first()
        assertEquals("Jordan", prefs.userName)
        assertEquals(520, prefs.totalXp)
        assertEquals(5, prefs.currentStreakDays)
        scope.coroutineContext.job.cancelAndJoin()
    }

    @Test
    fun exportContainsEveryRoutineTaskAndSetting() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LifeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile() }
        val store = UserPreferencesStore(dataStore)
        val coordinator = LifeDomainCoordinator(
            RoomTaskRepository(db.taskDao()), RoomRoutineRepository(db.routineDao()), store, clock,
            RoomHistoryRepository(db.completionDao(), db.dayLogDao()),
            RoomDayPlanRepository(db.dayAdjustmentDao(), db.dailyPriorityDao(), db.completionDao())
        )
        val routineId = coordinator.insertRoutine(
            LifeRoutine(name = "Morning", category = RoutineCategory.MORNING)
        )
        coordinator.insertTask(LifeTask(title = "Feed the cat", routineId = routineId))
        coordinator.insertTask(LifeTask(title = "Pay rent", scheduledTimeMinutes = null))
        store.updateProfile("Sam", com.example.domain.model.LifestyleType.STUDENT)

        val out = ByteArrayOutputStream()
        val summary = LifeDataExporter(db, dataStore).exportTo(out, 42L)
        val json = JSONObject(out.toString(Charsets.UTF_8.name()))

        assertEquals(1, summary.routineCount)
        assertEquals(2, summary.taskCount)
        assertEquals("life-backup", json.getString("format"))
        assertEquals(LifeDatabase.VERSION, json.getInt("databaseVersion"))
        assertEquals("Morning", json.getJSONArray("routines").getJSONObject(0).getString("name"))
        val titles = (0 until 2).map { json.getJSONArray("tasks").getJSONObject(it).getString("title") }
        assertTrue(titles.containsAll(listOf("Feed the cat", "Pay rent")))
        assertTrue(json.getJSONArray("tasks").getJSONObject(1).isNull("scheduledTimeMinutes"))
        assertEquals("Sam", json.getJSONObject("preferences").getString("user_name"))

        db.close()
        scope.coroutineContext.job.cancelAndJoin()
    }
}
