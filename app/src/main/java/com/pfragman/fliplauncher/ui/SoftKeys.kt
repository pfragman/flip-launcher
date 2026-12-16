package com.pfragman.fliplauncher.ui

import android.view.KeyEvent

enum class SoftKey { LEFT, RIGHT }

/** Labels for the bottom soft-key bar; a null side shows nothing. The center key always selects. */
data class SoftKeys(val left: String? = null, val right: String? = null)

/** A page that puts actions on the phone's left and right soft keys. */
interface SoftKeyPage {
    fun softKeys(): SoftKeys

    /** True when the page acted on the key. */
    fun onSoftKey(key: SoftKey): Boolean
}

/**
 * Which key codes the phone's soft keys and center key send. Null means the built-in guesses,
 * which cover the Kyocera keypad (F1/F2) and the standard Android soft-key codes; users whose
 * phone sends something else pick their own in Settings.
 */
data class SoftKeyMap(val left: Int? = null, val right: Int? = null, val center: Int? = null) {
    val isDefault: Boolean get() = left == null && right == null && center == null
}

object SoftKeyCodes {
    private val DEFAULT_LEFT = setOf(KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_SOFT_LEFT, KeyEvent.KEYCODE_MENU)
    private val DEFAULT_RIGHT = setOf(KeyEvent.KEYCODE_F2, KeyEvent.KEYCODE_SOFT_RIGHT)
    private val DEFAULT_CENTER = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)

    fun softKeyFor(keyCode: Int, map: SoftKeyMap = SoftKeyMap()): SoftKey? = when {
        matches(keyCode, map.left, DEFAULT_LEFT, KeyEvent.KEYCODE_SOFT_LEFT) -> SoftKey.LEFT
        matches(keyCode, map.right, DEFAULT_RIGHT, KeyEvent.KEYCODE_SOFT_RIGHT) -> SoftKey.RIGHT
        else -> null
    }

    /** A key the user chose as "center" that is not already one; it is delivered as DPAD_CENTER. */
    fun isRemappedCenter(keyCode: Int, map: SoftKeyMap): Boolean {
        val chosen = map.center ?: return false
        return keyCode == chosen && keyCode !in DEFAULT_CENTER
    }

    fun defaultLabelCode(key: SoftKey): Int = if (key == SoftKey.LEFT) KeyEvent.KEYCODE_F1 else KeyEvent.KEYCODE_F2

    /** A chosen code replaces the guesses; the unambiguous standard soft-key code always counts. */
    private fun matches(keyCode: Int, chosen: Int?, defaults: Set<Int>, standard: Int): Boolean {
        return if (chosen != null) keyCode == chosen || keyCode == standard else keyCode in defaults
    }
}

/** Short readable names for key codes shown in Settings, e.g. "F1", "Menu", "Dpad center". */
object KeyNames {
    fun of(keyCode: Int): String {
        return KeyEvent.keyCodeToString(keyCode)
            .removePrefix("KEYCODE_")
            .replace('_', ' ')
            .lowercase()
            .replaceFirstChar { it.uppercase() }
    }
}
