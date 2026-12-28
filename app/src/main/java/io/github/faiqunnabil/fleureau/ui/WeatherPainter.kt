package io.github.faiqunnabil.fleureau.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withClip
import androidx.core.graphics.withRotation
import androidx.core.graphics.withScale
import io.github.faiqunnabil.fleureau.weather.Sky
import kotlin.random.Random

/** Everything here is measured on a picture this wide. The home scene and the lands have their sky in the same place. */
private const val WIDTH = 360f
private const val HORIZON = 72f
private val white = Color(0xFFFFFDF6)
private val grey = Color(0xFFC3C7D6)
private val dark = Color(0xFF9298B2)
private val mist = Color(0xFFF0F0F4)
private val sun = Color(0xFFF8CE62)
private val rain = Color(0xFFE6EEFF)

/** Middle, height and size of each cloud. */
private val fewClouds = listOf(Triple(52f, 25f, 1f), Triple(168f, 15f, .75f), Triple(292f, 30f, 1.1f))
private val manyClouds = listOf(
    Triple(20f, 12f, 1.3f),
    Triple(110f, 9f, 1.4f),
    Triple(205f, 12f, 1.3f),
    Triple(310f, 9f, 1.5f),
    Triple(62f, 34f, 1.2f),
    Triple(165f, 32f, 1f),
    Triple(285f, 38f, 1.4f)
)

internal val Sky.falls: Boolean get() = drops > 0
private val Sky.drops: Int
    get() = when (this) {
        Sky.DRIZZLE -> 26
        Sky.RAIN -> 60
        Sky.STORM -> 90
        else -> 0
    }

private fun fill(color: Color) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toArgb() }

private fun thread(color: Color, width: Float) = fill(color).apply {
    style = Paint.Style.STROKE
    strokeWidth = width
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
}

private fun Color.under(light: Color) = Color(red * light.red, green * light.green, blue * light.blue, alpha)

/** Sun, clouds and lightning. Belongs behind animals and plants. */
internal fun Canvas.drawSky(sky: Sky, dayTime: DayTime, width: Float) = withScale(width / WIDTH, width / WIDTH) {
    if (sky == Sky.HOT && dayTime == DayTime.DAY) drawSun()
    if (sky == Sky.FOG) {
        val color = mist.under(dayTime.light)
        drawVeil(color.copy(alpha = .6f), color.copy(alpha = 0f), HORIZON, HORIZON * 3)
    }
    val color = when (sky) {
        Sky.CLOUDY -> white
        Sky.OVERCAST, Sky.DRIZZLE -> grey
        Sky.RAIN, Sky.STORM -> dark
        else -> return@withScale
    }.under(dayTime.light)
    if (sky != Sky.CLOUDY) {
        drawVeil(color.copy(alpha = .85f), color.copy(alpha = 0f), HORIZON * .55f, HORIZON * 1.4f)
    }
    if (sky == Sky.STORM) drawLightning()
    (if (sky == Sky.CLOUDY) fewClouds else manyClouds).forEachIndexed { index, (x, y, size) ->
        val shade = if (sky == Sky.CLOUDY) 0f else .05f + index % 3 * .06f
        drawCloud(x, y, size, lerp(color, Thread.Navy, shade), index)
    }
}

/** A cloud of short stitches, like the ones that are part of the backgrounds. */
private fun Canvas.drawCloud(x: Float, y: Float, size: Float, color: Color, seed: Int) {
    val random = Random(seed)
    val shape = Path().apply {
        addOval(RectF(x - 44 * size, y - 5 * size, x + 44 * size, y + 11 * size), Path.Direction.CW)
        addOval(RectF(x - 28 * size, y - 13 * size, x + 6 * size, y + 8 * size), Path.Direction.CW)
        addOval(RectF(x - 6 * size, y - 10 * size, x + 28 * size, y + 8 * size), Path.Direction.CW)
    }
    drawPath(shape, fill(color))
    withClip(shape) {
        repeat((130 * size).toInt()) {
            val shade = lerp(color, if (it % 2 == 0) Color.White else Thread.Navy, random.nextFloat() * .13f)
            val left = x + (random.nextFloat() * 96 - 52) * size
            val line = y + (random.nextFloat() * 24 - 13) * size
            drawLine(left, line, left + 6 + random.nextFloat() * 9, line, thread(shade, 1.6f))
        }
    }
}

