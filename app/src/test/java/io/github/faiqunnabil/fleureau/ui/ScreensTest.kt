package io.github.faiqunnabil.fleureau.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.faiqunnabil.fleureau.Today
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Breed
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.platform.Permission
import io.github.faiqunnabil.fleureau.platform.PhoneBrand
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.time.Instant
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
                TakeoverScreen(ReminderSettings(), answers::add, { done++ }, now = { LocalTime.of(14, 0) })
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
    fun `sound and vibration have their own switches`() {
        var settings = ReminderSettings()
        compose.setContent {
            FleureauTheme {
                SettingsScreen(settings, { settings = it(settings) }, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Suara").performScrollTo().performClick()
        assertFalse(settings.sound)
        assertEquals(true, settings.vibration)
        compose.onNodeWithText("Getar").performScrollTo().performClick()
        assertFalse(settings.vibration)
        compose.onNodeWithText("3 jam").performScrollTo().performClick()
        assertEquals(180, settings.intervalMinutes)
        compose.onNodeWithText("4 jam").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `setup lists only what is missing and the brand steps`() {
        val requested = mutableListOf<Permission>()
        compose.setContent {
            FleureauTheme {
                SetupScreen(setOf(Permission.OVERLAY), PhoneBrand.XIAOMI, requested::add, {}, {})
            }
        }
        compose.onNodeWithText("Nyalain").performClick()
        assertEquals(listOf(Permission.OVERLAY), requested)
        compose.onNodeWithText("Khusus HP Xiaomi, Redmi, POCO").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `home logs the portion and removes a mistake`() {
        val drink = Drink(id = 1, at = Instant.now().toEpochMilli(), ml = 960)
        val logged = mutableListOf<Int>()
        val removed = mutableListOf<Drink>()
        val today = Today(ReminderSettings(), Instant.now(), listOf(drink), Instant.now())
        compose.setContent {
            FleureauTheme { HomeScreen(today, false, logged::add, removed::add, {}, {}, {}) }
        }
        compose.onNodeWithText("0,96 L").assertIsDisplayed()
        compose.onNodeWithText("dari 2 L").assertIsDisplayed()
        compose.onNodeWithText("Barusan minum 120 ml").performScrollTo().performClick()
        compose.onNodeWithText("Jumlah lain").performScrollTo().performClick()
        compose.onNodeWithText("Catat 200 ml").performClick()
        assertEquals(listOf(120, 200), logged)
        compose.onNodeWithContentDescription("Hapus catatan", substring = true).performScrollTo().performClick()
        assertEquals(listOf(drink), removed)
    }

    @Test
    fun `each person gets their own animal`() {
        var settings by mutableStateOf(ReminderSettings())
        compose.setContent { FleureauTheme { AnimalScreen(settings, { settings = it(settings) }, {}) } }
        compose.onNodeWithText("Bengal").performScrollTo().performClick()
        compose.onNodeWithText("Hewan si dia").performScrollTo().performClick()
        compose.onNodeWithText("Kucing").performScrollTo().performClick()
        assertEquals(Animal(Breed.BENGAL), settings.animal)
        assertEquals(Animal(Breed.PERSIAN), settings.partnerAnimal)
    }
}
