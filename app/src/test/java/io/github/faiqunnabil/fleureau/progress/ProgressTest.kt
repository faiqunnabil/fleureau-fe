package io.github.faiqunnabil.fleureau.progress

import io.github.faiqunnabil.fleureau.data.DayTarget
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.Flare
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val today = LocalDate.of(2027, 3, 10)
    private val settings = ReminderSettings()

    private fun drink(daysAgo: Long, ml: Int, time: String = "10:00") =
        Drink(at = millis(today.minusDays(daysAgo), time), ml = ml)

    private fun millis(day: LocalDate, time: String) =
        day.atTime(LocalTime.parse(time)).atZone(zone).toInstant().toEpochMilli()

    private fun progress(
        drinks: List<Drink>,
        targets: List<DayTarget> = emptyList(),
        settings: ReminderSettings = this.settings
    ) = Progress.of(drinks, targets, settings, today.atTime(12, 0).atZone(zone))

    private fun flare(daysAgo: Long, length: Long? = 0) = today.minusDays(daysAgo).toEpochDay().let {
        Flare(startedOn = it, endedOn = length?.plus(it), symptoms = "FEVER,GONE,BACK", severity = 2, note = "")
    }

    @Test
    fun `points stop at the target`() {
        assertEquals(0, progress(emptyList()).points)
        assertEquals(0, progress(listOf(drink(0, 199))).points)
        assertEquals(5, progress(listOf(drink(0, 600), drink(0, 400))).points)
        assertEquals(10, progress(listOf(drink(0, 5_000))).points)
    }

    @Test
    fun `an unfinished today keeps the streak and a gap ends it`() {
        val past = listOf(drink(1, 2_000), drink(2, 2_000), drink(4, 2_000))
        assertEquals(2, progress(past).streak)
        assertEquals(2, progress(past + drink(0, 100)).streak)
        assertEquals(3, progress(past + drink(0, 2_000)).streak)
        assertEquals(0, progress(listOf(drink(2, 2_000))).streak)
        assertEquals(3, progress(past).daysReached)
    }

    @Test
    fun `each day keeps the target it had`() {
        val targets = listOf(DayTarget(today.minusDays(1).toEpochDay(), 1_000))
        val progress = progress(listOf(drink(1, 1_000), drink(2, 1_000)), targets)
        assertEquals(1, progress.daysReached)
        assertEquals(15, progress.points)
    }

    @Test
    fun `a drink after midnight counts for the evening of a late sleeper`() {
        val late = settings.copy(quietStart = LocalTime.of(1, 0), quietEnd = LocalTime.of(8, 0))
        val progress = progress(listOf(drink(0, 300, "00:30")), settings = late)
        assertEquals(setOf(today.minusDays(1)), progress.days.keys)
    }

    @Test
    fun `only repeated misses are listed, most frequent first`() {
        val slots = listOf(1L, 2L, 3L).map { millis(today.minusDays(it), "14:00") } +
            listOf(1L, 2L).map { millis(today.minusDays(it), "09:00") } + millis(today, "20:00")
        assertEquals(
            listOf(LocalTime.of(14, 0) to 3, LocalTime.of(9, 0) to 2),
            oftenMissed(slots, zone)
        )
    }

    @Test
    fun `the pattern needs three flares with logged days before them`() {
        val drinks = listOf(drink(5, 1_000), drink(20, 1_200), drink(40, 1_100), drink(12, 2_000), drink(0, 9_000))
        val flares = listOf(flare(4), flare(19), flare(39))
        assertNull(flarePattern(flares.take(2), progress(drinks)))
        assertNull(flarePattern(flares.take(2) + flare(300), progress(drinks)))
        assertEquals(FlarePattern(1_100, 2_000), flarePattern(flares, progress(drinks)))
    }

    @Test
    fun `an open flare lasts until today and unknown symptoms are ignored`() {
        val open = flare(3, null)
        assertEquals(true, open.covers(today, today))
        assertEquals(false, open.covers(today.minusDays(4), today))
        assertEquals(false, flare(3).covers(today, today))
        assertEquals(setOf(Symptom.FEVER, Symptom.BACK), open.symptomSet)
    }
}
