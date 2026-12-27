package io.github.faiqunnabil.fleureau.platform

import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.faiqunnabil.fleureau.container
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Rings, and keeps the takeover on top until the reminder is answered or missed. */
class ReminderService : Service() {
    private lateinit var scope: CoroutineScope
    private val ringer get() = container.ringer
    private lateinit var overlay: TakeoverOverlay
    private var following: Job? = null

    private val unlocked = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            container.rings.current.value?.takeIf { it.fullScreen }?.let { showOverlay(it.settings) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        scope = MainScope()
        overlay = TakeoverOverlay(this)
        ContextCompat.registerReceiver(
            this,
            unlocked,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A removed and re-posted notification launches its full-screen intent again; an updated one does not.
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        val ring = container.rings.current.value
        val fullScreen = ring?.fullScreen == true
        val portionMl = (ring?.settings ?: ReminderSettings()).portionMl
        ServiceCompat.startForeground(
            this,
            ReminderNotifier.NOTIFICATION_ID,
            container.notifier.build(fullScreen, portionMl, quiet = fullScreen && canOverlay()),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            } else {
                0
            }
        )
        if (following == null) following = scope.launch { container.rings.current.collectLatest(::follow) }
        return START_NOT_STICKY
    }

    private suspend fun follow(ring: Ring?) {
        if (ring == null) {
            ringer.stop()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            overlay.awaitFarewell()
            stopSelf()
            return
        }
        if (ring.fullScreen) showTakeover(ring.settings) else overlay.hide()
        ringer.start(ring.settings)
        withTimeoutOrNull(if (ring.fullScreen) FULL_RING else SHORT_RING) { awaitCall() }
        ringer.stop()
        if (!ring.fullScreen) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            stopSelf()
            return
        }
        awaitCall()
        overlay.hide()
    }

    /** Android 11 and older cannot report the start of a call, so this has to look. */
    private suspend fun awaitCall() {
        while (!ringer.inCall()) delay(CALL_CHECK)
    }

    private fun showTakeover(settings: ReminderSettings) {
        when {
            canOverlay() -> showOverlay(settings)
            !inUse() && Settings.canDrawOverlays(this) -> startActivity(TakeoverActivity.intent(this))
        }
    }

    private fun canOverlay() = inUse() && Settings.canDrawOverlays(this)

    private fun inUse() = getSystemService(PowerManager::class.java).isInteractive &&
        !getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private fun showOverlay(settings: ReminderSettings) {
        if (Settings.canDrawOverlays(this) && !ringer.inCall()) overlay.show(settings)
    }

    override fun onDestroy() {
        unregisterReceiver(unlocked)
        scope.cancel()
        ringer.stop()
        overlay.hide()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private companion object {
        val FULL_RING = 30.seconds
        val SHORT_RING = 5.seconds
        val CALL_CHECK = 1.seconds
    }
}
