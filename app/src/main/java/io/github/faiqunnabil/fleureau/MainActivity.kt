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
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.faiqunnabil.fleureau.platform.Permission
import io.github.faiqunnabil.fleureau.platform.PhoneBrand
import io.github.faiqunnabil.fleureau.ui.AnimalScreen
import io.github.faiqunnabil.fleureau.ui.FleureauTheme
import io.github.faiqunnabil.fleureau.ui.HomeScreen
import io.github.faiqunnabil.fleureau.ui.MainViewModel
import io.github.faiqunnabil.fleureau.ui.SettingsScreen
import io.github.faiqunnabil.fleureau.ui.SetupScreen
import io.github.faiqunnabil.fleureau.widget.DrinkWidgetReceiver
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(container) } }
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
        var open by rememberSaveable {
            mutableStateOf(
                if (state.setupSeen ||
                    missing.isEmpty()
                ) {
                    listOf(Page.HOME)
                } else {
                    listOf(Page.HOME, Page.SETUP)
                }
            )
        }
        val back = {
            if (open.last() == Page.SETUP) viewModel.finishSetup()
            open = open.dropLast(1)
        }
        BackHandler(enabled = open.size > 1, onBack = back)
        when (open.last()) {
            Page.HOME -> HomeScreen(
                today = state.today,
                permissionsMissing = missing.isNotEmpty(),
                onLog = viewModel::log,
                onRemove = viewModel::remove,
                onOpenSettings = { open += Page.SETTINGS },
                onOpenAnimals = { open += Page.ANIMALS },
                onOpenSetup = { open += Page.SETUP }
            )

            Page.SETTINGS -> SettingsScreen(
                settings = state.today.settings,
                onUpdate = viewModel::update,
                onTryNow = viewModel::tryNow,
                onOpenAnimals = { open += Page.ANIMALS },
                onOpenSetup = { open += Page.SETUP },
                onPinWidget = ::pinWidget,
                onBack = back
            )

            Page.ANIMALS -> AnimalScreen(state.today.settings, viewModel::update, back)

            Page.SETUP -> SetupScreen(
                missing = missing,
                brand = PhoneBrand.of(Build.MANUFACTURER, Build.BRAND),
                onRequest = ::request,
                onOpenBrandSettings = { it.openSettings(this) },
                onDone = back
            )
        }
    }

    private fun pinWidget() {
        lifecycleScope.launch {
            GlanceAppWidgetManager(this@MainActivity).requestPinGlanceAppWidget(DrinkWidgetReceiver::class.java)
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

private enum class Page { HOME, SETTINGS, ANIMALS, SETUP }
