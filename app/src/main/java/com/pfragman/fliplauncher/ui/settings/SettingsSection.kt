package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.view.View
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.ui.SettingsItemView

/**
 * One sub-menu of the Settings page, created when the user first opens it. The word or two shown next
 * to its entry in the top menu comes from the section's companion `summary`, which needs no views.
 */
interface SettingsSection {
    val root: View

    fun render()

    fun firstRow(): View

    /** What the left modifier key does on [row], if anything. */
    fun leftKeyLabel(row: SettingsItemView): String? = null

    fun onLeftKey(row: SettingsItemView) = Unit
}

/**
 * The value after [current] for [direction] 1, the one before it for -1, in a cycle that only
 * knows how to go forward: going back walks forward until the next step would be [current].
 */
internal fun <T> stepped(current: T, direction: Int, next: (T) -> T): T {
    if (direction >= 0) {
        return next(current)
    }
    var candidate = current
    repeat(MAX_CYCLE) {
        val following = next(candidate)
        if (following == current) {
            return candidate
        }
        candidate = following
    }
    return current
}

private const val MAX_CYCLE = 64

internal fun Context.onOff(enabled: Boolean): String {
    return getString(if (enabled) R.string.settings_on else R.string.settings_off)
}
