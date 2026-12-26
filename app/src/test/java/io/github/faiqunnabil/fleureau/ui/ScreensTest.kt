package io.github.faiqunnabil.fleureau.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
            FleureauTheme { TakeoverScreen(answers::add, { done++ }, now = { LocalTime.of(14, 0) }) }
        }
        compose.onNodeWithText("14.00").assertIsDisplayed()
        compose.onNodeWithText("Bentar, 10 menit lagi").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Oke, aku balik lagi jam 14.10 ya (-_-)zzZ").assertIsDisplayed()
        compose.onNodeWithText("Udah minum").assertIsNotEnabled().performClick()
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
                ReminderScreen(
                    ReminderUiState(settings, Instant.now(), setupSeen = true),
                    permissionsMissing = false,
                    onUpdate = { settings = it(settings) },
                    onTryNow = {},
                    onOpenSetup = {}
                )
            }
        }
        compose.onNodeWithText("Suara").performScrollTo().performClick()
        assertFalse(settings.sound)
        assertEquals(true, settings.vibration)
        compose.onNodeWithText("Getar").performScrollTo().performClick()
        assertFalse(settings.vibration)
        compose.onNodeWithText("3 jam").performScrollTo().performClick()
        assertEquals(180, settings.intervalMinutes)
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
}
