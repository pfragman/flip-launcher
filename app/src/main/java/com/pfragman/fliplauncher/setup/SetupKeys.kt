package com.pfragman.fliplauncher.setup

import android.view.KeyEvent
import com.pfragman.fliplauncher.ui.ModifierKey
import com.pfragman.fliplauncher.ui.ModifierKeyCodes
import com.pfragman.fliplauncher.ui.ModifierKeyMap
import com.pfragman.fliplauncher.ui.ModifierKeyRoles

/** What setup makes of the key pressed as an answer. */
sealed interface KeyChoice {
    data class Take(val map: ModifierKeyMap) : KeyChoice

    /** The select key moves on without choosing a modifier key. */
    data object Skip : KeyChoice

    /** An arrow, a number, Back and the like: these keep their own job. */
    data object Taken : KeyChoice
    data object OtherSide : KeyChoice

    /** The phone has a middle key and this is not it, so it has to be pressed twice to count. */
    data object AskAgain : KeyChoice
}

object SetupKeys {
    private val SELECT = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)

    /** [present] is what the phone says it has, [askedFor] the key pressed just before this one. */
    fun select(map: ModifierKeyMap, keyCode: Int, present: Set<Int>, askedFor: Int?): KeyChoice {
        val changed = ModifierKeyRoles.withCenter(map, keyCode) ?: return KeyChoice.Taken
        val isUnusual = keyCode !in SELECT && SELECT.any { it in present }
        return if (isUnusual && keyCode != askedFor) KeyChoice.AskAgain else KeyChoice.Take(changed)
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
