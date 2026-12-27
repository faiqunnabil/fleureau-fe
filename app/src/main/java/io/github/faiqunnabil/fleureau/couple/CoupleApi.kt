package io.github.faiqunnabil.fleureau.couple

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.json.JSONObject

private const val CONNECT_TIMEOUT_MS = 10_000
private const val READ_TIMEOUT_MS = 15_000

/** The server answered, but not with what was asked for. */
class Refusal(val status: Int, val waitSeconds: Long) : IOException("Server answered $status")

fun interface CoupleApi {
    /** Throws [Refusal], or another [IOException] when the server cannot be reached. */
    suspend fun call(method: String, path: String, token: String?, body: JSONObject?): JSONObject
}

class HttpCoupleApi(private val baseUrl: String) : CoupleApi {
    override suspend fun call(method: String, path: String, token: String?, body: JSONObject?): JSONObject =
        runInterruptible(Dispatchers.IO) {
            val connection = URL("$baseUrl/v1/$path").openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.instanceFollowRedirects = false
                token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
                body?.let {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { stream -> stream.write(it.toString().toByteArray()) }
                }
                val status = connection.responseCode
                val stream = if (status < HttpURLConnection.HTTP_BAD_REQUEST) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val answer = parse(stream?.use { it.readBytes().decodeToString() }.orEmpty())
                if (status !in 200..299) throw Refusal(status, answer.optLong("wait_seconds"))
                answer
            } finally {
                connection.disconnect()
            }
        }

    private fun parse(text: String) = try {
        JSONObject(text.ifEmpty { "{}" })
    } catch (_: org.json.JSONException) {
        JSONObject()
    }
}
