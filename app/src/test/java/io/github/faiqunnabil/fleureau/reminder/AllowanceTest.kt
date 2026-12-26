package io.github.faiqunnabil.fleureau.reminder

import io.github.faiqunnabil.fleureau.data.Drink
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class AllowanceTest {
    private val now = Instant.parse("2027-01-04T07:00:00Z")

    private fun drink(minutesAgo: Long, ml: Int) = Drink(at = inMinutes(-minutesAgo).toEpochMilli(), ml = ml)

    private fun inMinutes(minutes: Long): Instant = now.plus(Duration.ofMinutes(minutes))

    private fun of(vararg drinks: Drink) = Allowance.of(drinks.toList(), 120, now)

    @Test
    fun `nothing logged leaves one big bottle`() = assertEquals(Allowance(600, null), of())

    @Test
    fun `the portion pauses for ten minutes`() {
        assertEquals(Allowance(600, inMinutes(1)), of(drink(9, 120)))
        assertEquals(Allowance(600, null), of(drink(10, 120)))
    }

    @Test
    fun `a full hour waits until enough of it has passed`() {
        val drinks = arrayOf(drink(50, 100), drink(40, 500), drink(20, 400))
        assertEquals(Allowance(0, inMinutes(20)), of(*drinks))
        assertEquals(Allowance(600, null), of(drink(60, 600), drink(15, 400)))
    }

    @Test
    fun `a full day stays closed`() {
        val drinks = (2L..10L).map { drink(it * 61, 550) }.toTypedArray()
        assertEquals(Allowance(50, Instant.MAX), of(*drinks))
    }

    @Test
    fun `a drink from a clock that ran ahead does not block the button`() {
        assertEquals(Allowance(600, null), of(drink(-300, 600)))
    }
}
