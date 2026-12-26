package io.github.faiqunnabil.fleureau.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.faiqunnabil.fleureau.AppContainer
import io.github.faiqunnabil.fleureau.reminder.Pending
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.time.Instant
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReminderUiState(val settings: ReminderSettings, val nextAt: Instant?, val setupSeen: Boolean)

class ReminderViewModel(private val container: AppContainer) : ViewModel() {
    /** Null until the stored settings are read. */
    val state: StateFlow<ReminderUiState?> =
        combine(container.store.settings, container.store.pending, container.store.setupSeen) { settings, next, seen ->
            ReminderUiState(settings, next?.let(Pending::dueAt), seen)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun update(transform: (ReminderSettings) -> ReminderSettings) {
        container.scope.launch { container.coordinator.updateSettings(transform) }
    }

    fun tryNow() {
        state.value?.let { container.rings.tryOut(it.settings) }
    }

    fun finishSetup() {
        container.scope.launch { container.store.markSetupSeen() }
    }
}
