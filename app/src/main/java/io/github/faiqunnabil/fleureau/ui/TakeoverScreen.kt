package io.github.faiqunnabil.fleureau.ui

import android.content.res.Resources
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Pose
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import io.github.faiqunnabil.fleureau.reminder.ReminderEngine
import io.github.faiqunnabil.fleureau.reminder.ReminderSchedule
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

internal val clockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH.mm")
private val FAREWELL = 1.8.seconds
private val SCREEN_ON = 30.seconds

/**
 * The animal that will not move until you drink.
 *
 * [onAnswer] fires at most once, on the tap. [onDone] fires after the goodbye message.
 * An answer while [isTrial] promises nothing, since nothing is stored.
 */
@Composable
fun TakeoverScreen(
    settings: ReminderSettings,
    onAnswer: (ReminderAction) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    isTrial: () -> Boolean = { false },
    now: () -> ZonedDateTime = ZonedDateTime::now
) {
    var time by remember { mutableStateOf(now()) }
    var answer by remember { mutableStateOf<ReminderAction?>(null) }
    var goodbye by remember { mutableStateOf("") }
    val resources = LocalResources.current
    val currentOnDone by rememberUpdatedState(onDone)
    val currentNow by rememberUpdatedState(now)

    LaunchedEffect(Unit) {
        while (true) {
            time = currentNow()
            delay(1.seconds)
        }
    }
    LaunchedEffect(answer) {
        if (answer != null) {
            delay(FAREWELL)
            currentOnDone()
        }
    }
    KeepScreenOn()

    val choose = { action: ReminderAction ->
        if (answer == null) {
            goodbye = resources.goodbye(action, isTrial(), settings, now())
            answer = action
            onAnswer(action)
        }
    }
    val plea = remember { resources.plea(now().hour) }
    val message = if (answer == null) plea else goodbye

    val dayTime = DayTime.of(time.toLocalTime())
    val header = @Composable {
        Header(time.toLocalTime(), dayTime, answer == null, { choose(ReminderAction.CLOSE) })
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    Sky(dayTime)
                    Column {
                        header()
                        Spacer(Modifier.weight(1f))
                        Lounger(settings.animal, answer, dayTime, Modifier.fillMaxWidth().weight(4f, fill = false))
                    }
                }
                Answers(settings.portionMl, message, answer, choose, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    Sky(dayTime)
                    header()
                }
                Box {
                    Answers(settings.portionMl, message, answer, choose, Modifier.fillMaxWidth())
                    Lounger(
                        settings.animal,
                        answer,
                        dayTime,
                        Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxWidth()
                            .offset(y = (-206).dp)
                    )
                }
            }
        }
    }
}

/** Keeps the hills at the bottom, behind the animal, whatever the shape of the screen. */
@Composable
private fun Sky(dayTime: DayTime) {
    Image(
        painterResource(dayTime.sky),
        null,
        Modifier.fillMaxSize(),
        alignment = Alignment.BottomCenter,
        contentScale = ContentScale.Crop
    )
}

private fun Resources.goodbye(
    action: ReminderAction,
    trial: Boolean,
    settings: ReminderSettings,
    now: ZonedDateTime
): String {
    if (trial) return getString(R.string.takeover_tried)
    return when (action) {
        ReminderAction.DRANK -> getString(R.string.takeover_drank)

        ReminderAction.CLOSE -> getString(R.string.takeover_closed)

        ReminderAction.SNOOZE -> ReminderEngine(settings, now.zone).snoozedUntil(now.toInstant())
            ?.let { getString(R.string.takeover_snoozed, clockFormat.format(it.atZone(now.zone))) }
            ?: if (settings.fasting) {
                getString(R.string.takeover_snoozed, clockFormat.format(ReminderSchedule(settings).nextSlot(now)))
            } else {
                getString(R.string.takeover_bedtime)
            }
    }
}

/** What the animal says. It changes, because a sentence seen every hour is no longer read. */
private fun Resources.plea(hour: Int): String {
    val timely = when (hour) {
        in 3..9 -> R.array.takeover_morning
        in 10..14 -> R.array.takeover_day
        in 15..17 -> R.array.takeover_afternoon
        else -> R.array.takeover_evening
    }
    return (getStringArray(R.array.takeover_any) + getStringArray(timely)).random()
}

@Composable
private fun Header(time: LocalTime, dayTime: DayTime, closable: Boolean, onClose: () -> Unit) {
    val ink = if (dayTime == DayTime.NIGHT) Color.White else Thread.Navy
    Row(
        Modifier.safeDrawingPadding().fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(clockFormat.format(time), style = MaterialTheme.typography.displayLarge, color = ink)
        IconButton(onClick = onClose, enabled = closable) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.takeover_close), tint = ink)
        }
    }
}

@Composable
private fun Lounger(animal: Animal, answer: ReminderAction?, dayTime: DayTime, modifier: Modifier = Modifier) {
    Crossfade(answer == ReminderAction.DRANK, modifier, label = "animal mood") { happy ->
        AnimalImage(
            animal,
            if (happy) Pose.LOUNGING_HAPPY else Pose.LOUNGING,
            stringResource(R.string.takeover_animal),
            Modifier.fillMaxWidth(),
            colorFilter = ColorFilter.lighting(dayTime.petLight, Color.Black)
        )
    }
}

@Composable
private fun Answers(
    portionMl: Int,
    message: String,
    answer: ReminderAction?,
    onChoose: (ReminderAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .background(Thread.Navy)
            .verticalScroll(rememberScrollState())
            .safeDrawingPadding()
            .padding(start = 24.dp, end = 24.dp, top = 72.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            message,
            Modifier.heightIn(min = 76.dp).semantics { liveRegion = LiveRegionMode.Polite },
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium
        )
        Button(
            onClick = { onChoose(ReminderAction.DRANK) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(top = 8.dp),
            enabled = answer == null,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = Thread.Lavender,
                contentColor = Thread.Navy,
                disabledContainerColor = Thread.SoftNavy,
                disabledContentColor = Color.White
            )
        ) {
            Text(stringResource(R.string.action_drank, portionMl))
        }
        TextButton(
            onClick = { onChoose(ReminderAction.SNOOZE) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = answer == null,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.textButtonColors(
                contentColor = Color.White,
                disabledContentColor = Thread.Lavender
            )
        ) {
            Text(stringResource(R.string.takeover_snooze))
        }
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    LaunchedEffect(view) {
        view.keepScreenOn = true
        delay(SCREEN_ON)
        view.keepScreenOn = false
    }
    DisposableEffect(view) {
        onDispose { view.keepScreenOn = false }
    }
}
