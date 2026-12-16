package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.view.View
import com.pfragman.fliplauncher.R

/** One sub-menu of the Settings page. */
interface SettingsSection {
    val root: View

    /** Short line shown under this section's entry in the top menu. */
    fun summary(): String

    fun render()

    fun firstRow(): View
}

internal fun Context.onOff(enabled: Boolean): String {
    return getString(if (enabled) R.string.settings_on else R.string.settings_off)
}
