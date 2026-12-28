package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.fasting.City
import io.github.faiqunnabil.fleureau.reminder.FastingHours
import io.github.faiqunnabil.fleureau.reminder.ReminderMode
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import io.github.faiqunnabil.fleureau.reminder.Tone
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalTime
import kotlin.math.roundToInt

private const val TARGET_STEP = 100
private const val HIGH_TARGET = 3_000

private val hours = DecimalFormat("0.#", DecimalFormatSymbols(indonesian))

private val intervalLabels = mapOf(
    60 to R.string.interval_60,
    90 to R.string.interval_90,
    120 to R.string.interval_120,
    180 to R.string.interval_180,
    240 to R.string.interval_240
)

private val toneLabels = mapOf(
    Tone.WATER to R.string.tone_water,
    Tone.BELL to R.string.tone_bell,
    Tone.MUSIC_BOX to R.string.tone_music_box,
    Tone.MEOW to R.string.tone_meow,
    Tone.OWN to R.string.tone_own
)

private enum class SettingsTab(@param:StringRes val title: Int) {
    REMINDER(R.string.settings_reminder),
    TARGET(R.string.settings_target),
    OTHER(R.string.settings_other)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: ReminderSettings,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onTryNow: () -> Unit,
    onChooseTone: (Tone) -> Unit,
    onPickTone: () -> Unit,
    onOpenCouple: (() -> Unit)?,
    widgetPinned: Boolean,
    onOpenSetup: () -> Unit,
    onPinWidget: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    cityTask: CityTask = CityTask.IDLE,
    onChooseCity: (City?) -> Unit = {},
    timesOutdated: Boolean = false,
    startAtFasting: Boolean = false,
    weatherKnown: Boolean = false
) {
    Column(
        modifier.scrollingPage(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScreenBar(R.string.home_settings, onBack)
            Panel {
                SwitchRow(R.string.reminder_enabled, settings.enabled, { on -> onUpdate { it.copy(enabled = on) } })
            }
            var tab by rememberSaveable { mutableStateOf(SettingsTab.REMINDER) }
            LimitedFontScale {
                SecondaryTabRow(tab.ordinal, containerColor = Color.Transparent) {
                    SettingsTab.entries.forEach {
                        Tab(tab == it, onClick = { tab = it }, Modifier.height(48.dp)) {
                            Text(stringResource(it.title), maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            when (tab) {
                SettingsTab.REMINDER -> {
                    StylePanel(settings, onUpdate, onChooseTone, onPickTone)
                    if (!settings.fasting) QuietHoursPanel(settings, onUpdate)
                    val fastingPanel = remember { BringIntoViewRequester() }
                    if (startAtFasting) LaunchedEffect(Unit) { fastingPanel.bringIntoView() }
                    Box(Modifier.bringIntoViewRequester(fastingPanel)) {
                        FastingPanel(settings, onUpdate, cityTask, onChooseCity, timesOutdated)
                    }
                    Button(
                        onClick = onTryNow,
                        enabled = settings.enabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(stringResource(R.string.try_now))
                    }
                }

                SettingsTab.TARGET -> {
                    var target by remember(settings.dailyTargetMl) { mutableIntStateOf(settings.dailyTargetMl) }
                    val preview = settings.copy(dailyTargetMl = target).fitted()
                    TargetPanel(preview, { target = it }, { onUpdate { it.copy(dailyTargetMl = target) } })
                    if (!settings.fasting) IntervalPanel(preview, onUpdate)
                }

                SettingsTab.OTHER -> {
                    Panel {
                        SwitchRow(
                            R.string.flares_show,
                            settings.showFlares,
                            { on -> onUpdate { it.copy(showFlares = on) } },
                            R.string.flares_show_hint
                        )
                    }
                    WeatherPanel(settings, onUpdate, weatherKnown)
                    onOpenCouple?.let { WideButton(R.string.couple_open, onClick = it) }
                    WideButton(R.string.setup_open, onClick = onOpenSetup)
                    if (widgetPinned) {
                        WideButton(R.string.widget_pinned, enabled = false, onClick = onPinWidget)
                    } else {
                        WideButton(R.string.widget_pin, onClick = onPinWidget)
                        Hint(R.string.widget_pin_hint, Modifier.padding(horizontal = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetPanel(settings: ReminderSettings, onChange: (Int) -> Unit, onFinish: () -> Unit) {
    val target = settings.dailyTargetMl
    val title = stringResource(R.string.target_title)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Title(R.string.target_title, Modifier.weight(1f))
            Text(stringResource(R.string.litres, litres(target)), style = MaterialTheme.typography.headlineSmall)
        }
        StepSlider(
            title,
            target,
            ReminderSettings.TARGETS_ML,
            TARGET_STEP,
            onChange,
            onFinish
        )
        if (target > HIGH_TARGET) Hint(R.string.target_high)
        Text(
            stringResource(R.string.target_portion, settings.portionMl),
            style = MaterialTheme.typography.titleLarge
        )
        Text(stringResource(R.string.target_slots, settings.slotsPerDay), style = MaterialTheme.typography.bodyMedium)
        if (!settings.allows(settings.intervalMinutes)) Hint(R.string.target_unreachable)
    }
}

@Composable
private fun IntervalPanel(settings: ReminderSettings, onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit) {
    Panel {
        Title(R.string.reminder_interval)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ReminderSettings.INTERVALS.forEachIndexed { index, minutes ->
                val label = stringResource(intervalLabels.getValue(minutes))
                SegmentedButton(
                    selected = settings.intervalMinutes == minutes,
                    onClick = { onUpdate { it.copy(intervalMinutes = minutes) } },
                    shape = SegmentedButtonDefaults.itemShape(
                        index,
                        ReminderSettings.INTERVALS.size,
                        MaterialTheme.shapes.medium
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = label },
                    enabled = settings.allows(minutes),
                    colors = SegmentedButtonDefaults.colors(
                        activeBorderColor = Thread.Seam,
                        inactiveBorderColor = Thread.Seam,
                        disabledActiveBorderColor = Thread.Seam,
                        disabledInactiveBorderColor = Thread.Seam
                    ),
                    icon = {}
                ) {
                    Text(hours.format(minutes / 60.0), Modifier.clearAndSetSemantics {})
                }
            }
        }
        ReminderSettings.INTERVALS.firstOrNull { !settings.allows(it) }?.let { minutes ->
            Text(
                stringResource(
                    R.string.interval_blocked,
                    stringResource(intervalLabels.getValue(minutes)),
                    settings.neededPortion(minutes)
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
internal fun WideButton(@StringRes label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Text(stringResource(label))
    }
}

@Composable
internal fun SetupBanner(onOpenSetup: () -> Unit) {
    Surface(color = Thread.PaleLavender, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.setup_banner), style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = onOpenSetup, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.setup_open))
            }
        }
    }
}

@Composable
private fun StylePanel(
    settings: ReminderSettings,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onChooseTone: (Tone) -> Unit,
    onPickTone: () -> Unit
) {
    Panel {
        Title(R.string.reminder_style)
        if (!settings.enabled) Hint(R.string.style_off)
        Column(Modifier.selectableGroup()) {
            ModeRow(ReminderMode.FULL_SCREEN, R.string.mode_full, R.string.mode_full_hint, settings, onUpdate)
            ModeRow(
                ReminderMode.NOTIFICATION,
                R.string.mode_notification,
                R.string.mode_notification_hint,
                settings,
                onUpdate
            )
        }
        SwitchRow(
            R.string.sound,
            settings.sound,
            { on -> onUpdate { it.copy(sound = on) } },
            R.string.sound_hint,
            enabled = settings.enabled
        )
        if (settings.sound) ToneRow(settings, onChooseTone, onPickTone)
        SwitchRow(
            R.string.vibration,
            settings.vibration,
            { on -> onUpdate { it.copy(vibration = on) } },
            enabled = settings.enabled
        )
        if (!settings.sound && !settings.vibration) Hint(R.string.silent_hint)
    }
}

/** The current sound. Tapping it opens the list, which stays open so that sounds can be compared. */
@Composable
private fun ToneRow(settings: ReminderSettings, onChoose: (Tone) -> Unit, onPickOwn: () -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val own = settings.ownTone.takeIf { settings.tone == Tone.OWN }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(settings.enabled, role = Role.Button) { choosing = true }
            .dimmedUnless(settings.enabled),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.tone_title), style = MaterialTheme.typography.bodyLarge)
            ToneName(own ?: stringResource(toneLabels.getValue(settings.tone)))
        }
        Icon(painterResource(R.drawable.ic_next), contentDescription = null)
    }
    if (choosing) ToneDialog(settings, onChoose, onPickOwn, onClose = { choosing = false })
}

@Composable
private fun ToneDialog(
    settings: ReminderSettings,
    onChoose: (Tone) -> Unit,
    onPickOwn: () -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.tone_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                Tone.entries.forEach { tone ->
                    val own = tone == Tone.OWN
                    val selected = settings.tone == tone
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(selected, role = Role.RadioButton) {
                            if (own && settings.ownTone == null) onPickOwn() else onChoose(tone)
                        },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected, onClick = null)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(toneLabels.getValue(tone)), style = MaterialTheme.typography.bodyLarge)
                            if (own) ToneName(settings.ownTone ?: stringResource(R.string.tone_own_hint))
                        }
                        if (own && settings.ownTone != null) {
                            TextButton(onClick = onPickOwn) { Text(stringResource(R.string.tone_replace)) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.tone_done)) } }
    )
}

