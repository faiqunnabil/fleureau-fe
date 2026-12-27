package io.github.faiqunnabil.fleureau.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.backup.Backup
import java.time.ZoneId

@Composable
fun BackupPanel(
    task: BackupTask,
    onSave: () -> Unit,
    onOpen: () -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Panel(modifier) {
        Title(R.string.backup_title)
        Hint(R.string.backup_hint)
        WideButton(R.string.backup_save, enabled = !task.busy, onClick = onSave)
        WideButton(R.string.backup_restore, enabled = !task.busy, onClick = onOpen)
        task.notice?.let {
            Text(stringResource(it.text), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Hint(R.string.backup_private)
    }
    task.found?.let { RestoreDialog(it, onRestore, onDismiss) }
}

@Composable
private fun RestoreDialog(backup: Backup, onRestore: () -> Unit, onDismiss: () -> Unit) {
    val records = backup.records
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_ask)) },
        text = {
            Text(
                stringResource(
                    R.string.backup_content,
                    dateFormat.format(backup.savedAt.atZone(ZoneId.systemDefault())),
                    records.drinks.size,
                    records.plots.size,
                    records.flares.size
                )
            )
        },
        confirmButton = { TextButton(onClick = onRestore) { Text(stringResource(R.string.backup_replace)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.time_cancel)) } }
    )
}
