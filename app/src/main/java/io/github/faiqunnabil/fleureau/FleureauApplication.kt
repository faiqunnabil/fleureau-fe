package io.github.faiqunnabil.fleureau

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import io.github.faiqunnabil.fleureau.widget.DrinkWidget
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FleureauApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannel()
        container.scope.launch { container.coordinator.reconcile() }
        container.scope.launch {
            container.today.collectLatest {
                container.alarms.scheduleNewDay(it.endsAt)
                DrinkWidget().updateAll(this@FleureauApplication)
            }
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as FleureauApplication).container
