package io.github.faiqunnabil.fleureau.reminder

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** The slot that comes next, or the one still waiting for an answer. */
data class Pending(val slot: Instant, val attempt: Int = 0, val dueAt: Instant = slot) {
    val isOpen: Boolean get() = attempt > 0 || dueAt != slot
}

enum class Outcome { DRANK, CLOSED, MISSED, SKIPPED }

enum class ReminderAction { DRANK, SNOOZE, CLOSE }

enum class Signal { NONE, RING, STOP }

data class SlotResult(val slot: Instant, val outcome: Outcome, val at: Instant)

data class Step(val pending: Pending?, val signal: Signal, val results: List<SlotResult> = emptyList())

/** Decides what happens next. Holds no state and touches no Android API. */
class ReminderEngine(private val settings: ReminderSettings, private val zone: ZoneId) {
    private val schedule = ReminderSchedule(settings)

    fun onAlarm(pending: Pending?, now: Instant, lastDrinkAt: Instant?): Step {
        if (!settings.enabled) return Step(null, Signal.STOP)
        if (pending == null) return Step(freshAfter(now), Signal.NONE)
        if (now < pending.dueAt) return Step(pending, Signal.NONE)

        val following = slotAfter(pending.slot)
        val missed = SlotResult(pending.slot, Outcome.MISSED, now)
        return when {
            now > pending.dueAt + TOO_LATE -> Step(freshAfter(now), Signal.STOP, listOf(missed))

            now >= following ->
                onAlarm(Pending(following), now, lastDrinkAt).let { it.copy(results = listOf(missed) + it.results) }

            pending.attempt >= MAX_RINGS || schedule.isQuiet(now.atZone(zone).toLocalTime()) ->
                Step(freshAfter(now), Signal.STOP, listOf(missed))

            !pending.isOpen && lastDrinkAt != null && lastDrinkAt > now - RECENT_DRINK && lastDrinkAt <= now ->
                Step(freshAfter(now), Signal.NONE, listOf(missed.copy(outcome = Outcome.SKIPPED)))

            else -> Step(pending.again(pending.attempt + 1, now, following), Signal.RING)
        }
    }

    fun onAction(pending: Pending?, action: ReminderAction, now: Instant): Step {
        if (pending == null || !pending.isOpen) return Step(pending, Signal.STOP)
        val outcome = when (action) {
            ReminderAction.SNOOZE -> return Step(pending.again(0, now, slotAfter(pending.slot)), Signal.STOP)
            ReminderAction.DRANK -> Outcome.DRANK
            ReminderAction.CLOSE -> Outcome.CLOSED
        }
        return Step(freshAfter(now), Signal.STOP, listOf(SlotResult(pending.slot, outcome, now)))
    }

    /** When a snooze taken [now] rings again, or null when that is already bedtime. */
    fun snoozedUntil(now: Instant): Instant? = minOf(now + RING_GAP, slotAfter(now))
        .takeUnless { schedule.isQuiet(it.atZone(zone).toLocalTime()) }

    /** Brings the state back in line after a restart, a clock change or new settings. */
    fun reconcile(pending: Pending?, now: Instant, lastDrinkAt: Instant?): Step = when {
        !settings.enabled -> Step(null, Signal.STOP)
        pending != null && pending.dueAt <= now -> onAlarm(pending, now, lastDrinkAt)
        pending == null || !pending.isOpen -> Step(freshAfter(now), Signal.NONE)
        pending.dueAt > now + RING_GAP -> Step(freshAfter(now), Signal.STOP)
        else -> Step(pending, Signal.NONE)
    }

    private fun slotAfter(instant: Instant): Instant = schedule.nextSlot(instant.atZone(zone)).toInstant()

    private fun freshAfter(now: Instant) = Pending(slotAfter(now))

    private fun Pending.again(attempt: Int, now: Instant, following: Instant) =
        copy(attempt = attempt, dueAt = minOf(now + RING_GAP, following))

    companion object {
        val RING_GAP: Duration = Duration.ofMinutes(10)
        private const val MAX_RINGS = 3
        private val RECENT_DRINK = Duration.ofMinutes(20)
        private val TOO_LATE = Duration.ofMinutes(30)
    }
}
