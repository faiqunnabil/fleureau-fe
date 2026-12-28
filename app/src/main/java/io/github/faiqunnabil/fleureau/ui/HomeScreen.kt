package io.github.faiqunnabil.fleureau.ui

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.Today
import io.github.faiqunnabil.fleureau.animal.Pose
import io.github.faiqunnabil.fleureau.couple.Couple
import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.fasting.FastingOffer
import io.github.faiqunnabil.fleureau.reminder.Allowance
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import io.github.faiqunnabil.fleureau.weather.Sky
import io.github.faiqunnabil.fleureau.weather.Weather
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.delay

private const val SCENE_WIDTH = 360f
private const val SCENE_HEIGHT = 268f
private const val AMOUNT_STEP = 50
private const val USUAL_AMOUNT = 200

internal fun litres(ml: Int): String =
    DecimalFormat("0.##", DecimalFormatSymbols(Locale.forLanguageTag("id"))).format(ml / 1000.0)

@Composable
fun HomeScreen(
    today: Today,
    pets: List<Pet>,
    couple: Couple?,
    showInvite: Boolean,
    permissionsMissing: Boolean,
    onLog: (Int) -> Unit,
    onLogPortion: () -> Unit,
    onRemove: (Drink) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAnimals: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenCouple: () -> Unit,
    onHideInvite: () -> Unit,
    onHush: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    fastingOffer: FastingOffer? = null,
    onAnswerOffer: (Boolean) -> Unit = {},
    weather: Weather? = null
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
                OutlinedButton(onClick = onOpenAnimals) { Text(stringResource(R.string.home_change_animals)) }
                IconButton(onClick = onOpenSettings) {
                    Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.home_settings))
                }
            }
            Scene(pets, weather?.look ?: Sky.CLEAR, onOpenAnimals)
            val city = today.settings.weatherCity
            if (weather != null && city != null) WeatherLine(city.name, weather, today.settings.fasting)
            Progress(today)
            if (couple?.paired == true) PartnerLine(couple.partner, onOpenCouple)
            if (permissionsMissing) SetupBanner(onOpenSetup)
            LogButtons(today, onLog, onLogPortion)
            fastingOffer?.let { FastingCard(it, onAnswerOffer) }
            if (showInvite) InviteCard(onOpenCouple, onHideInvite)
            NextReminder(today, onHush)
            DrinkList(today.drinks, onRemove)
        }
    }
}

@Composable
private fun Scene(pets: List<Pet>, sky: Sky, onOpenAnimals: () -> Unit) {
    val names = pets.mapNotNull { it.name }
    val dayTime by currentDayTime()
    val description = if (names.size == 2) {
        stringResource(R.string.home_scene_together, names[0], names[1])
    } else {
        stringResource(R.string.home_scene)
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(SCENE_WIDTH / SCENE_HEIGHT).clip(MaterialTheme.shapes.large)
            .clickable(onClickLabel = stringResource(R.string.home_change_animals), onClick = onOpenAnimals)
            .clearAndSetSemantics { contentDescription = description }
    ) {
        val unit = maxWidth / SCENE_WIDTH
        val places = if (pets.size == 1) listOf(96) else listOf(20, 172)
        Image(painterResource(dayTime.homeBack), null, Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize().drawnOnce()) {
            drawIntoCanvas { it.nativeCanvas.drawSky(sky, dayTime, size.width) }
        }
        pets.zip(places).forEach { (pet, left) ->
            AnimalImage(
                pet.animal,
                Pose.SITTING,
                null,
                Modifier.offset(unit * left, unit * 68).width(unit * 168),
                colorFilter = ColorFilter.lighting(dayTime.petLight, Color.Black)
            )
            pet.name?.let {
                Box(
                    Modifier.offset(x = unit * left).size(unit * 168, unit * 80),
                    contentAlignment = Alignment.BottomCenter
                ) { NameTag(it) }
            }
        }
        Image(
            painterResource(R.drawable.home_front),
            null,
            Modifier.fillMaxSize(),
            colorFilter = ColorFilter.lighting(dayTime.light, Color.Black)
        )
        Canvas(Modifier.fillMaxSize().drawnOnce()) {
            drawIntoCanvas { it.nativeCanvas.drawAir(sky, dayTime, size.width, size.height) }
        }
        if (sky.falls) Rain(sky, Modifier.fillMaxSize())
    }
}

