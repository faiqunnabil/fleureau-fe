package io.github.faiqunnabil.fleureau.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.faiqunnabil.fleureau.AppContainer
import io.github.faiqunnabil.fleureau.Journal
import io.github.faiqunnabil.fleureau.Today
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.Flare
import io.github.faiqunnabil.fleureau.garden.GardenChange
import io.github.faiqunnabil.fleureau.garden.GardenItem
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(val today: Today, val setupSeen: Boolean, val journal: Journal)

class MainViewModel(private val container: AppContainer) : ViewModel() {
    /** Null until the stored settings are read. */
    val state: StateFlow<MainUiState?> =
        combine(container.today, container.store.setupSeen, container.journal, ::MainUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val undone = MutableStateFlow(emptyList<GardenChange>())
    val canUndo: StateFlow<Boolean> = undone.map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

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

    fun tryNow() {
        state.value?.let { container.rings.tryOut(it.today.settings) }
    }

    fun finishSetup() {
        container.scope.launch { container.store.markSetupSeen() }
    }
}
