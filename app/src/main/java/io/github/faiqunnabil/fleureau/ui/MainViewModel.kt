package io.github.faiqunnabil.fleureau.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.faiqunnabil.fleureau.AppContainer
import io.github.faiqunnabil.fleureau.Journal
import io.github.faiqunnabil.fleureau.Today
import io.github.faiqunnabil.fleureau.couple.Couple
import io.github.faiqunnabil.fleureau.couple.CoupleResult
import io.github.faiqunnabil.fleureau.couple.CoupleSync
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.Flare
import io.github.faiqunnabil.fleureau.fasting.City
import io.github.faiqunnabil.fleureau.fasting.FastingOffer
import io.github.faiqunnabil.fleureau.garden.GardenChange
import io.github.faiqunnabil.fleureau.garden.GardenItem
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import io.github.faiqunnabil.fleureau.reminder.Tone
import io.github.faiqunnabil.fleureau.weather.Weather
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [couple] is null in a build without a server. */
data class MainUiState(
    val today: Today,
    val setupSeen: Boolean,
    val journal: Journal,
    val couple: Couple?,
    val inviteHidden: Boolean
)

/** What the pairing screen is waiting for, or what went wrong last. */
data class CoupleTask(val busy: Boolean = false, val problem: CoupleResult? = null)

/** How the download of a city's times is going. */
enum class CityTask { IDLE, BUSY, FAILED }

class MainViewModel(private val container: AppContainer) : ViewModel() {
    /** Null until the stored settings are read. */
    val state: StateFlow<MainUiState?> =
        combine(
            container.today,
            container.store.setupSeen,
            container.journal,
            container.couple?.couple ?: flowOf(null),
            container.store.inviteHidden,
            ::MainUiState
        )
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val undone = MutableStateFlow(emptyList<GardenChange>())
    val lastChange: StateFlow<GardenChange?> = undone.map { it.lastOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            container.couple?.couple?.map { it.id }?.distinctUntilChanged()?.collect { undone.value = emptyList() }
        }
    }

    private val _coupleTask = MutableStateFlow(CoupleTask())
    val coupleTask: StateFlow<CoupleTask> = _coupleTask

    fun invite(name: String) = askServer { invite(name) }

    fun join(name: String, code: String) = askServer { join(name, code) }

    fun rename(name: String) {
        container.scope.launch { container.couple?.rename(name) }
    }

    fun poke() = askServer { poke() }

    fun leave() = askServer { leave() }

    fun forgetCoupleProblem() = _coupleTask.update { it.copy(problem = null) }

    /** Keeps the partner's day fresh while the app is on screen. */
    suspend fun stayInTouch() {
        val sync = container.couple ?: return
        sync.couple.map { !it.paired && it.invite != null }.distinctUntilChanged().collectLatest { waiting ->
            while (true) {
                sync.sync()
                delay(if (waiting) 3_000 else 30_000)
            }
        }
    }

    private fun askServer(work: suspend CoupleSync.() -> CoupleResult) {
        val sync = container.couple ?: return
        if (_coupleTask.getAndUpdate { CoupleTask(busy = true) }.busy) return
        container.scope.launch {
            val result = sync.work()
            _coupleTask.value = CoupleTask(problem = result.takeIf { it != CoupleResult.DONE })
        }
    }

    fun changeGarden(cell: Int, item: GardenItem?) {
        container.scope.launch {
            container.garden.change(cell, item)?.let { change -> undone.update { it + change } }
        }
    }

    fun undoGarden() {
        val change = undone.getAndUpdate { it.dropLast(1) }.lastOrNull() ?: return
        container.scope.launch { container.garden.undo(change) }
    }

    fun save(flare: Flare) {
        container.scope.launch { container.flares.save(flare) }
    }

    fun remove(flare: Flare) {
        container.scope.launch { container.flares.remove(flare) }
    }

    fun update(transform: (ReminderSettings) -> ReminderSettings) {
        container.scope.launch { container.coordinator.updateSettings(transform) }
    }

    fun log(ml: Int) {
        container.scope.launch { container.coordinator.logDrink(ml) }
    }

    fun logPortion() {
        container.scope.launch { container.coordinator.logPortion() }
    }

    fun remove(drink: Drink) {
        container.scope.launch { container.remove(drink) }
    }

    fun restore(drink: Drink) {
        container.scope.launch { container.restore(drink) }
    }

    fun tryNow() {
        state.value?.let { container.rings.tryOut(it.today.settings.ringingAt(Instant.now())) }
    }

    /** Reminders stay silent for [hours], or make noise again with null. */
    fun hush(hours: Int?) = update { settings ->
        settings.copy(hushedUntil = hours?.let { Instant.now() + Duration.ofHours(it.toLong()) })
    }

    /** [ownName] comes with a sound that was just added. */
    fun chooseTone(tone: Tone, ownName: String? = null) {
        update { it.copy(tone = tone, ownTone = ownName ?: it.ownTone) }
        container.ringer.preview(tone)
    }

    private val _cityTask = MutableStateFlow(CityTask.IDLE)
    val cityTask: StateFlow<CityTask> = _cityTask

    /** The days with known times for the chosen city, or null without one. */
    val knownDays: StateFlow<Set<LocalDate>?> =
        container.store.knownDays.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** This hour's weather in the chosen city, or null while it is not known. */
    val weather: StateFlow<Weather?> = combine(
        container.store.settings.map { it.weatherCity?.id },
        container.store.forecast,
        minutes()
    ) { cityId, forecast, _ -> forecast?.takeIf { it.cityId == cityId }?.at(Instant.now()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun minutes() = flow {
        while (true) {
            emit(Unit)
            delay(60_000)
        }
    }

    /** Looks for new weather while the app is on screen, and at once when another city is chosen. */
    suspend fun watchWeather() {
        container.store.settings.map { it.weatherCity }.distinctUntilChanged().collectLatest { city ->
            while (city != null) {
                container.weatherStation.refresh()
                delay(120_000)
            }
        }
    }

    fun forgetCityProblem() = _cityTask.update { if (it == CityTask.FAILED) CityTask.IDLE else it }

    /** Null goes back to times set by hand, starting from the current ones. */
    fun chooseCity(city: City?) {
        if (_cityTask.getAndUpdate { CityTask.BUSY } == CityTask.BUSY) return
        container.scope.launch {
            val done = if (city == null) {
                container.coordinator.updateSettings { it.copy(city = null) }
                true
            } else {
                container.fastingCalendar.choose(city)
            }
            _cityTask.value = if (done) CityTask.IDLE else CityTask.FAILED
        }
    }

    /** Switches fasting mode as [offer] suggests, or leaves it. Either way the offer does not come back. */
    fun answer(offer: FastingOffer, accepted: Boolean) = update {
        it.copy(hiddenOffer = offer.key, fasting = if (accepted) offer.start else it.fasting)
    }

    fun hideInvite() {
        container.scope.launch { container.store.hideInvite() }
    }

    fun finishSetup() {
        container.scope.launch { container.store.markSetupSeen() }
    }
}
