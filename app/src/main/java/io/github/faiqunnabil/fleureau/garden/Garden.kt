package io.github.faiqunnabil.fleureau.garden

import io.github.faiqunnabil.fleureau.data.GardenDao
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.progress.Progress
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val FLOWER_COST = 5

enum class GardenGroup { FLOWER, TREE, CROP, FENCE, NATURE, ORNAMENT }

/** What can stand on a plot. [flat] things lie on the ground, so everything else is drawn over them. */
enum class GardenItem(val group: GardenGroup, val cost: Int, val flat: Boolean = false) {
    LAVENDER(GardenGroup.FLOWER, FLOWER_COST),
    WHITE_ROSE(GardenGroup.FLOWER, FLOWER_COST),
    LISIANTHUS(GardenGroup.FLOWER, FLOWER_COST),
    BABYS_BREATH(GardenGroup.FLOWER, FLOWER_COST),
    HYDRANGEA(GardenGroup.FLOWER, FLOWER_COST),
    LILAC_TULIP(GardenGroup.FLOWER, FLOWER_COST),
    DAISY(GardenGroup.FLOWER, FLOWER_COST),
    ANEMONE(GardenGroup.FLOWER, FLOWER_COST),
    ALLIUM(GardenGroup.FLOWER, FLOWER_COST),
    LILY_OF_THE_VALLEY(GardenGroup.FLOWER, FLOWER_COST),
    CREAM_PEONY(GardenGroup.FLOWER, FLOWER_COST),
    IRIS(GardenGroup.FLOWER, FLOWER_COST),
    SUNFLOWER(GardenGroup.FLOWER, FLOWER_COST),
    JASMINE(GardenGroup.FLOWER, FLOWER_COST),
    EDELWEISS(GardenGroup.FLOWER, FLOWER_COST),
    JACARANDA(GardenGroup.TREE, 12),
    WISTERIA(GardenGroup.TREE, 12),
    WHITE_DOGWOOD(GardenGroup.TREE, 10),
    OLIVE_TREE(GardenGroup.TREE, 10),
    PINE(GardenGroup.TREE, 8),
    SHRUB(GardenGroup.TREE, 5),
    LEMON_TREE(GardenGroup.TREE, 12),
    BAMBOO(GardenGroup.TREE, 8),
    STRAWBERRY(GardenGroup.CROP, 6),
    PUMPKIN(GardenGroup.CROP, 6),
    CARROT(GardenGroup.CROP, 6),
    WHEAT(GardenGroup.CROP, 6),
    WHITE_FENCE(GardenGroup.FENCE, 4),
    WOODEN_FENCE(GardenGroup.FENCE, 4),
    ROSE_FENCE(GardenGroup.FENCE, 6),
    FLOWER_ARCH(GardenGroup.FENCE, 12),
    BOULDER(GardenGroup.NATURE, 4),
    PEBBLES(GardenGroup.NATURE, 2),
    PATH(GardenGroup.NATURE, 2, flat = true),
    STONE_STACK(GardenGroup.NATURE, 4),
    LILY_POND(GardenGroup.NATURE, 12, flat = true),
    DUCK_POND(GardenGroup.NATURE, 14, flat = true),
    REEDS(GardenGroup.NATURE, 6),
    BENCH(GardenGroup.ORNAMENT, 8),
    GARDEN_LAMP(GardenGroup.ORNAMENT, 8),
    WINDMILL(GardenGroup.ORNAMENT, 18),
    COTTAGE(GardenGroup.ORNAMENT, 20),
    FOUNTAIN(GardenGroup.ORNAMENT, 15),
    BEEHIVE(GardenGroup.ORNAMENT, 10),
    SCARECROW(GardenGroup.ORNAMENT, 10),
    BIRDHOUSE(GardenGroup.ORNAMENT, 8),
    PICNIC(GardenGroup.ORNAMENT, 8, flat = true);

    val asset: String get() = "garden/${name.lowercase()}.webp"
}

val Plot.gardenItem: GardenItem? get() = GardenItem.entries.find { it.name == item }

/** What is left to spend, counting only what the owner of this phone planted. Every day with the target reached gives a flower, more flowers cost points. */
class Wallet(progress: Progress, plots: List<Plot>) {
    private val placed = plots.filter { it.mine }.mapNotNull { it.gardenItem }.partition {
        it.group ==
            GardenGroup.FLOWER
    }
    private val balance = WELCOME_POINTS + progress.points -
        placed.second.sumOf(GardenItem::cost) -
        (placed.first.size - progress.daysReached).coerceAtLeast(0) * FLOWER_COST

    val points: Int get() = balance.coerceAtLeast(0)
    val freeFlowers: Int = (progress.daysReached - placed.first.size).coerceAtLeast(0)

    fun affords(item: GardenItem): Boolean = costOf(item) <= balance

    fun costOf(item: GardenItem): Int = if (item.group == GardenGroup.FLOWER && freeFlowers > 0) 0 else item.cost

    companion object {
        const val WELCOME_POINTS = 20
    }
}

/** A plot before it was changed, to undo it. */
data class GardenChange(val month: String, val cell: Int, val before: Plot?)

/** Plants and removes, one change at a time, so quick taps can not spend the same points twice. */
class Garden(private val dao: GardenDao, private val progress: Flow<Progress>) {
    private val mutex = Mutex()
    val plots: Flow<List<Plot>> = dao.plots()

    /** Puts [item] on a plot of this month, or empties it. Returns null when nothing changed. */
    suspend fun change(cell: Int, item: GardenItem?): GardenChange? = mutex.withLock {
        val progress = progress.first()
        val all = plots.first()
        val month = YearMonth.from(progress.today).toString()
        val before = all.find { it.month == month && it.cell == cell }
        val land = Land.of(cell) ?: return null
        if (before?.item == item?.name) return null
        if (item != null && land.missing(all) > 0) return null
        if (item != null && !Wallet(progress, all - setOfNotNull(before)).affords(item)) return null
        dao.change(month, cell, item?.let { Plot(month, cell, it.name, fullness(progress.streak)) })
        GardenChange(month, cell, before)
    }

    suspend fun undo(change: GardenChange) = mutex.withLock {
        dao.change(change.month, change.cell, change.before)
    }

    companion object {
        /** A longer streak plants a fuller patch. */
        fun fullness(streak: Int): Int = when {
            streak < 4 -> 1
            streak < 10 -> 2
            else -> 3
        }
    }
}
