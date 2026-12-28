package io.github.faiqunnabil.fleureau.couple

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.faiqunnabil.fleureau.data.FleureauDatabase
import io.github.faiqunnabil.fleureau.data.Plot
import java.io.File
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class CoupleSyncTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder<FleureauDatabase>(context)
        .setDriver(AndroidSQLiteDriver())
        .build()
    private val garden = database.garden()
    private val scope = CoroutineScope(Dispatchers.IO)
    private val now = Instant.ofEpochSecond(1_800_000_000)
    private val ownDay = Partner("", "PERSIAN/WHITE", 700, 2_000, 3, now, now.plusSeconds(3_600))

    private val calls = mutableListOf<Pair<String, JSONObject?>>()
    private var answer: suspend (path: String, body: JSONObject?) -> JSONObject = { _, _ -> JSONObject() }
    private val pokes = mutableListOf<String?>()
    private val partners = mutableListOf<Partner>()
    private var pushAddress: String? = null
    private lateinit var store: CoupleStore
    private lateinit var sync: CoupleSync

    @Before
    fun setUp() {
        store = CoupleStore(
            PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "couple.preferences_pb") }
        )
        val api = CoupleApi { _, path, _, body ->
            calls += path to body
            answer(path, body)
        }
        sync =
            CoupleSync(store, api, garden, flowOf(ownDay), partners::add, {
                pokes += it?.name
            }, { pushAddress }, { now })
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
    }

    private fun reply(
        couple: Long? = 7,
        rev: Long = 1,
        plots: List<JSONObject> = emptyList(),
        partner: Partner? = null,
        pokedAt: Long? = null
    ) = JSONObject()
        .put("couple", couple ?: JSONObject.NULL)
        .put("rev", rev)
        .put("plots", JSONArray(plots))
        .put("partner", partner?.toJson() ?: JSONObject.NULL)
        .put("poked_at", pokedAt ?: JSONObject.NULL)
        .put("poke_wait_seconds", 0)

    private fun plot(cell: Int, item: String?, mine: Boolean) = JSONObject()
        .put("month", "2027-01").put("cell", cell).put("item", item ?: JSONObject.NULL)
        .put("fullness", 1).put("mine", mine)

    private suspend fun pair() = store.update { it.copy(name = "Ana", token = "t", id = 7, rev = 5) }

    @Test
    fun `a phone without a partner sends nothing`() = runBlocking {
        assertEquals(CoupleResult.DONE, sync.sync())
        assertEquals(emptyList<Any>(), calls)
    }

    @Test
    fun `joining merges both gardens`() = runBlocking {
        garden.save(Plot("2027-01", 1, "DAISY", 1))
        garden.save(Plot("2027-01", 2, "PINE", 1))
        answer = { path, _ ->
            when (path) {
                "devices" -> JSONObject().put("token", "t")
                "sync" -> reply(plots = listOf(plot(1, "IRIS", false), plot(2, "PINE", true)))
                else -> JSONObject()
            }
        }
        assertEquals(CoupleResult.DONE, sync.join("Ana", "AB23CD"))
        assertEquals(listOf("devices", "couple", "sync", "sync"), calls.map { it.first })
        val merge = calls.last().second!!
        assertTrue(merge.getBoolean("merge"))
        assertEquals(0, merge.getInt("since"))
        assertEquals(2, merge.getJSONArray("plots").length())
        assertEquals(
            listOf(Plot("2027-01", 1, "IRIS", 1, mine = false), Plot("2027-01", 2, "PINE", 1)),
            garden.plots().first()
        )
        assertTrue(garden.changes().first().isEmpty())
        assertFalse(store.couple.first().merging)
    }

    @Test
    fun `only the day itself is told`() = runBlocking {
        pair()
        answer = { _, _ -> reply() }
        sync.sync()
        val status = calls.single().second!!.getJSONObject("status")
        val told = setOf("name", "animal", "drunk_ml", "target_ml", "streak", "last_drink_at", "day_ends_at")
        assertEquals(told, status.keys().asSequence().toSet())
        assertEquals("Ana", status.getString("name"))
        val sent = setOf("status", "couple", "since", "merge", "plots")
        assertEquals(sent, calls.single().second!!.keys().asSequence().toSet())
    }

    @Test
    fun `only a partner's server learns how to wake the phone`() = runBlocking {
        pushAddress = "fid"
        store.update { it.copy(name = "Ana", token = "t") }
        answer = { _, _ -> reply(couple = null) }
        sync.sync()
        assertFalse(calls.last().second!!.has("push_token"))
        pair()
        answer = { _, _ -> reply() }
        sync.sync()
        assertEquals("fid", calls.last().second!!.getString("push_token"))
    }

    @Test
    fun `a change made while sending is kept and sent next`() = runBlocking {
        pair()
        garden.change("2027-01", 3, Plot("2027-01", 3, "IRIS", 1))
        answer = { _, _ ->
            garden.change("2027-01", 3, Plot("2027-01", 3, "OLIVE_TREE", 1))
            reply(plots = listOf(plot(3, "IRIS", true)))
        }
        sync.sync()
        assertEquals("OLIVE_TREE", garden.plots().first().single().item)
        assertEquals(1, garden.changes().first().size)
    }

    @Test
    fun `removals travel both ways`() = runBlocking {
        pair()
        garden.save(Plot("2027-01", 1, "IRIS", 1))
        garden.change("2027-01", 2, null)
        answer = { _, _ -> reply(rev = 6, plots = listOf(plot(1, null, false))) }
        sync.sync()
        val sent = calls.single().second!!
        assertEquals(5, sent.getInt("since"))
        assertTrue(sent.getJSONArray("plots").getJSONObject(0).isNull("item"))
        assertTrue(garden.plots().first().isEmpty())
        assertEquals(6L, store.couple.first().rev)
    }

    @Test
    fun `a new nickname reaches the partner and keeps the pairing`() = runBlocking {
        pair()
        sync.rename("Nana")
        answer = { _, _ -> reply() }
        sync.sync()
        assertEquals("Nana", calls.single().second!!.getJSONObject("status").getString("name"))
        assertEquals(7L, store.couple.first().id)
        assertEquals("Nana", store.couple.first().name)
    }

    @Test
    fun `without internet changes wait`() = runBlocking {
        pair()
        garden.change("2027-01", 3, Plot("2027-01", 3, "IRIS", 1))
        answer = { _, _ -> throw IOException("no route") }
        assertEquals(CoupleResult.OFFLINE, sync.sync())
        assertEquals(1, garden.changes().first().size)
        assertTrue(store.couple.first().paired)
    }

    @Test
    fun `a broken answer changes nothing`() = runBlocking {
        pair()
        val before = store.couple.first()
        val ages = ownDay.toJson().put("name", "Ben").put("day_ends_at", Long.MAX_VALUE)
        listOf(JSONObject(), reply().put("plots", "none"), reply().put("partner", ages)).forEach { broken ->
            answer = { _, _ -> broken }
            sync.sync()
            assertNull(store.couple.first().partner)
        }
        assertEquals(before.token, store.couple.first().token)
    }

    @Test
    fun `a big garden goes out in parts`() = runBlocking {
        pair()
        (1..12).forEach { month ->
            repeat(91) { garden.save(Plot("2027-%02d".format(month), it, "DAISY", 1)) }
        }
        garden.markAll()
        answer = { _, _ -> reply() }
        sync.sync()
        assertEquals(listOf(500, 500, 92), calls.map { it.second!!.getJSONArray("plots").length() })
        assertTrue(garden.changes().first().isEmpty())
    }

    private val own = Plot("2027-01", 1, "DAISY", 1)

    private suspend fun plantTogether() {
        garden.save(own)
        garden.save(Plot("2027-01", 2, "PINE", 1, mine = false))
        garden.save(Plot("2026-12", 3, "BENCH", 1, mine = false))
    }

    @Test
    fun `when the partner leaves only their plants go`() = runBlocking {
        pair()
        plantTogether()
        answer = { _, _ -> reply(couple = null) }
        sync.sync()
        assertEquals(Couple(name = "Ana", token = "t"), store.couple.first())
        assertEquals(listOf(own), garden.plots().first())
    }

    @Test
    fun `leaving removes the partner's plants too`() = runBlocking {
        pair()
        plantTogether()
        assertEquals(CoupleResult.DONE, sync.leave())
        assertEquals(listOf(own), garden.plots().first())
    }

    @Test
    fun `a phone the server forgot starts over`() = runBlocking {
        pair()
        plantTogether()
        answer = { _, _ -> throw Refusal(401, 0) }
        assertEquals(CoupleResult.FAILED, sync.sync())
        assertEquals(Couple(name = "Ana"), store.couple.first())
        assertEquals(listOf(own), garden.plots().first())
    }

    @Test
    fun `a new partner is not told about plants of the last one`() = runBlocking {
        pair()
        plantTogether()
        answer = { _, _ -> reply(couple = 8) }
        sync.sync()
        val sent = calls.last().second!!.getJSONArray("plots")
        assertEquals(1, sent.length())
        assertEquals(1, sent.getJSONObject(0).getInt("cell"))
    }

    @Test
    fun `a poke rings once and an old one not at all`() = runBlocking {
        pair()
        val ben = ownDay.copy(name = "Ben")
        answer = { _, _ -> reply(partner = ben, pokedAt = now.epochSecond - 60) }
        repeat(2) { sync.sync() }
        assertEquals(listOf<String?>("Ben"), pokes)
        assertEquals(ben, partners.last())
        store.update { it.copy(pokedAt = null) }
        answer = { _, _ -> reply(partner = ben, pokedAt = now.epochSecond - 3 * 60 * 60) }
        sync.sync()
        assertEquals(1, pokes.size)
    }

    @Test
    fun `a refused poke says when the next one is possible`() = runBlocking {
        pair()
        answer = { _, _ -> throw Refusal(429, 90) }
        assertEquals(CoupleResult.DONE, sync.poke())
        assertEquals(now.plusSeconds(90), store.couple.first().pokeReadyAt)
    }

    @Test
    fun `leaving keeps the pairing when the server cannot hear it`() = runBlocking {
        pair()
        answer = { _, _ -> throw IOException("no route") }
        assertEquals(CoupleResult.OFFLINE, sync.leave())
        assertTrue(store.couple.first().paired)
        answer = { _, _ -> JSONObject() }
        assertEquals(CoupleResult.DONE, sync.leave())
        assertEquals(Couple(name = "Ana"), store.couple.first())
    }
}
