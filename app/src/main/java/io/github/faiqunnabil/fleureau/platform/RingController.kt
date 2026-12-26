package io.github.faiqunnabil.fleureau.platform

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.faiqunnabil.fleureau.reminder.ReminderMode
import io.github.faiqunnabil.fleureau.reminder.ReminderPresenter
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A reminder on display. [id] differs for every ring, [trial] marks the "try it now" button. */
data class Ring(val id: Long, val settings: ReminderSettings, val fullScreen: Boolean, val trial: Boolean)

/** The single source of truth for what is ringing. [ReminderService] and [TakeoverActivity] follow it. */
class RingController(private val context: Context, private val notifier: ReminderNotifier) : ReminderPresenter {
    private val ring = MutableStateFlow<Ring?>(null)
    val current: StateFlow<Ring?> = ring.asStateFlow()

    override fun ring(settings: ReminderSettings) = show(settings, trial = false)

    fun tryOut(settings: ReminderSettings) = show(settings, trial = true)

    override fun stop() {
        ring.value = null
        notifier.cancel()
    }

    private fun show(settings: ReminderSettings, trial: Boolean) {
        val inCall = Ringer.inCall(context.getSystemService(AudioManager::class.java).mode)
        val fullScreen = settings.mode == ReminderMode.FULL_SCREEN && !inCall
        ring.value = Ring(System.nanoTime(), settings, fullScreen, trial)
        try {
            ContextCompat.startForegroundService(context, Intent(context, ReminderService::class.java))
        } catch (refused: IllegalStateException) {
            Log.w(TAG, "Service start refused, showing only the notification", refused)
            notifier.post(fullScreen, settings.portionMl)
        }
    }

    private companion object {
        const val TAG = "RingController"
    }
}
