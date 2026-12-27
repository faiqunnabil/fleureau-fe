package io.github.faiqunnabil.fleureau.garden

import android.content.Context
import android.graphics.BitmapFactory
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.FleureauDatabase
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.progress.DayIntake
import io.github.faiqunnabil.fleureau.progress.Progress
import java.time.LocalDate
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class GardenTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder<FleureauDatabase>(context)
        .setDriver(AndroidSQLiteDriver())
        .build()
    private val today = LocalDate.of(2027, 3, 31)
    private val progress = MutableStateFlow(reached(days = 0))
    private val garden = Garden(database.garden(), progress)

    private fun reached(days: Int, on: LocalDate = today) = Progress(
        on,
        (0 until days).associate { on.minusDays(it.toLong()) to DayIntake(listOf(Drink(at = 0, ml = 2_000)), 2_000) }
    )

    private suspend fun wallet() = Wallet(progress.value, garden.plots.first())

    @After
    fun tearDown() = database.close()

    @Test
    fun `every item has its picture`() = GardenItem.entries.forEach { item ->
        assertNotNull(item.name, context.assets.open(item.asset).use(BitmapFactory::decodeStream))
    }

    @Test
    fun `reached days give free flowers and the rest costs points`() = runBlocking {
        progress.value = reached(days = 1)
        assertEquals(0, wallet().costOf(GardenItem.IRIS))
        garden.change(0, GardenItem.IRIS)
        assertEquals(30, wallet().points)
        garden.change(1, GardenItem.IRIS)
        assertEquals(25, wallet().points)
        garden.change(1, null)
        assertEquals(30, wallet().points)
    }

    @Test
    fun `quick taps cannot spend the same points twice`() = runBlocking {
        val changes = (0..3).map { async { garden.change(it, GardenItem.JACARANDA) } }.awaitAll()
        assertEquals(1, changes.count { it != null })
        assertEquals(8, wallet().points)
    }

    @Test
    fun `replacing pays back the old object first`() = runBlocking {
        garden.change(5, GardenItem.COTTAGE)
        assertNull(garden.change(6, GardenItem.PATH))
        assertNull(garden.change(5, GardenItem.COTTAGE))
        assertNotNull(garden.change(5, GardenItem.WINDMILL))
        assertEquals(2, wallet().points)
    }

    @Test
    fun `undo walks back one change at a time`() = runBlocking {
        val changes = listOf(GardenItem.BENCH, GardenItem.PINE, null).map { garden.change(16, it)!! }
        garden.undo(changes[2])
        assertEquals("PINE", garden.plots.first().single().item)
        garden.undo(changes[1])
        assertEquals("BENCH", garden.plots.first().single().item)
        garden.undo(changes[0])
        assertEquals(emptyList<Plot>(), garden.plots.first())
    }

    @Test
    fun `a new month starts empty and keeps the old one`() = runBlocking {
        progress.value = reached(days = 4)
        garden.change(3, GardenItem.DAISY)
        progress.value = reached(days = 0, on = today.plusDays(1))
        garden.change(3, GardenItem.PATH)
        assertEquals(
            listOf(Plot("2027-03", 3, "DAISY", 2), Plot("2027-04", 3, "PATH", 1)),
            garden.plots.first()
        )
    }

    @Test
    fun `the partner's plants cost nothing here`() = runBlocking {
        database.garden().save(Plot("2027-03", 1, "COTTAGE", 1, mine = false))
        assertEquals(20, wallet().points)
        garden.undo(garden.change(1, GardenItem.PATH)!!)
        assertEquals(false, garden.plots.first().single().mine)
    }

    @Test
    fun `points never show below zero`() = runBlocking {
        progress.value = reached(days = 2)
        repeat(2) { garden.change(it, GardenItem.COTTAGE) }
        progress.value = reached(days = 0)
        assertEquals(0, wallet().points)
        assertNull(garden.change(5, GardenItem.PATH))
        assertNotNull(garden.change(1, null))
    }

    @Test
    fun `every plot has its own cell and stays inside its land`() {
        val places = Land.entries.flatMap { it.places }
        assertEquals((0..120).toList(), places.map { it.cell }.sorted())
        assertTrue(places.all { it.left >= 0 && it.left + it.width <= Land.WIDTH && it.top + it.depth <= Land.HEIGHT })
    }

    @Test
    fun `a land opens with twenty plots in one month and stays open while something grows there`() = runBlocking {
        val dao = database.garden()
        val field = Land.FIELD.places.map { it.cell }
        field.take(19).forEach { dao.save(Plot("2027-03", it, "PATH", 1, mine = false)) }
        dao.save(Plot("2027-02", field[20], "PATH", 1))
        assertEquals(1, Land.RIVERSIDE.missing(garden.plots.first()))
        assertNull(garden.change(7, GardenItem.PATH))
        dao.save(Plot("2027-03", field[19], "PATH", 1, mine = false))
        assertNotNull(garden.change(7, GardenItem.PATH))
        dao.clearPartner()
        assertEquals(0, Land.RIVERSIDE.missing(garden.plots.first()))
        assertNull(garden.change(91, GardenItem.PATH))
        assertNull(garden.change(121, GardenItem.PATH))
    }
}
