package io.github.faiqunnabil.fleureau.ui

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class DayTimeTest {
    @Test
    fun `the pictures change at 5, 10, 15 and 18`() {
        val times = listOf("04:59", "05:00", "09:59", "10:00", "14:59", "15:00", "17:59", "18:00", "00:00")
        assertEquals(
            listOf("NIGHT", "MORNING", "MORNING", "DAY", "DAY", "AFTERNOON", "AFTERNOON", "NIGHT", "NIGHT"),
            times.map { DayTime.of(LocalTime.parse(it)).name }
        )
    }
}
