package io.github.faiqunnabil.fleureau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.Today
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Pose
import io.github.faiqunnabil.fleureau.data.Drink
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private const val SCENE_WIDTH = 360f
private const val SCENE_HEIGHT = 268f
private const val AMOUNT_STEP = 50
private val AMOUNTS = 50..1_000

internal fun litres(ml: Int): String =
    DecimalFormat("0.##", DecimalFormatSymbols(Locale.forLanguageTag("id"))).format(ml / 1000.0)

@Composable
fun HomeScreen(
    today: Today,
    permissionsMissing: Boolean,
    onLog: (Int) -> Unit,
    onRemove: (Drink) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAnimals: () -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().linen().verticalScroll(rememberScrollState()).safeDrawingPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_title),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.home_settings))
                }
            }
            Scene(today.settings.animal, today.settings.partnerAnimal, onOpenAnimals)
            Progress(today)
            if (permissionsMissing) SetupBanner(onOpenSetup)
            LogButtons(today.settings.portionMl, onLog)
            NextReminder(today)
            DrinkList(today.drinks, onRemove)
        }
    }
}

@Composable
private fun Scene(mine: Animal, partner: Animal, onOpenAnimals: () -> Unit) {
    val description = stringResource(R.string.home_scene)
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(SCENE_WIDTH / SCENE_HEIGHT).clip(MaterialTheme.shapes.large)
            .clickable(onClickLabel = stringResource(R.string.home_change_animals), onClick = onOpenAnimals)
            .semantics { contentDescription = description }
    ) {
        val unit = maxWidth / SCENE_WIDTH
        Image(painterResource(R.drawable.home_back), null, Modifier.fillMaxSize())
        listOf(mine to 20, partner to 172).forEach { (animal, left) ->
            AnimalImage(animal, Pose.SITTING, null, Modifier.offset(unit * left, unit * 68).width(unit * 168))
        }
        Image(painterResource(R.drawable.home_front), null, Modifier.fillMaxSize())
    }
}

@Composable
private fun Progress(today: Today) {
    val target = today.settings.dailyTargetMl
    Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.litres, litres(today.totalMl)),
                Modifier.alignByBaseline().semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.displayMedium
            )
            Text(
                stringResource(R.string.home_target, litres(target)),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.bodyLarge
            )
        }
        LinearProgressIndicator(
            progress = { today.progress },
            modifier = Modifier.fillMaxWidth().heightIn(min = 10.dp),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = Thread.Seam,
            drawStopIndicator = {}
        )
        if (today.totalMl >= target) {
            Text(
                stringResource(R.string.home_target_reached),
                color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun LogButtons(portionMl: Int, onLog: (Int) -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onLog(portionMl) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(stringResource(R.string.home_log, portionMl))
        }
        OutlinedButton(
            onClick = { asking = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(stringResource(R.string.home_log_other))
        }
    }
    if (asking) {
        AmountDialog(
            onDismiss = { asking = false },
            onSave = {
                asking = false
                onLog(it)
            }
        )
    }
}

@Composable
private fun AmountDialog(onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var amount by rememberSaveable { mutableIntStateOf(200) }
    val title = stringResource(R.string.amount_title)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(stringResource(R.string.millilitres, amount), style = MaterialTheme.typography.headlineMedium)
                StepSlider(title, amount, AMOUNTS, AMOUNT_STEP, onChange = { amount = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(amount) }) { Text(stringResource(R.string.amount_save, amount)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.time_cancel)) }
        }
    )
}

@Composable
private fun NextReminder(today: Today) {
    val next = today.nextAt
    Panel {
        if (today.settings.enabled && next != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Hint(R.string.reminder_next)
                    Text(
                        clockFormat.format(next.atZone(ZoneId.systemDefault())),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                Text(
                    stringResource(R.string.millilitres, today.settings.portionMl),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            Text(stringResource(R.string.reminder_off), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun DrinkList(drinks: List<Drink>, onRemove: (Drink) -> Unit) {
    Panel {
        Title(R.string.home_drinks)
        if (drinks.isEmpty()) Hint(R.string.home_drinks_empty)
        drinks.forEach { drink ->
            val time = clockFormat.format(Instant.ofEpochMilli(drink.at).atZone(ZoneId.systemDefault()))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(time, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.millilitres, drink.ml), style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { onRemove(drink) }) {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        stringResource(R.string.home_delete, time, drink.ml),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
