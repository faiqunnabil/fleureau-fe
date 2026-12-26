package io.github.faiqunnabil.fleureau

import android.app.Application
import android.content.Context
import kotlinx.coroutines.launch

class FleureauApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannel()
        container.scope.launch { container.coordinator.reconcile() }
    }
}

val Context.container: AppContainer get() = (applicationContext as FleureauApplication).container
