package io.github.faiqunnabil.fleureau.backup

import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.data.DayTarget
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.data.Flare
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.data.Records
import io.github.faiqunnabil.fleureau.data.ReminderRecord
import io.github.faiqunnabil.fleureau.reminder.Outcome
import io.github.faiqunnabil.fleureau.reminder.ReminderMode
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import org.json.JSONArray
import org.json.JSONObject

private const val APP = "fleureau"
private const val VERSION = 1
private val MOMENTS = 0..Instant.parse("2100-01-01T00:00:00Z").toEpochMilli()
private val DAYS = 0L..MOMENTS.last / 86_400_000

class NewerBackupException : Exception()

/** The key to the couple is left out on purpose: whoever holds it can act as this phone. */
data class Backup(val savedAt: Instant, val settings: ReminderSettings, val records: Records) {
    fun toJson(): String = JSONObject()
        .put("app", APP)
        .put("version", VERSION)
        .put("saved_at", savedAt.toEpochMilli())
        .put("settings", settings.toJson())
        .put("drinks", records.drinks.toArray { put("at", it.at).put("ml", it.ml) })
        .put("targets", records.targets.toArray { put("day", it.day).put("ml", it.ml) })
        .put(
            "reminders",
            records.reminders.toArray {
                put("slot", it.slot).put("outcome", it.outcome).put("recorded_at", it.recordedAt)
            }
        )
        .put(
            "plots",
            records.plots.toArray {
                put("month", it.month).put("cell", it.cell).put("item", it.item).put("fullness", it.fullness)
            }
        )
        .put(
            "flares",
            records.flares.toArray {
                put("started_on", it.startedOn).put("ended_on", it.endedOn ?: JSONObject.NULL)
                    .put("symptoms", it.symptoms).put("severity", it.severity).put("note", it.note)
            }
        )
        .toString()

    companion object {
        /** Throws for anything that is not a complete backup, so that nothing is replaced by half of one. */
        fun of(text: String): Backup {
            val json = JSONObject(text)
            require(json.getString("app") == APP)
            if (json.getInt("version") > VERSION) throw NewerBackupException()
            return Backup(
                Instant.ofEpochMilli(json.long("saved_at", MOMENTS)),
                settingsOf(json.getJSONObject("settings")),
                Records(
                    json.list("drinks") { Drink(at = long("at", MOMENTS), ml = int("ml", 1..100_000)) },
                    json.list("targets") { DayTarget(long("day", DAYS), int("ml", 1..100_000)) },
                    json.list("reminders") {
                        ReminderRecord(
                            long("slot", MOMENTS),
                            Outcome.valueOf(getString("outcome")).name,
                            long("recorded_at", MOMENTS)
                        )
                    },
                    json.list("plots") {
                        Plot(
                            YearMonth.parse(getString("month")).toString(),
                            int("cell", 0..499),
                            getString("item"),
                            int("fullness", 1..3)
                        )
                    },
                    json.list("flares") {
                        Flare(
                            startedOn = long("started_on", DAYS),
                            endedOn = if (isNull("ended_on")) null else long("ended_on", DAYS),
                            symptoms = getString("symptoms"),
                            severity = int("severity", 1..3),
                            note = getString("note")
                        )
                    }
                )
            )
        }
    }
}

private fun ReminderSettings.toJson() = JSONObject()
    .put("enabled", enabled)
    .put("interval_minutes", intervalMinutes)
    .put("quiet_start", quietStart.toString())
    .put("quiet_end", quietEnd.toString())
    .put("mode", mode.name)
    .put("sound", sound)
    .put("vibration", vibration)
    .put("daily_target_ml", dailyTargetMl)
    .put("animal", animal.key)
    .put("partner_animal", partnerAnimal.key)
    .put("show_flares", showFlares)

private fun settingsOf(json: JSONObject) = ReminderSettings(
    enabled = json.getBoolean("enabled"),
    intervalMinutes = json.getInt("interval_minutes").also { require(it in ReminderSettings.INTERVALS) },
    quietStart = LocalTime.parse(json.getString("quiet_start")),
    quietEnd = LocalTime.parse(json.getString("quiet_end")),
    mode = ReminderMode.valueOf(json.getString("mode")),
    sound = json.getBoolean("sound"),
    vibration = json.getBoolean("vibration"),
    dailyTargetMl = json.int("daily_target_ml", ReminderSettings.TARGETS_ML),
    animal = requireNotNull(Animal.ofKey(json.getString("animal"))),
    partnerAnimal = requireNotNull(Animal.ofKey(json.getString("partner_animal"))),
    showFlares = json.getBoolean("show_flares")
)

private fun <T> List<T>.toArray(write: JSONObject.(T) -> Unit) =
    JSONArray(map { item -> JSONObject().apply { write(item) } })

private fun <T> JSONObject.list(key: String, read: JSONObject.() -> T): List<T> {
    val array = getJSONArray(key)
    return List(array.length()) { array.getJSONObject(it).read() }
}

private fun JSONObject.long(key: String, range: LongRange) = getLong(key).also { require(it in range) }

private fun JSONObject.int(key: String, range: IntRange) = getInt(key).also { require(it in range) }
