package io.github.faiqunnabil.fleureau.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
    fun `version 1 keeps its answers and can store drinks`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("old.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val schema = JSONObject(File("schemas/${FleureauDatabase::class.java.name}/1.json").readText())
                .getJSONObject("database")
            val table = schema.getJSONArray("entities").getJSONObject(0)
            old.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName")))
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { old.execSQL(setup.getString(it)) }
            old.execSQL("INSERT INTO reminder VALUES (1000, 'DRANK', 2000)")
            old.version = 1
        }
        val database = Room.databaseBuilder<FleureauDatabase>(context, file.path)
            .setDriver(AndroidSQLiteDriver())
            .build()
        assertEquals(listOf(ReminderRecord(1000, "DRANK", 2000)), database.reminders().all())
        database.drinks().add(Drink(at = 3000, ml = 120))
        assertEquals(120, database.drinks().since(3000).first().single().ml)
        assertEquals(3000L, database.drinks().lastAt())
        database.close()
    }
}
