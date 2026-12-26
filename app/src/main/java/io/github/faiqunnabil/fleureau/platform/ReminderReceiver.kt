package io.github.faiqunnabil.fleureau.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import io.github.faiqunnabil.fleureau.AppContainer
import io.github.faiqunnabil.fleureau.container
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import io.github.faiqunnabil.fleureau.ui.refusal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Alarms, notification and widget buttons, and system events that can shift the schedule. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        val result = goAsync()
        container.scope.launch {
            try {
                container.recheckClock()
                val answer = ReminderAction.entries.find { it.name == intent.action }
                when {
                    answer != null -> container.answer(answer)
                    intent.action == ACTION_ALARM -> container.coordinator.onAlarm()
                    intent.action == ACTION_LOG -> logPortion(context, container)
                    else -> container.coordinator.reconcile()
                }
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun logPortion(context: Context, container: AppContainer) {
        val portion = container.store.settings.first().portionMl
        val refusal = container.coordinator.logPortion().refusal(context.resources, portion) ?: return
        withContext(Dispatchers.Main) { Toast.makeText(context, refusal, Toast.LENGTH_LONG).show() }
    }

    companion object {
        const val ACTION_ALARM = "io.github.faiqunnabil.fleureau.ALARM"
        const val ACTION_NEW_DAY = "io.github.faiqunnabil.fleureau.NEW_DAY"
        private const val ACTION_LOG = "io.github.faiqunnabil.fleureau.LOG"

        fun logIntent(context: Context): Intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_LOG)

        fun answerIntent(context: Context, action: ReminderAction): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(action.name),
            PendingIntent.FLAG_IMMUTABLE
        )
    }
}
