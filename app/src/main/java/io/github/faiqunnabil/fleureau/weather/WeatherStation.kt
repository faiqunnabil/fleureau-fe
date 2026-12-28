package io.github.faiqunnabil.fleureau.weather

import io.github.faiqunnabil.fleureau.data.ReminderStore
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val fresh = Duration.ofHours(1)

/** Keeps the forecast for the chosen city. An old one stays until there is a new one. */
class WeatherStation(
    private val store: ReminderStore,
    private val api: WeatherApi,
    private val placeOf: suspend (cityId: String) -> Place?,
    private val now: () -> Instant = Instant::now
) {
    private val mutex = Mutex()

    suspend fun refresh(): Unit = mutex.withLock {
        val city = store.settings.first().weatherCity ?: return
        val known = store.forecast.first()
        if (known?.cityId == city.id && known.readAt in now() - fresh..now()) return
        val place = placeOf(city.id) ?: return
        try {
            store.saveForecast(Forecast(city.id, now(), api.hours(place)))
        } catch (_: IOException) {
            return
        }
    }
}
