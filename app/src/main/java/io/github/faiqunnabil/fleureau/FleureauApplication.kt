package io.github.faiqunnabil.fleureau

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import io.github.faiqunnabil.fleureau.couple.CoupleSync
import io.github.faiqunnabil.fleureau.couple.Push
import io.github.faiqunnabil.fleureau.couple.SyncWorker
import io.github.faiqunnabil.fleureau.fasting.TimetableWorker
import io.github.faiqunnabil.fleureau.widget.DrinkWidget
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class FleureauApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Push.start(this)
        container = AppContainer(this)
        container.notifier.createChannels()
        container.scope.launch { container.coordinator.reconcile() }
        container.scope.launch {
            container.today.collectLatest {
                container.alarms.scheduleNewDay(it.endsAt)
            }
        }
        container.scope.launch {
            container.widget.collectLatest { DrinkWidget().updateAll(this@FleureauApplication) }
        }
        container.scope.launch {
            container.store.settings.map { it.fasting && it.city != null }.distinctUntilChanged().collect {
                TimetableWorker.daily(this@FleureauApplication, wanted = it)
            }
        }
        container.couple?.let(::keepInTouch)
    }

    private fun keepInTouch(sync: CoupleSync) {
        val paired = sync.couple.map { it.paired }.distinctUntilChanged()
        container.scope.launch {
            paired.collectLatest { paired ->
                SyncWorker.regularly(this@FleureauApplication, paired)
                Push.listen(paired)
                if (paired) container.unsent.collect { SyncWorker.soon(this@FleureauApplication) }
            }
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as FleureauApplication).container
