package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.faiqunnabil.fleureau.Journal
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.garden.GardenChange
import io.github.faiqunnabil.fleureau.garden.GardenItem
import io.github.faiqunnabil.fleureau.garden.Land
import io.github.faiqunnabil.fleureau.garden.Place
import io.github.faiqunnabil.fleureau.garden.Wallet
import io.github.faiqunnabil.fleureau.garden.gardenItem
import io.github.faiqunnabil.fleureau.weather.Sky
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val SPACE_FOR_TOOLS = 308.dp
private val SMALLEST_GARDEN = 380.dp
private const val DISABLED = .4f
private const val DAYS_TO_LOOK_BACK = 7
internal val indonesian: Locale = Locale.forLanguageTag("id")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", indonesian)
private val monthName = DateTimeFormatter.ofPattern("MMMM", indonesian)

@Composable
fun GardenScreen(
    journal: Journal,
    pets: List<Pet>,
    lastChange: GardenChange?,
    onChange: (Int, GardenItem?) -> Unit,
    onUndo: () -> Unit,
    onSavePicture: ((GardenCard, DayTime, Sky) -> Unit)?,
    modifier: Modifier = Modifier,
    sky: Sky = Sky.CLEAR,
    onOpenSettings: () -> Unit = {}
) {
    val thisMonth = YearMonth.from(journal.progress.today)
    val months = remember(journal.plots, thisMonth) {
        (journal.plots.map { YearMonth.parse(it.month) } + thisMonth).distinct().sorted()
    }
    var shownMonth by rememberSaveable(thisMonth) { mutableStateOf(thisMonth) }
    val month = shownMonth.takeIf { it in months } ?: thisMonth
    val editable = month == thisMonth
    val plots = remember(journal.plots, month) { journal.plots.filter { it.month == month.toString() } }
    val lands = Land.entries.filter { land -> editable || plots.any { it in land } }.ifEmpty { listOf(Land.FIELD) }
    var shownLand by rememberSaveable { mutableStateOf(Land.FIELD) }
    val land = shownLand.takeIf { it in lands } ?: lands.first()
    val missing = if (editable) land.missing(journal.plots) else 0
    val wallet = remember(journal) { Wallet(journal.progress, journal.plots) }
    var picked by rememberSaveable { mutableStateOf(GardenItem.LAVENDER) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var picturing by rememberSaveable { mutableStateOf(false) }

    val names = pets.mapNotNull { it.name }
    val card = GardenCard(
        title = gardenTitle(names) ?: stringResource(R.string.garden_mine),
        month = monthFormat.format(month),
        plots = plots,
        pets = pets
    )
    val finished = thisMonth.minusMonths(1).takeIf {
        editable && it in months && journal.progress.today.dayOfMonth <= DAYS_TO_LOOK_BACK
    }

    BoxWithConstraints(modifier.fillMaxSize().linen().safeDrawingPadding()) {
        val height = (maxHeight - SPACE_FOR_TOOLS).coerceAtLeast(SMALLEST_GARDEN)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonthBar(month, months, names, plots.size, onOpenSettings) { shownMonth = it }
            finished?.let { FinishedMonth(it) { shownMonth = it } }
            Earnings(journal.progress.streak, wallet)
            GardenView(
                land = land,
                plots = plots,
                pets = pets,
                editable = editable,
                missing = missing,
                sky = if (editable && missing == 0) sky else Sky.CLEAR,
                onTap = { onChange(it, picked.takeUnless { removing }) },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 12.dp)
                    .widthIn(max = height * (Land.WIDTH / Land.HEIGHT)).aspectRatio(Land.WIDTH / Land.HEIGHT)
            )
            LandBar(land, lands) { shownLand = it }
            when {
                !editable -> Hint(R.string.garden_album, Modifier.padding(horizontal = 24.dp))

                missing == 0 -> {
                    Status(picked.takeUnless { removing }, wallet)
                    Tools(
                        picked = picked,
                        wallet = wallet,
                        removing = removing,
                        canUndo = lastChange != null,
                        onChoose = { choosing = true },
                        onToggleRemoving = { removing = !removing },
                        onUndo = {
                            lastChange?.let { change ->
                                shownMonth = YearMonth.parse(change.month)
                                Land.of(change.cell)?.let { shownLand = it }
                            }
                            onUndo()
                        }
                    )
                }
            }
            if (onSavePicture != null && card.lands.isNotEmpty()) {
                Box(Modifier.padding(horizontal = 12.dp)) {
                    WideButton(R.string.garden_save_picture) { picturing = true }
                }
            }
        }
    }
    if (choosing) {
        ItemSheet(
            picked = picked,
            wallet = wallet,
            onPick = {
                picked = it
                removing = false
                choosing = false
            },
            onDismiss = { choosing = false }
        )
    }
    if (picturing && onSavePicture != null) {
        GardenPictureSheet(
            card = card,
            now = sky,
            onSave = { time, weather ->
                picturing = false
                onSavePicture(card, time, weather)
            },
            onDismiss = { picturing = false }
        )
    }
}

