package io.github.faiqunnabil.fleureau.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class MigrationTest {
    @Test
    fun `version 1 keeps its answers`() = runBlocking {
        val database = upgradedFrom(1) { execSQL("INSERT INTO reminder VALUES (1000, 'DRANK', 2000)") }
        assertEquals(listOf(ReminderRecord(1000, "DRANK", 2000)), database.reminders().all())
        database.drinks().add(Drink(at = 3000, ml = 120))
        assertEquals(3000L, database.drinks().lastAt())
        database.close()
    }

    @Test
    fun `version 2 keeps its drinks and can store the rest`() = runBlocking {
        val database = upgradedFrom(2) { execSQL("INSERT INTO drink VALUES (1, 3000, 120)") }
        assertEquals(listOf(Drink(1, 3000, 120)), database.drinks().since(0).first())
        val plot = Plot("2027-03", 4, "DAISY", 1)
        val flare = Flare(id = 1, startedOn = 5, endedOn = null, symptoms = "", severity = 1, note = "")
        database.garden().save(plot)
        database.flares().save(flare)
        database.drinks().saveTarget(DayTarget(5, 2_000))
        assertEquals(listOf(plot), database.garden().plots().first())
        assertEquals(listOf(flare), database.flares().flares().first())
        assertEquals(listOf(DayTarget(5, 2_000)), database.drinks().targets().first())
        database.close()
    }

    @Test
    fun `version 3 keeps its garden as the owner's own`() = runBlocking {
        val database = upgradedFrom(3) { execSQL("INSERT INTO plot VALUES ('2027-03', 4, 'DAISY', 2)") }
        assertEquals(listOf(Plot("2027-03", 4, "DAISY", 2, mine = true)), database.garden().plots().first())
        assertEquals(emptyList<PlotChange>(), database.garden().changes().first())
        database.garden().markAll()
        assertEquals(4, database.garden().changes().first().single().cell)
        database.close()
    }

    private fun upgradedFrom(version: Int, fill: SQLiteDatabase.() -> Unit): FleureauDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("old$version.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val schema = JSONObject(File("schemas/${FleureauDatabase::class.java.name}/$version.json").readText())
                .getJSONObject("database")
            schema.getJSONArray("entities").objects().forEach { table ->
                val name = table.getString("tableName")
                val indices = table.optJSONArray("indices")?.objects().orEmpty()
                (listOf(table) + indices).forEach {
                    old.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", name))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { old.execSQL(setup.getString(it)) }
            old.fill()
            old.version = version
        }
        return Room.databaseBuilder<FleureauDatabase>(context, file.path).setDriver(AndroidSQLiteDriver()).build()
    }

    private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
}
