package io.github.faiqunnabil.fleureau.reminder

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Breed
import io.github.faiqunnabil.fleureau.data.DayTarget
import io.github.faiqunnabil.fleureau.data.FleureauDatabase
import io.github.faiqunnabil.fleureau.data.ReminderStore
import io.github.faiqunnabil.fleureau.fasting.City
import io.github.faiqunnabil.fleureau.fasting.FastingCalendar
import io.github.faiqunnabil.fleureau.fasting.FastingTimes
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    private var loud = false to false
    private var now = at("13:30")
    private val coordinator by lazy {
        ReminderCoordinator(
            store,
            database.reminders(),
            database.drinks(),
            object : AlarmScheduler {
                override fun schedule(at: Instant?) {
                    alarms += at
                }
            },
            object : ReminderPresenter {
                override fun ring(settings: ReminderSettings) {
                    shown += "ring"
                    loud = settings.sound to settings.vibration
                }

                override fun stop() {
                    shown += "stop"
                }
            },
            clock = { Clock.fixed(now, ZoneId.of("Asia/Jakarta")) }
        )
    }

    private fun at(time: String): Instant = Instant.parse("2027-01-04T$time:00+07:00")

    private suspend fun drinks() = database.drinks().since(0).first().map { it.at to it.ml }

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
        assertEquals(listOf(now.toEpochMilli() to 120), drinks())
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
        coordinator.updateSettings { it.copy(tone = Tone.OWN, ownTone = "sayang.m4a") }
        assertEquals(Tone.OWN to "sayang.m4a", store.settings.first().let { it.tone to it.ownTone })
        coordinator.updateSettings { it.copy(enabled = false) }
        assertEquals(null, alarms.last())
        assertEquals("stop", shown.last())
    }

    @Test
    fun `logging during a reminder answers it and counts once`() = runBlocking {
        coordinator.reconcile()
        now = at("14:00")
        coordinator.onAlarm()
        coordinator.logDrink(200)
        coordinator.onAction(ReminderAction.DRANK)
        assertEquals(listOf(now.toEpochMilli() to 200), drinks())
        assertEquals("DRANK", database.reminders().all().single().outcome)
        assertEquals(at("15:00"), alarms.last())
        assertEquals("stop", shown.last())
    }

    @Test
    fun `logging between reminders keeps the next one and skips it when it is close`() = runBlocking {
        coordinator.reconcile()
        now = at("13:50")
        coordinator.logDrink(120)
        assertEquals(at("14:00"), alarms.last())
        assertEquals(emptyList<Any>(), database.reminders().all())
        now = at("14:00")
        coordinator.onAlarm()
        assertEquals("SKIPPED", database.reminders().all().single().outcome)
        assertFalse("ring" in shown)
        assertEquals(1, drinks().size)
    }

    @Test
    fun `closing or snoozing records no drink`() = runBlocking {
        coordinator.reconcile()
        now = at("14:00")
        coordinator.onAlarm()
        coordinator.onAction(ReminderAction.SNOOZE)
        coordinator.onAlarm()
        coordinator.onAction(ReminderAction.CLOSE)
        assertEquals(emptyList<Any>(), drinks())
    }

    @Test
    fun `target and animals are stored and a too long interval is shortened`() = runBlocking {
        val animal = Animal(Breed.BENGAL)
        store.updateSettings { it.copy(intervalMinutes = 180, dailyTargetMl = 3_000, animal = animal) }
        val settings = store.settings.first()
        assertEquals(animal, settings.animal)
        assertEquals(3_000, settings.dailyTargetMl)
        assertEquals(120, settings.intervalMinutes)
    }

    @Test
    fun `a day remembers the target it ended with`() = runBlocking {
        coordinator.updateSettings { it.copy(dailyTargetMl = 1_500) }
        assertEquals(emptyList<DayTarget>(), database.drinks().targets().first())
        coordinator.logDrink(100)
        coordinator.updateSettings { it.copy(dailyTargetMl = 2_500) }
        now = now.plus(Duration.ofDays(1))
        coordinator.updateSettings { it.copy(dailyTargetMl = 1_000) }
        val day = LocalDate.of(2027, 1, 4).toEpochDay()
        assertEquals(listOf(DayTarget(day, 2_500)), database.drinks().targets().first())
    }

    @Test
    fun `quick taps log one portion`() = runBlocking {
        listOf(launch { coordinator.logPortion() }, launch { coordinator.logPortion() }).joinAll()
        assertEquals(listOf(now.toEpochMilli() to 120), drinks())
        now = now.plus(Duration.ofMinutes(10))
        coordinator.logPortion()
        assertEquals(2, drinks().size)
    }

    @Test
    fun `an unbelievable amount is cut and a reminder is still answered`() = runBlocking {
        coordinator.logDrink(50_000)
        coordinator.logDrink(50_000)
        coordinator.logDrink(50_000)
        assertEquals(1_000, drinks().sumOf { it.second })
        store.savePending(Pending(at("14:00"), attempt = 1))
        now = at("14:00")
        coordinator.onAction(ReminderAction.DRANK)
        assertEquals("DRANK", database.reminders().all().single().outcome)
        assertEquals(1_000, drinks().sumOf { it.second })
    }

    @Test
    fun `being quiet for a while ends by itself`() = runBlocking {
        coordinator.updateSettings { it.copy(hushedUntil = at("14:30")) }
        now = at("14:00")
        coordinator.onAlarm()
        assertEquals("ring", shown.last())
        assertEquals(false to false, loud)
        now = at("14:30")
        coordinator.onAlarm()
        assertEquals(true to true, loud)
        assertEquals(at("14:30"), store.settings.first().hushedUntil)
        coordinator.updateSettings { it.copy(hushedUntil = null) }
        assertEquals(null, store.settings.first().hushedUntil)
    }

    @Test
    fun `a clock moved back does not keep it quiet`() {
        val settings = ReminderSettings(hushedUntil = at("20:00"))
        assertFalse(settings.isHushed(at("14:00")))
        assertTrue(settings.isHushed(at("17:00")))
        assertFalse(settings.isHushed(at("20:00")))
    }

    @Test
    fun `fasting hours survive and give the old rhythm back`() = runBlocking {
        val hours = FastingHours(iftar = LocalTime.of(17, 50), imsak = LocalTime.of(4, 5))
        coordinator.updateSettings { it.copy(intervalMinutes = 180, fasting = true, fastingHours = hours) }
        assertEquals(hours, store.settings.first().fastingHours)
        assertEquals(at("17:50"), alarms.last())
        coordinator.updateSettings { it.copy(fasting = false) }
        assertEquals(180, store.settings.first().intervalMinutes)
        assertEquals(at("14:00"), alarms.last())
    }

    private val malang = City("malang", "Kota Malang")
    private val asked = mutableListOf<String>()
    private var online = true
    private val calendar by lazy {
        FastingCalendar(store, coordinator, { city, month ->
            asked += "${city.id} $month"
            if (!online) throw IOException("offline")
            (1..month.lengthOfMonth()).associate {
                month.atDay(it) to FastingTimes(LocalTime.of(17, 30).plusMinutes(it.toLong()), LocalTime.of(4, it))
            }
        }, today = { LocalDate.ofInstant(now, ZoneId.of("Asia/Jakarta")) })
    }

    @Test
    fun `a city sets iftar and imsak for every day`() = runBlocking {
        coordinator.updateSettings { it.copy(fasting = true) }
        assertTrue(calendar.choose(malang))
        assertEquals(listOf("malang 2027-01"), asked)
        assertEquals(at("17:34"), alarms.last())
        val hours = FastingHours(LocalTime.of(17, 34), LocalTime.of(22, 0), LocalTime.of(3, 5), LocalTime.of(4, 5))
        assertEquals(hours, store.settings.first().fastingHours)

        now = at("21:34")
        coordinator.onAlarm()
        assertEquals(Instant.parse("2027-01-05T03:05:00+07:00"), alarms.last())
        now = Instant.parse("2027-01-05T03:05:00+07:00")
        coordinator.onAlarm()
        coordinator.onAction(ReminderAction.CLOSE)
        assertEquals(Instant.parse("2027-01-05T03:35:00+07:00"), alarms.last())
        now = Instant.parse("2027-01-05T04:30:00+07:00")
        coordinator.reconcile()
        assertEquals(Instant.parse("2027-01-05T17:35:00+07:00"), alarms.last())
    }

    @Test
    fun `without internet the known times stay`() = runBlocking {
        online = false
        assertFalse(calendar.choose(malang))
        assertEquals(ReminderSettings(), store.settings.first())
        assertTrue(calendar.refresh())

        online = true
        calendar.choose(malang)
        asked.clear()
        assertTrue(calendar.refresh())
        assertEquals(emptyList<String>(), asked)

        now = Instant.parse("2027-01-20T12:00:00+07:00")
        online = false
        assertFalse(calendar.refresh())
        coordinator.reconcile()
        assertEquals(LocalTime.of(17, 50), store.settings.first().fastingHours.iftar)
        online = true
        assertTrue(calendar.refresh())
        assertEquals("malang 2027-02", asked.last())
        now = Instant.parse("2027-02-02T12:00:00+07:00")
        coordinator.reconcile()
        assertEquals(LocalTime.of(17, 32), store.settings.first().fastingHours.iftar)
    }

    @Test
    fun `a missing next month does not block this one`() = runBlocking {
        now = Instant.parse("2027-01-25T12:00:00+07:00")
        val halfPublished = FastingCalendar(store, coordinator, { _, month ->
            if (month.monthValue == 2) throw IOException("not published")
            mapOf(LocalDate.of(2027, 1, 25) to FastingTimes(LocalTime.of(17, 45), LocalTime.of(4, 9)))
        }, today = { LocalDate.ofInstant(now, ZoneId.of("Asia/Jakarta")) })
        assertTrue(halfPublished.choose(malang))
        assertEquals(LocalTime.of(17, 45), store.settings.first().fastingHours.iftar)
        assertEquals(setOf(LocalDate.of(2027, 1, 25)), store.knownDays.first())
        assertFalse(halfPublished.refresh())
    }

    @Test
    fun `times set by hand are left alone`() = runBlocking {
        calendar.choose(malang)
        val own = FastingHours(iftar = LocalTime.of(18, 11))
        coordinator.updateSettings { it.copy(city = null, fastingHours = own) }
        now = Instant.parse("2027-01-06T12:00:00+07:00")
        coordinator.reconcile()
        assertTrue(calendar.refresh())
        assertEquals(own, store.settings.first().fastingHours)
    }
}
