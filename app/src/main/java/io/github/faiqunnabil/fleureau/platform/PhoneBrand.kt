package io.github.faiqunnabil.fleureau.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.annotation.ArrayRes
import io.github.faiqunnabil.fleureau.R

/** Phone families that stop background apps in their own way, with the steps and screens that prevent it. */
enum class PhoneBrand(
    val label: String,
    @param:ArrayRes val steps: Int,
    private val makers: Set<String>,
    private val screens: List<Pair<String, String>>
) {
    XIAOMI(
        "Xiaomi, Redmi, POCO",
        R.array.brand_xiaomi,
        setOf("xiaomi", "redmi", "poco"),
        listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity"
        )
    ),
    SAMSUNG(
        "Samsung",
        R.array.brand_samsung,
        setOf("samsung"),
        listOf(
            "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity"
        )
    ),
    TRANSSION(
        "Infinix, Tecno, itel",
        R.array.brand_transsion,
        setOf("infinix", "tecno", "itel", "transsion"),
        listOf(
            "com.transsion.phonemanager" to "com.itel.autobootmanager.activity.AutoBootMgrActivity"
        )
    ),
    OPPO(
        "OPPO, realme, OnePlus",
        R.array.brand_oppo,
        setOf("oppo", "realme", "oneplus"),
        listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
        )
    ),
    VIVO(
        "vivo, iQOO",
        R.array.brand_vivo,
        setOf("vivo", "iqoo"),
        listOf(
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
        )
    )
    ;

    /** Opens the brand's own screen when it exists, otherwise the app info page. */
    fun openSettings(context: Context) {
        val candidates = screens.map { (app, screen) -> Intent().setComponent(ComponentName(app, screen)) }
        if (candidates.none(context::tryStart)) context.tryStart(appDetails(context))
    }

    companion object {
        fun of(manufacturer: String, brand: String): PhoneBrand? =
            entries.find { manufacturer.lowercase() in it.makers || brand.lowercase() in it.makers }
    }
}