@Composable
private fun ToneName(name: String) {
    Text(
        name,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodySmall
    )
}

private fun Modifier.dimmedUnless(enabled: Boolean) = alpha(if (enabled) 1f else .5f)

@Composable
private fun ModeRow(
    mode: ReminderMode,
    @StringRes title: Int,
    @StringRes hint: Int,
    settings: ReminderSettings,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit
) {
    val selected = settings.mode == mode
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .selectable(selected, settings.enabled, Role.RadioButton) { onUpdate { it.copy(mode = mode) } }
            .dimmedUnless(settings.enabled),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected, onClick = null, enabled = settings.enabled)
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Hint(hint)
        }
    }
}

@Composable
private fun QuietHoursPanel(settings: ReminderSettings, onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit) {
    Panel {
        Title(R.string.quiet_hours)
        Hint(R.string.quiet_hours_hint)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeButton(R.string.quiet_from, settings.quietStart, { time ->
                onUpdate { it.copy(quietStart = time) }
            }, Modifier.weight(1f), title = R.string.quiet_from_title)
            TimeButton(R.string.quiet_to, settings.quietEnd, { time ->
                onUpdate { it.copy(quietEnd = time) }
            }, Modifier.weight(1f), title = R.string.quiet_to_title)
        }
    }
}

