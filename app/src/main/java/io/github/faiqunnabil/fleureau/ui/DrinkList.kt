package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.data.Drink
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

private const val LATEST = 3
private const val UNDO_MS = 8_000L

private data class Removal(val drink: Drink, val at: Long)

private val Drink.time: ZonedDateTime get() = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())

private val Drink.partOfDay: Int
    get() = if (time.hour < 5) R.string.time_early else DayTime.of(time.toLocalTime()).label

/** Today's [drinks], latest first. A long day starts folded. A removed drink keeps its line until it is too late to undo. */
@Composable
internal fun DrinkList(drinks: List<Drink>, onRemove: (Drink) -> Unit, onRestore: (Drink) -> Unit) {
    var unfolded by rememberSaveable { mutableStateOf(false) }
    var removal by remember { mutableStateOf<Removal?>(null) }
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(removal) {
        delay(accessibility?.calculateRecommendedTimeoutMillis(UNDO_MS, containsControls = true) ?: UNDO_MS)
        removal = null
    }
    // Undoing after another drink could go past what is healthy for an hour.
    val removed = removal?.takeIf { gone -> drinks.none { it.at > gone.at } }?.drink
    val lines = (drinks + listOfNotNull(removed)).distinctBy { it.id }.sortedByDescending { it.at }
    val kept = lines.filter { it.id != removed?.id }

    val line = @Composable { drink: Drink ->
        if (drink.id == removed?.id) {
            RemovedLine(drink) {
                removal?.let {
                    removal = null
                    onRestore(it.drink)
                }
            }
        } else {
            DrinkLine(drink) {
                removal = Removal(drink, System.currentTimeMillis())
                onRemove(drink)
            }
        }
    }
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Title(R.string.home_drinks, Modifier.weight(1f).alignByBaseline())
            if (kept.isNotEmpty()) {
                SmallText(
                    stringResource(R.string.home_drinks_count, kept.size),
                    Modifier.alignByBaseline()
                )
            }
        }
        if (lines.isEmpty()) Hint(R.string.home_drinks_empty)
        val long = lines.size > LATEST + 1
        if (long && unfolded) {
            lines.groupBy { it.partOfDay }.forEach { (part, group) ->
                PartHeader(part, group.filter { it in kept }.sumOf { it.ml })
                Column(Modifier.padding(start = 12.dp)) { group.forEach { line(it) } }
            }
        } else {
            (if (long) lines.take(LATEST) else lines).forEach { line(it) }
        }
        if (long) {
            TextButton(onClick = { unfolded = !unfolded }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(
                    if (unfolded) {
                        stringResource(R.string.home_drinks_fold)
                    } else {
                        stringResource(R.string.home_drinks_all, kept.size)
                    }
                )
            }
        }
    }
}

/** A band, so that a total is never mistaken for one more drink. */
@Composable
private fun PartHeader(@StringRes part: Int, totalMl: Int) {
    Surface(shape = MaterialTheme.shapes.small, color = Thread.PaleLavender) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
            Title(part, Modifier.weight(1f).alignByBaseline())
            Text(
                stringResource(R.string.home_part_total, totalMl),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun SmallText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
}

@Composable
private fun DrinkLine(drink: Drink, onRemove: () -> Unit) {
    val time = clockFormat.format(drink.time)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(time, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.millilitres, drink.ml), style = MaterialTheme.typography.bodyLarge)
        IconButton(onClick = onRemove) {
            Icon(
                painterResource(R.drawable.ic_close),
                stringResource(R.string.home_delete, time, drink.ml),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RemovedLine(drink: Drink, onUndo: () -> Unit) {
    Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallText(
            stringResource(R.string.home_deleted, clockFormat.format(drink.time)),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
        )
        TextButton(onClick = onUndo) { Text(stringResource(R.string.garden_undo)) }
    }
}
