package io.github.faiqunnabil.fleureau.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.faiqunnabil.fleureau.AppContainer
import io.github.faiqunnabil.fleureau.Today
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(val today: Today, val setupSeen: Boolean)

class MainViewModel(private val container: AppContainer) : ViewModel() {
    /** Null until the stored settings are read. */
    val state: StateFlow<MainUiState?> = combine(container.today, container.store.setupSeen, ::MainUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun update(transform: (ReminderSettings) -> ReminderSettings) {
        container.scope.launch { container.coordinator.updateSettings(transform) }
    }

    fun log(ml: Int) {
        container.scope.launch { container.coordinator.logDrink(ml) }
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
