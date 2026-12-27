package io.github.faiqunnabil.fleureau.platform

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process

/**
 * Xiaomi phones have two switches of their own, off by default. While they are off, a locked phone stays dark and only
 * shows the notification, although Android itself allows the full screen.
 */
internal object XiaomiLock {
    private const val SHOW_WHEN_LOCKED = 10020
    private const val OPEN_FROM_BACKGROUND = 10021

    /** Also true when the switches cannot be read, so nobody is asked for something that cannot be fixed. */
    fun isOpen(context: Context): Boolean = !Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) ||
        listOf(SHOW_WHEN_LOCKED, OPEN_FROM_BACKGROUND).all { allows(context, it) }

    @SuppressLint("DiscouragedPrivateApi")
    private fun allows(context: Context, switch: Int): Boolean = try {
        val check = AppOpsManager::class.java
            .getMethod("checkOpNoThrow", Int::class.java, Int::class.java, String::class.java)
        val operations = context.getSystemService(AppOpsManager::class.java)
        check.invoke(operations, switch, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    } catch (_: ReflectiveOperationException) {
        true
    }

    fun settings(context: Context): Intent = Intent("miui.intent.action.APP_PERM_EDITOR")
        .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
        .putExtra("extra_pkgname", context.packageName)
}