@Composable
private fun gardenTitle(owners: List<String>): String? =
    if (owners.size == 2) stringResource(R.string.garden_together, owners[0], owners[1]) else null

/** Leads to last month's garden while the new one is still young. */
@Composable
private fun FinishedMonth(month: YearMonth, onShow: () -> Unit) {
    Surface(
        onClick = onShow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = MaterialTheme.shapes.medium,
        color = Thread.PaleLavender
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.garden_finished, monthName.format(month)),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            Icon(painterResource(R.drawable.ic_next), null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MonthBar(
    month: YearMonth,
    months: List<YearMonth>,
    owners: List<String>,
    filled: Int,
    onOpenSettings: () -> Unit,
    onShow: (YearMonth) -> Unit
) {
    val name = monthFormat.format(month)
    val index = months.indexOf(month)
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val style = MaterialTheme.typography.headlineMedium
                val title = gardenTitle(owners) ?: stringResource(R.string.garden_mine)
                val smallest = rememberTextMeasurer().measure(title, style.copy(fontSize = 18.sp), maxLines = 1)
                Text(
                    if (smallest.size.width <= constraints.maxWidth) title else stringResource(R.string.garden_ours),
                    Modifier.fillMaxWidth().semantics { heading() },
                    autoSize = TextAutoSize.StepBased(18.sp, style.fontSize),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = style
                )
            }
            SettingsButton(onOpenSettings)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (owners.size == 2) stringResource(R.string.garden_together_plots, name, filled) else name,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            if (months.size > 1) {
                StepButton(R.drawable.ic_back, R.string.garden_older, index > 0) { onShow(months[index - 1]) }
                StepButton(R.drawable.ic_next, R.string.garden_newer, index < months.lastIndex) {
                    onShow(months[index + 1])
                }
            }
        }
    }
}

@Composable
internal fun StepButton(icon: Int, @StringRes label: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painterResource(icon),
            stringResource(label),
            tint = if (enabled) Thread.Navy else Thread.Seam
        )
    }
}

@Composable
private fun Earnings(streak: Int, wallet: Wallet) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Earning(streak, R.string.garden_streak)
        Earning(wallet.points, R.string.garden_points)
        Earning(wallet.freeFlowers, R.string.garden_flowers)
    }
}

