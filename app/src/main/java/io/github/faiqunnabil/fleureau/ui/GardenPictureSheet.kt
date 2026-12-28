package io.github.faiqunnabil.fleureau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shows the picture of [card] before it is saved. Starts at the time of day it is now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GardenPictureSheet(card: GardenCard, onSave: (DayTime) -> Unit, onDismiss: () -> Unit) {
    var dayTime by rememberSaveable { mutableStateOf(DayTime.of(LocalTime.now())) }
    val context = LocalContext.current
    val preview by produceState<ImageBitmap?>(null, card, dayTime) {
        value = withContext(Dispatchers.Default) { card.paint(context, dayTime).asImageBitmap() }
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
            Button(
                onClick = { onSave(dayTime) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(stringResource(R.string.garden_picture_save))
            }
        }
    }
}

private val DayTime.label: Int
    get() = when (this) {
        DayTime.MORNING -> R.string.time_morning
        DayTime.DAY -> R.string.time_day
        DayTime.AFTERNOON -> R.string.time_afternoon
        DayTime.NIGHT -> R.string.time_night
    }
