package io.github.faiqunnabil.fleureau.ui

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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.reminder.ReminderAction
import io.github.faiqunnabil.fleureau.reminder.ReminderEngine
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

internal val clockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH.mm")
private val FAREWELL = 1.8.seconds
private val SCREEN_ON = 30.seconds

/**
 * The cat that will not move until you drink.
 *
 * [onAnswer] fires at most once, on the tap. [onDone] fires after the goodbye message.
 */
@Composable
fun TakeoverScreen(
    onAnswer: (ReminderAction) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    now: () -> LocalTime = LocalTime::now
) {
    var time by remember { mutableStateOf(now()) }
    var answer by remember { mutableStateOf<ReminderAction?>(null) }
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
            answer = action
            onAnswer(action)
        }
    }
    val message = when (answer) {
        null -> stringResource(R.string.takeover_ask)

        ReminderAction.DRANK -> stringResource(R.string.takeover_drank)

        ReminderAction.CLOSE -> stringResource(R.string.takeover_closed)

        ReminderAction.SNOOZE -> stringResource(
            R.string.takeover_snoozed,
            clockFormat.format(time.plus(ReminderEngine.RING_GAP))
        )
    }

    BoxWithConstraints(modifier.fillMaxSize().linen()) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Header(time, answer == null, { choose(ReminderAction.CLOSE) }, Modifier.safeDrawingPadding())
                    Spacer(Modifier.weight(1f))
                    Cat(answer, Modifier.fillMaxWidth().weight(4f, fill = false))
                }
                Answers(message, answer, choose, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f)) {
                    Header(time, answer == null, { choose(ReminderAction.CLOSE) }, Modifier.safeDrawingPadding())
                }
                Box {
                    Answers(message, answer, choose, Modifier.fillMaxWidth().padding(top = 56.dp))
                    Cat(
                        answer,
                        Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxWidth()
                            .offset(y = (-150).dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(time: LocalTime, closable: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(clockFormat.format(time), style = MaterialTheme.typography.displayLarge, color = Thread.Navy)
        IconButton(onClick = onClose, enabled = closable) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.takeover_close), tint = Thread.Navy)
        }
    }
}

@Composable
private fun Cat(answer: ReminderAction?, modifier: Modifier = Modifier) {
    Crossfade(answer == ReminderAction.DRANK, modifier, label = "cat mood") { happy ->
        Image(
            painterResource(if (happy) R.drawable.cat_lounging_happy else R.drawable.cat_lounging),
            stringResource(R.string.takeover_cat),
            Modifier.fillMaxWidth(),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun Answers(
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
            Text(stringResource(R.string.action_drank))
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
