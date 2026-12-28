package io.github.faiqunnabil.fleureau.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.fasting.City
import io.github.faiqunnabil.fleureau.fasting.FastingTimes
import io.github.faiqunnabil.fleureau.fasting.Timetable
import io.github.faiqunnabil.fleureau.fasting.readTimetable
import io.github.faiqunnabil.fleureau.fasting.write
import io.github.faiqunnabil.fleureau.reminder.FastingHours
import io.github.faiqunnabil.fleureau.reminder.Pending
import io.github.faiqunnabil.fleureau.reminder.ReminderMode
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import io.github.faiqunnabil.fleureau.reminder.Tone
import io.github.faiqunnabil.fleureau.weather.Forecast
import io.github.faiqunnabil.fleureau.weather.readHours
import io.github.faiqunnabil.fleureau.weather.write
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Settings and the pending reminder, kept across restarts. */
class ReminderStore(private val preferences: DataStore<Preferences>) {
    val settings: Flow<ReminderSettings> = preferences.data.map(::readSettings).distinctUntilChanged()
    val pending: Flow<Pending?> = preferences.data.map(::readPending).distinctUntilChanged()
    val setupSeen: Flow<Boolean> = preferences.data.map { it[SETUP_SEEN] ?: false }.distinctUntilChanged()

    val inviteHidden: Flow<Boolean> = preferences.data.map { it[INVITE_HIDDEN] ?: false }.distinctUntilChanged()

    suspend fun updateSettings(transform: (ReminderSettings) -> ReminderSettings) {
        preferences.edit { stored ->
            val settings = transform(readSettings(stored))
            stored[ENABLED] = settings.enabled
            stored[INTERVAL] = settings.intervalMinutes
            stored[QUIET_START] = settings.quietStart.toMinutes()
            stored[QUIET_END] = settings.quietEnd.toMinutes()
            stored[MODE] = settings.mode.name
            stored[SOUND] = settings.sound
            stored[VIBRATION] = settings.vibration
            stored[TONE] = settings.tone.name
            settings.ownTone?.let { stored[OWN_TONE] = it }
            stored[TARGET] = settings.dailyTargetMl
            stored[ANIMAL] = settings.animal.key
            stored[PARTNER_ANIMAL] = settings.partnerAnimal.key
            stored[SHOW_FLARES] = settings.showFlares
            stored[FASTING] = settings.fasting
            stored[IFTAR] = settings.fastingHours.iftar.toMinutes()
            stored[FASTING_BED] = settings.fastingHours.bed.toMinutes()
            stored[SAHUR] = settings.fastingHours.sahur.toMinutes()
            stored[IMSAK] = settings.fastingHours.imsak.toMinutes()
            settings.hiddenOffer?.let { stored[HIDDEN_OFFER] = it }
            stored.save(settings.city, CITY_ID, CITY_NAME)
            stored.save(settings.weatherCity, WEATHER_CITY_ID, WEATHER_CITY_NAME)
            val hushedUntil = settings.hushedUntil
            if (hushedUntil == null) {
                stored.remove(HUSHED_UNTIL)
            } else {
                stored[HUSHED_UNTIL] = hushedUntil.toEpochMilli()
            }
        }
    }

    private fun MutablePreferences.save(city: City?, id: Preferences.Key<String>, name: Preferences.Key<String>) {
        if (city == null) {
            remove(id)
            remove(name)
        } else {
            this[id] = city.id
            this[name] = city.name
        }
    }

    suspend fun saveForecast(forecast: Forecast) {
        preferences.edit { stored ->
            stored[FORECAST_CITY] = forecast.cityId
            stored[FORECAST_AT] = forecast.readAt.toEpochMilli()
            stored[FORECAST] = forecast.hours.write()
        }
    }

    val forecast: Flow<Forecast?> = preferences.data.map { stored ->
        stored[FORECAST_CITY]?.let {
            Forecast(it, Instant.ofEpochMilli(stored[FORECAST_AT] ?: 0), readHours(stored[FORECAST]))
        }
    }.distinctUntilChanged()

    suspend fun saveTimetable(city: City, times: Timetable) {
        preferences.edit { stored ->
            stored[TIMETABLE_CITY] = city.id
            stored[TIMETABLE] = times.write()
        }
    }

    /** Empty when the stored times belong to another city. */
    suspend fun timetable(city: City): Timetable = readTimetable(preferences.data.first(), city.id)

    /** The days with known times, or null without a chosen city. */
    val knownDays: Flow<Set<LocalDate>?> = preferences.data.map { stored ->
        stored[CITY_ID]?.let { readTimetable(stored, it).keys }
    }.distinctUntilChanged()

    private fun readTimetable(stored: Preferences, cityId: String): Timetable =
        if (stored[TIMETABLE_CITY] == cityId) readTimetable(stored[TIMETABLE]) else emptyMap()

    /**
     * Takes over the next iftar and imsak after [now]. Without them the last known ones stay.
     *
     * From noon on that is tomorrow's imsak, so the sahur reminder is already right when the evening schedules it.
     */
    suspend fun followTimetable(now: LocalDateTime) {
        val city = settings.first().city ?: return
        val days = timetable(city)
        val today = days[now.toLocalDate()] ?: return
        val morning = if (now.toLocalTime() < LocalTime.NOON) today else days[now.toLocalDate().plusDays(1)] ?: today
        val times = FastingTimes(today.iftar, morning.imsak)
        if (times == settings.first().fastingHours.let { FastingTimes(it.iftar, it.imsak) }) return
        updateSettings { if (it.city == city) it.copy(fastingHours = it.fastingHours.following(times)) else it }
    }

