package io.github.faiqunnabil.fleureau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.Journal
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.progress.Progress
import io.github.faiqunnabil.fleureau.progress.covers
import io.github.faiqunnabil.fleureau.progress.oftenMissed
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val dayFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", indonesian)
private val shortDayFormat = DateTimeFormatter.ofPattern("d MMM", indonesian)
private val monthYearFormat = DateTimeFormatter.ofPattern("MMMM yyyy", indonesian)
private val weekdayFormat = DateTimeFormatter.ofPattern("EEE", indonesian)

internal enum class Span(val label: Int) {
    DAY(R.string.history_day),
    WEEK(R.string.history_week),
    MONTH(R.string.history_month);

    fun start(day: LocalDate): LocalDate = when (this) {
        DAY -> day
        WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        MONTH -> day.withDayOfMonth(1)
    }

    fun next(start: LocalDate): LocalDate = when (this) {
        DAY -> start.plusDays(1)
        WEEK -> start.plusWeeks(1)
        MONTH -> start.plusMonths(1)
    }

    fun title(start: LocalDate): String = when (this) {
        DAY -> dayFormat.format(start)
        WEEK -> "${shortDayFormat.format(start)} - ${shortDayFormat.format(start.plusDays(6))}"
        MONTH -> monthYearFormat.format(start)
    }
}

/** One bar of the chart. [targetMl] is null when a target makes no sense, as for a single hour. */
private data class Bar(
    val name: String,
    val tick: String,
    val ml: Int,
    val targetMl: Int? = null,
    val flare: Boolean = false
)

@Composable
fun HistoryScreen(journal: Journal, targetMl: Int, showFlares: Boolean, modifier: Modifier = Modifier) {
    val progress = journal.progress
    var span by rememberSaveable { mutableStateOf(Span.WEEK) }
    var day by rememberSaveable { mutableStateOf(progress.today) }
    val start = span.start(day)
    val oldest = remember(progress) { progress.days.keys.minOrNull() ?: progress.today }
    Column(
        modifier.scrollingPage(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.history_title),
                Modifier.padding(start = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Span.entries.forEach {
                    FilterChip(
                        selected = span == it,
                        onClick = {
                            span = it
                            day = minOf(day, progress.today)
                        },
                        label = { Text(stringResource(it.label)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(span.title(start), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    StepButton(R.drawable.ic_back, R.string.history_older, start > oldest) {
                        day = start.minusDays(1)
                    }
                    StepButton(R.drawable.ic_next, R.string.history_newer, span.next(start) <= progress.today) {
                        day = span.next(start)
                    }
                }
                val bars = if (span == Span.DAY) {
                    hourBars(progress, start)
                } else {
                    dayBars(journal, start, span, targetMl, showFlares)
                }
                Chart(bars, key = start to span)
            }
            Summary(progress, start, span)
            Missed(journal.missedSlots)
        }
    }
}

private fun hourBars(progress: Progress, day: LocalDate): List<Bar> {
    val byHour = progress.days[day]?.drinks.orEmpty()
        .groupBy { Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).hour }
    return (0..23).map { hour ->
        Bar(
            "%02d.00".format(hour),
            if (hour % 6 == 0) "%02d".format(hour) else "",
            byHour[hour].orEmpty().sumOf { it.ml }
        )
    }
}

private fun dayBars(journal: Journal, start: LocalDate, span: Span, targetMl: Int, showFlares: Boolean): List<Bar> =
    generateSequence(start) { it.plusDays(1) }.takeWhile { it < span.next(start) }.map { day ->
        val intake = journal.progress.days[day]
        val today = journal.progress.today
        Bar(
            name = dayFormat.format(day),
            tick = when {
                span == Span.WEEK -> weekdayFormat.format(day)
                day.dayOfMonth % 7 == 1 -> day.dayOfMonth.toString()
                else -> ""
            },
            ml = intake?.totalMl ?: 0,
            targetMl = intake?.targetMl ?: targetMl,
            flare = showFlares && day <= today && journal.flares.any { it.covers(day, today) }
        )
    }.toList()

@Composable
private fun Chart(bars: List<Bar>, key: Any) {
    var picked by remember(key) { mutableStateOf<Int?>(null) }
    val top = bars.maxOf { maxOf(it.ml, it.targetMl ?: 0) }.coerceAtLeast(250)
    val targets = bars.mapNotNull { it.targetMl }.distinct()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            picked?.let { describe(bars[it]) } ?: stringResource(R.string.history_tap),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium
        )
        Row(Modifier.fillMaxWidth()) {
            bars.forEachIndexed { index, bar ->
                ChartBar(bar, top, picked == index, { picked = index }, Modifier.weight(1f))
            }
        }
        LimitedFontScale {
            Row(Modifier.fillMaxWidth()) {
                bars.forEach { bar ->
                    Text(
                        bar.tick,
                        Modifier.weight(1f).wrapContentWidth(unbounded = true),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        softWrap = false
                    )
                }
            }
        }
        if (targets.size == 1) {
            Text(
                stringResource(R.string.history_target_amount, litres(targets.single())),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        } else if (targets.isNotEmpty()) {
            Hint(R.string.history_target_line)
        }
        if (bars.any { it.flare }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(Thread.Error, CircleShape))
                Hint(R.string.history_flare)
            }
        }
    }
}

