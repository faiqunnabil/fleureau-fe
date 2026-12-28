package io.github.faiqunnabil.fleureau.couple

import io.github.faiqunnabil.fleureau.data.GardenDao
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.data.PlotNews
import java.io.IOException
import java.net.HttpURLConnection
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private const val PLOTS_PER_CALL = 500
private const val HTTP_TOO_MANY = 429

enum class CoupleResult { DONE, OFFLINE, WRONG_CODE, TOO_SOON, FAILED }

/**
 * Keeps this phone and the partner's phone up to date through the server. Without a partner nothing is sent.
 * [ownDay] is all that is ever told about the owner, besides the garden. [pushAddress] lets the server wake the phone.
 */
class CoupleSync(
    private val store: CoupleStore,
    private val api: CoupleApi,
    private val garden: GardenDao,
    private val ownDay: Flow<Partner>,
    private val onPartner: suspend (Partner) -> Unit = {},
    private val onPoke: suspend (Partner?) -> Unit = {},
    private val pushAddress: suspend () -> String? = { null },
    private val now: () -> Instant = Instant::now
) {
    private val mutex = Mutex()
    val couple: Flow<Couple> = store.couple

    suspend fun invite(name: String): CoupleResult = guarded {
        val answer = api.call("POST", "invites", register(name), null)
        val invite = Invite(answer.getString("code"), now().plusSeconds(answer.getLong("expires_in_seconds")))
        store.update { it.copy(invite = invite) }
    }

    suspend fun join(name: String, code: String): CoupleResult = guarded {
        api.call("POST", "couple", register(name), JSONObject().put("code", code))
        exchangeAll()
    }

    /** The partner hears it with the next exchange. */
    suspend fun rename(name: String) = store.update { it.copy(name = name) }

    suspend fun sync(): CoupleResult = guarded { exchangeAll() }

    suspend fun poke(): CoupleResult = guarded {
        val token = store.couple.first().token ?: return@guarded
        val wait = try {
            api.call("POST", "pokes", token, null)
            POKE_PAUSE.seconds
        } catch (refusal: Refusal) {
            if (refusal.status != HTTP_TOO_MANY) throw refusal
            refusal.waitSeconds
        }
        store.update { it.copy(pokeReadyAt = now().plusSeconds(wait)) }
    }

    /** Each phone keeps what its owner planted, the server forgets everything. */
    suspend fun leave(): CoupleResult = guarded {
        store.couple.first().token?.let { api.call("DELETE", "device", it, null) }
        part(token = null)
    }

    /** The partner still has their own plants, so they return when the same two phones connect again. */
    private suspend fun part(token: String?) {
        garden.clearPartner()
        store.update { Couple(name = it.name, token = token) }
    }

    private suspend fun register(name: String): String {
        store.update { it.copy(name = name) }
        store.couple.first().token?.let { return it }
        val token = api.call("POST", "devices", null, null).getString("token")
        store.update { it.copy(token = token) }
        return token
    }

    private suspend fun exchangeAll() {
        do {
            val more = exchange()
        } while (more)
    }

    /** Returns true while there is more to send. */
    private suspend fun exchange(): Boolean {
        val couple = store.couple.first()
        val token = couple.token ?: return false
        val changes = if (couple.paired) garden.changes().first() else emptyList()
        val sent = changes.take(PLOTS_PER_CALL)
        val plots = garden.plots().first().associateBy { it.month to it.cell }
        val body = JSONObject()
            .put("status", ownDay.first().copy(name = couple.name).toJson())
            .put("couple", couple.id ?: JSONObject.NULL)
            .put("since", if (couple.merging) 0 else couple.rev)
            .put("merge", couple.merging)
            .put("plots", JSONArray(sent.map { json(it.month, it.cell, plots[it.month to it.cell]) }))
        if (couple.paired) pushAddress()?.let { body.put("push_token", it) }
        val answer = api.call("POST", "sync", token, body)

        val id = answer.longOrNull("couple")
        if (id == null) {
            if (couple.paired) part(token)
            return false
        }
        if (id != couple.id) {
            garden.clearPartner()
            garden.markAll()
            store.update { Couple(name = it.name, token = it.token, id = id, merging = true) }
            return true
        }
        garden.receive(answer.getJSONArray("plots").objects().map(::news), sent.map { it.id })
        val more = changes.size > sent.size
        val partner = answer.optJSONObject("partner")?.let(Partner::of)
        val pokedAt = answer.longOrNull("poked_at")
        store.update {
            it.copy(
                rev = answer.getLong("rev"),
                merging = it.merging && more,
                partner = partner,
                pokedAt = pokedAt,
                pokeReadyAt = now().plusSeconds(answer.getLong("poke_wait_seconds"))
            )
        }
        partner?.let { onPartner(it) }
        if (pokedAt != null && pokedAt != couple.pokedAt &&
            Instant.ofEpochSecond(pokedAt).plus(POKE_FRESH) > now()
        ) {
            onPoke(partner)
        }
        return more
    }

    private suspend fun guarded(work: suspend () -> Unit): CoupleResult = mutex.withLock {
        try {
            work()
            CoupleResult.DONE
        } catch (refusal: Refusal) {
            when (refusal.status) {
                HttpURLConnection.HTTP_NOT_FOUND -> CoupleResult.WRONG_CODE

                HTTP_TOO_MANY -> CoupleResult.TOO_SOON

                HttpURLConnection.HTTP_UNAUTHORIZED -> {
                    part(token = null)
                    CoupleResult.FAILED
                }

                else -> CoupleResult.FAILED
            }
        } catch (_: IOException) {
            CoupleResult.OFFLINE
        } catch (_: JSONException) {
            CoupleResult.FAILED
        } catch (_: DateTimeException) {
            CoupleResult.FAILED
        }
    }

    private fun json(month: String, cell: Int, plot: Plot?) = JSONObject()
        .put("month", month)
        .put("cell", cell)
        .put("item", plot?.item ?: JSONObject.NULL)
        .put("fullness", plot?.fullness ?: 1)
        .put("mine", plot?.mine ?: true)

    private fun news(json: JSONObject): PlotNews {
        val month = json.getString("month")
        val cell = json.getInt("cell")
        val item = if (json.isNull("item")) null else json.getString("item")
        return PlotNews(
            month,
            cell,
            item?.let { Plot(month, cell, it, json.getInt("fullness"), json.getBoolean("mine")) }
        )
    }

    private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)

    companion object {
        val POKE_PAUSE: Duration = Duration.ofMinutes(30)

        /** An older poke arrives silently, for example after a night without internet. */
        val POKE_FRESH: Duration = Duration.ofHours(2)
    }
}
