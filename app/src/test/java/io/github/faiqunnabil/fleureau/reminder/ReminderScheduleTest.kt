package io.github.faiqunnabil.fleureau.reminder

import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderScheduleTest {
    private fun at(day: Int, hour: Int, minute: Int = 0, zone: String = "Asia/Jakarta") =
        ZonedDateTime.of(2027, 1, day, hour, minute, 0, 0, ZoneId.of(zone))

    private fun schedule(interval: Int = 60, start: String = "22:00", end: String = "05:00") = ReminderSchedule(
        ReminderSettings(
            intervalMinutes = interval,
            quietStart = LocalTime.parse(start),
            quietEnd = LocalTime.parse(end)
        )
    )

    private fun ReminderSchedule.slotsOfDay(): List<ZonedDateTime> =
        generateSequence(nextSlot(at(4, 0).minusNanos(1))) { nextSlot(it) }
            .takeWhile { it.isBefore(at(5, 0)) }
            .toList()

    @Test
    fun `default day has 17 slots from 05 to 21`() {
        val slots = schedule().slotsOfDay()
        assertEquals(17, slots.size)
        assertEquals(at(4, 5), slots.first())
        assertEquals(at(4, 21), slots.last())
    }

    @Test
    fun `slots step by the interval from the end of quiet hours`() {
        assertEquals(at(4, 6, 30), schedule(interval = 90).nextSlot(at(4, 5)))
        assertEquals(6, schedule(interval = 180).slotsOfDay().size)
    }

    @Test
    fun `the next slot is strictly later and rolls over to the morning`() {
        assertEquals(at(4, 15), schedule().nextSlot(at(4, 14)))
        assertEquals(at(5, 5), schedule().nextSlot(at(4, 21)))
        assertEquals(at(4, 5), schedule().nextSlot(at(4, 1)))
    }

    @Test
    fun `quiet hours may sit inside one day`() {
        val dayShiftSleep = schedule(start = "08:00", end = "15:00")
        assertTrue(dayShiftSleep.isQuiet(LocalTime.of(8, 0)))
        assertFalse(dayShiftSleep.isQuiet(LocalTime.of(15, 0)))
        assertEquals(at(4, 7), dayShiftSleep.nextSlot(at(4, 6)))
        assertEquals(at(4, 15), dayShiftSleep.nextSlot(at(4, 7)))
    }

    @Test
    fun `equal start and end means no quiet hours`() {
        val always = schedule(start = "05:00", end = "05:00")
        assertFalse(always.isQuiet(LocalTime.of(3, 0)))
        assertEquals(24, always.slotsOfDay().size)
    }

    @Test
    fun `a tiny awake window still has one slot`() {
        assertEquals(1, schedule(start = "05:30", end = "05:00").slotsOfDay().size)
    }

    @Test
    fun `quiet hours cross midnight by default`() {
        assertTrue(schedule().isQuiet(LocalTime.of(23, 0)))
        assertTrue(schedule().isQuiet(LocalTime.of(4, 59)))
        assertFalse(schedule().isQuiet(LocalTime.of(5, 0)))
        assertFalse(schedule().isQuiet(LocalTime.of(21, 59)))
    }

    @Test
    fun `a daylight saving jump keeps wall clock times`() {
        val beforeJump = ZonedDateTime.of(2027, 3, 13, 21, 0, 0, 0, ZoneId.of("America/New_York"))
        assertEquals(5, schedule().nextSlot(beforeJump).hour)
    }
}
