package io.github.faiqunnabil.fleureau.platform

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.KeyEvent
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import io.github.faiqunnabil.fleureau.reminder.Tone
import java.io.File
import java.io.IOException

/** Plays the chosen sound and vibrates until [stop]. Call from the main thread. */
class Ringer(private val context: Context, private val ownTone: File) {
    private val later = Handler(Looper.getMainLooper())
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
        if (settings.sound && isAudible(audio.ringerMode, filter)) play(settings.tone)
        if (settings.vibration) vibrate()
    }

    /** Lets the user hear a sound while choosing. */
    fun preview(tone: Tone) {
        start(ReminderSettings(tone = tone, vibration = false))
        later.postDelayed(::stop, PREVIEW_MS)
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
        later.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        audio.abandonAudioFocusRequest(focus)
        vibrator.cancel()
    }

    private fun play(tone: Tone) {
        audio.requestAudioFocus(focus)
        val player = MediaPlayer()
        this.player = player
        try {
            player.setAudioAttributes(alarmAudio)
            val resource = resources[tone]
            if (resource != null) {
                context.resources.openRawResourceFd(resource).use(player::setDataSource)
                player.isLooping = true
            } else {
                player.setDataSource(ownTone.path)
                player.setOnCompletionListener { later.postDelayed(it::start, PAUSE_MS) }
            }
            player.setOnErrorListener { _, what, extra ->
                fallBack(tone, IOException("Player error $what, $extra"))
                true
            }
            player.prepare()
            player.start()
        } catch (failure: IOException) {
            fallBack(tone, failure)
        } catch (failure: IllegalStateException) {
            fallBack(tone, failure)
        }
    }

    private fun fallBack(tone: Tone, failure: Exception) {
        Log.e(TAG, "Could not play $tone", failure)
        player?.release()
        player = null
        if (tone != Tone.WATER) play(Tone.WATER)
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        vibrator.vibrate(VibrationEffect.createWaveform(VIBRATION_PATTERN, 0), alarmAudio)
    }

    companion object {
        private const val TAG = "Ringer"
        private const val PREVIEW_MS = 5_000L

        /** Keeps a short recording from repeating without a breath. */
        private const val PAUSE_MS = 1_500L

        /** [Tone.OWN] is a file. */
        private val resources = mapOf(
            Tone.WATER to R.raw.water_chime,
            Tone.BELL to R.raw.soft_bell,
            Tone.MUSIC_BOX to R.raw.music_box,
            Tone.MEOW to R.raw.meow
        )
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
