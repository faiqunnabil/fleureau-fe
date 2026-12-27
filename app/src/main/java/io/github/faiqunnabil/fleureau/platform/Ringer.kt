package io.github.faiqunnabil.fleureau.platform

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.KeyEvent
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.io.IOException

/** Plays the water chime and vibrates until [stop]. Call from the main thread. */
class Ringer(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val alarmAudio = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(alarmAudio)
        .build()
    private var player: MediaPlayer? = null
    private var ringing = false

    fun start(settings: ReminderSettings) {
        stop()
        if (inCall()) return
        ringing = settings.sound || settings.vibration
        val filter = context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
        if (settings.sound && isAudible(audio.ringerMode, filter)) play()
        if (settings.vibration) vibrate()
    }

    fun inCall(): Boolean = inCall(audio.mode)

    /** A volume button silences the reminder instead of changing the volume. Returns whether [event] is used up. */
    fun hush(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || event.keyCode !in VOLUME_KEYS) return false
        if (event.repeatCount > 0) return true
        return ringing.also { if (it) stop() }
    }

    fun stop() {
        ringing = false
        player?.release()
        player = null
        audio.abandonAudioFocusRequest(focus)
        vibrator.cancel()
    }

    private fun play() {
        audio.requestAudioFocus(focus)
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(alarmAudio)
                context.resources.openRawResourceFd(R.raw.water_chime).use(::setDataSource)
                isLooping = true
                prepare()
                start()
            }
        } catch (failure: IOException) {
            Log.e(TAG, "Could not play the reminder sound", failure)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        vibrator.vibrate(VibrationEffect.createWaveform(VIBRATION_PATTERN, 0), alarmAudio)
    }

    companion object {
        private const val TAG = "Ringer"
        private val VOLUME_KEYS =
            setOf(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_MUTE)
        private val VIBRATION_PATTERN = longArrayOf(0, 180, 160, 180, 2480)

        fun isAudible(ringerMode: Int, interruptionFilter: Int): Boolean =
            ringerMode == AudioManager.RINGER_MODE_NORMAL &&
                interruptionFilter <= NotificationManager.INTERRUPTION_FILTER_ALL

        fun inCall(audioMode: Int): Boolean = audioMode == AudioManager.MODE_RINGTONE ||
            audioMode == AudioManager.MODE_IN_CALL ||
            audioMode == AudioManager.MODE_IN_COMMUNICATION
    }
}
