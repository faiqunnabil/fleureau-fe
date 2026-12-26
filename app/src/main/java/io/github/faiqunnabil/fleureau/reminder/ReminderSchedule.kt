package io.github.faiqunnabil.fleureau.reminder

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

private const val DAY_MINUTES = 24 * 60
private const val MINUTES_BEFORE_QUIET = 60

/** Reminder slots of a day: from the end of quiet hours until one hour before they start again. */
class ReminderSchedule(private val settings: ReminderSettings) {
    private val awakeMinutes =
        minutesAfterQuiet(settings.quietStart).let { if (it == 0) DAY_MINUTES else it }
    private val lastOffset = maxOf(awakeMinutes - MINUTES_BEFORE_QUIET, 0)

    val slotsPerDay: Int get() = lastOffset / settings.intervalMinutes + 1

    fun isQuiet(time: LocalTime): Boolean = minutesAfterQuiet(time) >= awakeMinutes

    fun nextSlot(after: ZonedDateTime): ZonedDateTime {
        val today = after.toLocalDate()
        return (-1L..1L).asSequence()
            .map { today.plusDays(it).atTime(settings.quietEnd) }
            .flatMap { wakeUp ->
                (0..lastOffset step settings.intervalMinutes).asSequence()
                    .map { wakeUp.plusMinutes(it.toLong()).atZone(after.zone) }
            }
            .first { it.isAfter(after) }
    }

    /** Midnight, or bedtime for people who go to bed after midnight, so late drinks count for that evening. */
    fun dayStart(at: ZonedDateTime): ZonedDateTime {
        val turn = settings.quietStart.takeIf { it < settings.quietEnd } ?: LocalTime.MIDNIGHT
        val today = at.toLocalDate()
        val date = if (at.toLocalTime() < turn) today.minusDays(1) else today
        return date.atTime(turn).atZone(at.zone)
    }

    /** The date a moment counts for, see [dayStart]. */
    fun dayOf(at: ZonedDateTime): LocalDate = dayStart(at).toLocalDate()

    private fun minutesAfterQuiet(time: LocalTime): Int =
        Math.floorMod((time.toSecondOfDay() - settings.quietEnd.toSecondOfDay()) / 60, DAY_MINUTES)
}
