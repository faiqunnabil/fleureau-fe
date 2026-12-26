package io.github.faiqunnabil.fleureau.reminder

import java.time.LocalTime

enum class ReminderMode { FULL_SCREEN, NOTIFICATION }

data class ReminderSettings(
    val enabled: Boolean = true,
    val intervalMinutes: Int = 60,
    val quietStart: LocalTime = LocalTime.of(22, 0),
    val quietEnd: LocalTime = LocalTime.of(5, 0),
    val mode: ReminderMode = ReminderMode.FULL_SCREEN,
    val sound: Boolean = true,
    val vibration: Boolean = true
) {
    companion object {
        val INTERVALS = listOf(60, 90, 120, 180)
    }
}
