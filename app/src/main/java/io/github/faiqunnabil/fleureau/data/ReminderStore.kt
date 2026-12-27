package io.github.faiqunnabil.fleureau.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.reminder.FastingHours
import io.github.faiqunnabil.fleureau.reminder.Pending
import io.github.faiqunnabil.fleureau.reminder.ReminderMode
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import io.github.faiqunnabil.fleureau.reminder.Tone
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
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
            val hushedUntil = settings.hushedUntil
            if (hushedUntil == null) {
                stored.remove(HUSHED_UNTIL)
            } else {
                stored[HUSHED_UNTIL] = hushedUntil.toEpochMilli()
            }
        }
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
        val HUSHED_UNTIL = longPreferencesKey("hushed_until")
        val SETUP_SEEN = booleanPreferencesKey("setup_seen")
        val INVITE_HIDDEN = booleanPreferencesKey("invite_hidden")
        val SLOT = longPreferencesKey("pending_slot")
        val ATTEMPT = intPreferencesKey("pending_attempt")
        val DUE_AT = longPreferencesKey("pending_due_at")
    }
}
