package io.github.faiqunnabil.fleureau.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.faiqunnabil.fleureau.MainActivity
import io.github.faiqunnabil.fleureau.reminder.AlarmScheduler
import java.time.Instant

/** One alarm at a time. Alarm-clock alarms are the only kind Doze never delays. */
class ExactAlarmScheduler(private val context: Context) : AlarmScheduler {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun schedule(at: Instant?) {
        val alarm = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (at == null) {
            manager.cancel(alarm)
            return
        }
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        try {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(at.toEpochMilli(), openApp), alarm)
        } catch (denied: SecurityException) {
            Log.w(TAG, "Exact alarms not allowed, falling back to an inexact one", denied)
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), alarm)
        }
    }

    private companion object {
        const val TAG = "ExactAlarmScheduler"
    }
}
