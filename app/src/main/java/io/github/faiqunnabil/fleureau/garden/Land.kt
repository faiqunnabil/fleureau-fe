package io.github.faiqunnabil.fleureau.garden

import io.github.faiqunnabil.fleureau.data.Plot

/** Where a plot lies in the picture of its land. Row 0 is at the back. */
data class Place(
    val cell: Int,
    val row: Int,
    val column: Int,
    val left: Float,
    val top: Float,
    val width: Float,
    val depth: Float
) {
    val centre: Float get() = left + width / 2
    val foot: Float get() = top + depth * .86f
}

/**
 * The parts of the garden, each as big as one screen. Planted gardens and the partner's phone refer to the cells, so
 * a cell never moves to another land.
 */
enum class Land(val places: List<Place>) {
    FIELD(
        meadow(firstColumn = 0) { Place(it.cell, it.row, it.column, it.column * 72f, it.top, 72f, it.depth) }
    ),
    RIVERSIDE(
        meadow(firstColumn = 7, columns = 6) {
            val beyondRiver = if (it.column < 2) 2f else 124f
            Place(it.cell, it.row, it.column, beyondRiver + it.column * 63, it.top, 63f, it.depth)
        }
    ),
    HILL(
        terrace(cell = 91, row = 0, columns = 4, left = 62f, top = 166f, width = 76f, depth = 52f) +
            terrace(cell = 99, row = 2, columns = 5, left = 30f, top = 298f, width = 76f, depth = 59f) +
            terrace(cell = 109, row = 4, columns = 6, left = 4f, top = 444f, width = 73f, depth = 57f)
    );

    private val cells = places.mapTo(mutableSetOf(), Place::cell)

    operator fun contains(plot: Plot): Boolean = plot.cell in cells

    /**
     * How many plots of the land before still have to be filled. Zero means open. Whatever was planted here keeps the
     * land open, also when the partner takes their plants away.
     */
    fun missing(plots: List<Plot>): Int {
        val before = entries.getOrNull(ordinal - 1) ?: return 0
        if (plots.any { it in this }) return 0
        val best = plots.filter { it in before }.groupingBy { it.month }.eachCount().values.maxOrNull() ?: 0
        return (PLOTS_TO_OPEN - best).coerceAtLeast(0)
    }

    companion object {
        const val WIDTH = 504f
        const val HEIGHT = 560f
        const val PLOTS_TO_OPEN = 20

        fun of(cell: Int): Land? = entries.find { cell in it.cells }
    }
}

private const val MEADOW_ROWS = 7

/** The first garden had 13 columns. The first two lands share its cells. */
private const val MEADOW_COLUMNS = 13

private fun meadow(firstColumn: Int, columns: Int = 7, place: (Place) -> Place): List<Place> {
    fun top(row: Int) = 150f + row * 50 + row * row * 1.2f
    return (0 until MEADOW_ROWS).flatMap { row ->
        (0 until columns).map { column ->
            val cell = row * MEADOW_COLUMNS + firstColumn + column
            place(Place(cell, row, column, 0f, top(row), 0f, top(row + 1) - top(row)))
        }
    }
}

private fun terrace(
    cell: Int,
    row: Int,
    columns: Int,
    left: Float,
    top: Float,
    width: Float,
    depth: Float
): List<Place> = List(columns * 2) {
    val column = it % columns
    val step = it / columns
    Place(cell + it, row + step, column, left + column * width, top + step * depth, width, depth)
}
