package io.github.faiqunnabil.fleureau.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.faiqunnabil.fleureau.container
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

                    intent.action == ACTION_LOG ->
                        container.coordinator.logDrink(container.store.settings.first().portionMl)

                    else -> container.coordinator.reconcile()
                }
            } finally {
                result.finish()
            }
        }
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
