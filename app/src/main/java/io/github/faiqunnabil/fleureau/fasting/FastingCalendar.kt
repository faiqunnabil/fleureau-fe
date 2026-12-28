package io.github.faiqunnabil.fleureau.fasting

import io.github.faiqunnabil.fleureau.data.ReminderStore
import io.github.faiqunnabil.fleureau.reminder.ReminderCoordinator
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val DAYS_AHEAD = 14L

/** Keeps the times of the chosen city on the phone, long enough to do without internet for two weeks. */
class FastingCalendar(
    private val store: ReminderStore,
    private val coordinator: ReminderCoordinator,
    private val api: TimetableApi,
    private val today: () -> LocalDate = LocalDate::now
) {
    private val mutex = Mutex()

    /** Follows [city] from now on. Nothing changes when today's times cannot be downloaded. */
    suspend fun choose(city: City): Boolean = mutex.withLock {
        val times = download(city, emptyMap())
        if (today() !in times) return false
        store.saveTimetable(city, times)
        coordinator.updateSettings { it.copy(city = city) }
        true
    }

    /** False when it has to be tried again. */
    suspend fun refresh(): Boolean = mutex.withLock {
        val city = store.settings.first().city ?: return true
        val known = store.timetable(city)
        val times = download(city, known)
        if (times != known) {
            store.saveTimetable(city, times)
            coordinator.reconcile()
        }
        needed().all { it in times }
    }

    private fun needed() = listOf(today(), today().plusDays(DAYS_AHEAD))

    /** Adds the missing months to [known]. A month that cannot be downloaded stays missing. */
    private suspend fun download(city: City, known: Timetable): Timetable {
        val missing = needed().filter { it !in known }.map(YearMonth::from).distinct()
        return missing.fold(known.filterKeys { it >= today().minusDays(1) }) { times, month ->
            try {
                times + api.month(city, month)
            } catch (_: IOException) {
                times
            }
        }
    }
}
