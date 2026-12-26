package com.pfragman.fliplauncher.setup

import android.view.KeyEvent
import com.pfragman.fliplauncher.keys.ModifierKey
import com.pfragman.fliplauncher.keys.ModifierKeyCodes
import com.pfragman.fliplauncher.keys.ModifierKeyMap
import com.pfragman.fliplauncher.keys.ModifierKeyRoles

/** What setup makes of the key pressed as an answer. */
sealed interface KeyChoice {
    data class Take(val map: ModifierKeyMap) : KeyChoice

    /** The select key: no modifier key was chosen. */
    data object Skip : KeyChoice

    /** An arrow, a number, Back and the like: these keep their own job. */
    data object Taken : KeyChoice
    data object OtherSide : KeyChoice
}

object SetupKeys {
    private val SELECT = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)

    /** [present] is what the phone says it has: any free key selects only where there is no middle key. */
    fun select(map: ModifierKeyMap, keyCode: Int, present: Set<Int>): KeyChoice {
        if (keyCode !in SELECT && SELECT.any { it in present }) {
            return KeyChoice.Taken
        }
        return ModifierKeyRoles.withCenter(map, keyCode)?.let(KeyChoice::Take) ?: KeyChoice.Taken
    }

    fun modifier(map: ModifierKeyMap, key: ModifierKey, keyCode: Int): KeyChoice {
        if (keyCode in SELECT || keyCode == map.center) {
            return KeyChoice.Skip
        }
        val changed = ModifierKeyRoles.withModifierKey(map, key, keyCode)
        return when {
            changed != null -> KeyChoice.Take(changed)
            key == ModifierKey.RIGHT && ModifierKeyCodes.modifierKeyFor(keyCode, map) == ModifierKey.LEFT -> KeyChoice.OtherSide
            else -> KeyChoice.Taken
        }
    }
}
