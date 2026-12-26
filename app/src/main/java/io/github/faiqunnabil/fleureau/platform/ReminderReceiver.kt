package io.github.faiqunnabil.fleureau.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.faiqunnabil.fleureau.container
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import kotlinx.coroutines.launch

/** Alarms, notification buttons, and system events that can shift the schedule. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        val result = goAsync()
        container.scope.launch {
            try {
                val answer = ReminderAction.entries.find { it.name == intent.action }
                when {
                    answer != null -> container.answer(answer)
                    intent.action == ACTION_ALARM -> container.coordinator.onAlarm()
                    else -> container.coordinator.reconcile()
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val ACTION_ALARM = "io.github.faiqunnabil.fleureau.ALARM"

        fun answerIntent(context: Context, action: ReminderAction): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(action.name),
            PendingIntent.FLAG_IMMUTABLE
        )
    }
}
