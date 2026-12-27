package io.github.faiqunnabil.fleureau.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.faiqunnabil.fleureau.MainActivity
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.couple.Partner
import io.github.faiqunnabil.fleureau.reminder.ReminderAction

/** The reminder channel itself is silent: sound and vibration follow the in-app switches through [Ringer]. */
class ReminderNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_reminder),
            NotificationManager.IMPORTANCE_HIGH
        )
        channel.setSound(null, null)
        channel.enableVibration(false)
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        manager.createNotificationChannel(channel)
        manager.createNotificationChannel(
            NotificationChannel(
                POKE_CHANNEL_ID,
                context.getString(R.string.channel_poke),
                NotificationManager.IMPORTANCE_HIGH
            )
        )
    }

    /** [quiet] keeps the banner from covering a takeover that is already on screen. */
    fun build(fullScreen: Boolean, portionMl: Int, quiet: Boolean = false): Notification {
        val open = PendingIntent.getActivity(
            context,
            0,
            TakeoverActivity.intent(context),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_drop)
            .setColor(context.getColor(R.color.lavender_deep))
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(context.getString(R.string.notification_text, portionMl))
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(quiet)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                0,
                context.getString(R.string.action_drank, portionMl),
                ReminderReceiver.answerIntent(context, ReminderAction.DRANK)
            )
            .addAction(
                0,
                context.getString(R.string.action_snooze),
                ReminderReceiver.answerIntent(context, ReminderAction.SNOOZE)
            )
            .apply { if (fullScreen) setFullScreenIntent(open, true) }
            .build()
    }

    fun post(fullScreen: Boolean, portionMl: Int) {
        manager.notify(NOTIFICATION_ID, build(fullScreen, portionMl))
    }

    /** A [quiet] poke waits in the notification list without a sound. */
    fun postPoke(partner: Partner?, quiet: Boolean = false) {
        val name = partner?.name ?: context.getString(R.string.partner_unnamed)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, POKE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_drop)
            .setColor(context.getColor(R.color.lavender_deep))
            .setContentTitle(context.getString(R.string.poke_title, name))
            .setContentText(context.resources.getStringArray(R.array.poke_texts).random())
            .setContentIntent(open)
            .setAutoCancel(true)
            .setSilent(quiet)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(POKE_NOTIFICATION_ID, notification)
    }

    fun cancel() {
        manager.cancel(NOTIFICATION_ID)
    }

    companion object {
        const val NOTIFICATION_ID = 1
        private const val POKE_NOTIFICATION_ID = 2
        private const val CHANNEL_ID = "reminder"
        private const val POKE_CHANNEL_ID = "poke"
    }
}
