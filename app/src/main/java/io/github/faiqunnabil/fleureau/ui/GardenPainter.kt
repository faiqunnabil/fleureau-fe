package io.github.faiqunnabil.fleureau.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Pose
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.garden.Garden
import io.github.faiqunnabil.fleureau.garden.GardenGroup
import io.github.faiqunnabil.fleureau.garden.GardenItem
import io.github.faiqunnabil.fleureau.garden.gardenItem
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.sin

/** An animal in a picture. Only animals of connected phones carry a [name]. */
data class Pet(val animal: Animal, val name: String? = null)

/** Measures of the drawn garden, in its own units. Plots get deeper towards the front. */
internal object GardenPlan {
    const val WIDTH = 936f
    const val HEIGHT = 560f
    const val PLOT_WIDTH = WIDTH / Garden.COLUMNS

    fun top(row: Int): Float = 150f + row * 50 + row * row * 1.3f

    fun depth(row: Int): Float = top(row + 1) - top(row)
}

private const val PIXELS_PER_UNIT = 2
private const val FLOWERS_ACROSS = 7
private const val FLOWERS_DEEP = 4
private const val FLOWERS_PER_PLOT = FLOWERS_ACROSS * FLOWERS_DEEP
private val flowersByFullness = mapOf(1 to 10, 2 to 18, 3 to FLOWERS_PER_PLOT)

