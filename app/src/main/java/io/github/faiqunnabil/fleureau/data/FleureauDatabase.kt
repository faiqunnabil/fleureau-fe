package io.github.faiqunnabil.fleureau.data

import androidx.room3.AutoMigration
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Delete
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "reminder")
data class ReminderRecord(@PrimaryKey val slot: Long, val outcome: String, val recordedAt: Long)

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(records: List<ReminderRecord>)

    @Query("SELECT * FROM reminder ORDER BY slot")
    suspend fun all(): List<ReminderRecord>
}

@Entity(tableName = "drink", indices = [Index("at")])
data class Drink(@PrimaryKey(autoGenerate = true) val id: Long = 0, val at: Long, val ml: Int)

@Dao
interface DrinkDao {
    @Insert
    suspend fun add(drink: Drink)

    @Delete
    suspend fun remove(drink: Drink)

    @Query("SELECT * FROM drink WHERE at >= :from ORDER BY at DESC")
    fun since(from: Long): Flow<List<Drink>>

    @Query("SELECT MAX(at) FROM drink")
    suspend fun lastAt(): Long?
}

@Database(
    entities = [ReminderRecord::class, Drink::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
abstract class FleureauDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao

    abstract fun drinks(): DrinkDao
}
