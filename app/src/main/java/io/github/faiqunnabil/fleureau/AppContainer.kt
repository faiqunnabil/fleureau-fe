package io.github.faiqunnabil.fleureau

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.FleureauDatabase
import io.github.faiqunnabil.fleureau.data.ReminderStore
import io.github.faiqunnabil.fleureau.platform.ExactAlarmScheduler
import io.github.faiqunnabil.fleureau.platform.ReminderNotifier
import io.github.faiqunnabil.fleureau.platform.RingController
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import io.github.faiqunnabil.fleureau.reminder.ReminderCoordinator
import io.github.faiqunnabil.fleureau.reminder.ReminderSchedule
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Everything that lives as long as the process. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val notifier = ReminderNotifier(context)
    val rings = RingController(context, notifier)
    val store = ReminderStore(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope
        ) { context.preferencesDataStoreFile("reminder") }
    )
    private val database = Room.databaseBuilder<FleureauDatabase>(context, "fleureau.db")
        .setDriver(AndroidSQLiteDriver())
        .build()
    val alarms = ExactAlarmScheduler(context)
    val coordinator = ReminderCoordinator(
        store,
        database.reminders(),
        database.drinks(),
        alarms,
        rings
    )

    private val clockChecks = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val today: Flow<Today> = combine(store.settings, store.pending, clockChecks) { settings, pending, _ ->
        settings to pending
    }.flatMapLatest { (settings, pending) ->
        val dayStart = ReminderSchedule(settings).dayStart(ZonedDateTime.now())
        database.drinks().since(dayStart.toInstant().toEpochMilli())
            .map { Today(settings, pending?.dueAt, it, dayStart.plusDays(1).toInstant()) }
    }

    /** Nothing stored changes when a day ends or the clock is moved, so [today] has to be told. */
    fun recheckClock() = clockChecks.update { it + 1 }

    suspend fun remove(drink: Drink) = database.drinks().remove(drink)

    suspend fun answer(action: ReminderAction) {
        if (rings.current.value?.trial == true) rings.stop() else coordinator.onAction(action)
    }
}
