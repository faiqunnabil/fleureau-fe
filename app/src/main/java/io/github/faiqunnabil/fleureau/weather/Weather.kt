package io.github.faiqunnabil.fleureau.weather

import java.time.Instant

private const val HOUR = 3_600L
private const val HOT = 32

enum class Sky {
    CLEAR,

    /** Never forecast as such, but what a [Weather.hot] and bright hour looks like. */
    HOT,
    CLOUDY,
    OVERCAST,
    FOG,
    DRIZZLE,
    RAIN,
    STORM;

    companion object {
        /**
         * From the WMO weather codes. The lightest drizzle counts as overcast: it is forecast for almost half of all
         * hours in Indonesia. So does the snow on a few peaks in Papua.
         */
        fun of(code: Int): Sky = when (code) {
            0, 1 -> CLEAR
            2 -> CLOUDY
            45, 48 -> FOG
            in 53..57 -> DRIZZLE
            in 61..67, in 80..82 -> RAIN
            in 95..99 -> STORM
            else -> OVERCAST
        }
    }
}

data class Weather(val temperature: Int, val sky: Sky) {
    private val dry: Boolean get() = sky != Sky.DRIZZLE && sky != Sky.RAIN && sky != Sky.STORM
    val hot: Boolean get() = temperature >= HOT && dry
    val look: Sky get() = if (hot && (sky == Sky.CLEAR || sky == Sky.CLOUDY)) Sky.HOT else sky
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