@Composable
private fun NameTag(name: String) {
    Surface(Modifier.padding(horizontal = 4.dp), shape = MaterialTheme.shapes.small) {
        Text(
            name,
            Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium
        )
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
private fun LogButtons(today: Today, onLog: (Int) -> Unit, onLogPortion: () -> Unit) {
    val portionMl = today.settings.portionMl
    val allowance by produceState(Allowance.of(today.drinks, portionMl, Instant.now()), today) {
        while (true) {
            value = Allowance.of(today.drinks, portionMl, Instant.now())
            delay(1_000)
        }
    }
    val largest = allowance.maxMl / AMOUNT_STEP * AMOUNT_STEP
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onLogPortion,
            enabled = allowance.readyAt == null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(stringResource(R.string.home_log, portionMl))
        }
        allowance.refusal(LocalResources.current, portionMl)?.let {
            Text(
                it,
                Modifier.padding(horizontal = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium
            )
        }
        OutlinedButton(
            onClick = { asking = true },
            enabled = largest > AMOUNT_STEP,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(stringResource(R.string.home_log_other))
        }
    }
    if (asking && largest > AMOUNT_STEP) {
        AmountDialog(
            largest,
            onDismiss = { asking = false },
            onSave = {
                asking = false
                onLog(it)
            }
        )
    }
}

/** Why the usual portion cannot be logged now, or null when it can. */
internal fun Allowance.refusal(resources: Resources, portionMl: Int): String? {
    val ready = readyAt ?: return null
    if (ready == Instant.MAX) return resources.getString(R.string.log_enough_today)
    val time = clockFormat.format(ready.plusSeconds(59).atZone(ZoneId.systemDefault()))
    val text = if (maxMl < portionMl) R.string.log_enough_hour else R.string.log_pause
    return resources.getString(text, time)
}

@Composable
private fun AmountDialog(largest: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var chosen by rememberSaveable { mutableIntStateOf(USUAL_AMOUNT) }
    val amount = chosen.coerceAtMost(largest)
    val title = stringResource(R.string.amount_title)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(stringResource(R.string.millilitres, amount), style = MaterialTheme.typography.headlineMedium)
                StepSlider(title, amount, AMOUNT_STEP..largest, AMOUNT_STEP, onChange = { chosen = it })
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
private fun FastingCard(offer: FastingOffer, onAnswer: (Boolean) -> Unit) {
    Panel(color = Thread.PaleLavender) {
        Title(if (offer.start) R.string.offer_start else R.string.offer_end)
        Text(
            stringResource(if (offer.start) R.string.offer_start_hint else R.string.offer_end_hint),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onAnswer(true) }, shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.offer_yes))
            }
            TextButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.offer_no)) }
        }
    }
}

/** Silences the next reminders for a while, so that nobody has to remember to turn the sound back on. */
@Composable
private fun Hush(settings: ReminderSettings, onHush: (Int?) -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val until by produceState(settings.hushedUntil.takeIf { settings.isHushed(Instant.now()) }, settings) {
        while (true) {
            value = settings.hushedUntil.takeIf { settings.isHushed(Instant.now()) }
            delay(1_000)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        val end = until
        if (end == null) {
            WideButton(R.string.hush) { asking = true }
        } else {
            Text(
                stringResource(R.string.hushed_until, clockFormat.format(end.atZone(ZoneId.systemDefault()))),
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = { onHush(null) }) { Text(stringResource(R.string.hush_end)) }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.hush_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hint(R.string.hush_hint)
                    ReminderSettings.HUSH_HOURS.forEach { hours ->
                        OutlinedButton(
                            onClick = {
                                asking = false
                                onHush(hours)
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(stringResource(R.string.hush_hours, hours))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.time_cancel)) }
            }
        )
    }
}

@Composable
private fun NextReminder(today: Today, onHush: (Int?) -> Unit) {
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
            if (today.settings.sound || today.settings.vibration) Hush(today.settings, onHush)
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
