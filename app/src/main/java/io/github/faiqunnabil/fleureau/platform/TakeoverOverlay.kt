package io.github.faiqunnabil.fleureau.platform

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.faiqunnabil.fleureau.container
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import io.github.faiqunnabil.fleureau.ui.FleureauTheme
import io.github.faiqunnabil.fleureau.ui.TakeoverScreen
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch

/** The takeover drawn above whatever app is open. Call from the main thread. */
class TakeoverOverlay(private val context: Context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var owner: Owner? = null
    private var farewell: CompletableDeferred<Unit>? = null

    fun show(settings: ReminderSettings) {
        if (farewell != null) hide()
        if (view != null) return
        val owner = Owner()
        val screen = ComposeView(context).apply {
            setContent {
                FleureauTheme {
                    TakeoverScreen(
                        settings = settings,
                        onAnswer = { action ->
                            farewell = CompletableDeferred()
                            context.container.run { scope.launch { answer(action) } }
                        },
                        onDone = { farewell?.complete(Unit) },
                        isTrial = { context.container.rings.current.value?.trial == true }
                    )
                }
            }
        }
        val content = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent) =
                context.container.ringer.hush(event) || super.dispatchKeyEvent(event)
        }.apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            addView(screen)
        }
        try {
            windows.addView(content, layout())
        } catch (refused: WindowManager.BadTokenException) {
            Log.w(TAG, "Overlay refused, the notification stays", refused)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            content.windowInsetsController?.hide(WindowInsets.Type.statusBars())
        }
        view = content
        this.owner = owner
        owner.registry.currentState = Lifecycle.State.RESUMED
    }

    /** Lets the goodbye message finish before the overlay goes away. */
    suspend fun awaitFarewell() {
        farewell?.await()
        hide()
    }

    fun hide() {
        view?.let(windows::removeViewImmediate)
        owner?.registry?.currentState = Lifecycle.State.DESTROYED
        view = null
        owner = null
        farewell = null
    }

    private fun layout() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.OPAQUE
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
    }

    private class Owner :
        LifecycleOwner,
        SavedStateRegistryOwner {
        val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this).apply { performRestore(null) }
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry get() = savedState.savedStateRegistry
    }

    private companion object {
        const val TAG = "TakeoverOverlay"
    }
}
