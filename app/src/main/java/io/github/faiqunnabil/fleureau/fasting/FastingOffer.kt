package io.github.faiqunnabil.fleureau.fasting

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

private const val SHABAN = 8
private const val RAMADAN = 9
private const val SHAWWAL = 10

/** [key] is the same for a whole year, so an offer that was put away stays away until the next one. */
data class FastingOffer(val start: Boolean, val key: String)

/**
 * What to suggest around Ramadan. The phone's calendar can be a day or two off the official one, so the start is
 * offered days before and the end only after the first of Shawwal.
 */
fun fastingOffer(day: LocalDate, fasting: Boolean): FastingOffer? {
    val date = HijrahDate.from(day)
    val month = date.get(ChronoField.MONTH_OF_YEAR)
    val number = date.get(ChronoField.DAY_OF_MONTH)
    val year = date.get(ChronoField.YEAR)
    return when {
        !fasting && ((month == SHABAN && number >= 25) || (month == RAMADAN && number <= 25)) ->
            FastingOffer(start = true, key = "$year-start")

        fasting && month == SHAWWAL && number >= 3 -> FastingOffer(start = false, key = "$year-end")

        else -> null
    }
}
