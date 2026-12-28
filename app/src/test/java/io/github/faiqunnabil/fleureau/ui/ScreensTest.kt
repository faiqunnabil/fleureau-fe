package io.github.faiqunnabil.fleureau.ui

import android.app.Application
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import io.github.faiqunnabil.fleureau.Journal
import io.github.faiqunnabil.fleureau.Today
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Breed
import io.github.faiqunnabil.fleureau.couple.Couple
import io.github.faiqunnabil.fleureau.couple.Invite
import io.github.faiqunnabil.fleureau.couple.Partner
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.Flare
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.fasting.City
import io.github.faiqunnabil.fleureau.fasting.FastingOffer
import io.github.faiqunnabil.fleureau.garden.GardenItem
import io.github.faiqunnabil.fleureau.garden.Land
import io.github.faiqunnabil.fleureau.platform.Permission
import io.github.faiqunnabil.fleureau.progress.DayIntake
import io.github.faiqunnabil.fleureau.progress.Progress
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import io.github.faiqunnabil.fleureau.reminder.Tone
import io.github.faiqunnabil.fleureau.weather.Sky
import io.github.faiqunnabil.fleureau.weather.Weather
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w360dp-h740dp")
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the takeover answers once and says goodbye`() {
        val answers = mutableListOf<ReminderAction>()
        var done = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FleureauTheme {
                TakeoverScreen(ReminderSettings(), answers::add, { done++ }, now = { at("14:00") })
            }
        }
        compose.onNodeWithText("14.00").assertIsDisplayed()
        compose.onNodeWithText("Bentar, 10 menit lagi").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Oke, aku balik lagi jam 14.10 ya (-_-)zzZ").assertIsDisplayed()
        compose.onNodeWithText("Udah minum 120 ml").assertIsNotEnabled().performClick()
        assertEquals(0, done)
        compose.mainClock.advanceTimeBy(2_000)
        assertEquals(listOf(ReminderAction.SNOOZE), answers)
        assertEquals(1, done)
    }

    @Test
    fun `a snooze names the next slot or bedtime and a trial promises nothing`() {
        var trial = false
        var settings by mutableStateOf(ReminderSettings())
        var now = at("14:55")
        var round by mutableIntStateOf(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FleureauTheme {
                key(round) { TakeoverScreen(settings, {}, {}, isTrial = { trial }, now = { now }) }
            }
        }
        fun snooze(goodbye: String) {
            compose.onNodeWithText("Bentar, 10 menit lagi").performClick()
            compose.mainClock.advanceTimeBy(500)
            compose.onNodeWithText(goodbye).assertIsDisplayed()
            round++
            compose.mainClock.advanceTimeBy(500)
        }
        snooze("Oke, aku balik lagi jam 15.00 ya (-_-)zzZ")
        now = at("21:55")
        snooze("Udah masuk jam tidur. Besok lagi ya (-_-)zzZ")
        now = at("03:55")
        settings = ReminderSettings(fasting = true)
        compose.mainClock.advanceTimeBy(100)
        snooze("Oke, aku balik lagi jam 18.00 ya (-_-)zzZ")
        trial = true
        snooze("Ini cuma coba-coba, jadi nggak ada yang kecatat ya (^_^)")
    }

    private fun at(time: String) = ZonedDateTime.parse("2027-01-04T$time:00+07:00")

    @Test
    fun `the own sound asks for a file until there is one`() {
        var settings by mutableStateOf(ReminderSettings())
        var picks = 0
        compose.setContent {
            FleureauTheme {
                SettingsScreen(settings, {
                }, {}, { settings = settings.copy(tone = it) }, { picks++ }, null, false, {}, {}, {})
            }
        }
        compose.onNodeWithText("Pilihan suara").performScrollTo().performClick()
        compose.onNodeWithText("Meong").performClick()
        assertEquals(Tone.MEOW, settings.tone)
        compose.onNodeWithText("Audio sendiri").performScrollTo().performClick()
        assertEquals(1 to Tone.MEOW, picks to settings.tone)
        settings = settings.copy(ownTone = "sayang.m4a")
        compose.onNodeWithText("Audio sendiri").performScrollTo().performClick()
        assertEquals(1 to Tone.OWN, picks to settings.tone)
        compose.onNodeWithText("Ganti").performScrollTo().performClick()
        assertEquals(2, picks)
        compose.onNodeWithText("Selesai").performClick()
        compose.onNodeWithText("sayang.m4a").assertExists()
        settings = settings.copy(sound = false)
        compose.onNodeWithText("Pilihan suara").assertDoesNotExist()
    }

    @Test
    fun `sound and vibration have their own switches`() {
        var settings by mutableStateOf(ReminderSettings())
        compose.setContent {
            FleureauTheme {
                SettingsScreen(settings, { settings = it(settings) }, {}, {}, {}, null, false, {}, {}, {})
            }
        }
        compose.onNodeWithText("Suara").performScrollTo().performClick()
        assertFalse(settings.sound)
        assertEquals(true, settings.vibration)
        compose.onNodeWithText("Getar").performScrollTo().performClick()
        assertFalse(settings.vibration)
        compose.onNodeWithText("Target").performScrollTo().performClick()
        compose.onNodeWithContentDescription("3 jam").performScrollTo().performClick()
        assertEquals(180, settings.intervalMinutes)
        compose.onNodeWithContentDescription("4 jam").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Pengingat").performScrollTo().performClick()
        compose.onNodeWithText("Ingetin aku minum").performScrollTo().performClick()
        listOf("Suara", "Getar", "Notifikasi aja", "Coba sekarang").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsNotEnabled()
        }
    }

    @Test
    fun `setup asks for what is missing and gives every phone the same steps`() {
        val requested = mutableListOf<Permission>()
        var opened = 0
        compose.setContent {
            FleureauTheme {
                SetupScreen(setOf(Permission.OVERLAY), requested::add, { opened++ }, {})
            }
        }
        compose.onNodeWithText("Nyalain").performClick()
        assertEquals(listOf(Permission.OVERLAY), requested)
        compose.onNodeWithText("Mulai otomatis", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Buka pengaturan").performScrollTo().performClick()
        assertEquals(1, opened)
    }

    @Test
    fun `home logs the portion and removes a mistake`() {
        val drink = Drink(id = 1, at = Instant.now().minusSeconds(7_200).toEpochMilli(), ml = 960)
        val logged = mutableListOf<Int>()
        val removed = mutableListOf<Drink>()
        val today = Today(ReminderSettings(), Instant.now(), listOf(drink), Instant.now())
        compose.setContent {
            FleureauTheme {
                HomeScreen(today, listOf(Pet(today.settings.animal)), null, false, false, logged::add, {
                    logged += 0
                }, removed::add, {}, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("0,96 L").assertIsDisplayed()
        compose.onNodeWithText("dari 2 L").assertIsDisplayed()
        compose.onNodeWithText("Barusan minum 120 ml").performScrollTo().performClick()
        compose.onNodeWithText("Jumlah lain").performScrollTo().performClick()
        compose.onNodeWithText("Catat 200 ml").performClick()
        assertEquals(listOf(0, 200), logged)
        compose.onNodeWithContentDescription("Hapus catatan", substring = true).performScrollTo().performClick()
        assertEquals(listOf(drink), removed)
    }

    @Test
    fun `a long day is folded and a removed drink can come back`() {
        fun at(hour: Int) = LocalDate.of(2026, 3, 10).atTime(hour, 5).atZone(ZoneId.systemDefault()).toInstant()
        val hours = listOf(20, 19, 16, 11, 9, 4)
        var drinks by mutableStateOf(hours.map { Drink(it.toLong(), at(it).toEpochMilli(), 100) })
        compose.setContent {
            FleureauTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DrinkList(drinks, { drinks = drinks - it }, { drinks = (drinks + it).sortedByDescending { it.at } })
                }
            }
        }
        compose.onNodeWithText("6 kali minum").assertExists()
        compose.onNodeWithText("16.05").assertExists()
        compose.onNodeWithText("11.05").assertDoesNotExist()
        compose.onNodeWithText("Lihat semua (6)").performClick()
        listOf("Malam", "Sore", "Siang", "Pagi", "Dini hari", "Total 200 ml").forEach {
            compose.onNodeWithText(it).assertExists()
        }

        compose.onNodeWithContentDescription("Hapus catatan 19.05, 100 ml").performScrollTo().performClick()
        compose.onNodeWithText("5 kali minum").assertExists()
        compose.onNodeWithText("Total 200 ml").assertDoesNotExist()
        compose.onNodeWithText("Batalkan").performScrollTo().performClick()
        compose.onNodeWithText("6 kali minum").assertExists()
        compose.onNodeWithText("Batalkan").assertDoesNotExist()

        compose.onNodeWithContentDescription("Hapus catatan 04.05, 100 ml").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(9_000)
        compose.onNodeWithText("Batalkan").assertDoesNotExist()
        compose.onNodeWithText("Dini hari").assertDoesNotExist()

        compose.onNodeWithContentDescription("Hapus catatan 20.05, 100 ml").performScrollTo().performClick()
        drinks = listOf(Drink(99, System.currentTimeMillis() + 1_000, 100)) + drinks
        compose.onNodeWithText("Batalkan").assertDoesNotExist()
        compose.onNodeWithText("Lihat yang terbaru aja").performScrollTo().performClick()
        compose.onNodeWithText("09.05").assertDoesNotExist()
    }

    @Test
    fun `only the own animal can be changed`() {
        var settings by mutableStateOf(ReminderSettings())
        val partnerAnimal = settings.partnerAnimal
        compose.setContent { FleureauTheme { AnimalScreen(settings, false, { settings = it(settings) }, {}) } }
        compose.onNodeWithText("Bengal").performScrollTo().performClick()
        assertEquals(Animal(Breed.BENGAL), settings.animal)
        assertEquals(partnerAnimal, settings.partnerAnimal)
    }

    @Test
    fun `home invites until connected and then names both`() {
        val now = Instant.now()
        val partner = Partner("Ben", "", 1_200, 2_000, 4, now, now.plusSeconds(3_600))
        val today = Today(ReminderSettings(), now, emptyList(), now)
        var couple by mutableStateOf(Couple())
        var hidden = 0
        var opened = 0
        compose.setContent {
            val pets = if (couple.paired) listOf("Ana", "Ben") else listOf(null)
            FleureauTheme {
                HomeScreen(
                    today,
                    pets.map { Pet(today.settings.animal, it) },
                    couple,
                    !couple.paired,
                    false,
                    {},
                    {},
                    {},
                    {},
                    {},
                    {},
                    { opened++ },
                    { hidden++ },
                    {}
                )
            }
        }
        compose.onNodeWithContentDescription("Hewanmu di tengah kebun bunga").assertExists()
        compose.onNodeWithText("Nanti aja").performScrollTo().performClick()
        assertEquals(1, hidden)
        couple = Couple(id = 1, partner = partner)
        compose.onNodeWithText("Nanti aja").assertDoesNotExist()
        val button = compose.onNodeWithText("Barusan minum 120 ml").getUnclippedBoundsInRoot()
        assertTrue(
            button.bottom <= compose.onNodeWithText("1,2 L dari 2 L").getUnclippedBoundsInRoot().top
        )
        compose.onNodeWithContentDescription("Ana dan Ben di tengah kebun bunga").assertExists()
        compose.onNodeWithText("1,2 L dari 2 L").performScrollTo().performClick()
        assertEquals(1, opened)
    }

    @Test
    fun `a pinned widget cannot be pinned again`() {
        var pinned by mutableStateOf(false)
        compose.setContent {
            FleureauTheme { SettingsScreen(ReminderSettings(), {}, {}, {}, {}, null, pinned, {}, {}, {}) }
        }
        compose.onNodeWithText("Lainnya").performClick()
        compose.onNodeWithText("Pasang widget").assertExists()
        pinned = true
        compose.onNodeWithText("Pasang widget").assertDoesNotExist()
        compose.onNodeWithText("Widget udah terpasang").performScrollTo().assertIsNotEnabled()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a garden title without room for both names names neither`() {
        val journal = Journal(Progress(LocalDate.of(2027, 3, 10), emptyMap()))
        val pets = listOf("W", "M").map { Pet(Animal(Breed.BENGAL), it.repeat(20)) }
        compose.setContent { FleureauTheme { GardenScreen(journal, pets, null, { _, _ -> }, {}, null) } }
        compose.onNodeWithText("Kebun kita").assertIsDisplayed()
    }

    @Test
    fun `a shared garden carries both names`() {
        val journal = Journal(Progress(LocalDate.of(2027, 3, 10), emptyMap()), listOf(Plot("2027-03", 0, "PINE", 1)))
        val pets = listOf("Ana", "Ben").map { Pet(Animal(Breed.BENGAL), it) }
        compose.setContent { FleureauTheme { GardenScreen(journal, pets, null, { _, _ -> }, {}, null) } }
        compose.onNodeWithText("Kebun Ana & Ben").assertIsDisplayed()
        compose.onNodeWithText("Maret 2027, udah 1 petak keisi").assertIsDisplayed()
    }

    @Test
    fun `the garden plants the chosen item and old months are only shown`() {
        val today = LocalDate.of(2027, 3, 10)
        val journal = Journal(Progress(today, emptyMap()), listOf(Plot("2027-02", 0, "PINE", 1)))
        val changes = mutableListOf<Pair<Int, GardenItem?>>()
        compose.setContent {
            FleureauTheme {
                GardenScreen(journal, emptyList(), null, { cell, item -> changes += cell to item }, {}, null)
            }
        }
        compose.onNodeWithContentDescription("Baris 1, petak 2: kosong").performClick()
        compose.onNodeWithText("Lavender").performScrollTo().performClick()
        compose.onNodeWithText("Pohon").performClick()
        compose.onNodeWithText("Cemara").performClick()
        compose.onNodeWithText("Mau naruh apa?").assertDoesNotExist()
        compose.onNodeWithContentDescription("Baris 2, petak 1: kosong").performScrollTo().performClick()
        compose.onNodeWithText("Cabut").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Baris 1, petak 1: kosong").performClick()
        val expected = listOf(1 to GardenItem.LAVENDER, 13 to GardenItem.PINE, 0 to null)
        assertEquals(expected, changes)
        compose.onNodeWithContentDescription("Kebun bulan sebelumnya").performScrollTo().performClick()
        compose.onNodeWithText("Februari 2027").assertIsDisplayed()
        compose.onNodeWithContentDescription("Baris 1, petak 1: Cemara").assertIsNotEnabled()
    }

    @Test
    fun `a new month leads to the finished garden and its picture`() {
        val today = LocalDate.of(2027, 3, 7)
        val plots = listOf(Plot("2027-02", 0, "PINE", 1), Plot("2027-02", 7, "PINE", 1))
        val pets = listOf(Pet(Animal(Breed.BENGAL), "Ana"), Pet(Animal(Breed.SPHYNX), "Ben"))
        val saved = mutableListOf<Any>()
        compose.setContent {
            FleureauTheme {
                GardenScreen(Journal(Progress(today, emptyMap()), plots), pets, null, { _, _ ->
                }, {}, { card, time, sky ->
                    saved.add(listOf(card, time, sky))
                }, sky = Sky.HOT)
            }
        }
        compose.onNodeWithText("Simpan & bagikan gambar").assertDoesNotExist()
        compose.onNodeWithText("Kebun Februari udah jadi", substring = true).performClick()
        compose.onNodeWithText("Simpan & bagikan gambar").performScrollTo().performClick()
        assertEquals(emptyList<Any>(), saved)
        compose.onNodeWithText("Siang").performClick()
        compose.onNodeWithText("Cuaca: panas").assertExists()
        compose.onNodeWithText("Malam").performClick()
        compose.onNodeWithText("Cuaca: cerah").assertExists()
        compose.onNodeWithContentDescription("Cuaca sebelumnya").performClick()
        compose.onNodeWithText("Cuaca: hujan petir").assertExists()
        compose.onNodeWithContentDescription("Cuaca berikutnya").performClick()
        compose.onNodeWithContentDescription("Cuaca berikutnya").performClick()
        compose.onNodeWithText("Simpan & bagikan").performClick()
        compose.onNodeWithText("Mau suasana yang mana?").assertDoesNotExist()
        val card = GardenCard("Kebun Ana & Ben", "Februari 2027", plots, pets)
        assertEquals(listOf(listOf(card, DayTime.NIGHT, Sky.CLOUDY)), saved)
        assertEquals(listOf(Land.FIELD, Land.RIVERSIDE), card.lands)
    }

    @Test
    fun `history explains a bar and marks a flare`() {
        val today = LocalDate.of(2027, 3, 10)
        val days = mapOf(today to DayIntake(listOf(Drink(at = 0, ml = 1_800)), 2_000))
        val flare = Flare(1, today.toEpochDay(), null, "", 1, "")
        compose.setContent {
            FleureauTheme { HistoryScreen(Journal(Progress(today, days), flares = listOf(flare)), 2_000, true) }
        }
        val text = "Rabu, 10 Maret: 1,8 L dari 2 L, lagi kambuh"
        compose.onNodeWithContentDescription(text).performScrollTo().performClick()
        compose.onNodeWithText(text).assertIsDisplayed()
        compose.onNodeWithText("Garis putus-putus = target 2\u00A0L").assertExists()
        compose.onNodeWithText("Hari").performScrollTo().performClick()
        compose.onNodeWithText("1,8 L dari 2 L").assertExists()
    }

    @Test
    fun `leaving a filled in flare asks first`() {
        var left = 0
        val today = LocalDate.of(2027, 3, 10)
        lateinit var system: OnBackPressedDispatcher
        compose.setContent {
            system = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            FleureauTheme { FlareEditScreen(null, today, {}, {}, { left++ }) }
        }
        val back = compose.onNodeWithContentDescription("Kembali")
        back.performClick()
        assertEquals(1, left)
        compose.onNodeWithText("Lemas").performScrollTo().performClick()
        back.performScrollTo().performClick()
        compose.onNodeWithText("Lanjut ngisi").performClick()
        assertEquals(1, left)
        compose.runOnIdle { system.onBackPressed() }
        compose.onNodeWithText("Buang").performClick()
        assertEquals(2, left)
    }

    @Test
    fun `an urgent symptom warns and the flare is saved`() {
        val saved = mutableListOf<Flare>()
        val today = LocalDate.of(2027, 3, 10)
        compose.setContent { FleureauTheme { FlareEditScreen(null, today, saved::add, {}, {}) } }
        compose.onNodeWithText("Demam atau menggigil").performScrollTo().performClick()
        compose.onNodeWithText("Gejala ini perlu segera", substring = true).assertExists()
        compose.onNodeWithText("Parah").performScrollTo().performClick()
        compose.onNodeWithText("Simpan").performScrollTo().performClick()
        assertEquals(listOf(Flare(0, today.toEpochDay(), null, "FEVER", 3, "")), saved)
    }

    @Test
    fun `another land says how to open it and plants its own cells`() {
        val changes = mutableListOf<Int>()
        var plots by mutableStateOf(Land.FIELD.places.take(18).map { Plot("2027-03", it.cell, "PINE", 1) })
        compose.setContent {
            FleureauTheme {
                val journal = Journal(Progress(LocalDate.of(2027, 3, 10), emptyMap()), plots)
                GardenScreen(journal, emptyList(), null, { cell, _ -> changes += cell }, {}, null)
            }
        }
        compose.onNodeWithContentDescription("Lahan berikutnya").performScrollTo().performClick()
        compose.onNodeWithText("Isi 2 petak lagi di Padang, nanti lahan ini kebuka sendiri.").assertIsDisplayed()
        plots = Land.FIELD.places.take(20).map { Plot("2027-03", it.cell, "PINE", 1) }
        compose.onNodeWithContentDescription("Baris 1, petak 1: kosong").performScrollTo().performClick()
        assertEquals(listOf(7), changes)
    }

    @Test
    fun `an unfinished today does not lower the average`() {
        val today = LocalDate.of(2027, 3, 10)
        fun day(ml: Int) = DayIntake(listOf(Drink(at = 0, ml = ml)), 2_000)
        val days = mapOf(today to day(100), today.minusDays(1) to day(1_900))
        compose.setContent { FleureauTheme { HistoryScreen(Journal(Progress(today, days)), 2_000, true) } }
        compose.onNodeWithText("1,9 L").assertExists()
    }

    @Test
    fun `home pauses after a drink and says when it is ready`() {
        val drink = Drink(id = 1, at = Instant.now().toEpochMilli(), ml = 950)
        val today = Today(ReminderSettings(), Instant.now(), listOf(drink), Instant.now())
        compose.setContent {
            FleureauTheme {
                HomeScreen(today, listOf(Pet(today.settings.animal)), null, false, false, {
                }, {}, {}, {}, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Barusan minum 120 ml").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Jumlah lain").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Sejam ini udah banyak banget", substring = true).assertExists()
    }

    @Test
    fun `a flare gets an end date only once it is over`() {
        val saved = mutableListOf<Flare>()
        val today = LocalDate.of(2027, 3, 10)
        compose.setContent { FleureauTheme { FlareEditScreen(null, today, saved::add, {}, {}) } }
        compose.onNodeWithText("Sembuh kapan?").assertDoesNotExist()
        compose.onNodeWithText("Udah").performClick()
        compose.onNodeWithText("Sembuh kapan?").assertExists()
        compose.onNodeWithText("Simpan").performScrollTo().performClick()
        assertEquals(today.toEpochDay(), saved.single().endedOn)
    }

    @Test
    fun `pairing needs a name and a whole code`() {
        val joined = mutableListOf<Pair<String, String>>()
        val couple = Couple(invite = Invite("AB23CD", Instant.now().plusSeconds(600)))
        compose.setContent {
            FleureauTheme {
                CoupleScreen(
                    couple,
                    CoupleTask(),
                    Animal(Breed.BENGAL),
                    {},
                    { name, code -> joined += name to code },
                    {},
                    {},
                    {}
                )
            }
        }
        compose.onNodeWithText("AB23CD").assertExists()
        compose.onNodeWithText("Buat kode baru").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Isi nama panggilanmu dulu ya.").assertExists()
        compose.onNodeWithText("Nama panggilanmu").performScrollTo().performTextInput(" Ana ")
        compose.onNodeWithText("Isi nama panggilanmu dulu ya.").assertDoesNotExist()
        compose.onNodeWithText("Kode 6 huruf atau angka").performScrollTo().performTextInput("xy 45")
        compose.onNodeWithText("Sambungin").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Kode 6 huruf atau angka").performTextInput("zw9")
        compose.onNodeWithText("Sambungin").performScrollTo().performClick()
        assertEquals("Ana", joined.single().first)
        assertEquals(6, joined.single().second.length)
    }

    @Test
    fun `a long nickname stops at the limit without breaking an emoji`() {
        compose.setContent {
            FleureauTheme {
                CoupleScreen(Couple(), CoupleTask(), Animal(Breed.BENGAL), {}, { _, _ -> }, {}, {}, {})
            }
        }
        compose.onNodeWithText("Nama panggilanmu").performScrollTo().performTextInput("a".repeat(15))
        compose.onNodeWithText("15/20").assertDoesNotExist()
        compose.onNodeWithText("Nama panggilanmu").performTextInput("b".repeat(9))
        compose.onNodeWithText("20/20").assertExists()

        assertEquals("a".repeat(20), shortName("a".repeat(30)))
        assertEquals("a".repeat(19), shortName("a".repeat(19) + "\uD83C\uDF38"))
        assertEquals("a".repeat(18) + "\uD83C\uDF38", shortName("a".repeat(18) + "\uD83C\uDF38!"))
        assertEquals("AnaBen", shortName("Ana\nBen"))
    }

    @Test
    fun `the couple tab shows the partner's day and pauses pokes`() {
        val now = Instant.now()
        val partner = Partner("Ben", "", 1_200, 2_000, 4, now, now.plusSeconds(3_600))
        var couple by mutableStateOf(Couple(id = 1, partner = partner))
        var pokes = 0
        compose.setContent {
            FleureauTheme {
                CoupleScreen(couple, CoupleTask(), Animal(Breed.BENGAL), {}, { _, _ -> }, { pokes++ }, {}, {})
            }
        }
        compose.onNodeWithText("1,2 L dari 2 L").assertExists()
        compose.onNodeWithText("Streak 4 hari").assertExists()
        compose.onNodeWithText("Colek Ben").performScrollTo().performClick()
        assertEquals(1, pokes)
        couple = couple.copy(
            partner = partner.copy(dayEndsAt = now.minusSeconds(1)),
            pokeReadyAt = now.plusSeconds(600)
        )
        compose.onNodeWithText("Belum ada kabar hari ini.").assertExists()
        compose.onNodeWithText("Colek Ben").assertIsNotEnabled()
    }

    @Test
    fun `every other tab opens the settings too`() {
        val journal = Journal(Progress(LocalDate.of(2027, 3, 10), emptyMap()))
        var tab by mutableIntStateOf(0)
        var opened = 0
        val open: () -> Unit = { opened++ }
        compose.setContent {
            FleureauTheme {
                when (tab) {
                    0 -> GardenScreen(journal, emptyList(), null, { _, _ -> }, {}, null, onOpenSettings = open)

                    1 -> HistoryScreen(journal, 2_000, true, onOpenSettings = open)

                    2 -> FlaresScreen(journal, {}, {}, onOpenSettings = open)

                    else -> CoupleScreen(
                        Couple(id = 1),
                        CoupleTask(),
                        Animal(Breed.BENGAL),
                        {},
                        { _, _ -> },
                        {},
                        {},
                        {},
                        onOpenSettings = open
                    )
                }
            }
        }
        repeat(4) {
            tab = it
            compose.onNodeWithContentDescription("Pengaturan").assertIsDisplayed().performClick()
            assertEquals(it + 1, opened)
        }
    }

    @Test
    fun `the opening waits for the app and then leaves`() {
        var ready by mutableStateOf(false)
        compose.setContent { FleureauTheme { Opening(ready) } }
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithText("Fleureau").assertExists()
        ready = true
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Fleureau").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `home can be quiet for a while`() {
        var today by mutableStateOf(Today(ReminderSettings(), Instant.now(), emptyList(), Instant.now()))
        val asked = mutableListOf<Int?>()
        compose.setContent {
            FleureauTheme {
                HomeScreen(today, listOf(Pet(today.settings.animal)), null, false, false, {
                }, {}, {}, {}, {}, {}, {}, {}, asked::add)
            }
        }
        compose.onNodeWithText("Diam dulu").performScrollTo().performClick()
        compose.onNodeWithText("2 jam").performClick()
        today = today.copy(settings = ReminderSettings(hushedUntil = Instant.now().plusSeconds(3_600)))
        compose.onNodeWithText("Diam sampai jam", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Nyalain lagi").performScrollTo().performClick()
        assertEquals(listOf(2, null), asked)
        today = today.copy(settings = ReminderSettings(sound = false, vibration = false))
        compose.onNodeWithText("Diam dulu").assertDoesNotExist()
    }

    @Test
    fun `weather asks for a city once`() {
        var settings by mutableStateOf(ReminderSettings())
        compose.setContent {
            FleureauTheme { SettingsScreen(settings, { settings = it(settings) }, {}, {}, {}, null, false, {}, {}, {}) }
        }
        compose.onNodeWithText("Lainnya").performClick()
        compose.onNodeWithText("Cuaca").performClick()
        compose.onNodeWithText("Atur jam sendiri").assertDoesNotExist()
        compose.onNodeWithText("Cari kota atau kabupaten").performTextInput("kota malang")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Kota Malang").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Kota Malang").performClick()
        assertEquals("Kota Malang", settings.weatherCity?.name)
        assertNull(settings.city)
        compose.onNodeWithText("Cuaca").performClick()
        assertNull(settings.weatherCity)
        settings = settings.copy(city = City("1", "Kab. Malang"))
        compose.onNodeWithText("Cuaca").performClick()
        assertEquals("Kab. Malang", settings.weatherCity?.name)
        compose.onNodeWithText("Nunggu kabar cuaca", substring = true).assertExists()
    }

    @Test
    fun `the weather source can be opened`() {
        val opened = mutableListOf<String>()
        val browser = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        compose.setContent { CompositionLocalProvider(LocalUriHandler provides browser) { WeatherSource() } }
        compose.onNodeWithText("Open-Meteo.com", substring = true).performFirstLinkClick()
        assertEquals(listOf("https://open-meteo.com"), opened)
    }

    @Test
    fun `heat comes with a nudge`() {
        var weather by mutableStateOf(Weather(33, Sky.CLEAR))
        var fasting by mutableStateOf(false)
        compose.setContent { FleureauTheme { WeatherLine("Kota Malang", weather, fasting) } }
        compose.onNodeWithText("Kota Malang 33°, cerah. Lagi panas, jangan lupa minum ya.").assertExists()
        fasting = true
        compose.onNodeWithText("Kota Malang 33°, cerah").assertExists()
        weather = Weather(27, Sky.STORM)
        compose.onNodeWithText("Kota Malang 27°, hujan petir").assertExists()
    }

    @Test
    fun `accepting the fasting offer lands on the fasting panel`() {
        compose.setContent {
            FleureauTheme {
                SettingsScreen(ReminderSettings(), {}, {}, {}, {}, null, false, {}, {}, {}, startAtFasting = true)
            }
        }
        compose.onNodeWithText("Mode puasa").assertIsDisplayed()
    }

    @Test
    fun `fasting swaps the rhythm and sleeping hours for its own times`() {
        var settings by mutableStateOf(ReminderSettings())
        compose.setContent {
            FleureauTheme {
                SettingsScreen(settings, { settings = it(settings) }, {}, {}, {}, null, false, {}, {}, {})
            }
        }
        compose.onNodeWithText("Mode puasa").performScrollTo().performClick()
        assertTrue(settings.fasting)
        compose.onNodeWithText("Jam tidur").assertDoesNotExist()
        listOf("Buka", "Tidur", "Sahur", "Imsak").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Target").performScrollTo().performClick()
        compose.onNodeWithText("Ingetin tiap berapa jam?").assertDoesNotExist()
    }

    @Test
    fun `a chosen city takes over iftar and imsak`() {
        var settings by mutableStateOf(ReminderSettings(fasting = true))
        val chosen = mutableListOf<City?>()
        var outdated by mutableStateOf(false)
        compose.setContent {
            FleureauTheme {
                SettingsScreen(settings, { settings = it(settings) }, {}, {}, {}, null, false, {}, {}, {
                }, onChooseCity = chosen::add, timesOutdated = outdated)
            }
        }
        compose.onNodeWithText("Atur jam sendiri").performScrollTo().performClick()
        compose.onNodeWithText("Cari kota atau kabupaten").performTextInput("kota malang")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Kota Malang").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Kota Malang").performClick()
        assertEquals(listOf("Kota Malang"), chosen.map { it?.name })
        compose.onNodeWithText("Kamu di kota mana?").assertDoesNotExist()
        settings = settings.copy(city = chosen.single())
        compose.onNodeWithText("Buka").assertIsNotEnabled()
        compose.onNodeWithText("Sahur").assertIsEnabled()
        compose.onNodeWithText("Buka dan imsak ikut", substring = true).assertExists()
        outdated = true
        compose.onNodeWithText("masih pakai jam terakhir", substring = true).assertExists()
    }

    @Test
    fun `the end of Ramadan can be answered on the home screen`() {
        val answers = mutableListOf<Boolean>()
        val today = Today(ReminderSettings(fasting = true), Instant.now(), emptyList(), Instant.now())
        compose.setContent {
            FleureauTheme {
                HomeScreen(
                    today, listOf(Pet(today.settings.animal)), null, false, false, {
                    }, {
                    }, {
                    }, {
                    }, {
                    }, {
                    }, {
                    }, {
                    }, {
                    },
                    fastingOffer = FastingOffer(
                        false,
                        "1448-end"
                    ),
                    onAnswerOffer = answers::add
                )
            }
        }
        compose.onNodeWithText("Iya, mau").performScrollTo().performClick()
        compose.onNodeWithText("Nggak usah").performClick()
        assertEquals(listOf(true, false), answers)
    }
}
