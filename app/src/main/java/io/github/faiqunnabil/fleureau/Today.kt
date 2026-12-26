package io.github.faiqunnabil.fleureau

import io.github.faiqunnabil.fleureau.data.Drink
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings
import java.time.Instant

/** What the home screen and the widget show. */
data class Today(val settings: ReminderSettings, val nextAt: Instant?, val drinks: List<Drink>, val endsAt: Instant) {
    val totalMl: Int get() = drinks.sumOf(Drink::ml)
    val progress: Float get() = (totalMl.toFloat() / settings.dailyTargetMl).coerceAtMost(1f)
}
