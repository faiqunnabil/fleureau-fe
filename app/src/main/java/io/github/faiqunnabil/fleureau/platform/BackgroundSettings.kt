package io.github.faiqunnabil.fleureau.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Where makers hide the switch that lets apps start by themselves. A phone has at most one of these. */
private val screens = listOf(
    "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
    "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
    "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity",
    "com.transsion.phonemanager" to "com.itel.autobootmanager.activity.AutoBootMgrActivity",
    "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
    "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
    "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
)

/** Opens the maker's own screen when there is one, otherwise the app info page. */
fun openBackgroundSettings(context: Context) {
    val candidates = screens.map { (app, screen) -> Intent().setComponent(ComponentName(app, screen)) }
    if (candidates.none(context::tryStart)) context.tryStart(appDetails(context))
}
