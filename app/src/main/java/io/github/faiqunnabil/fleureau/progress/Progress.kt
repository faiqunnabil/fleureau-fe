package io.github.faiqunnabil.fleureau.progress

import io.github.faiqunnabil.fleureau.data.DayTarget
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.reminder.ReminderSchedule
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private const val POINTS_PER_DAY = 10
private const val OFTEN_MISSED = 2

data class DayIntake(val drinks: List<Drink>, val targetMl: Int) {
    val totalMl: Int = drinks.sumOf(Drink::ml)
    val reached: Boolean get() = totalMl >= targetMl

    /** One point per tenth of the target. Drinking more than the target earns nothing extra. */
    val points: Int get() = totalMl.coerceAtMost(targetMl) * POINTS_PER_DAY / targetMl
}

/** Everything that follows from the drink log. [days] only holds days with a drink. */
class Progress(val today: LocalDate, val days: Map<LocalDate, DayIntake>) {
    val points: Int = days.values.sumOf(DayIntake::points)
    val daysReached: Int = days.values.count(DayIntake::reached)

    /** Days in a row with the target reached. An unfinished today does not break it. */
    val streak: Int = run {
        val last = if (reached(today)) today else today.minusDays(1)
        generateSequence(last) { it.minusDays(1) }.takeWhile(::reached).count()
    }

    private fun reached(day: LocalDate) = days[day]?.reached == true

    companion object {
        fun of(
            drinks: List<Drink>,
            targets: List<DayTarget>,
            settings: ReminderSettings,
            now: ZonedDateTime
        ): Progress {
            val schedule = ReminderSchedule(settings)
            val targetOf = targets.associate { LocalDate.ofEpochDay(it.day) to it.ml }
            val days = drinks
                .groupBy { schedule.dayOf(Instant.ofEpochMilli(it.at).atZone(now.zone)) }
                .mapValues { (day, drunk) -> DayIntake(drunk, targetOf[day] ?: settings.dailyTargetMl) }
            return Progress(schedule.dayOf(now), days)
        }
    }
}

/** The reminder times that are missed most, with how often. A single miss is no habit. */
fun oftenMissed(slots: List<Long>, zone: ZoneId, limit: Int = 3): List<Pair<LocalTime, Int>> =
    slots.groupingBy { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }.eachCount().toList()
        .filter { (_, count) -> count >= OFTEN_MISSED }
        .sortedWith(compareByDescending<Pair<LocalTime, Int>> { it.second }.thenBy { it.first })
        .take(limit)
