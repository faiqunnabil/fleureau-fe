package io.github.faiqunnabil.fleureau.reminder

import java.time.LocalTime
import java.time.ZonedDateTime

private const val DAY_MINUTES = 24 * 60
private const val MINUTES_BEFORE_QUIET = 60

/** Reminder slots of a day: from the end of quiet hours until one hour before they start again. */
class ReminderSchedule(private val settings: ReminderSettings) {
    private val awakeMinutes =
        minutesAfterQuiet(settings.quietStart).let { if (it == 0) DAY_MINUTES else it }

    fun isQuiet(time: LocalTime): Boolean = minutesAfterQuiet(time) >= awakeMinutes

    fun nextSlot(after: ZonedDateTime): ZonedDateTime {
        val today = after.toLocalDate()
        val lastOffset = maxOf(awakeMinutes - MINUTES_BEFORE_QUIET, 0)
        return (-1L..1L).asSequence()
            .map { today.plusDays(it).atTime(settings.quietEnd) }
            .flatMap { wakeUp ->
                (0..lastOffset step settings.intervalMinutes).asSequence()
                    .map { wakeUp.plusMinutes(it.toLong()).atZone(after.zone) }
            }
            .first { it.isAfter(after) }
    }

    private fun minutesAfterQuiet(time: LocalTime): Int =
        Math.floorMod((time.toSecondOfDay() - settings.quietEnd.toSecondOfDay()) / 60, DAY_MINUTES)
}
