package io.github.faiqunnabil.fleureau.weather

import java.time.Instant

private const val HOUR = 3_600L
private const val HOT = 32

enum class Sky {
    CLEAR,
    CLOUDY,
    FOG,
    RAIN,
    STORM;

    companion object {
        /** From the WMO weather codes. A light drizzle counts as cloudy, and so does the snow on a few peaks in Papua. */
        fun of(code: Int): Sky = when (code) {
            0, 1 -> CLEAR
            45, 48 -> FOG
            in 55..67, in 80..82 -> RAIN
            in 95..99 -> STORM
            else -> CLOUDY
        }
    }
}

data class Weather(val temperature: Int, val sky: Sky) {
    val rains: Boolean get() = sky == Sky.RAIN || sky == Sky.STORM
    val hot: Boolean get() = temperature >= HOT && !rains
}

/** The expected weather by hour, each given by its first second. */
data class Forecast(val cityId: String, val readAt: Instant, val hours: Map<Long, Weather>) {
    fun at(now: Instant): Weather? = hours[now.epochSecond / HOUR * HOUR]
}

internal fun Map<Long, Weather>.write(): String =
    entries.joinToString("\n") { (hour, weather) -> "$hour ${weather.temperature} ${weather.sky}" }

internal fun readHours(text: String?): Map<Long, Weather> = text.orEmpty().lines().mapNotNull { line ->
    runCatching {
        val (hour, temperature, sky) = line.split(' ')
        hour.toLong() to Weather(temperature.toInt(), Sky.valueOf(sky))
    }.getOrNull()
}.toMap()
