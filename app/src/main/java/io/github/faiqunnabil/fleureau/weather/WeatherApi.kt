package io.github.faiqunnabil.fleureau.weather

import io.github.faiqunnabil.fleureau.data.download
import java.io.IOException
import kotlin.math.roundToInt
import org.json.JSONException
import org.json.JSONObject

/** Two days are about 1.5 KB. */
private const val MAX_CHARS = 50_000
private val possible = -20.0..55.0

data class Place(val latitude: Double, val longitude: Double)

fun interface WeatherApi {
    /** The coming hours. Throws an [IOException] when there is no usable answer. */
    suspend fun hours(place: Place): Map<Long, Weather>
}

class OpenMeteoApi(private val baseUrl: String = "https://api.open-meteo.com/v1") : WeatherApi {
    override suspend fun hours(place: Place): Map<Long, Weather> = parseHours(
        download(
            "$baseUrl/forecast?latitude=${place.latitude}&longitude=${place.longitude}" +
                "&hourly=temperature_2m,weather_code&timeformat=unixtime&forecast_days=2",
            MAX_CHARS
        )
    )
}

internal fun parseHours(text: String): Map<Long, Weather> = try {
    val hourly = JSONObject(text).getJSONObject("hourly")
    val times = hourly.getJSONArray("time")
    val temperatures = hourly.getJSONArray("temperature_2m")
    val codes = hourly.getJSONArray("weather_code")
    if (times.length() == 0) throw IOException("Empty forecast")
    (0 until times.length()).associate { index ->
        val temperature = temperatures.getDouble(index)
        if (temperature !in possible) throw IOException("Impossible temperature")
        times.getLong(index) to Weather(temperature.roundToInt(), Sky.of(codes.getInt(index)))
    }
} catch (broken: JSONException) {
    throw IOException("Unreadable forecast", broken)
}
