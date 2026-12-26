package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.Journal
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.garden.Garden
import io.github.faiqunnabil.fleureau.garden.GardenGroup
import io.github.faiqunnabil.fleureau.garden.GardenItem
import io.github.faiqunnabil.fleureau.garden.Wallet
import io.github.faiqunnabil.fleureau.garden.gardenItem
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_ZOOM = 3f
private const val SPACE_FOR_TOOLS = 340
internal val indonesian: Locale = Locale.forLanguageTag("id")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", indonesian)

@Composable
fun GardenScreen(
    journal: Journal,
    pets: List<Animal>,
    canUndo: Boolean,
    onChange: (Int, GardenItem?) -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thisMonth = YearMonth.from(journal.progress.today)
    val months = remember(journal.plots, thisMonth) {
        (journal.plots.map { YearMonth.parse(it.month) } + thisMonth).distinct().sorted()
    }
    var shown by rememberSaveable(thisMonth) { mutableStateOf(thisMonth) }
    val month = shown.takeIf { it in months } ?: thisMonth
    val editable = month == thisMonth
    val wallet = remember(journal) { Wallet(journal.progress, journal.plots) }
    var tool by rememberSaveable { mutableStateOf<GardenItem?>(GardenItem.LAVENDER) }

    BoxWithConstraints(modifier.fillMaxSize().linen().safeDrawingPadding()) {
        val gardenHeight = (maxHeight - SPACE_FOR_TOOLS.dp).coerceAtLeast(340.dp)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonthBar(month, months, { shown = it })
            Earnings(journal.progress.streak, wallet)
            GardenView(
                plots = journal.plots.filter { it.month == month.toString() },
                pets = pets,
                editable = editable,
                height = gardenHeight,
                onTap = { onChange(it, tool) }
            )
            if (editable) {
                Status(tool, wallet, canUndo, onUndo)
                Toolbox(tool, wallet, { tool = it })
            } else {
                Hint(R.string.garden_album, Modifier.padding(horizontal = 24.dp))
            }
        }
    }
}

@Composable
private fun MonthBar(month: YearMonth, months: List<YearMonth>, onShow: (YearMonth) -> Unit) {
    val index = months.indexOf(month)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            monthFormat.format(month),
            Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall
        )
        if (months.size > 1) {
            StepButton(R.drawable.ic_back, R.string.garden_older, index > 0) { onShow(months[index - 1]) }
            StepButton(R.drawable.ic_next, R.string.garden_newer, index < months.lastIndex) {
                onShow(months[index + 1])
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
private fun GardenView(plots: List<Plot>, pets: List<Animal>, editable: Boolean, height: Dp, onTap: (Int) -> Unit) {
    val context = LocalContext.current
    val painter = remember(context) { GardenPainter(context) }
    val picture by produceState<ImageBitmap?>(null, plots, pets, editable) {
        value = withContext(Dispatchers.Default) { painter.paint(plots, pets, editable).asImageBitmap() }
    }
    val unit = height / GardenPlan.HEIGHT
    val width = unit * GardenPlan.WIDTH
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(height).clip(MaterialTheme.shapes.large)
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val view = with(density) { Offset(maxWidth.toPx(), height.toPx()) }
        val content = with(density) { Offset(width.toPx(), height.toPx()) }
        val fit = (view.x / content.x).coerceAtLeast(1f)
        var zoom by remember(fit) { mutableFloatStateOf(fit) }
        var position by remember(view, content) { mutableStateOf(Offset.Zero) }
        val limits by rememberUpdatedState(view to content)
        Box(
            Modifier.fillMaxSize().pointerInput(fit) {
                detectTransformGestures { centre, pan, change, _ ->
                    val (screen, size) = limits
                    val next = (zoom * change).coerceIn(fit, MAX_ZOOM)
                    val moved = centre + pan - (centre - position) * (next / zoom)
                    position = Offset(
                        moved.x.coerceIn(minOf(screen.x - size.x * next, 0f), 0f),
                        moved.y.coerceIn(minOf(screen.y - size.y * next, 0f), 0f)
                    )
                    zoom = next
                }
            }
        ) {
            Box(
                Modifier.align(Alignment.TopStart).wrapToGarden(width, height).graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = zoom
                    scaleY = zoom
                    translationX = position.x
                    translationY = position.y
                }
            ) {
                picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
                val names = plots.associate { it.cell to it.gardenItem }
                repeat(Garden.CELLS) { cell -> PlotSpot(cell, names[cell], editable, unit, onTap) }
            }
        }
    }
}

private fun Modifier.wrapToGarden(width: Dp, height: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints.fixed(width.roundToPx(), height.roundToPx()))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
}

@Composable
private fun PlotSpot(cell: Int, item: GardenItem?, editable: Boolean, unit: Dp, onTap: (Int) -> Unit) {
    val row = cell / Garden.COLUMNS
    val column = cell % Garden.COLUMNS
    val content = stringResource(item?.label ?: R.string.garden_empty)
    val description = stringResource(R.string.garden_plot, row + 1, column + 1, content)
    Box(
        Modifier.offset(unit * (column * GardenPlan.PLOT_WIDTH), unit * GardenPlan.top(row))
            .size(unit * GardenPlan.PLOT_WIDTH, unit * GardenPlan.depth(row))
            .semantics { contentDescription = description }
            .clickable(enabled = editable) { onTap(cell) }
    )
}

