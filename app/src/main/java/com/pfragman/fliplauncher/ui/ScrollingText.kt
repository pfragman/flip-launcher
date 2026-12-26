package com.pfragman.fliplauncher.ui

import android.text.TextUtils
import android.widget.TextView

/**
 * On the selected row a text that does not fit scrolls slowly past, again and again; on every
 * other row it is cut with dots at [cut]. A text that fits stays still either way.
 */
class ScrollingText(private val view: TextView, private val cut: TextUtils.TruncateAt) {
    // Android only scrolls a text that is focused or selected, and here the row has the focus.
    private val start = Runnable { view.isSelected = true }

    init {
        view.marqueeRepeatLimit = -1
    }

    /** Call when the row is selected or left, and when its text changes: each time the text first stands still. */
    fun update(rowSelected: Boolean) {
        view.removeCallbacks(start)
        view.isSelected = false
        view.ellipsize = if (rowSelected) TextUtils.TruncateAt.MARQUEE else cut
        if (rowSelected) {
            view.postDelayed(start, START_DELAY_MS)
        }
    }

    private companion object {
        /** Android pauses between rounds but not before the first, which hid the first letters. */
        const val START_DELAY_MS = 1000L
    }
}
