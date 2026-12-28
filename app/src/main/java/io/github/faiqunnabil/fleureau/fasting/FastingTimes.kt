package io.github.faiqunnabil.fleureau.fasting

import java.time.LocalDate
import java.time.LocalTime

/** A city or regency as the timetable service knows it. */
data class City(val id: String, val name: String)

/** The official times of one day. */
data class FastingTimes(val iftar: LocalTime, val imsak: LocalTime)

typealias Timetable = Map<LocalDate, FastingTimes>

internal fun Timetable.write(): String = entries.joinToString("\n") { (day, times) ->
    "$day ${times.iftar} ${times.imsak}"
}

/** Lines that cannot be read are left out, so they are downloaded again. */
internal fun readTimetable(text: String?): Timetable = text.orEmpty().lines().mapNotNull { line ->
    runCatching {
        val (day, iftar, imsak) = line.split(' ')
        LocalDate.parse(day) to FastingTimes(LocalTime.parse(iftar), LocalTime.parse(imsak))
    }.getOrNull()
}.toMap()

/** [query] can be any part of the name. Names with a word that starts with it come first. */
internal fun List<City>.matching(query: String): List<City> {
    val wanted = query.trim()
    return filter { it.name.contains(wanted, ignoreCase = true) }
        .sortedByDescending { " ${it.name}".contains(" $wanted", ignoreCase = true) }
}
