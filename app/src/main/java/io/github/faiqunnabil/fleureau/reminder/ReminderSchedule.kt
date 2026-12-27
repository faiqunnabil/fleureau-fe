package io.github.faiqunnabil.fleureau.reminder

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

private const val DAY_MINUTES = 24 * 60
private const val MINUTES_BEFORE_QUIET = 60

private const val FASTING_INTERVAL = 60
private const val SAHUR_INTERVAL = 30
private const val SAHUR_SLOTS = 3

/**
 * Reminder slots of a day: from the end of quiet hours until one hour before they start again.
 *
 * A fasting day starts at iftar instead, and has a second, short window between sahur and imsak.
 */
class ReminderSchedule(private val settings: ReminderSettings) {
    private val hours = settings.fastingHours
    private val dayStartsAt = if (settings.fasting) hours.iftar else settings.quietEnd
    private val bed = if (settings.fasting) hours.bed else settings.quietStart
    private val wakeUp = if (settings.fasting) hours.sahur else settings.quietEnd

    private val imsakOffset = offsetOf(hours.imsak)
    private val sahurOffset = minOf(offsetOf(hours.sahur), imsakOffset)
    private val awakeMinutes = if (settings.fasting) {
        minOf(offsetOf(hours.bed), sahurOffset)
    } else {
        offsetOf(settings.quietStart).let { if (it == 0) DAY_MINUTES else it }
    }

    /** Minutes after [dayStartsAt]. */
    private val slots: List<Int> = run {
        val interval = if (settings.fasting) FASTING_INTERVAL else settings.intervalMinutes
        val day = (0..maxOf(awakeMinutes - MINUTES_BEFORE_QUIET, 0) step interval).toList()
        if (!settings.fasting) return@run day
        day + (sahurOffset until imsakOffset step SAHUR_INTERVAL).take(SAHUR_SLOTS)
    }

    val slotsPerDay: Int get() = slots.size

    fun isQuiet(time: LocalTime): Boolean {
        val offset = offsetOf(time)
        return offset >= awakeMinutes && !(settings.fasting && offset in sahurOffset until imsakOffset)
    }

    fun nextSlot(after: ZonedDateTime): ZonedDateTime {
        val today = after.toLocalDate()
        return (-1L..1L).asSequence()
            .map { today.plusDays(it).atTime(dayStartsAt) }
            .flatMap { start -> slots.asSequence().map { start.plusMinutes(it.toLong()).atZone(after.zone) } }
            .first { it.isAfter(after) }
    }

    /** Midnight, or bedtime for people who go to bed after midnight, so late drinks count for that evening. */
    fun dayStart(at: ZonedDateTime): ZonedDateTime {
        val turn = bed.takeIf { it < wakeUp } ?: LocalTime.MIDNIGHT
        val today = at.toLocalDate()
        val date = if (at.toLocalTime() < turn) today.minusDays(1) else today
        return date.atTime(turn).atZone(at.zone)
    }

    /** The date a moment counts for, see [dayStart]. */
    fun dayOf(at: ZonedDateTime): LocalDate = dayStart(at).toLocalDate()

    private fun offsetOf(time: LocalTime): Int =
        Math.floorMod((time.toSecondOfDay() - dayStartsAt.toSecondOfDay()) / 60, DAY_MINUTES)
}
