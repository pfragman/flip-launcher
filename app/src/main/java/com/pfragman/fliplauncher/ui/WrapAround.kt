package com.pfragman.fliplauncher.ui

import android.view.KeyEvent

/** Where focus lands when a direction key is pressed at the edge of a list or grid: the opposite edge. */
object WrapAround {

    /** The far end of a list of [count] rows when [keyCode] moves past [position]; null when it does not. */
    fun listTarget(position: Int, count: Int, keyCode: Int): Int? {
        if (count < 2 || position !in 0 until count) {
            return null
        }
        return when {
            keyCode == KeyEvent.KEYCODE_DPAD_UP && position == 0 -> count - 1
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN && position == count - 1 -> 0
            else -> null
        }
    }

    /**
     * The cell on the opposite side of the same row or column when [keyCode] moves past the edge
     * of a grid filled row by row; null when the key stays inside the grid or there is nowhere to wrap to.
     */
    fun gridTarget(index: Int, columns: Int, count: Int, keyCode: Int): Int? {
        if (columns < 1 || index !in 0 until count) {
            return null
        }
        val column = index % columns
        val rowStart = index - column
        val rowEnd = minOf(rowStart + columns, count) - 1
        val lastInColumn = column + ((count - 1 - column) / columns) * columns
        val target = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> rowEnd.takeIf { index == rowStart }
            KeyEvent.KEYCODE_DPAD_RIGHT -> rowStart.takeIf { index == rowEnd }
            KeyEvent.KEYCODE_DPAD_UP -> lastInColumn.takeIf { index == column }
            KeyEvent.KEYCODE_DPAD_DOWN -> column.takeIf { index == lastInColumn }
            else -> null
        }
        return target?.takeIf { it != index }
    }
}
