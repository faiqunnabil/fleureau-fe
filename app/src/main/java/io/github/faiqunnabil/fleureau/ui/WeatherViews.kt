package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.weather.Sky
import io.github.faiqunnabil.fleureau.weather.Weather
import kotlin.random.Random

private const val DROPS = 60
private val linkStyle = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
private val thread = Color(0xFFE6EEFF)

private val Sky.label: Int
    @StringRes get() = when (this) {
        Sky.CLEAR -> R.string.weather_clear
        Sky.CLOUDY -> R.string.weather_cloudy
        Sky.FOG -> R.string.weather_fog
        Sky.RAIN -> R.string.weather_rain
        Sky.STORM -> R.string.weather_storm
    }

/** Heat comes with a nudge to drink, but not to someone who is [fasting]. */
@Composable
internal fun WeatherLine(city: String, weather: Weather, fasting: Boolean) {
    Text(
        if (weather.hot && !fasting) {
            stringResource(R.string.weather_hot, city, weather.temperature)
        } else {
            stringResource(R.string.weather_now, city, weather.temperature, stringResource(weather.sky.label))
        },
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

/** Falling stitches. They stand still when animations are switched off on the phone. */
@Composable
internal fun Rain(modifier: Modifier = Modifier) {
    val drops = remember { Random(7).let { random -> List(DROPS) { Offset(random.nextFloat(), random.nextFloat()) } } }
    val fall by rememberInfiniteTransition(label = "rain")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1_300, easing = LinearEasing)), label = "fall")
    Canvas(modifier) {
        drawRect(Thread.Navy, alpha = .16f)
        val length = 12.dp.toPx()
        val slant = length / 4
        drops.forEach { drop ->
            val y = (drop.y + fall) % 1 * (size.height + length) - length
            val x = drop.x * (size.width + slant)
            drawLine(thread, Offset(x, y), Offset(x - slant, y + length), 1.8.dp.toPx(), StrokeCap.Round, alpha = .8f)
        }
    }
}
