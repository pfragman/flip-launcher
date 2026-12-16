package com.pfragman.fliplauncher.ui

import android.view.KeyEvent

/** Favorites slots follow the keypad: 1-9, then *, 0, #. Slots past 12 have no key. */
object FavoriteKeys {
    private val LABELS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")

    fun labelFor(slot: Int): String? = LABELS.getOrNull(slot)

    fun slotForKey(keyCode: Int): Int? = when (keyCode) {
        in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> keyCode - KeyEvent.KEYCODE_1
        in KeyEvent.KEYCODE_NUMPAD_1..KeyEvent.KEYCODE_NUMPAD_9 -> keyCode - KeyEvent.KEYCODE_NUMPAD_1
        KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> 9
        KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> 10
        KeyEvent.KEYCODE_POUND -> 11
        else -> null
    }
}
