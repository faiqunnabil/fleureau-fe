package io.github.faiqunnabil.fleureau.backup

import android.content.ContentResolver
import android.net.Uri
import io.github.faiqunnabil.fleureau.data.RecordsDao
import io.github.faiqunnabil.fleureau.data.ReminderStore
import io.github.faiqunnabil.fleureau.reminder.ReminderCoordinator
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Writes everything on this phone to a file the user picks, and takes it back. */
class Backups(
    private val files: ContentResolver,
    private val records: RecordsDao,
    private val store: ReminderStore,
    private val coordinator: ReminderCoordinator
) {
    suspend fun save(file: Uri) = withContext(Dispatchers.IO) {
        val backup = Backup(Instant.now(), store.settings.first(), records.read())
        val output = files.openOutputStream(file, "wt") ?: throw IOException("No access to the file")
        output.use { it.write(backup.toJson().toByteArray()) }
    }

    suspend fun open(file: Uri): Backup = withContext(Dispatchers.IO) {
        val input = files.openInputStream(file) ?: throw IOException("No access to the file")
        Backup.of(input.use { it.readAtMost(MAX_BYTES) }.decodeToString())
    }

    suspend fun restore(backup: Backup) {
        records.replace(backup.records)
        coordinator.updateSettings { backup.settings }
    }

    private companion object {
        const val MAX_BYTES = 20_000_000
    }
}

private fun InputStream.readAtMost(limit: Int): ByteArray {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < 0) return bytes.toByteArray()
        bytes.write(buffer, 0, count)
        if (bytes.size() > limit) throw IOException("Too large for a backup")
    }
}
