package io.github.faiqunnabil.fleureau.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.Journal
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.data.Flare
import io.github.faiqunnabil.fleureau.progress.Symptom
import io.github.faiqunnabil.fleureau.progress.end
import io.github.faiqunnabil.fleureau.progress.flarePattern
import io.github.faiqunnabil.fleureau.progress.start
import io.github.faiqunnabil.fleureau.progress.symptomSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private const val NOTE_LENGTH = 500
private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", indonesian)
private val severities = mapOf(1 to R.string.flare_mild, 2 to R.string.flare_medium, 3 to R.string.flare_bad)

@Composable
fun FlaresScreen(journal: Journal, onEdit: (Long) -> Unit, onOpenSummary: () -> Unit, modifier: Modifier = Modifier) {
    val pattern = remember(journal) { flarePattern(journal.flares, journal.progress) }
    Page(modifier) {
        Text(
            stringResource(R.string.flares_title),
            Modifier.padding(start = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium
        )
        Hint(R.string.flares_private, Modifier.padding(horizontal = 8.dp))
        Button(
            onClick = { onEdit(0) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(stringResource(R.string.flare_add))
        }
        Panel {
            Title(R.string.flares_list)
            if (journal.flares.isEmpty()) Hint(R.string.flares_empty)
            journal.flares.forEach { flare -> FlareRow(flare, onClick = { onEdit(flare.id) }) }
        }
        if (pattern != null) {
            Panel {
                Title(R.string.pattern_title)
                Fact(R.string.pattern_before, stringResource(R.string.litres, litres(pattern.beforeMl)))
                Fact(R.string.pattern_other, stringResource(R.string.litres, litres(pattern.otherMl)))
                Hint(R.string.pattern_note)
            }
        }
        if (journal.flares.isNotEmpty()) {
            OutlinedButton(
                onClick = onOpenSummary,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(stringResource(R.string.summary_open))
            }
        }
        DoctorAdvice()
    }
}

@Composable
private fun Page(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.scrollingPage(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun FlareRow(flare: Flare, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.small) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlareDetails(flare, Modifier.weight(1f))
            Icon(painterResource(R.drawable.ic_next), contentDescription = null)
        }
    }
}

@Composable
private fun FlareDetails(flare: Flare, modifier: Modifier = Modifier) {
    val end = flare.end
    val severity = stringResource(severities.getValue(flare.severity))
    val symptoms = flare.symptomSet.map { stringResource(it.label) }.joinToString()
    Column(modifier) {
        Text(
            if (end == null) {
                stringResource(R.string.flare_ongoing, dateFormat.format(flare.start))
            } else {
                stringResource(
                    R.string.flare_dates,
                    dateFormat.format(flare.start),
                    dateFormat.format(end),
                    ChronoUnit.DAYS.between(flare.start, end) + 1
                )
            },
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            if (symptoms.isEmpty()) severity else "$severity: $symptoms",
            style = MaterialTheme.typography.bodyMedium
        )
        if (flare.note.isNotBlank()) Text(flare.note, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DoctorAdvice() {
    Panel(color = Thread.PaleRose, seam = Thread.Rose) {
        Title(R.string.advice_title)
        Text(
            stringResource(R.string.advice_now),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelLarge
        )
        Text(stringResource(R.string.advice_soon), style = MaterialTheme.typography.labelLarge)
        stringArrayResource(R.array.advice_signs).forEach { sign ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("\u2022", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodyMedium)
                Text(sign, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Hint(R.string.advice_source)
    }
}

@Composable
fun FlareEditScreen(
    flare: Flare?,
    today: LocalDate,
    onSave: (Flare) -> Unit,
    onDelete: (Flare) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var start by rememberSaveable { mutableStateOf(flare?.start ?: today) }
    var end by rememberSaveable { mutableStateOf(flare?.end) }
    var symptoms by rememberSaveable { mutableStateOf(flare?.symptomSet.orEmpty().toList()) }
    var severity by rememberSaveable { mutableIntStateOf(flare?.severity ?: 2) }
    var note by rememberSaveable { mutableStateOf(flare?.note.orEmpty()) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val changed = start != (flare?.start ?: today) || end != flare?.end || severity != (flare?.severity ?: 2) ||
        symptoms.toSet() != flare?.symptomSet.orEmpty() || note != flare?.note.orEmpty()
    BackHandler(changed) { leaving = true }
    if (leaving) {
        Confirm(
            R.string.flare_discard_ask,
            R.string.flare_discard_yes,
            R.string.flare_discard_no,
            onYes = onBack,
            onNo = { leaving = false }
        )
    }
    Page(modifier) {
        ScreenBar(if (flare == null) R.string.flare_new else R.string.flare_edit) {
            if (changed) leaving = true else onBack()
        }
        Panel {
            Title(R.string.flare_started)
            DateButton(start, today) {
                start = it
                end = end?.coerceAtLeast(it)
            }
            Title(R.string.flare_over)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickChip(R.string.flare_not_yet, end == null) { end = null }
                PickChip(R.string.flare_recovered, end != null) { end = end ?: today }
            }
            end?.let { day ->
                Title(R.string.flare_ended)
                DateButton(day, today) { end = it.coerceAtLeast(start) }
            }
        }
        Panel {
            Title(R.string.flare_symptoms)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Symptom.entries.forEach {
                    PickChip(it.label, it in symptoms) {
                        symptoms = if (it in symptoms) symptoms - it else symptoms + it
                    }
                }
            }
            if (symptoms.any(Symptom::urgent)) {
                Text(
                    stringResource(R.string.flare_urgent),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        Panel {
            Title(R.string.flare_severity)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                severities.forEach { (level, label) -> PickChip(label, severity == level) { severity = level } }
            }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(NOTE_LENGTH) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.flare_note)) },
            minLines = 3
        )
        Button(
            onClick = {
                onSave(
                    Flare(
                        id = flare?.id ?: 0,
                        startedOn = start.toEpochDay(),
                        endedOn = end?.toEpochDay(),
                        symptoms = symptoms.sorted().joinToString(",") { it.name },
                        severity = severity,
                        note = note.trim()
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(stringResource(R.string.flare_save))
        }
        if (flare != null) DeleteButton { onDelete(flare) }
    }
}

@Composable
private fun PickChip(@StringRes label: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected, onClick, { Text(stringResource(label)) }, Modifier.heightIn(min = 48.dp))
}

@Composable
private fun DeleteButton(onDelete: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { asking = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.flare_delete), color = MaterialTheme.colorScheme.error)
    }
    if (asking) {
        Confirm(
            R.string.flare_delete_ask,
            R.string.flare_delete_yes,
            R.string.time_cancel,
            onYes = {
                asking = false
                onDelete()
            },
            onNo = { asking = false }
        )
    }
}

@Composable
private fun Confirm(
    @StringRes question: Int,
    @StringRes yes: Int,
    @StringRes no: Int,
    onYes: () -> Unit,
    onNo: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(stringResource(question)) },
        confirmButton = { TextButton(onClick = onYes) { Text(stringResource(yes)) } },
        dismissButton = { TextButton(onClick = onNo) { Text(stringResource(no)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateButton(date: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { picking = true }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(dateFormat.format(date))
    }
    if (picking) {
        val lastDay = today.toUtcMillis()
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = date.toUtcMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= lastDay

                override fun isSelectableYear(year: Int) = year <= today.year
            }
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        picking = false
                        picker.selectedDateMillis?.let {
                            onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                    }
                ) {
                    Text(stringResource(R.string.flare_date_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.time_cancel)) }
            }
        ) {
            DatePicker(picker)
        }
    }
}

private fun LocalDate.toUtcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** Facts for an appointment, without any judgement. */
@Composable
fun SummaryScreen(journal: Journal, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val today = journal.progress.today
    val month = journal.progress.days.filterKeys { it >= today.minusDays(30) && it < today }.values
    Page(modifier) {
        ScreenBar(R.string.summary_title, onBack)
        Panel {
            Title(R.string.summary_count)
            Fact(R.string.summary_half_year, stringResource(R.string.times, countSince(journal, today.minusMonths(6))))
            Fact(R.string.summary_year, stringResource(R.string.times, countSince(journal, today.minusYears(1))))
        }
        Panel {
            Title(R.string.summary_intake)
            if (month.isEmpty()) {
                Hint(R.string.history_empty)
            } else {
                Fact(
                    R.string.history_average,
                    stringResource(
                        R.string.litres,
                        litres(
                            month.sumOf {
                                it.totalMl
                            } / month.size
                        )
                    )
                )
                Fact(R.string.summary_logged, stringResource(R.string.days, month.size))
                Fact(R.string.history_reached, stringResource(R.string.days, month.count { it.reached }))
            }
        }
        Panel {
            Title(R.string.flares_list)
            journal.flares.forEach { FlareDetails(it, Modifier.padding(vertical = 4.dp)) }
        }
    }
}

private fun countSince(journal: Journal, day: LocalDate) = journal.flares.count { it.start >= day }

private val Symptom.label: Int
    get() = when (this) {
        Symptom.BURNING -> R.string.symptom_burning
        Symptom.FREQUENT -> R.string.symptom_frequent
        Symptom.SUDDEN -> R.string.symptom_sudden
        Symptom.CLOUDY -> R.string.symptom_cloudy
        Symptom.TIRED -> R.string.symptom_tired
        Symptom.BLOOD -> R.string.symptom_blood
        Symptom.LOWER_BELLY -> R.string.symptom_lower_belly
        Symptom.BACK -> R.string.symptom_back
        Symptom.FEVER -> R.string.symptom_fever
    }
