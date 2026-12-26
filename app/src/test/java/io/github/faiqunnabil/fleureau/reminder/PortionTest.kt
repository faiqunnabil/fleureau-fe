package io.github.faiqunnabil.fleureau.reminder

import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortionTest {
    private val default = ReminderSettings()

    private fun dayStart(at: String, start: Int = 22, end: Int = 5): String {
        val settings = default.copy(quietStart = LocalTime.of(start, 0), quietEnd = LocalTime.of(end, 0))
        val time = ZonedDateTime.parse("$at+07:00")
        return ReminderSchedule(settings).dayStart(time).toLocalDateTime().toString()
    }

    @Test
    fun `the target is spread over the slots and rounded up`() {
        assertEquals(17, default.slotsPerDay)
        assertEquals(listOf(120, 190, 230, 340, 400), ReminderSettings.INTERVALS.map(default::neededPortion))
        ReminderSettings.INTERVALS.filter(default::allows).forEach {
            val settings = default.copy(intervalMinutes = it)
            assertTrue(settings.portionMl * settings.slotsPerDay >= settings.dailyTargetMl)
        }
    }

    @Test
    fun `an interval that needs too much at once is shortened`() {
        assertFalse(default.allows(240))
        assertEquals(180, default.copy(intervalMinutes = 240).fitted().intervalMinutes)
        assertEquals(240, default.copy(intervalMinutes = 240, dailyTargetMl = 1_500).fitted().intervalMinutes)
        assertEquals(60, default.copy(dailyTargetMl = 3_000).fitted().intervalMinutes)
    }

    @Test
    fun `a target that cannot fit keeps the safe portion`() {
        val short = default.copy(quietStart = LocalTime.of(12, 0), quietEnd = LocalTime.of(6, 0), dailyTargetMl = 4_000)
        assertEquals(60, short.copy(intervalMinutes = 180).fitted().intervalMinutes)
        assertEquals(350, short.portionMl)
        assertFalse(short.allows(60))
    }

    @Test
    fun `a day turns at midnight or at a bedtime after midnight`() {
        assertEquals("2027-01-04T00:00", dayStart("2027-01-04T23:59:00"))
        assertEquals("2027-01-05T00:00", dayStart("2027-01-05T00:00:00"))
        assertEquals("2027-01-04T01:00", dayStart("2027-01-05T00:30:00", start = 1, end = 8))
        assertEquals("2027-01-05T01:00", dayStart("2027-01-05T01:00:00", start = 1, end = 8))
        assertEquals("2027-01-05T00:00", dayStart("2027-01-05T09:00:00", start = 6, end = 6))
    }
}
