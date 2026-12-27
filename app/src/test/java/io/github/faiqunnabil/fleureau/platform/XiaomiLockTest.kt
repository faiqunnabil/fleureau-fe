package io.github.faiqunnabil.fleureau.platform

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class XiaomiLockTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun turn(switch: Int, mode: Int) = shadowOf(context.getSystemService(AppOpsManager::class.java))
        .setMode(switch, Process.myUid(), context.packageName, mode)

    @Test
    fun `both switches of a Xiaomi phone have to be on`() {
        ShadowBuild.setManufacturer("Xiaomi")
        turn(10020, AppOpsManager.MODE_IGNORED)
        turn(10021, AppOpsManager.MODE_ALLOWED)
        assertFalse(Permission.LOCK_SCREEN.isGranted(context))
        turn(10020, AppOpsManager.MODE_ALLOWED)
        assertTrue(XiaomiLock.isOpen(context))
        turn(10021, AppOpsManager.MODE_IGNORED)
        assertFalse(XiaomiLock.isOpen(context))
    }

    @Test
    fun `other phones are not asked`() {
        ShadowBuild.setManufacturer("samsung")
        turn(10020, AppOpsManager.MODE_IGNORED)
        assertTrue(XiaomiLock.isOpen(context))
    }
}
