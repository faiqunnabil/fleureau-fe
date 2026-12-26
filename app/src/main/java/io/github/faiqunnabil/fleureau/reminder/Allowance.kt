package io.github.faiqunnabil.fleureau.reminder

import io.github.faiqunnabil.fleureau.data.Drink
import java.time.Duration
import java.time.Instant

/** The most that fits in one entry, a big bottle. */
const val MAX_DRINK_ML = 600

/** Stays below the 1.4 litres an hour that NIOSH gives as the most a worker in the heat should drink. */
const val MAX_HOUR_ML = 1_000
const val MAX_DAY_ML = 5_000
private val HOUR = Duration.ofHours(1).toMillis()
private val PAUSE = Duration.ofMinutes(10).toMillis()

/**
 * What can still be logged, so that the log stays believable.
 *
 * [readyAt] tells when the usual portion can be logged with one tap again: null means now and
 * [Instant.MAX] means not today.
 */
data class Allowance(val maxMl: Int, val readyAt: Instant?) {
    companion object {
        fun of(drinksToday: List<Drink>, portionMl: Int, now: Instant): Allowance {
            val time = now.toEpochMilli()
            val past = drinksToday.filter { it.at <= time }.sortedBy { it.at }
            val lastHour = past.filter { it.at > time - HOUR }
            val leftToday = MAX_DAY_ML - drinksToday.sumOf { it.ml }
            val leftThisHour = MAX_HOUR_ML - lastHour.sumOf { it.ml }

            var room = leftThisHour
            var roomAt = time
            for (drink in lastHour) {
                if (room >= portionMl) break
                room += drink.ml
                roomAt = drink.at + HOUR
            }
            val readyAt = maxOf(roomAt, past.lastOrNull()?.let { it.at + PAUSE } ?: time)
            return Allowance(
                maxMl = minOf(leftToday, leftThisHour, MAX_DRINK_ML).coerceAtLeast(0),
                readyAt = when {
                    leftToday < portionMl -> Instant.MAX
                    readyAt > time -> Instant.ofEpochMilli(readyAt)
                    else -> null
                }
            )
        }
    }
}
