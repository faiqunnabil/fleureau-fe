package io.github.faiqunnabil.fleureau.platform

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ExactAlarmSchedulerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(AlarmManager::class.java)
    private val scheduler = ExactAlarmScheduler(context)

    @Test
    fun `the new day alarm leaves the reminder alone and does not wake the phone`() {
        val reminder = Instant.parse("2026-12-28T05:00:00Z")
        val midnight = Instant.parse("2026-12-28T00:00:00Z")

        scheduler.schedule(reminder)
        scheduler.scheduleNewDay(midnight)
        scheduler.scheduleNewDay(midnight)

        val alarms = shadowOf(manager).scheduledAlarms.associate { it.triggerAtMs to it.getType() }
        assertEquals(
            mapOf(midnight.toEpochMilli() to AlarmManager.RTC, reminder.toEpochMilli() to AlarmManager.RTC_WAKEUP),
            alarms
        )
    }
}
