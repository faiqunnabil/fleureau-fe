package io.github.faiqunnabil.fleureau.fasting

import android.content.Context
import io.github.faiqunnabil.fleureau.weather.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val FILE = "cities.tsv"

internal suspend fun Context.readCities(): List<City> = readLines { lines -> lines.map { City(it[0], it[1]) }.toList() }

/** Where most people of a city live, precise to about a kilometre. */
internal suspend fun Context.placeOf(cityId: String): Place? = readLines { lines ->
    lines.find { it[0] == cityId }?.let { Place(it[2].toDouble(), it[3].toDouble()) }
}

private suspend fun <T> Context.readLines(read: (Sequence<List<String>>) -> T): T = withContext(Dispatchers.IO) {
    assets.open(FILE).bufferedReader().useLines { lines -> read(lines.map { it.split('\t') }) }
}
