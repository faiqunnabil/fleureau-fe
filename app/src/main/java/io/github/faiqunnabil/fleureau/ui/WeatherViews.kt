package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.weather.Sky
import io.github.faiqunnabil.fleureau.weather.Weather
import kotlinx.coroutines.delay

private const val FALL_MS = 1_300L

/** About 20 pictures a second. Every screen refresh would cost far more battery than rain is worth. */
private const val STEP_MS = 40L
private val linkStyle = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))

internal val Sky.label: Int
    @StringRes get() = when (this) {
        Sky.CLEAR -> R.string.weather_clear
        Sky.HOT -> R.string.weather_hot
        Sky.CLOUDY -> R.string.weather_cloudy
        Sky.OVERCAST -> R.string.weather_overcast
        Sky.FOG -> R.string.weather_fog
        Sky.DRIZZLE -> R.string.weather_drizzle
        Sky.RAIN -> R.string.weather_rain
        Sky.STORM -> R.string.weather_storm
    }

/** Heat comes with a nudge to drink, but not to someone who is [fasting]. */
@Composable
internal fun WeatherLine(city: String, weather: Weather, fasting: Boolean) {
    val text = if (weather.hot && !fasting) R.string.weather_nudge else R.string.weather_now
    Text(
        stringResource(text, city, weather.temperature, stringResource(weather.sky.label)),
        Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium
    )
}

/** The licence of the forecast asks for a link. */
@Composable
internal fun WeatherSource() {
    val credit = stringResource(R.string.weather_source)
    Text(
        buildAnnotatedString {
            withLink(LinkAnnotation.Url("https://open-meteo.com", linkStyle)) { append(credit) }
        },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall
    )
}

/** Keeps many stitches as one picture, so that they are not drawn again while something else moves. */
internal fun Modifier.drawnOnce() = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)

/**
 * The falling drops, drawn once and then only moved, which takes far less work. They stand still when animations are
 * switched off on the phone, and stop with the screen.
 */
@Composable
internal fun Rain(sky: Sky, modifier: Modifier = Modifier) {
    val fall = produceState(0f) {
        while (coroutineContext[MotionDurationScale]?.scaleFactor != 0f) {
            value = withInfiniteAnimationFrameMillis { it % FALL_MS / FALL_MS.toFloat() }
            delay(STEP_MS)
        }
    }
    Box(modifier.clipToBounds()) {
        listOf(0, 1).forEach { ahead ->
            val sheet = Modifier.fillMaxSize().graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                translationY = (fall.value - ahead) * size.height
            }
            Canvas(sheet) { drawIntoCanvas { it.nativeCanvas.drawDrops(sky, size.width, size.height) } }
        }
    }
}