@Composable
private fun FastingPanel(
    settings: ReminderSettings,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit,
    cityTask: CityTask,
    onChooseCity: (City?) -> Unit,
    timesOutdated: Boolean
) {
    val hours = settings.fastingHours
    val byHand = settings.city == null
    val change = { transform: FastingHours.() -> FastingHours ->
        onUpdate { it.copy(fastingHours = it.fastingHours.transform()) }
    }
    Panel {
        SwitchRow(
            R.string.fasting,
            settings.fasting,
            { on -> onUpdate { it.copy(fasting = on) } },
            R.string.fasting_hint
        )
        if (settings.fasting) {
            CityChoice(settings.city, cityTask, onChooseCity)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeButton(R.string.fasting_iftar, hours.iftar, {
                    change { copy(iftar = it) }
                }, Modifier.weight(1f), byHand)
                TimeButton(R.string.fasting_bed, hours.bed, { change { copy(bed = it) } }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeButton(R.string.fasting_sahur, hours.sahur, { change { copy(sahur = it) } }, Modifier.weight(1f))
                TimeButton(R.string.fasting_imsak, hours.imsak, {
                    change { copy(imsak = it) }
                }, Modifier.weight(1f), byHand)
            }
            Hint(
                when {
                    byHand -> R.string.fasting_by_hand
                    timesOutdated -> R.string.fasting_outdated
                    else -> R.string.fasting_by_city
                }
            )
            Hint(R.string.fasting_advice)
        }
    }
}

