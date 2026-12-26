package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import com.pfragman.fliplauncher.keys.KeyCatalog
import com.pfragman.fliplauncher.keys.KeyMappings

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

    /** The key that acts as [key] now, preferring one the phone really has. */
    fun codeFor(key: SoftKey, map: SoftKeyMap, present: Set<Int>): Int {
        val (chosen, defaults) = if (key == SoftKey.LEFT) map.left to DEFAULT_LEFT else map.right to DEFAULT_RIGHT
        return chosen ?: defaults.firstOrNull { it in present } ?: defaults.first()
    }

    /** A chosen code replaces the guesses; the unambiguous standard soft-key code always counts. */
    private fun matches(keyCode: Int, chosen: Int?, defaults: Set<Int>, standard: Int): Boolean {
        return if (chosen != null) keyCode == chosen || keyCode == standard else keyCode in defaults
    }
}

/**
 * Gives a key one of the launcher's own jobs. Digits, arrows and keys like Back or volume already
 * have one, so they are refused with null; a key that already does the job changes nothing.
 */
object SoftKeyRoles {
    fun withSoftKey(map: SoftKeyMap, key: SoftKey, keyCode: Int): SoftKeyMap? {
        val current = SoftKeyCodes.softKeyFor(keyCode, map)
        if (current == key) {
            return map
        }
        if (isTaken(keyCode)) {
            return null
        }
        val free = without(map, keyCode)
        val changed = if (key == SoftKey.LEFT) free.copy(left = keyCode) else free.copy(right = keyCode)
        // Still the other side's key: one key can't stand for both words.
        return changed.takeIf { SoftKeyCodes.softKeyFor(keyCode, it) == key && (current == null || key == SoftKey.LEFT) }
    }

    fun withCenter(map: SoftKeyMap, keyCode: Int): SoftKeyMap? = when {
        keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER -> map
        isTaken(keyCode) -> null
        else -> without(map, keyCode).copy(center = keyCode)
    }

    fun without(map: SoftKeyMap, keyCode: Int): SoftKeyMap = SoftKeyMap(
        left = map.left.takeIf { it != keyCode },
        right = map.right.takeIf { it != keyCode },
        center = map.center.takeIf { it != keyCode }
    )

    private fun isTaken(keyCode: Int): Boolean {
        return KeyCatalog.isFixed(keyCode) || KeyMappings.builtInDigit(keyCode) != null ||
            keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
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
