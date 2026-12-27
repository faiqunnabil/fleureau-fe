package io.github.faiqunnabil.fleureau.reminder

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderEngineTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val engine = ReminderEngine(ReminderSettings(), zone)

    private fun at(time: String, day: Int = 4): Instant = Instant.parse("2027-01-0${day}T$time:00+07:00")

    private fun outcomes(step: Step) = step.results.map { it.slot to it.outcome }

    @Test
    fun `a slot rings and repeats after ten minutes`() {
        val step = engine.onAlarm(Pending(at("14:00")), at("14:00"), null)
        assertEquals(Signal.RING, step.signal)
        assertEquals(Pending(at("14:00"), attempt = 1, dueAt = at("14:10")), step.pending)
    }

    @Test
    fun `three ignored rings end as missed`() {
        var step = engine.onAlarm(Pending(at("14:00")), at("14:00"), null)
        val signals = mutableListOf(step.signal)
        repeat(3) {
            val due = requireNotNull(step.pending).dueAt
            step = engine.onAlarm(step.pending, due, null)
            signals += step.signal
        }
        assertEquals(listOf(Signal.RING, Signal.RING, Signal.RING, Signal.STOP), signals)
        assertEquals(listOf(at("14:00") to Outcome.MISSED), outcomes(step))
        assertEquals(Pending(at("15:00")), step.pending)
    }

    @Test
    fun `a drink recorded before the clock was set back does not skip the slot`() {
        val step = engine.onAlarm(Pending(at("15:00")), at("15:00"), lastDrinkAt = at("10:00", day = 6))
        assertEquals(Signal.RING, step.signal)
    }

    @Test
    fun `a drink in the last twenty minutes skips the slot`() {
        val step = engine.onAlarm(Pending(at("15:00")), at("15:00"), lastDrinkAt = at("14:45"))
        assertEquals(Signal.NONE, step.signal)
        assertEquals(listOf(at("15:00") to Outcome.SKIPPED), outcomes(step))
        assertEquals(Pending(at("16:00")), step.pending)
        assertEquals(Signal.RING, engine.onAlarm(Pending(at("15:00")), at("15:00"), at("14:39")).signal)
    }

    @Test
    fun `answers resolve the slot`() {
        val ringing = Pending(at("14:00"), attempt = 1, dueAt = at("14:10"))
        val drank = engine.onAction(ringing, ReminderAction.DRANK, at("14:02"))
        assertEquals(listOf(at("14:00") to Outcome.DRANK), outcomes(drank))
        assertEquals(Pending(at("15:00")), drank.pending)
        val closed = engine.onAction(ringing, ReminderAction.CLOSE, at("14:02"))
        assertEquals(listOf(at("14:00") to Outcome.CLOSED), outcomes(closed))
        val snoozed = engine.onAction(ringing, ReminderAction.SNOOZE, at("14:02"))
        assertEquals(Pending(at("14:00"), attempt = 0, dueAt = at("14:12")), snoozed.pending)
        assertEquals(emptyList<Any>(), snoozed.results)
    }

    @Test
    fun `an answer without an open reminder changes nothing`() {
        val step = engine.onAction(Pending(at("15:00")), ReminderAction.DRANK, at("14:02"))
        assertEquals(Pending(at("15:00")), step.pending)
        assertEquals(emptyList<Any>(), step.results)
    }

    @Test
    fun `a snooze into the next slot gives way to it`() {
        val ringing = Pending(at("14:00"), attempt = 1, dueAt = at("15:00"))
        val snoozed = engine.onAction(ringing, ReminderAction.SNOOZE, at("14:55"))
        assertEquals(at("15:00"), snoozed.pending?.dueAt)
        val next = engine.onAlarm(snoozed.pending, at("15:00"), null)
        assertEquals(Signal.RING, next.signal)
        assertEquals(listOf(at("14:00") to Outcome.MISSED), outcomes(next))
        assertEquals(at("15:00"), next.pending?.slot)
    }

    @Test
    fun `a snooze promises the time it really comes back`() {
        assertEquals(at("14:12"), engine.snoozedUntil(at("14:02")))
        assertEquals(at("15:00"), engine.snoozedUntil(at("14:55")))
        assertEquals(at("21:59"), engine.snoozedUntil(at("21:49")))
        assertNull(engine.snoozedUntil(at("21:50")))
    }

    @Test
    fun `a snooze never rings inside quiet hours`() {
        val step = engine.onAlarm(Pending(at("21:00"), attempt = 0, dueAt = at("22:01")), at("22:01"), null)
        assertEquals(Signal.STOP, step.signal)
        assertEquals(listOf(at("21:00") to Outcome.MISSED), outcomes(step))
        assertEquals(Pending(at("05:00", day = 5)), step.pending)
    }

    @Test
    fun `a phone that was off does not ring late`() {
        val step = engine.reconcile(Pending(at("14:00")), at("16:31"), null)
        assertEquals(Signal.STOP, step.signal)
        assertEquals(listOf(at("14:00") to Outcome.MISSED), outcomes(step))
        assertEquals(Pending(at("17:00")), step.pending)
    }

    @Test
    fun `a phone that restarts during a slot rings again`() {
        assertEquals(Signal.RING, engine.reconcile(Pending(at("14:00")), at("14:05"), null).signal)
    }

    @Test
    fun `an open reminder survives a restart`() {
        val open = Pending(at("14:00"), attempt = 1, dueAt = at("14:10"))
        val step = engine.reconcile(open, at("14:04"), null)
        assertEquals(open, step.pending)
        assertEquals(Signal.NONE, step.signal)
    }

    @Test
    fun `moving the clock back does not strand an open reminder`() {
        val open = Pending(at("14:00"), attempt = 1, dueAt = at("14:10"))
        val step = engine.reconcile(open, at("09:30"), null)
        assertEquals(Pending(at("10:00")), step.pending)
        assertEquals(Signal.STOP, step.signal)
    }

    @Test
    fun `a new interval replaces a waiting slot`() {
        val slower = ReminderEngine(ReminderSettings(intervalMinutes = 180), zone)
        assertEquals(Pending(at("17:00")), slower.reconcile(Pending(at("15:00")), at("14:30"), null).pending)
    }

    @Test
    fun `switching off clears everything`() {
        val off = ReminderEngine(ReminderSettings(enabled = false), zone)
        val step = off.reconcile(Pending(at("14:00"), 1, at("14:10")), at("14:04"), null)
        assertNull(step.pending)
        assertEquals(Signal.STOP, step.signal)
        assertNull(off.onAlarm(Pending(at("14:00")), at("14:00"), null).pending)
    }

    @Test
    fun `an early alarm waits`() {
        val step = engine.onAlarm(Pending(at("15:00")), at("15:00") - Duration.ofSeconds(5), null)
        assertEquals(Signal.NONE, step.signal)
        assertEquals(Pending(at("15:00")), step.pending)
    }
}
