package io.github.faiqunnabil.fleureau.data

import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase

@Entity(tableName = "reminder")
data class ReminderRecord(@PrimaryKey val slot: Long, val outcome: String, val recordedAt: Long)

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(records: List<ReminderRecord>)

    @Query("SELECT * FROM reminder ORDER BY slot")
    suspend fun all(): List<ReminderRecord>

    @Query("SELECT MAX(recordedAt) FROM reminder WHERE outcome = 'DRANK'")
    suspend fun lastDrinkAt(): Long?
}

@Database(entities = [ReminderRecord::class], version = 1)
abstract class FleureauDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao
}