@Composable
private fun CityChoice(city: City?, task: CityTask, onChoose: (City?) -> Unit) {
    val state = when (task) {
        CityTask.BUSY -> stringResource(R.string.city_busy)
        CityTask.FAILED -> stringResource(R.string.city_failed)
        CityTask.IDLE -> city?.name ?: stringResource(R.string.city_none)
    }
    CityRow(state, task != CityTask.BUSY, R.string.city_none, onChoose)
}

@Composable
private fun CityRow(state: String, enabled: Boolean, @StringRes none: Int?, onChoose: (City?) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(enabled, role = Role.Button) { choosing = true },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.city), style = MaterialTheme.typography.bodyLarge)
            Text(
                state,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Icon(painterResource(R.drawable.ic_next), contentDescription = null)
    }
    if (choosing) {
        CitySheet(
            onPick = {
                choosing = false
                onChoose(it)
            },
            onDismiss = { choosing = false },
            none = none
        )
    }
}

/** Starts with the city of the fasting times, if there is one. */
@Composable
private fun WeatherPanel(
    settings: ReminderSettings,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit,
    known: Boolean
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val city = settings.weatherCity
    val choose = { chosen: City? -> onUpdate { it.copy(weatherCity = chosen) } }
    Panel {
        SwitchRow(
            R.string.weather_show,
            city != null,
            { on -> if (on && settings.city == null) choosing = true else choose(settings.city.takeIf { on }) },
            R.string.weather_show_hint
        )
        if (city != null) {
            CityRow(city.name, enabled = true, none = null, choose)
            if (known) WeatherSource() else Hint(R.string.weather_waiting)
        }
    }
    if (choosing) {
        CitySheet(
            onPick = {
                choosing = false
                choose(it)
            },
            onDismiss = { choosing = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(
    @StringRes label: Int,
    time: LocalTime,
    onPick: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @StringRes title: Int = label
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(
        onClick = { picking = true },
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = Thread.Navy)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(label), style = MaterialTheme.typography.bodySmall)
            Text(clockFormat.format(time), style = MaterialTheme.typography.titleMedium)
        }
    }
    if (picking) {
        val picker = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(title)) },
            text = { TimeInput(picker) },
            confirmButton = {
                TextButton(
                    onClick = {
                        picking = false
                        onPick(LocalTime.of(picker.hour, picker.minute))
                    }
                ) {
                    Text(stringResource(R.string.time_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.time_cancel)) }
            }
        )
    }
}

@Composable
private fun SwitchRow(
    @StringRes title: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    @StringRes hint: Int? = null,
    enabled: Boolean = true
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .dimmedUnless(enabled),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (hint != null) Hint(hint)
        }
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    seam: Color = Thread.Seam,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = color,
        border = BorderStroke(1.dp, seam)
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
internal fun Title(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
internal fun Hint(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
internal fun StepSlider(
    label: String,
    value: Int,
    range: IntRange,
    step: Int,
    onChange: (Int) -> Unit,
    onFinish: () -> Unit = {}
) {
    val state = remember(range, step) {
        SliderState(
            value.toFloat(),
            steps = (range.last - range.first) / step - 1,
            trackRange = range.first.toFloat()..range.last.toFloat()
        )
    }
    Slider(
        state,
        onValueChange = {
            state.value = it
            onChange((it / step).roundToInt() * step)
        },
        modifier = Modifier.semantics { contentDescription = label },
        onValueChangeFinished = onFinish
    )
}
