package io.github.faiqunnabil.fleureau

import io.github.faiqunnabil.fleureau.data.Flare
import io.github.faiqunnabil.fleureau.data.Plot
import io.github.faiqunnabil.fleureau.progress.Progress

/** What the garden, history and flare screens show. [missedSlots] covers the last 30 days. */
data class Journal(
    val progress: Progress,
    val plots: List<Plot> = emptyList(),
    val flares: List<Flare> = emptyList(),
    val missedSlots: List<Long> = emptyList()
)