/** Paints a whole month into one picture. Slow enough to need a background thread. */
internal class GardenPainter(private val context: Context) {
    private val pictures = ConcurrentHashMap<String, Bitmap>()
    private val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(255, 250, 240)
        style = Paint.Style.STROKE
        strokeWidth = 2f
        pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
    }

    private val cloth = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Thread.Paper.toArgb() }
    private val letters = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Thread.Navy.toArgb()
        textAlign = Paint.Align.CENTER
        textSize = 25f
        typeface = context.resources.getFont(R.font.grandstander)
        fontVariationSettings = "'wght' 600"
    }

    fun paint(plots: List<Plot>, pets: List<Pet>, showEmptyPlots: Boolean): Bitmap {
        val bitmap = createBitmap(
            GardenPlan.WIDTH.toInt() * PIXELS_PER_UNIT,
            GardenPlan.HEIGHT.toInt() * PIXELS_PER_UNIT
        )
        val canvas = Canvas(bitmap)
        canvas.scale(PIXELS_PER_UNIT.toFloat(), PIXELS_PER_UNIT.toFloat())
        canvas.drawBitmap(
            picture("garden/backdrop.webp"),
            null,
            area(0f, 0f, GardenPlan.WIDTH, GardenPlan.HEIGHT),
            smooth
        )

        val filled = plots.associateBy { it.cell }
        val layers = mutableListOf<Pair<Float, () -> Unit>>()
        repeat(Garden.CELLS) { cell ->
            val plot = filled[cell]
            val item = plot?.gardenItem
            val left = cell % Garden.COLUMNS * GardenPlan.PLOT_WIDTH
            val row = cell / Garden.COLUMNS
            val top = GardenPlan.top(row)
            when {
                item == null -> if (showEmptyPlots) layers += top to { canvas.drawEmpty(left, row) }

                item.group == GardenGroup.FLOWER -> {
                    val behind = filled[cell - Garden.COLUMNS]?.gardenItem
                    val low = behind != null && behind.group != GardenGroup.FLOWER
                    layers += flowers(canvas, item, cell, plot.fullness, if (low) 2 else 0)
                }

                else -> layers += (if (item.flat) top else top + GardenPlan.depth(row) * .86f) to
                    { canvas.drawObject(item, left, row) }
            }
        }
        val gap = if (pets.any { it.name != null }) NAMED_PET_GAP else PET_GAP
        pets.forEachIndexed { index, pet ->
            val place = area(210f + index * gap, PET_LINE - PET_SIZE, PET_SIZE, PET_SIZE)
            layers += PET_LINE to { canvas.drawBitmap(picture(pet.animal.asset(Pose.SITTING)), null, place, smooth) }
        }
        layers.sortedBy { it.first }.forEach { (_, draw) -> draw() }
        pets.forEachIndexed { index, pet ->
            pet.name?.let { canvas.drawName(it, 210f + index * gap + PET_SIZE / 2) }
        }
        return bitmap
    }

    private fun Canvas.drawName(name: String, x: Float) {
        val text = TextUtils.ellipsize(name, letters, NAMED_PET_GAP - 24, TextUtils.TruncateAt.END).toString()
        val half = letters.measureText(text) / 2 + 9
        val bottom = PET_LINE - PET_SIZE + 4
        drawRoundRect(RectF(x - half, bottom - 32, x + half, bottom), 12f, 12f, cloth)
        drawText(text, x, bottom - 8, letters)
    }

    private fun Canvas.drawEmpty(left: Float, row: Int) {
        val x = left + GardenPlan.PLOT_WIDTH / 2
        val y = GardenPlan.top(row) + GardenPlan.depth(row) * .6f
        drawOval(x - 22, y - 9, x + 22, y + 9, seam)
    }

    private fun Canvas.drawObject(item: GardenItem, left: Float, row: Int) {
        val wide = item.flat || item.group == GardenGroup.FENCE
        val scale = (GardenPlan.PLOT_WIDTH + 2) / 76 * if (wide) 1f else .82f + row * .04f
        val base = GardenPlan.top(row) + GardenPlan.depth(row) * .86f
        drawItem(item, left + GardenPlan.PLOT_WIDTH / 2, base, scale)
    }

    /** [firstLine] leaves the back of a patch empty, so flowers do not hide an object behind them. */
    private fun flowers(
        canvas: Canvas,
        item: GardenItem,
        cell: Int,
        fullness: Int,
        firstLine: Int
    ): List<Pair<Float, () -> Unit>> {
        val row = cell / Garden.COLUMNS
        val left = cell % Garden.COLUMNS * GardenPlan.PLOT_WIDTH
        val count = flowersByFullness[fullness] ?: FLOWERS_PER_PLOT
        val picked = (firstLine * FLOWERS_ACROSS until FLOWERS_PER_PLOT).filter { it * 11 % FLOWERS_PER_PLOT < count }
        return picked.map { index ->
            val seed = cell * FLOWERS_PER_PLOT + index
            val line = index / FLOWERS_ACROSS
            val shift = if (line % 2 == 1) .75f else .25f
            val y = GardenPlan.top(row) + (line + .75f + noise(seed, 1) * .5f) / FLOWERS_DEEP * GardenPlan.depth(row)
            val x = left + (index % FLOWERS_ACROSS + shift + (noise(seed, 2) - .5f) * .5f) / FLOWERS_ACROSS *
                GardenPlan.PLOT_WIDTH
            val scale = (.56f + row * .055f) * (.9f + noise(seed, 3) * .2f)
            y to { canvas.drawItem(item, x, y, scale, lean = seed % 4) }
        }
    }

    private fun Canvas.drawItem(item: GardenItem, x: Float, y: Float, scale: Float, lean: Int = 0) {
        withTranslation(x, y) {
            if (lean > 0) rotate((lean - 1.5f) * 4)
            scale(if (lean % 2 == 1) -scale else scale, scale)
            drawBitmap(picture(item.asset), null, area(-42f, -126f, 84f, 136f), smooth)
        }
    }

    private fun picture(asset: String): Bitmap = pictures.getOrPut(asset) { loadPicture(context, asset) }

    private fun area(left: Float, top: Float, width: Float, height: Float) =
        RectF(left, top, left + width, top + height)

    /** The same number between 0 and 1 for the same flower every time. */
    private fun noise(seed: Int, salt: Int): Float {
        val value = sin(seed * 127.1 + salt * 311.7) * 43_758.5
        return (value - floor(value)).toFloat()
    }

    private companion object {
        const val PET_LINE = 158f
        const val PET_SIZE = 84f
        const val PET_GAP = 78f
        const val NAMED_PET_GAP = 190f
    }
}
