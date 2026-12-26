package com.pfragman.fliplauncher.keys

import android.view.KeyEvent
import com.pfragman.fliplauncher.navigation.LauncherPageId

enum class KeyPress { TAP, HOLD }

/** One thing that can be set: a key, and whether it is tapped or held. */
data class KeySlot(val keyCode: Int, val press: KeyPress)

/** What the user made each key do on home; a slot that is not here keeps its built-in meaning. */
data class KeyMappings(val chosen: Map<KeySlot, KeyAction> = emptyMap()) {

    /** What the slot does now: the user's choice, else the built-in meaning; null does nothing. */
    fun actionFor(slot: KeySlot): KeyAction? = chosen[slot] ?: builtIn(slot)

    fun isChanged(keyCode: Int): Boolean = KeyPress.entries.any { KeySlot(keyCode, it) in chosen }

    /** A held key has to wait to see whether it is a tap, so only keys that do something on hold wait. */
    fun waitsForHold(keyCode: Int): Boolean = chosen[KeySlot(keyCode, KeyPress.HOLD)].let { it != null && it != KeyAction.Nothing }

    fun with(slot: KeySlot, action: KeyAction?): KeyMappings {
        return KeyMappings(if (action == null) chosen - slot else chosen + (slot to action))
    }

    /** False when none of [keyCodes] would open Settings any more, which would lock the user out of undoing it. */
    fun canReachSettings(keyCodes: Collection<Int>): Boolean = keyCodes.any { code ->
        KeyPress.entries.any { actionFor(KeySlot(code, it)) == KeyAction.Page(LauncherPageId.SETTINGS) }
    }

    companion object {
        fun builtIn(slot: KeySlot): KeyAction? = if (slot.press == KeyPress.TAP) builtInTap(slot.keyCode) else null

        /** True for keys that type into whatever has focus, also into an app that the key itself opened. */
        fun types(keyCode: Int): Boolean = builtInDigit(keyCode) != null

        /** The character a keypad key starts a phone number with; null for every other key. */
        fun builtInDigit(keyCode: Int): String? = when (keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> ('0' + (keyCode - KeyEvent.KEYCODE_0)).toString()
            KeyEvent.KEYCODE_STAR -> "*"
            KeyEvent.KEYCODE_POUND -> "#"
            else -> null
        }

        private fun builtInTap(keyCode: Int): KeyAction? = builtInDigit(keyCode)?.let(KeyAction::Dial) ?: when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> KeyAction.Page(LauncherPageId.SETTINGS)
            KeyEvent.KEYCODE_DPAD_LEFT -> KeyAction.Page(LauncherPageId.QUICK_TOGGLES)
            KeyEvent.KEYCODE_DPAD_RIGHT -> KeyAction.Page(LauncherPageId.APP_DRAWER)
            KeyEvent.KEYCODE_DPAD_DOWN -> KeyAction.Contacts
            KeyEvent.KEYCODE_DPAD_CENTER -> KeyAction.Page(LauncherPageId.FAVORITES)
            KeyEvent.KEYCODE_CALL -> KeyAction.Page(LauncherPageId.SPEED_DIAL)
            KeyEvent.KEYCODE_CAMERA -> KeyAction.Camera
            else -> null
        }
    }
}