@Composable
private fun Status(tool: GardenItem?, wallet: Wallet, canUndo: Boolean, onUndo: () -> Unit) {
    val text = when {
        tool == null -> stringResource(R.string.garden_remove_hint)
        wallet.affords(tool) -> stringResource(R.string.garden_plant_hint, stringResource(tool.label))
        else -> stringResource(R.string.garden_poor, wallet.costOf(tool) - wallet.points, stringResource(tool.label))
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium
        )
        if (canUndo) TextButton(onClick = onUndo) { Text(stringResource(R.string.garden_undo)) }
    }
}

@Composable
private fun Toolbox(tool: GardenItem?, wallet: Wallet, onPick: (GardenItem?) -> Unit) {
    var group by rememberSaveable { mutableStateOf(GardenGroup.FLOWER) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GardenGroup.entries.forEach {
                FilterChip(
                    selected = tool != null && group == it,
                    onClick = {
                        group = it
                        if (tool?.group != it) onPick(GardenItem.entries.first { item -> item.group == it })
                    },
                    label = { Text(stringResource(it.label)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            FilterChip(
                selected = tool == null,
                onClick = { onPick(null) },
                label = { Text(stringResource(R.string.garden_remove)) },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
        key(group) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GardenItem.entries.filter { it.group == group }.forEach { item ->
                    ItemCard(item, wallet.costOf(item), tool == item) { onPick(item) }
                }
            }
        }
    }
}

@Composable
private fun ItemCard(item: GardenItem, cost: Int, selected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val picture by produceState<ImageBitmap?>(null, item) {
        value = withContext(Dispatchers.IO) { loadPicture(context, item.asset).asImageBitmap() }
    }
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.fillMaxHeight(),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) Thread.PaleLavender else Thread.Paper,
        border = BorderStroke(2.dp, if (selected) Thread.DeepLavender else Thread.Seam)
    ) {
        Column(Modifier.width(96.dp).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(52.dp)) {
                picture?.let { Image(it, null, Modifier.height(52.dp), contentScale = ContentScale.FillHeight) }
            }
            Text(stringResource(item.label), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
            Text(
                if (cost == 0) stringResource(R.string.garden_free) else stringResource(R.string.garden_cost, cost),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private val GardenGroup.label: Int
    get() = when (this) {
        GardenGroup.FLOWER -> R.string.garden_group_flower
        GardenGroup.TREE -> R.string.garden_group_tree
        GardenGroup.FENCE -> R.string.garden_group_fence
        GardenGroup.STONE -> R.string.garden_group_stone
        GardenGroup.ORNAMENT -> R.string.garden_group_ornament
    }

private val GardenItem.label: Int
    get() = when (this) {
        GardenItem.LAVENDER -> R.string.item_lavender
        GardenItem.WHITE_ROSE -> R.string.item_white_rose
        GardenItem.LISIANTHUS -> R.string.item_lisianthus
        GardenItem.BABYS_BREATH -> R.string.item_babys_breath
        GardenItem.HYDRANGEA -> R.string.item_hydrangea
        GardenItem.LILAC_TULIP -> R.string.item_lilac_tulip
        GardenItem.DAISY -> R.string.item_daisy
        GardenItem.ANEMONE -> R.string.item_anemone
        GardenItem.ALLIUM -> R.string.item_allium
        GardenItem.LILY_OF_THE_VALLEY -> R.string.item_lily_of_the_valley
        GardenItem.CREAM_PEONY -> R.string.item_cream_peony
        GardenItem.IRIS -> R.string.item_iris
        GardenItem.JACARANDA -> R.string.item_jacaranda
        GardenItem.WISTERIA -> R.string.item_wisteria
        GardenItem.WHITE_DOGWOOD -> R.string.item_white_dogwood
        GardenItem.OLIVE_TREE -> R.string.item_olive_tree
        GardenItem.PINE -> R.string.item_pine
        GardenItem.SHRUB -> R.string.item_shrub
        GardenItem.WHITE_FENCE -> R.string.item_white_fence
        GardenItem.WOODEN_FENCE -> R.string.item_wooden_fence
        GardenItem.ROSE_FENCE -> R.string.item_rose_fence
        GardenItem.FLOWER_ARCH -> R.string.item_flower_arch
        GardenItem.BOULDER -> R.string.item_boulder
        GardenItem.PEBBLES -> R.string.item_pebbles
        GardenItem.PATH -> R.string.item_path
        GardenItem.STONE_STACK -> R.string.item_stone_stack
        GardenItem.LILY_POND -> R.string.item_lily_pond
        GardenItem.BENCH -> R.string.item_bench
        GardenItem.GARDEN_LAMP -> R.string.item_garden_lamp
        GardenItem.WINDMILL -> R.string.item_windmill
        GardenItem.COTTAGE -> R.string.item_cottage
        GardenItem.FOUNTAIN -> R.string.item_fountain
    }
