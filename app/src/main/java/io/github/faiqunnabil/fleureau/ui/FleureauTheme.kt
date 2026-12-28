package io.github.faiqunnabil.fleureau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.faiqunnabil.fleureau.R

internal object Thread {
    val Linen = Color(0xFFF1E8D8)
    val Paper = Color(0xFFFCF7EE)
    val Navy = Color(0xFF24305E)
    val SoftNavy = Color(0xFF56608A)
    val Lavender = Color(0xFFA592D6)
    val PaleLavender = Color(0xFFE4DBF4)
    val DeepLavender = Color(0xFF6F5AA8)
    val Green = Color(0xFF4F6E45)
    val Seam = Color(0xFFD9CBB2)
    val Error = Color(0xFF9C3348)
    val PaleRose = Color(0xFFF6DFDD)
    val Rose = Color(0xFFDDA9AC)
}

private val colors = lightColorScheme(
    primary = Thread.Navy,
    onPrimary = Color.White,
    primaryContainer = Thread.PaleLavender,
    onPrimaryContainer = Thread.Navy,
    secondary = Thread.DeepLavender,
    onSecondary = Color.White,
    secondaryContainer = Thread.PaleLavender,
    onSecondaryContainer = Thread.Navy,
    tertiary = Thread.Green,
    onTertiary = Color.White,
    tertiaryContainer = Thread.PaleLavender,
    onTertiaryContainer = Thread.Navy,
    background = Thread.Linen,
    onBackground = Thread.Navy,
    surface = Thread.Paper,
    onSurface = Thread.Navy,
    onSurfaceVariant = Thread.SoftNavy,
    surfaceContainerLowest = Thread.Paper,
    surfaceContainerLow = Thread.Paper,
    surfaceContainer = Thread.Paper,
    surfaceContainerHigh = Thread.Paper,
    surfaceContainerHighest = Thread.PaleLavender,
    outline = Thread.SoftNavy,
    outlineVariant = Thread.Seam,
    error = Thread.Error
)

@OptIn(ExperimentalTextApi::class)
private fun variable(resource: Int, weight: Int) =
    Font(resource, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private val heading = FontFamily(variable(R.font.grandstander, 600), variable(R.font.grandstander, 700))
private val body = FontFamily(
    variable(R.font.albert_sans, 400),
    variable(R.font.albert_sans, 500),
    variable(R.font.albert_sans, 600)
)

private fun heading(size: Int, line: Int, weight: Int = 600) =
    TextStyle(fontFamily = heading, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp)

private fun body(size: Int, line: Int, weight: Int = 400) =
    TextStyle(fontFamily = body, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp)

private val typography = Typography(
    displayLarge = heading(64, 68, 700),
    displayMedium = heading(56, 60, 700),
    headlineMedium = heading(28, 34),
    headlineSmall = heading(24, 30),
    titleLarge = heading(22, 28),
    titleMedium = heading(18, 24),
    bodyLarge = body(17, 24),
    bodyMedium = body(15, 21),
    bodySmall = body(14, 20),
    labelLarge = body(16, 22, 600),
    labelMedium = body(14, 18, 600)
)

private val shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Light only: the whole look is embroidery on linen. */
@Composable
fun FleureauTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes) {
        CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
    }
}

private const val LARGEST_LABEL = 1.2f

/** For labels in places that cannot grow, such as tabs. */
@Composable
internal fun LimitedFontScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val limited = Density(density.density, density.fontScale.coerceAtMost(LARGEST_LABEL))
    CompositionLocalProvider(LocalDensity provides limited, content = content)
}

/** Scrolls below the status bar instead of behind it. */
@Composable
internal fun Modifier.scrollingPage(): Modifier =
    fillMaxSize().linen().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp)

/** Woven linen, the cloth everything is stitched on. */
@Composable
internal fun Modifier.linen(): Modifier {
    val resources = LocalResources.current
    val cloth = remember(resources) {
        ShaderBrush(
            ImageShader(
                ImageBitmap.imageResource(resources, R.drawable.linen),
                TileMode.Repeated,
                TileMode.Repeated
            )
        )
    }
    return background(cloth)
}
