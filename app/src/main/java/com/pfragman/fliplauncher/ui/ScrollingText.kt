package com.pfragman.fliplauncher.ui

import android.text.TextUtils
import android.widget.TextView

/**
 * On the selected row a text that does not fit scrolls slowly past, again and again; on every
 * other row it is cut with dots at [cut]. A text that fits stays still either way.
 */
fun TextView.scrollIfCut(rowSelected: Boolean, cut: TextUtils.TruncateAt) {
    ellipsize = if (rowSelected) TextUtils.TruncateAt.MARQUEE else cut
    marqueeRepeatLimit = -1
    // Android only scrolls a text that is focused or selected, and here the row has the focus.
    isSelected = rowSelected
}