    suspend fun savePending(pending: Pending?) {
        preferences.edit { stored ->
            if (pending == null) {
                stored.remove(SLOT)
                stored.remove(ATTEMPT)
                stored.remove(DUE_AT)
            } else {
                stored[SLOT] = pending.slot.toEpochMilli()
                stored[ATTEMPT] = pending.attempt
                stored[DUE_AT] = pending.dueAt.toEpochMilli()
            }
        }
    }

    suspend fun markSetupSeen() {
        preferences.edit { it[SETUP_SEEN] = true }
    }

    suspend fun hideInvite() {
        preferences.edit { it[INVITE_HIDDEN] = true }
    }

    private fun readSettings(stored: Preferences): ReminderSettings {
        val default = ReminderSettings()
        return ReminderSettings(
            enabled = stored[ENABLED] ?: default.enabled,
            intervalMinutes = stored[INTERVAL]?.takeIf { it in ReminderSettings.INTERVALS } ?: default.intervalMinutes,
            quietStart = stored[QUIET_START]?.toTime() ?: default.quietStart,
            quietEnd = stored[QUIET_END]?.toTime() ?: default.quietEnd,
            mode = ReminderMode.entries.find { it.name == stored[MODE] } ?: default.mode,
            sound = stored[SOUND] ?: default.sound,
            vibration = stored[VIBRATION] ?: default.vibration,
            tone = Tone.entries.find { it.name == stored[TONE] } ?: default.tone,
            ownTone = stored[OWN_TONE],
            dailyTargetMl = stored[TARGET]?.takeIf { it in ReminderSettings.TARGETS_ML } ?: default.dailyTargetMl,
            animal = Animal.ofKey(stored[ANIMAL]) ?: default.animal,
            partnerAnimal = Animal.ofKey(stored[PARTNER_ANIMAL]) ?: default.partnerAnimal,
            showFlares = stored[SHOW_FLARES] ?: default.showFlares,
            fasting = stored[FASTING] ?: default.fasting,
            fastingHours = FastingHours(
                iftar = stored[IFTAR]?.toTime() ?: default.fastingHours.iftar,
                bed = stored[FASTING_BED]?.toTime() ?: default.fastingHours.bed,
                sahur = stored[SAHUR]?.toTime() ?: default.fastingHours.sahur,
                imsak = stored[IMSAK]?.toTime() ?: default.fastingHours.imsak
            ),
            city = stored[CITY_ID]?.let { City(it, stored[CITY_NAME].orEmpty()) },
            weatherCity = stored[WEATHER_CITY_ID]?.let { City(it, stored[WEATHER_CITY_NAME].orEmpty()) },
            hiddenOffer = stored[HIDDEN_OFFER],
            hushedUntil = stored[HUSHED_UNTIL]?.let(Instant::ofEpochMilli)
        ).fitted()
    }

    private fun readPending(stored: Preferences): Pending? {
        val slot = stored[SLOT] ?: return null
        return Pending(
            slot = Instant.ofEpochMilli(slot),
            attempt = stored[ATTEMPT] ?: 0,
            dueAt = Instant.ofEpochMilli(stored[DUE_AT] ?: slot)
        )
    }

    private fun LocalTime.toMinutes(): Int = toSecondOfDay() / 60

    private fun Int.toTime(): LocalTime = LocalTime.ofSecondOfDay(this * 60L)

    private companion object {
        val ENABLED = booleanPreferencesKey("enabled")
        val INTERVAL = intPreferencesKey("interval_minutes")
        val QUIET_START = intPreferencesKey("quiet_start_minute")
        val QUIET_END = intPreferencesKey("quiet_end_minute")
        val MODE = stringPreferencesKey("mode")
        val SOUND = booleanPreferencesKey("sound")
        val VIBRATION = booleanPreferencesKey("vibration")
        val TONE = stringPreferencesKey("tone")
        val OWN_TONE = stringPreferencesKey("own_tone")
        val TARGET = intPreferencesKey("daily_target_ml")
        val ANIMAL = stringPreferencesKey("animal")
        val PARTNER_ANIMAL = stringPreferencesKey("partner_animal")
        val SHOW_FLARES = booleanPreferencesKey("show_flares")
        val FASTING = booleanPreferencesKey("fasting")
        val IFTAR = intPreferencesKey("iftar_minute")
        val FASTING_BED = intPreferencesKey("fasting_bed_minute")
        val SAHUR = intPreferencesKey("sahur_minute")
        val IMSAK = intPreferencesKey("imsak_minute")
        val CITY_ID = stringPreferencesKey("city_id")
        val CITY_NAME = stringPreferencesKey("city_name")
        val WEATHER_CITY_ID = stringPreferencesKey("weather_city_id")
        val WEATHER_CITY_NAME = stringPreferencesKey("weather_city_name")
        val FORECAST_CITY = stringPreferencesKey("forecast_city")
        val FORECAST_AT = longPreferencesKey("forecast_at")
        val FORECAST = stringPreferencesKey("forecast")
        val TIMETABLE_CITY = stringPreferencesKey("timetable_city")
        val TIMETABLE = stringPreferencesKey("timetable")
        val HIDDEN_OFFER = stringPreferencesKey("hidden_offer")
        val HUSHED_UNTIL = longPreferencesKey("hushed_until")
        val SETUP_SEEN = booleanPreferencesKey("setup_seen")
        val INVITE_HIDDEN = booleanPreferencesKey("invite_hidden")
        val SLOT = longPreferencesKey("pending_slot")
        val ATTEMPT = intPreferencesKey("pending_attempt")
        val DUE_AT = longPreferencesKey("pending_due_at")
    }
}
