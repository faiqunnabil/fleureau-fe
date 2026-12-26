package io.github.faiqunnabil.fleureau.reminder

import io.github.faiqunnabil.fleureau.data.ReminderDao
import io.github.faiqunnabil.fleureau.data.ReminderRecord
import io.github.faiqunnabil.fleureau.data.ReminderStore
import java.time.Clock
import java.time.Instant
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
    private val alarms: AlarmScheduler,
    private val presenter: ReminderPresenter,
    private val clock: () -> Clock = Clock::systemDefaultZone
) {
    private val mutex = Mutex()

    suspend fun onAlarm() = advance { pending, now, lastDrinkAt -> onAlarm(pending, now, lastDrinkAt) }

    suspend fun onAction(action: ReminderAction) = advance { pending, now, _ -> onAction(pending, action, now) }

    suspend fun reconcile() = advance { pending, now, lastDrinkAt -> reconcile(pending, now, lastDrinkAt) }

    suspend fun updateSettings(transform: (ReminderSettings) -> ReminderSettings) {
        store.updateSettings(transform)
        reconcile()
    }

    private suspend fun advance(decide: ReminderEngine.(Pending?, Instant, Instant?) -> Step) = mutex.withLock {
        val clock = clock()
        val settings = store.settings.first()
        val lastDrinkAt = records.lastDrinkAt()?.let(Instant::ofEpochMilli)
        val step = ReminderEngine(settings, clock.zone).decide(store.pending.first(), clock.instant(), lastDrinkAt)

        alarms.schedule(step.pending?.dueAt)
        if (step.results.isNotEmpty()) {
            records.save(
                step.results.map {
                    ReminderRecord(it.slot.toEpochMilli(), it.outcome.name, it.at.toEpochMilli())
                }
            )
        }
        store.savePending(step.pending)
        when (step.signal) {
            Signal.RING -> presenter.ring(settings)
            Signal.STOP -> presenter.stop()
            Signal.NONE -> Unit
        }
    }
}
