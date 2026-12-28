package io.github.faiqunnabil.fleureau.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.garden.Land
import io.github.faiqunnabil.fleureau.weather.Sky

private const val LAND_WIDTH = 1008f
private const val MARGIN = 56f
private const val HEADER = 216f
private const val GAP = 20f
private const val CORNER = 36f
private const val LARGEST_TITLE = 68f

/** One month of the garden as a picture to keep. */
data class GardenCard(val title: String, val month: String, val plots: List<Plot>, val pets: List<Pet>) {
    val lands: List<Land> get() = Land.entries.filter { land -> plots.any { it in land } }
}

/** Slow enough to need a background thread. */
internal fun GardenCard.paint(context: Context, dayTime: DayTime, sky: Sky): Bitmap {
    val spots = spots(lands.size)
    val bitmap = createBitmap((LAND_WIDTH + 2 * MARGIN).toInt(), (spots.maxOf { it.bottom } + MARGIN).toInt())
    val canvas = Canvas(bitmap)
    val linen = BitmapFactory.decodeResource(context.resources, R.drawable.linen)
    canvas.drawPaint(Paint().apply { shader = BitmapShader(linen, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) })
    val stitches = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Thread.DeepLavender.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(18f, 14f), 0f)
    }
    val inset = MARGIN / 2
    canvas.drawRoundRect(inset, inset, bitmap.width - inset, bitmap.height - inset, CORNER, CORNER, stitches)
    canvas.drawHeader(context, this)

    val painter = GardenPainter(context)
    lands.zip(spots).forEachIndexed { index, (land, spot) ->
        val picture = painter.paint(
            land,
            plots,
            if (index == 0) pets else emptyList(),
            showEmptyPlots = false,
            dayTime,
            sky
        )
        Canvas(picture).drawDrops(sky, picture.width.toFloat(), picture.height.toFloat())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                val scale = spot.width() / picture.width
                setLocalMatrix(
                    Matrix().apply {
                        setScale(scale, scale)
                        postTranslate(spot.left, spot.top)
                    }
                )
            }
        }
        canvas.drawRoundRect(spot, CORNER, CORNER, paint)
    }
    return bitmap
}

private fun Canvas.drawHeader(context: Context, card: GardenCard) {
    val letters = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Thread.Navy.toArgb()
        textAlign = Paint.Align.CENTER
        typeface = context.resources.getFont(R.font.grandstander)
        fontVariationSettings = "'wght' 600"
        textSize = LARGEST_TITLE
    }
    letters.textSize *= (LAND_WIDTH / letters.measureText(card.title)).coerceAtMost(1f)
    drawText(card.title, width / 2f, 124f, letters)
    letters.color = Thread.DeepLavender.toArgb()
    letters.textSize = 42f
    drawText(card.month, width / 2f, 184f, letters)
}

/** One or two lands below each other. The third one shares its line with the second. */
private fun spots(lands: Int): List<RectF> {
    fun spot(left: Float, top: Float, width: Float) =
        RectF(left, top, left + width, top + width * Land.HEIGHT / Land.WIDTH)
    val first = spot(MARGIN, HEADER, LAND_WIDTH)
    val below = first.bottom + GAP
    val half = (LAND_WIDTH - GAP) / 2
    return when (lands) {
        1 -> listOf(first)
        2 -> listOf(first, spot(MARGIN, below, LAND_WIDTH))
        else -> listOf(first, spot(MARGIN, below, half), spot(MARGIN + half + GAP, below, half))
    }
}
