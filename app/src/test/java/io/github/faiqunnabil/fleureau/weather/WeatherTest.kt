package io.github.faiqunnabil.fleureau.weather

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.faiqunnabil.fleureau.data.ReminderStore
import io.github.faiqunnabil.fleureau.fasting.City
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class WeatherTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val hour = 1_798_434_000L
    private var now = Instant.ofEpochSecond(hour + 1_200)

    private fun answer(temperature: String = "31.6", code: String = "95") =
        """{"hourly":{"time":[$hour],"temperature_2m":[$temperature],"weather_code":[$code]}}"""

    @Test
    fun `a forecast is read for the current hour`() {
        val hours = parseHours(answer())
        val forecast = Forecast("a", now, readHours(hours.write()))
        assertEquals(Weather(32, Sky.STORM), forecast.at(now))
        assertNull(forecast.at(now + Duration.ofHours(1)))
    }

    @Test
    fun `a broken forecast is refused`() {
        val broken =
            listOf("", "{}", answer("null"), answer("400"), answer(code = "null"), answer().replace("$hour", ""))
        broken.forEach { text -> assertThrows(text, IOException::class.java) { parseHours(text) } }
        assertEquals(emptyMap<Any, Any>(), readHours("12 nonsense"))
    }

    @Test
    fun `rain is never called hot`() {
        assertTrue(Weather(32, Sky.CLEAR).hot)
        assertFalse(Weather(31, Sky.CLEAR).hot)
        assertFalse(Weather(33, Sky.of(61)).hot)
        assertEquals(
            listOf(Sky.HOT, Sky.HOT, Sky.OVERCAST, Sky.FOG),
            listOf(Sky.CLEAR, Sky.CLOUDY, Sky.OVERCAST, Sky.FOG).map { Weather(33, it).look }
        )
        assertEquals(
            listOf(Sky.CLEAR, Sky.CLOUDY, Sky.OVERCAST, Sky.OVERCAST, Sky.DRIZZLE, Sky.FOG, Sky.RAIN, Sky.RAIN),
            listOf(1, 2, 3, 51, 53, 45, 61, 80).map(Sky::of)
        )
    }

    @Test
    fun `the forecast is renewed when it is old, from the future or for another city`() = runBlocking {
        val store = ReminderStore(PreferenceDataStoreFactory.create { File(folder.root, "weather.preferences_pb") })
        val asked = mutableListOf<Place>()
        var offline = false
        val api = WeatherApi { place ->
            asked += place
            if (offline) throw IOException()
            mapOf(hour to Weather(27, Sky.RAIN))
        }
        val station = WeatherStation(store, api, { Place(it.toDouble(), 0.0) }, { now })
        suspend fun choose(id: String?) = store.updateSettings { it.copy(weatherCity = id?.let { City(id, "Kota") }) }

        station.refresh()
        assertEquals(0, asked.size)
        choose("1")
        repeat(2) { station.refresh() }
        assertEquals(1, asked.size)
        choose("2")
        station.refresh()
        now += Duration.ofHours(4)
        station.refresh()
        now -= Duration.ofHours(2)
        station.refresh()
        assertEquals(listOf(1.0, 2.0, 2.0, 2.0), asked.map { it.latitude })

        offline = true
        now += Duration.ofHours(9)
        station.refresh()
        assertEquals(5, asked.size)
        assertEquals(Weather(27, Sky.RAIN), store.forecast.first()?.at(Instant.ofEpochSecond(hour)))
    }
}
