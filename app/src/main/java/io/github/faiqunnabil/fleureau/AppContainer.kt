package io.github.faiqunnabil.fleureau

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import io.github.faiqunnabil.fleureau.data.FleureauDatabase
import io.github.faiqunnabil.fleureau.data.ReminderStore
import io.github.faiqunnabil.fleureau.platform.ExactAlarmScheduler
import io.github.faiqunnabil.fleureau.platform.ReminderNotifier
import io.github.faiqunnabil.fleureau.platform.RingController
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import io.github.faiqunnabil.fleureau.reminder.ReminderCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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
    val coordinator = ReminderCoordinator(store, database.reminders(), ExactAlarmScheduler(context), rings)

    suspend fun answer(action: ReminderAction) {
        if (rings.current.value?.trial == true) rings.stop() else coordinator.onAction(action)
    }
}
