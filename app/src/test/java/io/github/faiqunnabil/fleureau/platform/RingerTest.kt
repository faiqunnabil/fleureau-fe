package io.github.faiqunnabil.fleureau.platform

import android.app.NotificationManager.INTERRUPTION_FILTER_ALL
import android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingerTest {
    @Test
    fun `sound needs a normal ringer and no do not disturb`() {
        assertTrue(Ringer.isAudible(AudioManager.RINGER_MODE_NORMAL, INTERRUPTION_FILTER_ALL))
        assertFalse(Ringer.isAudible(AudioManager.RINGER_MODE_SILENT, INTERRUPTION_FILTER_ALL))
        assertFalse(Ringer.isAudible(AudioManager.RINGER_MODE_VIBRATE, INTERRUPTION_FILTER_ALL))
        assertFalse(Ringer.isAudible(AudioManager.RINGER_MODE_NORMAL, INTERRUPTION_FILTER_PRIORITY))
    }

    @Test
    fun `calls are recognised`() {
        assertTrue(Ringer.inCall(AudioManager.MODE_IN_COMMUNICATION))
        assertFalse(Ringer.inCall(AudioManager.MODE_NORMAL))
    }

    @Test
    fun `phone brands are matched by maker or brand`() {
        assertEquals(PhoneBrand.XIAOMI, PhoneBrand.of("Xiaomi", "POCO"))
        assertEquals(PhoneBrand.TRANSSION, PhoneBrand.of("INFINIX MOBILITY LIMITED", "Infinix"))
        assertEquals(PhoneBrand.SAMSUNG, PhoneBrand.of("samsung", "samsung"))
        assertNull(PhoneBrand.of("Google", "google"))
    }
}
