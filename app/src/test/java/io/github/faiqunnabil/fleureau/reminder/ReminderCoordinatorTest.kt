package io.github.faiqunnabil.fleureau.reminder

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.faiqunnabil.fleureau.data.FleureauDatabase
import io.github.faiqunnabil.fleureau.data.ReminderStore
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ReminderCoordinatorTest {
    @get:Rule val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder<FleureauDatabase>(context)
        .setDriver(AndroidSQLiteDriver())
        .build()
    private val store by lazy {
        ReminderStore(PreferenceDataStoreFactory.create { File(folder.root, "reminder.preferences_pb") })
    }
    private val alarms = mutableListOf<Instant?>()
    private val shown = mutableListOf<String>()
    private var now = at("13:30")
    private val coordinator by lazy {
        ReminderCoordinator(
            store,
            database.reminders(),
            object : AlarmScheduler {
                override fun schedule(at: Instant?) {
                    alarms += at
                }
            },
            object : ReminderPresenter {
                override fun ring(settings: ReminderSettings) {
                    shown += "ring"
                }

                override fun stop() {
                    shown += "stop"
                }
            },
            clock = { Clock.fixed(now, ZoneId.of("Asia/Jakarta")) }
        )
    }

    private fun at(time: String): Instant = Instant.parse("2027-01-04T$time:00+07:00")

    @After
    fun tearDown() = database.close()

    @Test
    fun `first start schedules the next slot`() = runBlocking {
        coordinator.reconcile()
        assertEquals(listOf<Instant?>(at("14:00")), alarms)
        assertEquals(Pending(at("14:00")), store.pending.first())
    }

    @Test
    fun `answering twice records one drink`() = runBlocking {
        coordinator.reconcile()
        now = at("14:00")
        coordinator.onAlarm()
        now = at("14:01")
        listOf(
            launch { coordinator.onAction(ReminderAction.DRANK) },
            launch { coordinator.onAction(ReminderAction.DRANK) }
        ).joinAll()
        val records = database.reminders().all()
        assertEquals(1, records.size)
        assertEquals("DRANK", records.single().outcome)
        assertEquals(now.toEpochMilli(), database.reminders().lastDrinkAt())
        assertEquals(at("15:00"), alarms.last())
        assertEquals("ring", shown.first())
    }

    @Test
    fun `settings survive and move the alarm`() = runBlocking {
        coordinator.reconcile()
        coordinator.updateSettings { it.copy(intervalMinutes = 180, sound = false, mode = ReminderMode.NOTIFICATION) }
        val settings = store.settings.first()
        assertEquals(180, settings.intervalMinutes)
        assertFalse(settings.sound)
        assertEquals(ReminderMode.NOTIFICATION, settings.mode)
        assertEquals(at("14:00"), alarms.last())
        coordinator.updateSettings { it.copy(enabled = false) }
        assertEquals(null, alarms.last())
        assertEquals("stop", shown.last())
    }
}
