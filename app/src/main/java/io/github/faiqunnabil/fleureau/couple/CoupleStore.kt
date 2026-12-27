package io.github.faiqunnabil.fleureau.couple

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONObject

/** What this phone knows about the couple. [merging] lasts until the whole garden was sent once. */
data class Couple(
    val name: String = "",
    val token: String? = null,
    val id: Long? = null,
    val rev: Long = 0,
    val merging: Boolean = false,
    val invite: Invite? = null,
    val partner: Partner? = null,
    val pokedAt: Long? = null,
    val pokeReadyAt: Instant = Instant.EPOCH
) {
    val paired: Boolean get() = id != null
}

data class Invite(val code: String, val expiresAt: Instant)

/** How the partner's day was going when their phone last reported it. */
data class Partner(
    val name: String,
    val animal: String,
    val drunkMl: Int,
    val targetMl: Int,
    val streak: Int,
    val lastDrinkAt: Instant?,
    val dayEndsAt: Instant
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("animal", animal)
        .put("drunk_ml", drunkMl)
        .put("target_ml", targetMl)
        .put("streak", streak)
        .put("last_drink_at", lastDrinkAt?.epochSecond ?: JSONObject.NULL)
        .put("day_ends_at", dayEndsAt.epochSecond)

    companion object {
        fun of(json: JSONObject) = Partner(
            json.getString("name"),
            json.getString("animal"),
            json.getInt("drunk_ml"),
            json.getInt("target_ml"),
            json.getInt("streak"),
            json.longOrNull("last_drink_at")?.let(Instant::ofEpochSecond),
            Instant.ofEpochSecond(json.getLong("day_ends_at"))
        )
    }
}

internal fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)

class CoupleStore(private val preferences: DataStore<Preferences>) {
    val couple: Flow<Couple> = preferences.data.map(::read).distinctUntilChanged()

    suspend fun update(transform: (Couple) -> Couple) {
        preferences.edit { stored ->
            val couple = transform(read(stored))
            stored.clear()
            stored[NAME] = couple.name
            stored[REV] = couple.rev
            stored[MERGING] = couple.merging
            stored[POKE_READY_AT] = couple.pokeReadyAt.epochSecond
            couple.token?.let { stored[TOKEN] = it }
            couple.id?.let { stored[ID] = it }
            couple.partner?.let { stored[PARTNER] = it.toJson().toString() }
            couple.pokedAt?.let { stored[POKED_AT] = it }
            couple.invite?.let {
                stored[CODE] = it.code
                stored[CODE_EXPIRES_AT] = it.expiresAt.epochSecond
            }
        }
    }

    private fun read(stored: Preferences) = Couple(
        name = stored[NAME].orEmpty(),
        token = stored[TOKEN],
        id = stored[ID],
        rev = stored[REV] ?: 0,
        merging = stored[MERGING] ?: false,
        invite = stored[CODE]?.let { Invite(it, Instant.ofEpochSecond(stored[CODE_EXPIRES_AT] ?: 0)) },
        partner = stored[PARTNER]?.let { Partner.of(JSONObject(it)) },
        pokedAt = stored[POKED_AT],
        pokeReadyAt = Instant.ofEpochSecond(stored[POKE_READY_AT] ?: 0)
    )

    private companion object {
        val NAME = stringPreferencesKey("name")
        val TOKEN = stringPreferencesKey("token")
        val ID = longPreferencesKey("id")
        val REV = longPreferencesKey("rev")
        val MERGING = booleanPreferencesKey("merging")
        val CODE = stringPreferencesKey("code")
        val CODE_EXPIRES_AT = longPreferencesKey("code_expires_at")
        val PARTNER = stringPreferencesKey("partner")
        val POKED_AT = longPreferencesKey("poked_at")
        val POKE_READY_AT = longPreferencesKey("poke_ready_at")
    }
}
