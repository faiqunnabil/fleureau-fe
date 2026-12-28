package io.github.faiqunnabil.fleureau

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.couple.CoupleStore
import io.github.faiqunnabil.fleureau.couple.CoupleSync
import io.github.faiqunnabil.fleureau.couple.HttpCoupleApi
import io.github.faiqunnabil.fleureau.couple.Partner
import io.github.faiqunnabil.fleureau.couple.Push
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.FleureauDatabase
import io.github.faiqunnabil.fleureau.data.ReminderStore
import io.github.faiqunnabil.fleureau.fasting.FastingCalendar
import io.github.faiqunnabil.fleureau.fasting.MyQuranApi
import io.github.faiqunnabil.fleureau.fasting.placeOf
import io.github.faiqunnabil.fleureau.garden.Garden
import io.github.faiqunnabil.fleureau.platform.ExactAlarmScheduler
import io.github.faiqunnabil.fleureau.platform.OwnTone
import io.github.faiqunnabil.fleureau.platform.ReminderNotifier
import io.github.faiqunnabil.fleureau.platform.RingController
import io.github.faiqunnabil.fleureau.platform.Ringer
import io.github.faiqunnabil.fleureau.progress.Progress
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import io.github.faiqunnabil.fleureau.reminder.ReminderCoordinator
import io.github.faiqunnabil.fleureau.reminder.ReminderSchedule
import io.github.faiqunnabil.fleureau.weather.OpenMeteoApi
import io.github.faiqunnabil.fleureau.weather.WeatherStation
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Everything that lives as long as the process. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val notifier = ReminderNotifier(context)
    val ownTone = OwnTone(context)
    val ringer = Ringer(context, ownTone.file)
    val rings = RingController(context, notifier, ringer)
    val store = ReminderStore(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope
        ) { context.preferencesDataStoreFile("reminder") }
    )
    private val database = Room.databaseBuilder<FleureauDatabase>(context, "fleureau.db")
        .setDriver(AndroidSQLiteDriver())
        .build()
    val alarms = ExactAlarmScheduler(context)
    val coordinator = ReminderCoordinator(
        store,
        database.reminders(),
        database.drinks(),
        alarms,
        rings
    )

    val fastingCalendar = FastingCalendar(store, coordinator, MyQuranApi())
    val weatherStation = WeatherStation(store, OpenMeteoApi(), context::placeOf)

    private val clockChecks = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val today: Flow<Today> = combine(store.settings, store.pending, clockChecks) { settings, pending, _ ->
        settings to pending
    }.flatMapLatest { (settings, pending) ->
        val dayStart = ReminderSchedule(settings).dayStart(ZonedDateTime.now())
        database.drinks().since(dayStart.toInstant().toEpochMilli())
            .map { Today(settings, pending?.dueAt, it, dayStart.plusDays(1).toInstant()) }
    }

    private val progress: Flow<Progress> = combine(
        store.settings,
        database.drinks().since(0),
        database.drinks().targets(),
        clockChecks
    ) { settings, drinks, targets, _ -> Progress.of(drinks, targets, settings, ZonedDateTime.now()) }
        .flowOn(Dispatchers.Default)

    val garden = Garden(database.garden(), progress)

    private val ownDay: Flow<Partner> = combine(today, progress) { today, progress ->
        Partner(
            name = "",
            animal = today.settings.animal.key,
            drunkMl = today.totalMl,
            targetMl = today.settings.dailyTargetMl,
            streak = progress.streak,
            lastDrinkAt = today.drinks.firstOrNull()?.let { Instant.ofEpochMilli(it.at) },
            dayEndsAt = today.endsAt
        )
    }

    /** Null in a build without a server. */
    val couple: CoupleSync? = BuildConfig.SERVER_URL.ifEmpty { null }?.let { url ->
        CoupleSync(
            CoupleStore(
                PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    scope = scope
                ) { context.preferencesDataStoreFile("couple") }
            ),
            HttpCoupleApi(url),
            database.garden(),
            ownDay,
            onPartner = { partner ->
                Animal.ofKey(partner.animal)?.let { animal ->
                    store.updateSettings { if (it.partnerAnimal == animal) it else it.copy(partnerAnimal = animal) }
                }
            },
            onPoke = { partner ->
                val settings = store.settings.first()
                val quiet = settings.isHushed(Instant.now()) || ReminderSchedule(settings).isQuiet(LocalTime.now())
                notifier.postPoke(partner, quiet)
            },
            pushAddress = Push::address
        )
    }

    /** Changes whenever the partner should hear something new. */
    val unsent: Flow<Any> = combine(
        ownDay,
        database.garden().changes(),
        couple?.couple?.map { it.name } ?: flowOf(""),
        ::Triple
    ).distinctUntilChanged()
    val flares = database.flares()

    val widget: Flow<WidgetState> = combine(today, couple?.couple ?: flowOf(null)) { today, couple ->
        WidgetState(today, couple?.name.orEmpty(), couple?.partner)
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val journal: Flow<Journal> = combine(
        progress,
        garden.plots,
        flares.flares(),
        clockChecks.flatMapLatest {
            database.reminders().missedSince(Instant.now().minus(Duration.ofDays(30)).toEpochMilli())
        },
        ::Journal
    )

    /** Nothing stored changes when a day ends or the clock is moved, so [today] has to be told. */
    fun recheckClock() = clockChecks.update { it + 1 }

    suspend fun remove(drink: Drink) = database.drinks().remove(drink)

    suspend fun restore(drink: Drink) = database.drinks().add(drink)

    suspend fun answer(action: ReminderAction) {
        if (rings.current.value?.trial == true) rings.stop() else coordinator.onAction(action)
    }
}
