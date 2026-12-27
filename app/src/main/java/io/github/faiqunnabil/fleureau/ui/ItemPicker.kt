package io.github.faiqunnabil.fleureau.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.garden.GardenGroup
import io.github.faiqunnabil.fleureau.garden.GardenItem
import io.github.faiqunnabil.fleureau.garden.Wallet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val LARGE_FONT = 1.3f
private const val TOO_EXPENSIVE = .4f

/** Everything that can be planted, one kind at a time. Opens at the kind of [picked]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ItemSheet(picked: GardenItem, wallet: Wallet, onPick: (GardenItem) -> Unit, onDismiss: () -> Unit) {
    var group by rememberSaveable { mutableStateOf(picked.group) }
    val largeFont = LocalDensity.current.fontScale >= LARGE_FONT
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = Thread.Linen
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Title(R.string.garden_pick, Modifier.weight(1f).padding(end = 12.dp))
            Text(
                stringResource(R.string.garden_wallet, wallet.points, wallet.freeFlowers),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Groups(group, if (largeFont) 3 else GardenGroup.entries.size) { group = it }
        key(group) {
            LazyVerticalGrid(
                GridCells.Fixed(if (largeFont) 2 else 3),
                Modifier.weight(1f, fill = false).height(400.dp).padding(horizontal = 12.dp),
                state = rememberLazyGridState(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(GardenItem.entries.filter { it.group == group }, key = { it.name }) { item ->
                    ItemCard(item, wallet, item == picked) { onPick(item) }
                }
            }
        }
    }
}

@Composable
private fun Groups(selected: GardenGroup, perRow: Int, onSelect: (GardenGroup) -> Unit) {
    Column(
        Modifier.padding(horizontal = 12.dp, vertical = 12.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        GardenGroup.entries.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { group ->
                    val chosen = group == selected
                    Surface(
                        selected = chosen,
                        onClick = { onSelect(group) },
                        modifier = Modifier.weight(1f).semantics { role = Role.Tab },
                        shape = MaterialTheme.shapes.medium,
                        color = if (chosen) Thread.DeepLavender else Thread.Paper,
                        contentColor = if (chosen) Thread.Paper else Thread.Navy,
                        border = BorderStroke(1.dp, if (chosen) Thread.DeepLavender else Thread.Seam)
                    ) {
                        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            ItemPicture(group.cover, Modifier.size(34.dp))
                            Text(
                                stringResource(group.label),
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemCard(item: GardenItem, wallet: Wallet, selected: Boolean, onClick: () -> Unit) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) Thread.PaleLavender else Thread.Paper,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Thread.DeepLavender else Thread.Seam)
    ) {
        Column(
            Modifier.heightIn(min = 84.dp + 52.dp * LocalDensity.current.fontScale).padding(8.dp),
            Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally
        ) {
            ItemPicture(item, Modifier.size(64.dp).alpha(if (wallet.affords(item)) 1f else TOO_EXPENSIVE))
            Text(
                stringResource(item.label),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall
            )
            Text(priceOf(item, wallet), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun priceOf(item: GardenItem, wallet: Wallet): String {
    val cost = wallet.costOf(item)
    return if (cost == 0) stringResource(R.string.garden_free) else stringResource(R.string.garden_cost, cost)
}

@Composable
internal fun ItemPicture(item: GardenItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val picture by produceState<ImageBitmap?>(null, item) {
        value = loadItem(context, item)
    }
    Box(modifier) { picture?.let { Image(it, null, Modifier.matchParentSize()) } }
}

internal suspend fun loadItem(context: Context, item: GardenItem): ImageBitmap =
    withContext(Dispatchers.IO) { loadPicture(context, item.asset).trimmed().asImageBitmap() }

/** Without the empty space around what is drawn, so small flowers are as easy to see as trees. */
private fun Bitmap.trimmed(): Bitmap {
    val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
    val drawn = pixels.indices.filter { pixels[it] ushr 24 != 0 }
    if (drawn.isEmpty()) return this
    val top = drawn.first() / width
    val left = drawn.minOf { it % width }
    return Bitmap.createBitmap(this, left, top, drawn.maxOf { it % width } - left + 1, drawn.last() / width - top + 1)
}

private val GardenGroup.cover: GardenItem
    get() = when (this) {
        GardenGroup.FLOWER -> GardenItem.SUNFLOWER
        GardenGroup.TREE -> GardenItem.OLIVE_TREE
        GardenGroup.CROP -> GardenItem.PUMPKIN
        GardenGroup.FENCE -> GardenItem.WHITE_FENCE
        GardenGroup.NATURE -> GardenItem.DUCK_POND
        GardenGroup.ORNAMENT -> GardenItem.COTTAGE
    }

private val GardenGroup.label: Int
    get() = when (this) {
        GardenGroup.FLOWER -> R.string.garden_group_flower
        GardenGroup.TREE -> R.string.garden_group_tree
        GardenGroup.CROP -> R.string.garden_group_crop
        GardenGroup.FENCE -> R.string.garden_group_fence
        GardenGroup.NATURE -> R.string.garden_group_nature
        GardenGroup.ORNAMENT -> R.string.garden_group_ornament
    }

internal val GardenItem.label: Int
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
        GardenItem.SUNFLOWER -> R.string.item_sunflower
        GardenItem.JASMINE -> R.string.item_jasmine
        GardenItem.EDELWEISS -> R.string.item_edelweiss
        GardenItem.LEMON_TREE -> R.string.item_lemon_tree
        GardenItem.BAMBOO -> R.string.item_bamboo
        GardenItem.STRAWBERRY -> R.string.item_strawberry
        GardenItem.PUMPKIN -> R.string.item_pumpkin
        GardenItem.CARROT -> R.string.item_carrot
        GardenItem.WHEAT -> R.string.item_wheat
        GardenItem.DUCK_POND -> R.string.item_duck_pond
        GardenItem.REEDS -> R.string.item_reeds
        GardenItem.BEEHIVE -> R.string.item_beehive
        GardenItem.SCARECROW -> R.string.item_scarecrow
        GardenItem.BIRDHOUSE -> R.string.item_birdhouse
        GardenItem.PICNIC -> R.string.item_picnic
    }
