package com.pfragman.fliplauncher.data

/**
 * How the favorites grid looks. 3 x 4 matches the phone keypad (1-9, *, 0, #); bigger grids
 * have cells without a key, which the D-pad still reaches.
 */
data class FavoritesOptions(
    val columns: Int = 3,
    val rows: Int = 4,
    val showNames: Boolean = false,
    val showKeys: Boolean = false
) {
    val capacity: Int get() = columns * rows

    fun withNextColumns(): FavoritesOptions = copy(columns = next(columns, COLUMN_CHOICES))

    fun withNextRows(): FavoritesOptions = copy(rows = next(rows, ROW_CHOICES))

    private fun next(current: Int, choices: IntRange): Int {
        return if (current >= choices.last) choices.first else (current + 1).coerceAtLeast(choices.first)
    }

    companion object {
        val COLUMN_CHOICES = 2..4
        val ROW_CHOICES = 2..6
    }
}