@Composable
private fun Earning(amount: Int, @StringRes label: Int) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(amount.toString(), Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(label), Modifier.alignByBaseline(), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun GardenView(
    land: Land,
    plots: List<Plot>,
    pets: List<Pet>,
    editable: Boolean,
    missing: Int,
    sky: Sky,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val painter = remember(context) { GardenPainter(context) }
    val open = missing == 0
    val dayTime by currentDayTime()
    val painting by produceState<Pair<Land, ImageBitmap>?>(null, land, plots, pets, editable, open, dayTime, sky) {
        value = withContext(Dispatchers.Default) {
            val shownPets = if (open) pets else emptyList()
            land to painter.paint(land, plots, shownPets, editable && open, dayTime, sky).asImageBitmap()
        }
    }
    BoxWithConstraints(modifier.clip(MaterialTheme.shapes.large)) {
        val unit = maxWidth / Land.WIDTH
        AnimatedContent(
            painting,
            Modifier.fillMaxSize(),
            transitionSpec = {
                val side = if ((targetState?.first ?: land) >= (initialState?.first ?: land)) 1 else -1
                (slideInHorizontally { it * side } togetherWith slideOutHorizontally { -it * side })
            },
            contentKey = { it?.first },
            label = "land"
        ) { shown ->
            shown?.let { Image(it.second, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
        }
        if (open) {
            if (sky.falls) Rain(sky, Modifier.fillMaxSize())
            val items = plots.associate { it.cell to it.gardenItem }
            land.places.forEach { PlotSpot(it, items[it.cell], editable, unit, onTap) }
        } else {
            LockedLand(land, missing, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun LockedLand(land: Land, missing: Int, modifier: Modifier = Modifier) {
    Box(modifier.background(Thread.Linen.copy(alpha = .45f)).padding(24.dp), Alignment.Center) {
        Surface(shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, Thread.Seam)) {
            Column(
                Modifier.padding(20.dp),
                Arrangement.spacedBy(6.dp),
                Alignment.CenterHorizontally
            ) {
                Title(R.string.land_locked)
                Text(
                    stringResource(
                        R.string.land_locked_hint,
                        missing,
                        stringResource(Land.entries[land.ordinal - 1].label)
                    ),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun PlotSpot(place: Place, item: GardenItem?, editable: Boolean, unit: Dp, onTap: (Int) -> Unit) {
    val content = stringResource(item?.label ?: R.string.garden_empty)
    val description = stringResource(R.string.garden_plot, place.row + 1, place.column + 1, content)
    Box(
        Modifier.offset(unit * place.left, unit * place.top)
            .size(unit * place.width, unit * place.depth)
            .semantics { contentDescription = description }
            .clickable(enabled = editable) { onTap(place.cell) }
    )
}

@Composable
private fun LandBar(land: Land, lands: List<Land>, onShow: (Land) -> Unit) {
    val index = lands.indexOf(land)
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        LandButton(R.drawable.ic_back, R.string.land_previous, index > 0) { onShow(lands[index - 1]) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Title(land.label)
            Text(
                stringResource(R.string.land_number, land.ordinal + 1, Land.entries.size),
                style = MaterialTheme.typography.bodySmall
            )
        }
        LandButton(R.drawable.ic_next, R.string.land_next, index < lands.lastIndex) { onShow(lands[index + 1]) }
    }
}

@Composable
private fun LandButton(icon: Int, @StringRes label: Int, enabled: Boolean, onClick: () -> Unit) {
    FilledIconButton(onClick, Modifier.size(48.dp), enabled) { Icon(painterResource(icon), stringResource(label)) }
}

private val Land.label: Int
    get() = when (this) {
        Land.FIELD -> R.string.land_field
        Land.RIVERSIDE -> R.string.land_riverside
        Land.HILL -> R.string.land_hill
    }

@Composable
private fun Status(tool: GardenItem?, wallet: Wallet) {
    val text = when {
        tool == null -> stringResource(R.string.garden_remove_hint)
        wallet.affords(tool) -> stringResource(R.string.garden_plant_hint, stringResource(tool.label))
        else -> stringResource(R.string.garden_poor, wallet.costOf(tool) - wallet.points, stringResource(tool.label))
    }
    Text(
        text,
        Modifier.padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium
    )
}

/** The chosen item, which opens everything else there is, beside what can be done to the garden itself. */
@Composable
private fun Tools(
    picked: GardenItem,
    wallet: Wallet,
    removing: Boolean,
    canUndo: Boolean,
    onChoose: () -> Unit,
    onToggleRemoving: () -> Unit,
    onUndo: () -> Unit
) {
    val choice = @Composable { modifier: Modifier -> Choice(picked, wallet, active = !removing, onChoose, modifier) }
    val largeFont = LocalDensity.current.fontScale >= LARGE_FONT
    Column(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
        if (largeFont) choice(Modifier.fillMaxWidth())
        Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
            if (!largeFont) choice(Modifier.weight(1f).fillMaxHeight())
            Tool(R.drawable.ic_shovel, R.string.garden_remove, onToggleRemoving, active = removing)
            Tool(R.drawable.ic_undo, R.string.garden_undo, onUndo, enabled = canUndo)
        }
    }
}

@Composable
private fun Choice(
    picked: GardenItem,
    wallet: Wallet,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (active) Thread.PaleLavender else Thread.Paper,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Thread.DeepLavender else Thread.Seam)
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ItemPicture(picked, Modifier.size(44.dp))
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(
                    stringResource(picked.label),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge
                )
                Text(priceOf(picked, wallet), style = MaterialTheme.typography.bodySmall)
            }
            Icon(painterResource(R.drawable.ic_expand), stringResource(R.string.garden_choose), Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Tool(
    icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
    active: Boolean = false,
    enabled: Boolean = true
) {
    Surface(
        selected = active,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.widthIn(min = 68.dp).fillMaxHeight(),
        shape = MaterialTheme.shapes.medium,
        color = if (active) Thread.DeepLavender else Thread.Paper,
        contentColor = if (active) Thread.Paper else Thread.Navy,
        border = BorderStroke(1.dp, Thread.Seam)
    ) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 8.dp).alpha(if (enabled) 1f else DISABLED),
            Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally
        ) {
            Icon(painterResource(icon), null, Modifier.size(22.dp))
            Text(stringResource(label), maxLines = 1, style = MaterialTheme.typography.labelMedium)
        }
    }
}
