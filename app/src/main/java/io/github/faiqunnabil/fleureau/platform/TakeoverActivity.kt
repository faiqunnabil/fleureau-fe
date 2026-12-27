package io.github.faiqunnabil.fleureau.platform

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.faiqunnabil.fleureau.container
import io.github.faiqunnabil.fleureau.ui.DayTime
import io.github.faiqunnabil.fleureau.ui.FleureauTheme
import io.github.faiqunnabil.fleureau.ui.TakeoverScreen
import java.time.LocalTime
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The takeover for the lock screen, and the place a tapped notification leads to. */
class TakeoverActivity : ComponentActivity() {
    private var answered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DayTime.of(LocalTime.now()) == DayTime.NIGHT) {
            enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        } else {
            enableEdgeToEdge()
        }
        showOverLockScreen()
        setContent {
            val settings by container.store.settings.collectAsStateWithLifecycle(null)
            FleureauTheme {
                TakeoverScreen(
                    settings = settings ?: return@FleureauTheme,
                    onAnswer = { action ->
                        answered = true
                        container.run { scope.launch { answer(action) } }
                    },
                    onDone = ::finish,
                    isTrial = { container.rings.current.value?.trial == true }
                )
            }
        }
        lifecycleScope.launch {
            container.rings.current.dropWhile { it == null }.first { it == null }
            if (!answered) finish()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent) =
        container.ringer.hush(event) || super.onKeyDown(keyCode, event)

    @Suppress("DEPRECATION")
    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, TakeoverActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
