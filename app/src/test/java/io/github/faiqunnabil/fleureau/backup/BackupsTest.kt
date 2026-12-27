package io.github.faiqunnabil.fleureau.backup

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Breed
import io.github.faiqunnabil.fleureau.data.DayTarget
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.Flare
import io.github.faiqunnabil.fleureau.data.FleureauDatabase
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.data.Records
import io.github.faiqunnabil.fleureau.data.ReminderRecord
import io.github.faiqunnabil.fleureau.data.ReminderStore
import io.github.faiqunnabil.fleureau.reminder.AlarmScheduler
import io.github.faiqunnabil.fleureau.reminder.ReminderCoordinator
import io.github.faiqunnabil.fleureau.reminder.ReminderMode
import io.github.faiqunnabil.fleureau.reminder.ReminderPresenter
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.io.File
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class BackupsTest {
    @get:Rule val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder<FleureauDatabase>(context)
        .setDriver(AndroidSQLiteDriver())
        .build()
    private val store by lazy {
        ReminderStore(PreferenceDataStoreFactory.create { File(folder.root, "reminder.preferences_pb") })
    }
    private val alarms = mutableListOf<Instant?>()
    private val backups by lazy {
        val coordinator = ReminderCoordinator(
            store,
            database.reminders(),
            database.drinks(),
            object : AlarmScheduler {
                override fun schedule(at: Instant?) {
                    alarms += at
                }
            },
            object : ReminderPresenter {
                override fun ring(settings: ReminderSettings) = Unit

                override fun stop() = Unit
            }
        )
        Backups(context.contentResolver, database.records(), store, coordinator)
    }
    private val file by lazy { File(folder.root, "backup.json") }

    private val settings = ReminderSettings(
        enabled = false,
        intervalMinutes = 90,
        quietStart = LocalTime.of(23, 30),
        quietEnd = LocalTime.of(6, 0),
        mode = ReminderMode.NOTIFICATION,
        sound = false,
        vibration = false,
        dailyTargetMl = 2_500,
        animal = Animal(Breed.BENGAL),
        partnerAnimal = Animal(Breed.PERSIAN),
        showFlares = false
    )
    private val records = Records(
        listOf(Drink(1, 1_800_000_000_000, 120), Drink(2, 1_800_000_500_000, 250)),
        listOf(DayTarget(20_833, 2_500)),
        listOf(ReminderRecord(1_800_000_000_000, "MISSED", 1_800_000_900_000)),
        listOf(Plot("2027-01", 4, "DAISY", 2), Plot("2027-01", 120, "BEEHIVE", 1)),
        listOf(
            Flare(1, 20_800, 20_803, "BURNING,FEVER", 3, "\"sakit\"\nbanget <3"),
            Flare(2, 20_830, null, "", 1, "")
        )
    )

    @After
    fun close() = database.close()

    @Test
    fun `a new phone gets everything back`() = runBlocking {
        database.records().replace(records)
        store.updateSettings { settings }
        backups.save(Uri.fromFile(file))
        database.records().replace(
            Records(listOf(Drink(at = 5, ml = 5)), emptyList(), emptyList(), emptyList(), emptyList())
        )
        store.updateSettings { ReminderSettings() }

        val found = backups.open(Uri.fromFile(file))
        assertEquals(settings, found.settings)
        backups.restore(found)

        val restored = database.records().read()
        assertEquals(records.drinks.map { it.at to it.ml }, restored.drinks.map { it.at to it.ml })
        assertEquals(records.flares.map { it.copy(id = 0) }, restored.flares.map { it.copy(id = 0) })
        assertEquals(
            records.copy(drinks = emptyList(), flares = emptyList()),
            restored.copy(drinks = emptyList(), flares = emptyList())
        )
        assertEquals(settings, store.settings.first())
        assertEquals(null, alarms.last())
    }

    @Test
    fun `saving over a longer file leaves nothing of it`() = runBlocking {
        file.writeText("x".repeat(100_000))
        backups.save(Uri.fromFile(file))
        assertEquals(ReminderSettings(), backups.open(Uri.fromFile(file)).settings)
    }

    @Test
    fun `the partner's plants are neither saved nor replaced`() = runBlocking {
        val theirs = Plot("2027-01", 4, "PINE", 1, mine = false)
        database.garden().save(theirs)
        database.garden().save(Plot("2027-01", 9, "TULIP", 1))
        assertEquals(listOf(9), database.records().read().plots.map { it.cell })

        database.records().replace(records)

        assertEquals(listOf(theirs, records.plots[1]), database.garden().plots().first())
        assertEquals(setOf(9, 120), database.garden().changes().first().map { it.cell }.toSet())
    }

    @Test
    fun `other and damaged files are refused`() {
        val good = Backup(Instant.ofEpochMilli(1_800_000_000_000), settings, records).toJson()
        assertEquals(settings, Backup.of(good).settings)
        listOf(
            "",
            "halo",
            "{}",
            good.dropLast(good.length / 3),
            good.replace("\"app\":\"fleureau\"", "\"app\":\"lain\""),
            good.replace("\"ml\":120", "\"ml\":-120"),
            good.replace("MISSED", "???"),
            good.replace("2027-01", "2027-13"),
            JSONObject(good).apply { remove("flares") }.toString()
        ).forEach { text -> assertThrows(text.take(40), Exception::class.java) { Backup.of(text) } }
        assertThrows(NewerBackupException::class.java) {
            Backup.of(JSONObject(good).put("version", 2).toString())
        }
    }

    @Test
    fun `a backup holds no key to the couple`() {
        val json = JSONObject(Backup(Instant.EPOCH, settings, records).toJson())
        val expected = setOf(
            "app", "version", "saved_at", "settings", "drinks", "targets", "reminders", "plots", "flares"
        )
        assertEquals(expected, json.keys().asSequence().toSet())
    }
}
