package io.github.faiqunnabil.fleureau.fasting

import io.github.faiqunnabil.fleureau.data.download
import java.io.IOException
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import org.json.JSONException
import org.json.JSONObject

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
    override suspend fun month(city: City, month: YearMonth): Timetable =
        parseMonth(download("$baseUrl/sholat/jadwal/${city.id}/$month", MAX_CHARS), month)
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
