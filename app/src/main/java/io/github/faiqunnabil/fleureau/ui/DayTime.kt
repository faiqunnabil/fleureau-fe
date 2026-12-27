package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import io.github.faiqunnabil.fleureau.R
import java.time.LocalTime
import kotlinx.coroutines.delay

/**
 * The time of day in the pictures. Text, buttons and cards never change with it.
 *
 * Skies and land are drawn for each time. Flowers and objects are drawn once and multiplied by [light], and animals
 * by the softer [petLight], so that their colours stay recognisable.
 */
internal enum class DayTime(
    val light: Color,
    val petLight: Color,
    @param:DrawableRes val sky: Int,
    @param:DrawableRes val homeBack: Int,
    val landSuffix: String
) {
    MORNING(Color(0xFFFFF0E2), Color(0xFFFFF8F0), R.drawable.sky_morning, R.drawable.home_back_morning, "_morning"),
    DAY(Color.White, Color.White, R.drawable.sky_day, R.drawable.home_back, ""),
    AFTERNOON(
        Color(0xFFFFE4CC),
        Color(0xFFFFF0E2),
        R.drawable.sky_afternoon,
        R.drawable.home_back_afternoon,
        "_afternoon"
    ),
    NIGHT(Color(0xFFA4ACDE), Color(0xFFD2D6F0), R.drawable.sky_night, R.drawable.home_back_night, "_night");

    companion object {
        fun of(time: LocalTime): DayTime = when (time.hour) {
            in 5..9 -> MORNING
            in 10..14 -> DAY
            in 15..17 -> AFTERNOON
            else -> NIGHT
        }
    }
}

@Composable
internal fun currentDayTime(): State<DayTime> = produceState(DayTime.of(LocalTime.now())) {
    while (true) {
        value = DayTime.of(LocalTime.now())
        delay(1_000)
    }
}
