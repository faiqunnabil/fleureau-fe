package io.github.faiqunnabil.fleureau.fasting

import java.io.IOException
import java.io.Reader
import java.net.HttpURLConnection
import java.net.URL
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.json.JSONException
import org.json.JSONObject

private const val TIMEOUT_MS = 15_000

/** A month is about 10 KB. */
private const val MAX_CHARS = 200_000
private val iftarHours = 16..20
private val imsakHours = 2..6

fun interface TimetableApi {
    /** Throws an [IOException] when there is no usable answer. */
    suspend fun month(city: City, month: YearMonth): Timetable
}

/** The timetable of the Ministry of Religious Affairs, served by api.myquran.com. */
class MyQuranApi(private val baseUrl: String = "https://api.myquran.com/v3") : TimetableApi {
    override suspend fun month(city: City, month: YearMonth): Timetable = runInterruptible(Dispatchers.IO) {
        val connection = URL("$baseUrl/sholat/jadwal/${city.id}/$month").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "Fleureau")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Timetable service answered ${connection.responseCode}")
            }
            parseMonth(connection.inputStream.reader().use { it.readAtMost(MAX_CHARS) }, month)
        } finally {
            connection.disconnect()
        }
    }
}

/** Refuses a longer answer instead of filling the memory with it. */
internal fun Reader.readAtMost(limit: Int): String {
    val text = StringBuilder()
    val buffer = CharArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < 0) return text.toString()
        text.appendRange(buffer, 0, count)
        if (text.length > limit) throw IOException("The answer is too long")
    }
}

/** Refuses a month with missing days or impossible times, because reminders would ring at the wrong moment. */
internal fun parseMonth(text: String, month: YearMonth): Timetable = try {
    val days = JSONObject(text).getJSONObject("data").getJSONObject("jadwal")
    (1..month.lengthOfMonth()).associate { number ->
        val day: LocalDate = month.atDay(number)
        val times = days.getJSONObject(day.toString())
        val iftar = LocalTime.parse(times.getString("maghrib"))
        val imsak = LocalTime.parse(times.getString("imsak"))
        if (iftar.hour !in iftarHours || imsak.hour !in imsakHours) throw IOException("Impossible times on $day")
        day to FastingTimes(iftar, imsak)
    }
} catch (broken: JSONException) {
    throw IOException("Unreadable timetable", broken)
} catch (broken: DateTimeException) {
    throw IOException("Unreadable timetable", broken)
}