private fun Canvas.drawSun() {
    val x = 326f
    val y = 27f
    drawCircle(x, y, 13f, fill(sun))
    val ray = thread(sun, 2.4f)
    repeat(12) {
        withRotation(it * 30f, x, y) { drawLine(x, y - 17, x, y - if (it % 2 == 0) 24 else 21, ray) }
    }
    val stitches = thread(Color(0xFFE9A93C), 1.2f)
    repeat(18) {
        withRotation(it * 20f, x, y) { drawLine(x - 1, y - 11, x + 1, y - 11, stitches) }
    }
}

/** At the edge, where it never strikes an animal. */
private fun Canvas.drawLightning() {
    val bolt = Path().apply {
        moveTo(334f, 44f)
        lineTo(322f, 67f)
        lineTo(333f, 66f)
        lineTo(321f, 93f)
    }
    drawPath(bolt, thread(Color(0xFFE9A93C), 5.5f))
    drawPath(bolt, thread(Color(0xFFFFE48F), 3f))
}

/** The light and the fog in front of everything. */
internal fun Canvas.drawAir(sky: Sky, dayTime: DayTime, width: Float, height: Float) {
    val tint = when (sky) {
        Sky.HOT -> if (dayTime == DayTime.NIGHT) null else sun.copy(alpha = .14f)
        Sky.OVERCAST -> Thread.Navy.copy(alpha = .07f)
        Sky.DRIZZLE -> Thread.Navy.copy(alpha = .1f)
        Sky.RAIN -> Thread.Navy.copy(alpha = .16f)
        Sky.STORM -> Thread.Navy.copy(alpha = .26f)
        else -> null
    }
    if (tint != null) drawRect(0f, 0f, width, height, fill(tint))
    if (sky ==
        Sky.FOG
    ) {
        withScale(width / WIDTH, width / WIDTH) { drawFog(mist.under(dayTime.light), height * WIDTH / width) }
    }
}

private fun Canvas.drawFog(color: Color, height: Float) {
    drawVeil(color.copy(alpha = .38f), color.copy(alpha = .16f), 0f, height)
    val random = Random(3)
    repeat(46) {
        val y = height * random.nextFloat()
        val left = random.nextFloat() * (WIDTH + 80) - 80
        val stitch = color.copy(alpha = .42f - .22f * y / height)
        drawLine(left, y, left + 50 + random.nextFloat() * 90, y, thread(stitch, 3.5f))
    }
}

private fun Canvas.drawVeil(from: Color, to: Color, top: Float, bottom: Float) {
    val veil = Paint().apply {
        shader = LinearGradient(0f, top, 0f, bottom, from.toArgb(), to.toArgb(), Shader.TileMode.CLAMP)
    }
    drawRect(0f, 0f, WIDTH, bottom, veil)
}

/** Falling stitches. No drop crosses the edge, so that copies of this can follow each other down without a seam. */
internal fun Canvas.drawDrops(sky: Sky, width: Float, height: Float) = withScale(width / WIDTH, width / WIDTH) {
    val random = Random(7)
    val length = if (sky == Sky.DRIZZLE) 7f else 12f
    val lowest = height * WIDTH / width - length
    val paint = thread(rain.copy(alpha = .8f), if (sky == Sky.DRIZZLE) 1.4f else 1.8f)
    repeat(sky.drops) {
        val x = random.nextFloat() * (WIDTH + length / 4)
        val y = random.nextFloat() * lowest
        drawLine(x, y, x - length / 4, y + length, paint)
    }
}
