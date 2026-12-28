package io.github.faiqunnabil.fleureau.reminder

import io.github.faiqunnabil.fleureau.data.DayTarget
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.DrinkDao
import io.github.faiqunnabil.fleureau.data.ReminderDao
import io.github.faiqunnabil.fleureau.data.ReminderRecord
import io.github.faiqunnabil.fleureau.data.ReminderStore
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface AlarmScheduler {
    fun schedule(at: Instant?)
}

interface ReminderPresenter {
    fun ring(settings: ReminderSettings)
    fun stop()
}

/** Runs the engine, one event at a time, and carries out its decisions. */
class ReminderCoordinator(
    private val store: ReminderStore,
    private val records: ReminderDao,
    private val drinks: DrinkDao,
    private val alarms: AlarmScheduler,
    private val presenter: ReminderPresenter,
    private val clock: () -> Clock = Clock::systemDefaultZone
) {
    private val mutex = Mutex()

    suspend fun onAlarm() {
        advance { pending, now, lastDrinkAt -> onAlarm(pending, now, lastDrinkAt) }
    }

    suspend fun onAction(action: ReminderAction) {
        advance { pending, now, _ -> onAction(pending, action, now) }
    }

    /** A drink logged outside a reminder. It also answers a reminder that is still waiting. */
    suspend fun logDrink(ml: Int) {
        advance(ml) { pending, now, _ -> onAction(pending, ReminderAction.DRANK, now) }
    }

    /** Logs the usual portion, unless the returned allowance says that it is too soon. */
    suspend fun logPortion(): Allowance {
        val portion = store.settings.first().portionMl
        return advance(portion, onlyWhenReady = true) { pending, now, _ ->
            onAction(pending, ReminderAction.DRANK, now)
        }
    }

    suspend fun reconcile() {
        advance { pending, now, lastDrinkAt -> reconcile(pending, now, lastDrinkAt) }
    }

    suspend fun updateSettings(transform: (ReminderSettings) -> ReminderSettings) {
        store.updateSettings(transform)
        val settings = store.settings.first()
        drinks.changeTarget(today(settings, clock()), settings.dailyTargetMl)
        reconcile()
    }

    private fun today(settings: ReminderSettings, clock: Clock): Long =
        ReminderSchedule(settings).dayOf(ZonedDateTime.now(clock)).toEpochDay()

    private suspend fun allowance(settings: ReminderSettings, clock: Clock): Allowance {
        val dayStart = ReminderSchedule(settings).dayStart(ZonedDateTime.now(clock)).toInstant()
        return Allowance.of(drinks.since(dayStart.toEpochMilli()).first(), settings.portionMl, clock.instant())
    }

    private suspend fun advance(
        loggedMl: Int? = null,
        onlyWhenReady: Boolean = false,
        decide: ReminderEngine.(Pending?, Instant, Instant?) -> Step
    ): Allowance = mutex.withLock {
        val clock = clock()
        val now = clock.instant()
        store.followTimetable(LocalDateTime.now(clock))
        val settings = store.settings.first()
        val allowance = allowance(settings, clock)
        if (onlyWhenReady && allowance.readyAt != null) return allowance
        val lastDrinkAt = drinks.lastAt()?.let(Instant::ofEpochMilli)
        val step = ReminderEngine(settings, clock.zone).decide(store.pending.first(), now, lastDrinkAt)

        alarms.schedule(step.pending?.dueAt)
        val drunk = loggedMl ?: settings.portionMl.takeIf { step.results.any { it.outcome == Outcome.DRANK } }
        val ml = (drunk ?: 0).coerceAtMost(allowance.maxMl)
        if (ml > 0) {
            drinks.add(Drink(at = now.toEpochMilli(), ml = ml))
            drinks.saveTarget(DayTarget(today(settings, clock), settings.dailyTargetMl))
        }
        if (step.results.isNotEmpty()) {
            records.save(
                step.results.map {
                    ReminderRecord(it.slot.toEpochMilli(), it.outcome.name, it.at.toEpochMilli())
                }
            )
        }
        store.savePending(step.pending)
        when (step.signal) {
            Signal.RING -> presenter.ring(settings.ringingAt(now))
            Signal.STOP -> presenter.stop()
            Signal.NONE -> Unit
        }
        allowance
    }
}
