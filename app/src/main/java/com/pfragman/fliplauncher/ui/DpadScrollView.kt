package com.pfragman.fliplauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.FocusFinder
import android.widget.ScrollView

/**
 * ScrollView that releases a D-pad key when there is no further row in that direction,
 * so the activity's edge navigation (e.g. DOWN from the last row returns to Main) still works.
 * Before releasing it, it first scrolls to the edge so content without rows (a preview) is seen.
 */
class DpadScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ScrollView(context, attrs) {

    override fun arrowScroll(direction: Int): Boolean {
        val focused = findFocus()?.takeIf { it != this }
        val next = FocusFinder.getInstance().findNextFocus(this, focused, direction)
        if (next == null) {
            return revealEdge(direction)
        }
        return super.arrowScroll(direction)
    }

    private fun revealEdge(direction: Int): Boolean {
        val towardsTop = direction == FOCUS_UP
        if (!canScrollVertically(if (towardsTop) -1 else 1)) {
            return false
        }
        val bottom = (getChildAt(0)?.height ?: 0) - height + paddingTop + paddingBottom
        scrollTo(0, if (towardsTop) 0 else bottom.coerceAtLeast(0))
        return true
    }
}
