package io.github.faiqunnabil.fleureau.reminder

import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Breed
import io.github.faiqunnabil.fleureau.animal.Coat
import io.github.faiqunnabil.fleureau.fasting.City
import io.github.faiqunnabil.fleureau.fasting.FastingTimes
import java.time.Duration
import java.time.Instant
import java.time.LocalTime

/** The times of a fasting day: drinking from [iftar] until [imsak], with sleep from [bed] to [sahur]. */
data class FastingHours(
    val iftar: LocalTime = LocalTime.of(18, 0),
    val bed: LocalTime = LocalTime.of(22, 0),
    val sahur: LocalTime = LocalTime.of(3, 0),
    val imsak: LocalTime = LocalTime.of(4, 0)
) {
    /** Sahur keeps its distance to imsak. */
    fun following(times: FastingTimes): FastingHours = copy(
        iftar = times.iftar,
        sahur = sahur.plus(Duration.between(imsak, times.imsak)),
        imsak = times.imsak
    )
}

enum class ReminderMode { FULL_SCREEN, NOTIFICATION }

enum class Tone { WATER, BELL, MUSIC_BOX, MEOW, OWN }

data class ReminderSettings(
    val enabled: Boolean = true,
    val intervalMinutes: Int = 60,
    val quietStart: LocalTime = LocalTime.of(22, 0),
    val quietEnd: LocalTime = LocalTime.of(5, 0),
    val mode: ReminderMode = ReminderMode.FULL_SCREEN,
    val sound: Boolean = true,
    val vibration: Boolean = true,
    val tone: Tone = Tone.WATER,
    /** The name of the user's own sound, or null when there is none. */
    val ownTone: String? = null,
    val dailyTargetMl: Int = 2_000,
    val animal: Animal = Animal(Breed.DOMESTIC, Coat.ORANGE_WHITE),
    val partnerAnimal: Animal = Animal(Breed.SYRIAN, Coat.GOLD),
    val showFlares: Boolean = true,
    val fasting: Boolean = false,
    val fastingHours: FastingHours = FastingHours(),
    /** Where iftar and imsak come from, or null when they are set by hand. */
    val city: City? = null,
    /** Where the weather is shown for, or null without weather. */
    val weatherCity: City? = null,
    /** The last [io.github.faiqunnabil.fleureau.fasting.FastingOffer] that was answered. */
    val hiddenOffer: String? = null,
    /** Reminders make no noise before this moment. */
    val hushedUntil: Instant? = null
) {
    val slotsPerDay: Int get() = ReminderSchedule(this).slotsPerDay

    /** What to drink per reminder. Never more than [MAX_PORTION_ML], even when that misses the target. */
    val portionMl: Int get() = neededPortion(intervalMinutes).coerceAtMost(MAX_PORTION_ML)

    fun neededPortion(interval: Int): Int {
        val slots = copy(intervalMinutes = interval).slotsPerDay
        return (dailyTargetMl + slots * PORTION_STEP_ML - 1) / (slots * PORTION_STEP_ML) * PORTION_STEP_ML
    }

    fun allows(interval: Int): Boolean = neededPortion(interval) <= MAX_PORTION_ML

    /** Whether "be quiet for now" still counts. A longer rest than can be chosen means that the clock was moved. */
    fun isHushed(now: Instant): Boolean =
        hushedUntil != null && now < hushedUntil && hushedUntil <= now + Duration.ofHours(HUSH_HOURS.last.toLong())

    /** How a reminder rings at [now]. */
    fun ringingAt(now: Instant): ReminderSettings = if (isHushed(now)) copy(sound = false, vibration = false) else this

    /** Shortens an interval that would need too much water at once. Fasting has its own rhythm. */
    fun fitted(): ReminderSettings = if (fasting || allows(intervalMinutes)) {
        this
    } else {
        copy(intervalMinutes = INTERVALS.lastOrNull(::allows) ?: INTERVALS.first())
    }

    companion object {
        val INTERVALS = listOf(60, 90, 120, 180, 240)
        val HUSH_HOURS = 1..3
        val TARGETS_ML = 1_000..4_000
        const val MAX_PORTION_ML = 350
        private const val PORTION_STEP_ML = 10
    }
}
