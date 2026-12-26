package io.github.faiqunnabil.fleureau

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.faiqunnabil.fleureau.platform.Permission
import io.github.faiqunnabil.fleureau.platform.PhoneBrand
import io.github.faiqunnabil.fleureau.ui.FleureauTheme
import io.github.faiqunnabil.fleureau.ui.ReminderScreen
import io.github.faiqunnabil.fleureau.ui.ReminderViewModel
import io.github.faiqunnabil.fleureau.ui.SetupScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: ReminderViewModel by viewModels {
        viewModelFactory { initializer { ReminderViewModel(container) } }
    }
    private var missing by mutableStateOf(emptySet<Permission>())
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        missing = Permission.missing(this)
        val blocked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        if (!granted && blocked) Permission.NOTIFICATIONS.openSettings(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        missing = Permission.missing(this)
        setContent { FleureauTheme { App() } }
    }

    override fun onResume() {
        super.onResume()
        missing = Permission.missing(this)
        container.scope.launch { container.coordinator.reconcile() }
    }

    @Composable
    private fun App() {
        val state = viewModel.state.collectAsStateWithLifecycle().value ?: return
        var setupOpen by rememberSaveable { mutableStateOf(!state.setupSeen && missing.isNotEmpty()) }
        if (setupOpen) {
            val close = {
                viewModel.finishSetup()
                setupOpen = false
            }
            BackHandler(onBack = close)
            SetupScreen(
                missing = missing,
                brand = PhoneBrand.of(Build.MANUFACTURER, Build.BRAND),
                onRequest = ::request,
                onOpenBrandSettings = { it.openSettings(this) },
                onDone = close
            )
        } else {
            ReminderScreen(
                state = state,
                permissionsMissing = missing.isNotEmpty(),
                onUpdate = viewModel::update,
                onTryNow = viewModel::tryNow,
                onOpenSetup = { setupOpen = true }
            )
        }
    }

    private fun request(permission: Permission) {
        if (permission == Permission.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permission.openSettings(this)
        }
    }
}
