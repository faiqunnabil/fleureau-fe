package io.github.faiqunnabil.fleureau.platform

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import io.github.faiqunnabil.fleureau.R

/** What the app needs from the system, whether it has it, and the screen that grants it. */
enum class Permission(@param:StringRes val title: Int, @param:StringRes val hint: Int) {
    NOTIFICATIONS(R.string.permission_notifications, R.string.permission_notifications_hint) {
        override fun isGranted(context: Context) =
            context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

        override fun request(context: Context) = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    },
    OVERLAY(R.string.permission_overlay, R.string.permission_overlay_hint) {
        override fun isGranted(context: Context) = Settings.canDrawOverlays(context)

        override fun request(context: Context) = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, context.packageUri())
    },
    ALARM(R.string.permission_alarm, R.string.permission_alarm_hint) {
        override fun isGranted(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

        override fun request(context: Context) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, context.packageUri())
        } else {
            appDetails(context)
        }
    },
    LOCK_SCREEN(R.string.permission_lock_screen, R.string.permission_lock_screen_hint) {
        override fun isGranted(context: Context) = androidAllows(context) && XiaomiLock.isOpen(context)

        override fun request(context: Context) = if (androidAllows(context)) {
            XiaomiLock.settings(context)
        } else {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, context.packageUri())
        }

        private fun androidAllows(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    },
    BATTERY(R.string.permission_battery, R.string.permission_battery_hint) {
        override fun isGranted(context: Context) =
            context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

        @SuppressLint("BatteryLife")
        override fun request(context: Context) =
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, context.packageUri())
    };

    abstract fun isGranted(context: Context): Boolean

    protected abstract fun request(context: Context): Intent

    fun openSettings(context: Context) {
        if (!context.tryStart(request(context))) context.tryStart(appDetails(context))
    }

    companion object {
        fun missing(context: Context): Set<Permission> = entries.filterNot { it.isGranted(context) }.toSet()
    }
}

internal fun appDetails(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, context.packageUri())

internal fun Context.tryStart(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (missing: ActivityNotFoundException) {
    Log.i("Permissions", "No screen for $intent", missing)
    false
} catch (closed: SecurityException) {
    Log.i("Permissions", "Screen is not open to other apps: $intent", closed)
    false
}

private fun Context.packageUri() = Uri.fromParts("package", packageName, null)
