package io.github.faiqunnabil.fleureau.fasting

import io.github.faiqunnabil.fleureau.data.readAtMost
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class TimetableTest {
    private val february = YearMonth.of(2027, 2)

    private fun answer(days: Int = 28, maghrib: String = "18:00") = (1..days).joinToString(
        prefix = """{"status":true,"data":{"jadwal":{""",
        postfix = "}}}"
    ) { """"2027-02-%02d":{"imsak":"04:0${it % 10}","maghrib":"$maghrib"}""".format(it) }

    @Test
    fun `a month is read and survives being stored`() {
        val month = parseMonth(answer(), february)
        assertEquals(28, month.size)
        val third = FastingTimes(LocalTime.of(18, 0), LocalTime.of(4, 3))
        assertEquals(third, month[LocalDate.of(2027, 2, 3)])
        assertEquals(month, readTimetable(month.write()))
    }

    @Test
    fun `a broken month is refused`() {
        val broken = listOf("", "<html>", "{}", answer(days = 27), answer(maghrib = "06:00"), answer(maghrib = "24:61"))
        broken.forEach { text -> assertThrows(text, IOException::class.java) { parseMonth(text, february) } }
        assertEquals(emptyMap<Any, Any>(), readTimetable("2027-02-01 18:00\nnonsense"))
    }

    @Test
    fun `an endless answer is refused`() {
        assertEquals("a".repeat(100), "a".repeat(100).reader().readAtMost(100))
        assertThrows(IOException::class.java) { "a".repeat(101).reader().readAtMost(100) }
    }

    @Test
    fun `every city can be found by a part of its name`() {
        val cities = File("src/main/assets/cities.tsv").readLines().map { it.split('\t') }.map { City(it[0], it[1]) }
        assertEquals(517, cities.distinctBy { it.id }.size)
        File("src/main/assets/cities.tsv").readLines().map {
            it.split('\t')
        }.forEach { (_, name, latitude, longitude) ->
            assertTrue(name, latitude.toDouble() in -11.0..6.0 && longitude.toDouble() in 95.0..141.0)
        }
        val names = cities.matching(" malang").map { it.name }
        assertEquals(listOf("Kab. Malang", "Kota Malang", "Kab. Pemalang"), names)
    }

    @Test
    fun `Ramadan offers fasting mode and Shawwal its end`() {
        fun offer(day: String, fasting: Boolean) = fastingOffer(LocalDate.parse(day), fasting)
        assertNull(offer("2027-01-20", fasting = false))
        assertEquals(FastingOffer(true, "1448-start"), offer("2027-02-06", fasting = false))
        assertEquals(FastingOffer(true, "1448-start"), offer("2027-02-20", fasting = false))
        assertNull(offer("2027-02-20", fasting = true))
        assertNull(offer("2027-03-10", fasting = true))
        assertEquals(FastingOffer(false, "1448-end"), offer("2027-03-14", fasting = true))
        assertNull(offer("2027-03-14", fasting = false))
    }
}
