package io.github.faiqunnabil.fleureau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.weather.Sky
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shows the picture of [card] before it is saved. Starts at the time of day and with the weather there is [now]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GardenPictureSheet(card: GardenCard, now: Sky, onSave: (DayTime, Sky) -> Unit, onDismiss: () -> Unit) {
    var dayTime by rememberSaveable { mutableStateOf(DayTime.of(LocalTime.now())) }
    var chosen by rememberSaveable { mutableStateOf(now) }
    val skies = if (dayTime == DayTime.NIGHT) Sky.entries - Sky.HOT else Sky.entries
    val sky = chosen.takeIf { it in skies } ?: Sky.CLEAR
    val context = LocalContext.current
    val preview by produceState<ImageBitmap?>(null, card, dayTime, sky) {
        value = withContext(Dispatchers.Default) { card.paint(context, dayTime, sky).asImageBitmap() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = Thread.Linen
    ) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Title(R.string.garden_picture_time)
            Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(400.dp)) {
                preview?.let { Image(it, null, Modifier.fillMaxSize()) }
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                DayTime.entries.forEachIndexed { index, time ->
                    SegmentedButton(
                        selected = time == dayTime,
                        onClick = { dayTime = time },
                        shape = SegmentedButtonDefaults.itemShape(
                            index,
                            DayTime.entries.size,
                            MaterialTheme.shapes.medium
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = SegmentedButtonDefaults.colors(
                            activeBorderColor = Thread.Seam,
                            inactiveBorderColor = Thread.Seam
                        ),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        icon = {}
                    ) {
                        Text(stringResource(time.label), maxLines = 1)
                    }
                }
            }
            SkyBar(sky, skies) { chosen = it }
            Button(
                onClick = { onSave(dayTime, sky) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(stringResource(R.string.garden_picture_save))
            }
        }
    }
}

/** Goes round, because there are too many kinds of weather to show them side by side. */
@Composable
private fun SkyBar(sky: Sky, skies: List<Sky>, onShow: (Sky) -> Unit) {
    val index = skies.indexOf(sky)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepButton(R.drawable.ic_back, R.string.garden_weather_previous, true) {
            onShow(skies[(index + skies.size - 1) % skies.size])
        }
        Text(
            stringResource(R.string.garden_picture_weather, stringResource(sky.label)),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge
        )
        StepButton(R.drawable.ic_next, R.string.garden_weather_next, true) { onShow(skies[(index + 1) % skies.size]) }
    }
}

internal val DayTime.label: Int
    get() = when (this) {
        DayTime.MORNING -> R.string.time_morning
        DayTime.DAY -> R.string.time_day
        DayTime.AFTERNOON -> R.string.time_afternoon
        DayTime.NIGHT -> R.string.time_night
    }
