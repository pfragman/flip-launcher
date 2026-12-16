package com.pfragman.fliplauncher.ui

import android.view.KeyEvent

/** Keypad-phone letter jumps: 2 = ABC, 3 = DEF ... 9 = WXYZ. Pure, so it can be unit tested. */
object KeypadJump {
    private val LETTERS = mapOf(
        2 to "ABC", 3 to "DEF", 4 to "GHI", 5 to "JKL",
        6 to "MNO", 7 to "PQRS", 8 to "TUV", 9 to "WXYZ"
    )

    fun lettersForKey(keyCode: Int): String? {
        val digit = when (keyCode) {
            in KeyEvent.KEYCODE_2..KeyEvent.KEYCODE_9 -> keyCode - KeyEvent.KEYCODE_0
            in KeyEvent.KEYCODE_NUMPAD_2..KeyEvent.KEYCODE_NUMPAD_9 -> keyCode - KeyEvent.KEYCODE_NUMPAD_0
            else -> return null
        }
        return LETTERS[digit]
    }

    /** First label after [from] (wrapping) starting with one of [letters]; repeated presses walk through them. */
    fun nextMatch(labels: List<String>, from: Int, letters: String): Int? {
        if (labels.isEmpty()) {
            return null
        }
        for (step in 1..labels.size) {
            val index = (from + step).mod(labels.size)
            val first = labels[index].firstOrNull()?.uppercaseChar() ?: continue
            if (first in letters) {
                return index
            }
        }
        return null
    }
}
