package io.github.faiqunnabil.fleureau.platform

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The user's own reminder sound, copied so that it still plays when the original is gone. */
class OwnTone(private val context: Context) {
    val file = File(context.filesDir, "own_tone")

    class TooBig : IOException("The sound is bigger than $MAX_BYTES bytes")

    /** Replaces the sound only when the new one can be played. Returns its name. */
    @Throws(IOException::class)
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val copy = File.createTempFile("tone", null, context.filesDir)
        try {
            copyTo(copy, uri)
            check(copy)
            val name = nameOf(uri)
            if (!copy.renameTo(file)) throw IOException("The sound could not be stored")
            name
        } catch (closed: SecurityException) {
            throw IOException(closed)
        } finally {
            copy.delete()
        }
    }

    private fun copyTo(copy: File, uri: Uri) {
        val source = context.contentResolver.openInputStream(uri) ?: throw IOException("Nothing to read at $uri")
        source.use { input ->
            copy.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var size = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    size += read
                    if (size > MAX_BYTES) throw TooBig()
                    output.write(buffer, 0, read)
                }
            }
        }
    }

    private fun check(copy: File) {
        val player = MediaPlayer()
        try {
            player.setDataSource(copy.path)
            player.prepare()
            if (player.duration <= 0 || player.trackInfo.none { it.trackType == AUDIO }) throw IOException("No sound")
        } catch (broken: IllegalStateException) {
            throw IOException(broken)
        } finally {
            player.release()
        }
    }

    private fun nameOf(uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: uri.lastPathSegment.orEmpty()

    private companion object {
        const val MAX_BYTES = 10 * 1024 * 1024
        const val AUDIO = MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO
    }
}
