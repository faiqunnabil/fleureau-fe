package io.github.faiqunnabil.fleureau.data

import java.io.IOException
import java.io.Reader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

private const val TIMEOUT_MS = 15_000

/** Reads a public address. Throws an [IOException] when there is no answer of at most [maxChars]. */
internal suspend fun download(url: String, maxChars: Int): String = runInterruptible(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "Fleureau")
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            throw IOException("${connection.url.host} answered ${connection.responseCode}")
        }
        connection.inputStream.reader().use { it.readAtMost(maxChars) }
    } finally {
        connection.disconnect()
    }
}

/** Refuses a longer answer instead of filling the memory with it. */
internal fun Reader.readAtMost(limit: Int): String {
    val text = StringBuilder()
    val buffer = CharArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < 0) return text.toString()
        text.appendRange(buffer, 0, count)
        if (text.length > limit) throw IOException("The answer is too long")
    }
}
