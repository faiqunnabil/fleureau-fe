package io.github.faiqunnabil.fleureau.progress

import io.github.faiqunnabil.fleureau.data.Flare
import java.time.LocalDate

private const val DAYS_BEFORE = 7L
private const val FLARES_FOR_PATTERN = 3

/** [urgent] symptoms need a doctor soon, following the advice on nhs.uk. */
enum class Symptom(val urgent: Boolean = false) {
    BURNING,
    FREQUENT,
    SUDDEN,
    CLOUDY,
    TIRED,
    BLOOD(urgent = true),
    LOWER_BELLY(urgent = true),
    BACK(urgent = true),
    FEVER(urgent = true)
}

val Flare.start: LocalDate get() = LocalDate.ofEpochDay(startedOn)
val Flare.end: LocalDate? get() = endedOn?.let(LocalDate::ofEpochDay)
val Flare.symptomSet: Set<Symptom>
    get() = symptoms.split(',').mapNotNull { name -> Symptom.entries.find { it.name == name } }.toSet()

fun Flare.covers(day: LocalDate, today: LocalDate): Boolean = day in start..(end ?: maxOf(start, today))

/** Average daily intake in the week before a flare, next to all other days. */
data class FlarePattern(val beforeMl: Int, val otherMl: Int)

/** Null until enough flares have logged days before them: fewer would only show chance. */
fun flarePattern(flares: List<Flare>, progress: Progress): FlarePattern? {
    val finished = progress.days.filterKeys { it < progress.today }
    val weeks = flares.map { flare ->
        finished.keys.filter { it >= flare.start.minusDays(DAYS_BEFORE) && it < flare.start }.toSet()
    }
    if (weeks.count { it.isNotEmpty() } < FLARES_FOR_PATTERN) return null
    val before = weeks.flatten().toSet()
    val other = finished.keys.filter { day -> day !in before && flares.none { it.covers(day, progress.today) } }
    if (other.isEmpty()) return null
    val average = { days: Collection<LocalDate> -> days.map { finished.getValue(it).totalMl }.average().toInt() }
    return FlarePattern(average(before), average(other))
}