@Composable
private fun describe(bar: Bar): String {
    val amount = if (bar.targetMl == null) {
        stringResource(R.string.history_hour_value, bar.name, bar.ml)
    } else {
        stringResource(R.string.history_day_value, bar.name, litres(bar.ml), litres(bar.targetMl))
    }
    return if (bar.flare) stringResource(R.string.history_with_flare, amount) else amount
}

@Composable
private fun ChartBar(bar: Bar, top: Int, picked: Boolean, onPick: () -> Unit, modifier: Modifier = Modifier) {
    val description = describe(bar)
    Column(
        modifier.clickable(onClick = onPick).semantics(mergeDescendants = true) {
            contentDescription = description
            selected = picked
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.fillMaxWidth().height(160.dp).drawBehind {
                drawLine(Thread.Seam, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                val target = bar.targetMl ?: return@drawBehind
                val y = size.height * (1 - target.toFloat() / top)
                val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                drawLine(Thread.SoftNavy, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dash)
            },
            contentAlignment = Alignment.BottomCenter
        ) {
            if (bar.ml > 0) {
                Box(
                    Modifier.padding(horizontal = 1.dp).widthIn(max = 24.dp).fillMaxWidth()
                        .fillMaxHeight(bar.ml.toFloat() / top)
                        .background(
                            if (picked) Thread.Navy else Thread.DeepLavender,
                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                        )
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.size(6.dp).background(if (bar.flare) Thread.Error else Thread.Paper, CircleShape))
    }
}

@Composable
private fun Summary(progress: Progress, start: LocalDate, span: Span) {
    val logged = progress.days.filterKeys { it >= start && it < span.next(start) }
    val days = logged.values
    val finished = (logged - progress.today).values.ifEmpty { days }
    Panel {
        Title(R.string.history_summary)
        if (days.isEmpty()) {
            Hint(R.string.history_empty)
        } else if (span == Span.DAY) {
            val day = days.single()
            Fact(
                R.string.history_total,
                stringResource(R.string.amount_of_target, litres(day.totalMl), litres(day.targetMl))
            )
        } else {
            val average = finished.sumOf { it.totalMl } / finished.size
            Fact(R.string.history_average, stringResource(R.string.litres, litres(average)))
            Fact(R.string.history_reached, stringResource(R.string.days, days.count { it.reached }))
        }
    }
}

@Composable
internal fun Fact(label: Int, value: String) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(label), Modifier.weight(1f).alignByBaseline(), style = MaterialTheme.typography.bodyLarge)
        Text(value, Modifier.alignByBaseline(), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Missed(slots: List<Long>) {
    val often = remember(slots) { oftenMissed(slots, ZoneId.systemDefault()) }
    Panel {
        Title(R.string.history_missed)
        Hint(if (often.isEmpty()) R.string.history_missed_none else R.string.history_missed_period)
        often.forEach { (time, count) ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                Text(clockFormat.format(time), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.times, count), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
