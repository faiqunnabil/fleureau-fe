package io.github.faiqunnabil.fleureau

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.faiqunnabil.fleureau.fasting.fastingOffer
import io.github.faiqunnabil.fleureau.platform.OwnTone
import io.github.faiqunnabil.fleureau.platform.Permission
import io.github.faiqunnabil.fleureau.platform.openBackgroundSettings
import io.github.faiqunnabil.fleureau.platform.saveToGallery
import io.github.faiqunnabil.fleureau.reminder.Tone
import io.github.faiqunnabil.fleureau.ui.AnimalScreen
import io.github.faiqunnabil.fleureau.ui.CoupleScreen
import io.github.faiqunnabil.fleureau.ui.DayTime
import io.github.faiqunnabil.fleureau.ui.FlareEditScreen
import io.github.faiqunnabil.fleureau.ui.FlaresScreen
import io.github.faiqunnabil.fleureau.ui.FleureauTheme
import io.github.faiqunnabil.fleureau.ui.GardenCard
import io.github.faiqunnabil.fleureau.ui.GardenScreen
import io.github.faiqunnabil.fleureau.ui.HistoryScreen
import io.github.faiqunnabil.fleureau.ui.HomeScreen
import io.github.faiqunnabil.fleureau.ui.LimitedFontScale
import io.github.faiqunnabil.fleureau.ui.MainUiState
import io.github.faiqunnabil.fleureau.ui.MainViewModel
import io.github.faiqunnabil.fleureau.ui.Opening
import io.github.faiqunnabil.fleureau.ui.Pet
import io.github.faiqunnabil.fleureau.ui.SettingsScreen
import io.github.faiqunnabil.fleureau.ui.SetupScreen
import io.github.faiqunnabil.fleureau.ui.SummaryScreen
import io.github.faiqunnabil.fleureau.ui.paint
import io.github.faiqunnabil.fleureau.weather.Sky
import io.github.faiqunnabil.fleureau.widget.DrinkWidgetReceiver
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(container) } }
    }
    private var savingPicture: Job? = null
    private var widgetPinned by mutableStateOf(false)
    private var missing by mutableStateOf(emptySet<Permission>())
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        missing = Permission.missing(this)
        val blocked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        if (!granted && blocked) Permission.NOTIFICATIONS.openSettings(this)
    }

    private val askTone = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(::addTone)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The default exit fades the cat out just before the opening shows it again.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) splashScreen.setOnExitAnimationListener { it.remove() }
        missing = Permission.missing(this)
        setContent {
            FleureauTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                Box {
                    state?.let { App(it) }
                    Opening(ready = state != null)
                }
            }
        }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.stayInTouch() } }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.watchWeather() } }
    }

    override fun onResume() {
        super.onResume()
        checkWidget()
        missing = Permission.missing(this)
        container.scope.launch {
            container.coordinator.reconcile()
            if (container.store.settings.first().fasting) container.fastingCalendar.refresh()
        }
    }

    @Composable
    private fun App(state: MainUiState) {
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
        val page = open.last()
        val tabs = Tab.entries.filter {
            when (it) {
                Tab.COUPLE -> state.couple?.paired == true
                Tab.FLARES -> state.today.settings.showFlares
                else -> true
            }
        }
        val tab = tabs.find { it.page == page }
        Column(Modifier.fillMaxSize()) {
            Box(
                if (tab == null) {
                    Modifier.weight(1f)
                } else {
                    Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars)
                }
            ) {
                Content(page, state, { open += it }, back)
            }
            if (tab != null) {
                Tabs(tabs, tab) {
                    viewModel.forgetCoupleProblem()
                    open = listOf(Page.HOME, it.page).distinct()
                }
            }
        }
    }

    @Composable
    private fun Content(page: Page, state: MainUiState, onOpen: (Page) -> Unit, onBack: () -> Unit) {
        var flareId by rememberSaveable { mutableLongStateOf(0) }
        var toFasting by rememberSaveable { mutableStateOf(false) }
        val coupleTask by viewModel.coupleTask.collectAsStateWithLifecycle()
        val settings = state.today.settings
        val weather by viewModel.weather.collectAsStateWithLifecycle()
        val couple = state.couple
        val pets = if (couple?.paired == true) {
            val partner = couple.partner?.name ?: stringResource(R.string.partner_unnamed)
            listOf(Pet(settings.animal, couple.name), Pet(settings.partnerAnimal, partner))
        } else {
            listOf(Pet(settings.animal))
        }
        val openCouple = {
            viewModel.forgetCoupleProblem()
            onOpen(Page.COUPLE)
        }
        val openSettings = {
            checkWidget()
            viewModel.forgetCityProblem()
            toFasting = false
            onOpen(Page.SETTINGS)
        }
        val offer = fastingOffer(LocalDate.now(), settings.fasting)?.takeIf { it.key != settings.hiddenOffer }
        when (page) {
            Page.HOME -> HomeScreen(
                today = state.today,
                pets = pets,
                couple = couple,
                showInvite = couple?.paired == false && !state.inviteHidden,
                permissionsMissing = missing.isNotEmpty(),
                onLog = viewModel::log,
                onLogPortion = viewModel::logPortion,
                onRemove = viewModel::remove,
                onOpenSettings = openSettings,
                onOpenAnimals = { onOpen(Page.ANIMALS) },
                onOpenSetup = { onOpen(Page.SETUP) },
                onOpenCouple = openCouple,
                onHideInvite = viewModel::hideInvite,
                onHush = viewModel::hush,
                fastingOffer = offer,
                onAnswerOffer = { accepted ->
                    offer?.let { viewModel.answer(it, accepted) }
                    if (accepted && offer?.start == true) {
                        toFasting = true
                        onOpen(Page.SETTINGS)
                    }
                },
                weather = weather,
                onRestore = viewModel::restore
            )

            Page.GARDEN -> GardenScreen(
                journal = state.journal,
                pets = pets,
                lastChange = viewModel.lastChange.collectAsStateWithLifecycle().value,
                onChange = viewModel::changeGarden,
                onUndo = viewModel::undoGarden,
                onSavePicture = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ::savePicture else null,
                sky = weather?.look ?: Sky.CLEAR,
                onOpenSettings = openSettings
            )

            Page.HISTORY -> HistoryScreen(
                state.journal,
                state.today.settings.dailyTargetMl,
                state.today.settings.showFlares,
                onOpenSettings = openSettings
            )

            Page.FLARES -> FlaresScreen(
                journal = state.journal,
                onEdit = {
                    flareId = it
                    onOpen(Page.FLARE)
                },
                onOpenSummary = { onOpen(Page.SUMMARY) },
                onOpenSettings = openSettings
            )

            Page.FLARE -> FlareEditScreen(
                flare = state.journal.flares.find { it.id == flareId },
                today = state.journal.progress.today,
                onSave = {
                    viewModel.save(it)
                    onBack()
                },
                onDelete = {
                    viewModel.remove(it)
                    onBack()
                },
                onBack = onBack
            )

            Page.SUMMARY -> SummaryScreen(state.journal, onBack)

            Page.SETTINGS -> SettingsScreen(
                settings = state.today.settings,
                onUpdate = viewModel::update,
                onTryNow = viewModel::tryNow,
                onChooseTone = viewModel::chooseTone,
                onPickTone = ::pickTone,
                onOpenCouple = openCouple.takeIf { couple?.paired == false && state.inviteHidden },
                widgetPinned = widgetPinned,
                onOpenSetup = { onOpen(Page.SETUP) },
                onPinWidget = ::pinWidget,
                onBack = onBack,
                cityTask = viewModel.cityTask.collectAsStateWithLifecycle().value,
                onChooseCity = viewModel::chooseCity,
                timesOutdated = viewModel.knownDays.collectAsStateWithLifecycle().value
                    ?.let { LocalDate.now() !in it } == true,
                startAtFasting = toFasting,
                weatherKnown = weather != null
            )

            Page.ANIMALS -> AnimalScreen(
                state.today.settings,
                paired = state.couple?.paired == true,
                viewModel::update,
                onBack
            )

            Page.COUPLE -> CoupleScreen(
                couple = couple ?: return,
                task = coupleTask,
                partnerAnimal = settings.partnerAnimal,
                onInvite = viewModel::invite,
                onJoin = viewModel::join,
                onPoke = viewModel::poke,
                onLeave = viewModel::leave,
                onBack = onBack,
                onOpenSettings = openSettings,
                onRename = viewModel::rename
            )

            Page.SETUP -> SetupScreen(
                missing = missing,
                onRequest = ::request,
                onOpenBackgroundSettings = { openBackgroundSettings(this) },
                onDone = onBack
            )
        }
    }

    private fun checkWidget() {
        val widget = ComponentName(this, DrinkWidgetReceiver::class.java)
        widgetPinned = AppWidgetManager.getInstance(this).getAppWidgetIds(widget).isNotEmpty()
    }

    private fun pinWidget() {
        lifecycleScope.launch {
            GlanceAppWidgetManager(this@MainActivity).requestPinGlanceAppWidget(DrinkWidgetReceiver::class.java)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun savePicture(card: GardenCard, dayTime: DayTime, sky: Sky) {
        if (savingPicture?.isActive == true) return
        savingPicture = lifecycleScope.launch {
            try {
                val picture = withContext(Dispatchers.Default) { card.paint(this@MainActivity, dayTime, sky) }
                val uri =
                    withContext(Dispatchers.IO) {
                        saveToGallery(picture, "Fleureau ${card.month} ${Instant.now().epochSecond}")
                    }
                Toast.makeText(this@MainActivity, R.string.garden_picture_saved, Toast.LENGTH_LONG).show()
                val share = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(Intent.createChooser(share, null))
            } catch (_: IOException) {
                Toast.makeText(this@MainActivity, R.string.garden_picture_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun pickTone() = try {
        askTone.launch(arrayOf("audio/*", "application/ogg"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.tone_no_picker, Toast.LENGTH_LONG).show()
    }

    private fun addTone(uri: Uri) {
        lifecycleScope.launch {
            try {
                viewModel.chooseTone(Tone.OWN, container.ownTone.import(uri))
            } catch (_: OwnTone.TooBig) {
                Toast.makeText(this@MainActivity, R.string.tone_too_big, Toast.LENGTH_LONG).show()
            } catch (_: IOException) {
                Toast.makeText(this@MainActivity, R.string.tone_unreadable, Toast.LENGTH_LONG).show()
            }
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

private enum class Page { HOME, GARDEN, HISTORY, FLARES, FLARE, SUMMARY, SETTINGS, ANIMALS, COUPLE, SETUP }

private enum class Tab(val page: Page, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    HOME(Page.HOME, R.string.home_title, R.drawable.ic_today),
    COUPLE(Page.COUPLE, R.string.couple_tab, R.drawable.ic_heart),
    GARDEN(Page.GARDEN, R.string.tab_garden, R.drawable.ic_flower),
    HISTORY(Page.HISTORY, R.string.history_title, R.drawable.ic_history),
    FLARES(Page.FLARES, R.string.tab_flares, R.drawable.ic_notes)
}

@Composable
private fun Tabs(tabs: List<Tab>, selected: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), null) },
                label = { LimitedFontScale { Text(stringResource(tab.label), maxLines = 1) } }
            )
        }
    }
}
