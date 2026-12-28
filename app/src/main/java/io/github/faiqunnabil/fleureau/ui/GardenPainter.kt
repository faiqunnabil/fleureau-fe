package io.github.faiqunnabil.fleureau.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LightingColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Pose
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.garden.GardenGroup
import io.github.faiqunnabil.fleureau.garden.GardenItem
import io.github.faiqunnabil.fleureau.garden.Land
import io.github.faiqunnabil.fleureau.garden.Place
import io.github.faiqunnabil.fleureau.garden.gardenItem
import io.github.faiqunnabil.fleureau.weather.Sky
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.sin

/** An animal in a picture. Only animals of connected phones carry a [name]. */
data class Pet(val animal: Animal, val name: String? = null)

private const val PIXELS_PER_UNIT = 2
private const val FLOWERS_ACROSS = 7
private const val FLOWERS_DEEP = 4
private const val FLOWERS_PER_PLOT = FLOWERS_ACROSS * FLOWERS_DEEP
private val flowersByFullness = mapOf(1 to 10, 2 to 18, 3 to FLOWERS_PER_PLOT)

/** Paints a land into one picture. Slow enough to need a background thread. */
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

    fun paint(
        land: Land,
        plots: List<Plot>,
        pets: List<Pet>,
        showEmptyPlots: Boolean,
        dayTime: DayTime,
        sky: Sky
    ): Bitmap {
        val lit = Paint(smooth).apply { colorFilter = LightingColorFilter(dayTime.light.toArgb(), 0) }
        val petLit = Paint(smooth).apply { colorFilter = LightingColorFilter(dayTime.petLight.toArgb(), 0) }
        val bitmap = createBitmap(Land.WIDTH.toInt() * PIXELS_PER_UNIT, Land.HEIGHT.toInt() * PIXELS_PER_UNIT)
        val canvas = Canvas(bitmap)
        canvas.scale(PIXELS_PER_UNIT.toFloat(), PIXELS_PER_UNIT.toFloat())
        canvas.drawBitmap(
            picture("garden/land_${land.name.lowercase()}${dayTime.landSuffix}.webp"),
            null,
            area(0f, 0f, Land.WIDTH, Land.HEIGHT),
            smooth
        )
        canvas.drawSky(sky, dayTime, Land.WIDTH)

        val filled = plots.associateBy { it.cell }
        val layers = mutableListOf<Pair<Float, () -> Unit>>()
        land.places.forEach { place ->
            val plot = filled[place.cell]
            val item = plot?.gardenItem
            when {
                item == null -> if (showEmptyPlots) layers += place.top to { canvas.drawEmpty(place) }

                item.group == GardenGroup.FLOWER -> {
                    val behind = land.places.find { it.row == place.row - 1 && it.column == place.column }
                    val group = behind?.let { filled[it.cell]?.gardenItem?.group }
                    val low = group != null && group != GardenGroup.FLOWER
                    layers += flowers(canvas, item, place, plot.fullness, if (low) 2 else 0, lit)
                }

                else -> layers += (if (item.flat) place.top else place.foot) to {
                    val glows = dayTime == DayTime.NIGHT && item == GardenItem.GARDEN_LAMP
                    canvas.drawObject(item, place, if (glows) smooth else lit)
                    if (glows) canvas.drawGlow(place)
                }
            }
        }
        val centres = if (pets.size > 1) listOf(95f, 340f) else listOf(330f)
        pets.zip(centres).forEach { (pet, x) ->
            val at = area(x - PET_SIZE / 2, PET_LINE - PET_SIZE, PET_SIZE, PET_SIZE)
            layers += PET_LINE to { canvas.drawBitmap(picture(pet.animal.asset(Pose.SITTING)), null, at, petLit) }
        }
        layers.sortedBy { it.first }.forEach { (_, draw) -> draw() }
        canvas.drawAir(sky, dayTime, Land.WIDTH, Land.HEIGHT)
        pets.zip(centres).forEach { (pet, x) -> pet.name?.let { canvas.drawName(it, x) } }
        return bitmap
    }

    private fun Canvas.drawName(name: String, x: Float) {
        val text = TextUtils.ellipsize(name, letters, NAME_WIDTH, TextUtils.TruncateAt.END).toString()
        val half = letters.measureText(text) / 2 + 9
        val bottom = PET_LINE - PET_SIZE + 4
        drawRoundRect(RectF(x - half, bottom - 32, x + half, bottom), 12f, 12f, cloth)
        drawText(text, x, bottom - 8, letters)
    }

    private fun Canvas.drawEmpty(place: Place) {
        val y = place.top + place.depth * .6f
        drawOval(place.centre - 22, y - 9, place.centre + 22, y + 9, seam)
    }

    private fun Canvas.drawObject(item: GardenItem, place: Place, paint: Paint) {
        val wide = item.flat || item.group == GardenGroup.FENCE || item.group == GardenGroup.CROP
        drawItem(item, place.centre, place.foot, if (wide) (place.width + 2) / 76 else tallScale(place), paint)
    }

    private fun tallScale(place: Place) = (place.width + 2) / 76 * (.82f + place.row * .04f)

    private fun Canvas.drawGlow(place: Place) {
        val y = place.foot - LANTERN_HEIGHT * tallScale(place)
        val colors = intArrayOf(Color.argb(170, 255, 226, 150), Color.argb(60, 255, 214, 130), Color.TRANSPARENT)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(place.centre, y, GLOW, colors, floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        }
        drawCircle(place.centre, y, GLOW, glow)
    }

    /** [firstLine] leaves the back of a patch empty, so flowers do not hide an object behind them. */
    private fun flowers(
        canvas: Canvas,
        item: GardenItem,
        place: Place,
        fullness: Int,
        firstLine: Int,
        paint: Paint
    ): List<Pair<Float, () -> Unit>> {
        val count = flowersByFullness[fullness] ?: FLOWERS_PER_PLOT
        val picked = (firstLine * FLOWERS_ACROSS until FLOWERS_PER_PLOT).filter { it * 11 % FLOWERS_PER_PLOT < count }
        return picked.map { index ->
            val seed = place.cell * FLOWERS_PER_PLOT + index
            val line = index / FLOWERS_ACROSS
            val shift = if (line % 2 == 1) .75f else .25f
            val y = place.top + (line + .75f + noise(seed, 1) * .5f) / FLOWERS_DEEP * place.depth
            val x = place.left + (index % FLOWERS_ACROSS + shift + (noise(seed, 2) - .5f) * .5f) / FLOWERS_ACROSS *
                place.width
            val scale = (.56f + place.row * .055f) * (.9f + noise(seed, 3) * .2f)
            y to { canvas.drawItem(item, x, y, scale, paint, lean = seed % 4) }
        }
    }

    private fun Canvas.drawItem(item: GardenItem, x: Float, y: Float, scale: Float, paint: Paint, lean: Int = 0) {
        withTranslation(x, y) {
            if (lean > 0) rotate((lean - 1.5f) * 4)
            scale(if (lean % 2 == 1) -scale else scale, scale)
            drawBitmap(picture(item.asset), null, area(-42f, -126f, 84f, 136f), paint)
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
        const val NAME_WIDTH = 160f
        const val LANTERN_HEIGHT = 65f
        const val GLOW = 74f
    }
}
