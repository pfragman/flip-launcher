package com.pfragman.fliplauncher.ui

import com.pfragman.fliplauncher.keys.ModifierKey

/** Labels for the bottom modifier key bar; a null side shows nothing. The center key always selects. */
data class ModifierKeys(val left: String? = null, val right: String? = null)

/** A page that puts actions on the phone's left and right modifier keys. */
interface ModifierKeyPage {
    fun modifierKeys(): ModifierKeys

    /** True when the page acted on the key. */
    fun onModifierKey(key: ModifierKey): Boolean
}
