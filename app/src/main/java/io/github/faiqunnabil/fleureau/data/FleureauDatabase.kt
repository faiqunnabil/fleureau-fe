package io.github.faiqunnabil.fleureau.data

import androidx.room3.AutoMigration
import androidx.room3.ColumnInfo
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
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

@Entity(tableName = "reminder")
data class ReminderRecord(@PrimaryKey val slot: Long, val outcome: String, val recordedAt: Long)

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(records: List<ReminderRecord>)

    @Query("SELECT slot FROM reminder WHERE outcome = 'MISSED' AND slot >= :from")
    fun missedSince(from: Long): Flow<List<Long>>

    @Query("SELECT * FROM reminder ORDER BY slot")
    suspend fun all(): List<ReminderRecord>
}

@Entity(tableName = "drink", indices = [Index("at")])
data class Drink(@PrimaryKey(autoGenerate = true) val id: Long = 0, val at: Long, val ml: Int)

/** The target that counted on a day. Days are stored as epoch days. */
@Entity(tableName = "day_target")
data class DayTarget(@PrimaryKey val day: Long, val ml: Int)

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTarget(target: DayTarget)

    @Query("UPDATE day_target SET ml = :ml WHERE day = :day")
    suspend fun changeTarget(day: Long, ml: Int)

    @Query("SELECT * FROM day_target")
    fun targets(): Flow<List<DayTarget>>
}

/** One filled plot. [month] is written as 2026-12, [fullness] runs from 1 to 3. The partner planted what is not [mine]. */
@Entity(tableName = "plot", primaryKeys = ["month", "cell"])
data class Plot(
    val month: String,
    val cell: Int,
    val item: String,
    val fullness: Int,
    @ColumnInfo(defaultValue = "1") val mine: Boolean = true
)

/** A plot that changed on this phone and still has to be sent. A newer change gets a new [id]. */
@Entity(tableName = "plot_change", indices = [Index("month", "cell", unique = true)])
data class PlotChange(@PrimaryKey(autoGenerate = true) val id: Long = 0, val month: String, val cell: Int)

/** A plot as the partner's phone left it. Without a [plot] it has been emptied. */
data class PlotNews(val month: String, val cell: Int, val plot: Plot?)

@Dao
interface GardenDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(plot: Plot)

    @Query("DELETE FROM plot WHERE month = :month AND cell = :cell")
    suspend fun clear(month: String, cell: Int)

    @Query("DELETE FROM plot WHERE mine = 0")
    suspend fun clearPartner()

    @Query("SELECT * FROM plot ORDER BY month, cell")
    fun plots(): Flow<List<Plot>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun mark(change: PlotChange)

    @Query("SELECT * FROM plot_change ORDER BY id")
    fun changes(): Flow<List<PlotChange>>

    @Query("DELETE FROM plot_change WHERE id IN (:ids)")
    suspend fun unmark(ids: List<Long>)

    @Query("INSERT OR REPLACE INTO plot_change (month, cell) SELECT month, cell FROM plot")
    suspend fun markAll()

    @Transaction
    suspend fun change(month: String, cell: Int, plot: Plot?) {
        if (plot == null) clear(month, cell) else save(plot)
        mark(PlotChange(month = month, cell = cell))
    }

    /** Takes over what the server knows, except where this phone changed something meanwhile. */
    @Transaction
    suspend fun receive(news: List<PlotNews>, sent: List<Long>) {
        unmark(sent)
        val waiting = changes().first().mapTo(mutableSetOf()) { it.month to it.cell }
        news.filter { (it.month to it.cell) !in waiting }.forEach {
            if (it.plot == null) clear(it.month, it.cell) else save(it.plot)
        }
    }
}

/** Days are stored as epoch days, [symptoms] as names joined by commas. */
@Entity(tableName = "flare")
data class Flare(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedOn: Long,
    val endedOn: Long?,
    val symptoms: String,
    val severity: Int,
    val note: String
)

@Dao
interface FlareDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(flare: Flare)

    @Delete
    suspend fun remove(flare: Flare)

    @Query("SELECT * FROM flare ORDER BY startedOn DESC, id DESC")
    fun flares(): Flow<List<Flare>>
}

@Database(
    entities = [ReminderRecord::class, Drink::class, DayTarget::class, Plot::class, PlotChange::class, Flare::class],
    version = 4,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4)
    ]
)
abstract class FleureauDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao

    abstract fun drinks(): DrinkDao

    abstract fun garden(): GardenDao

    abstract fun flares(): FlareDao
}
