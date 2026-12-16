package com.pfragman.fliplauncher.calls

import android.view.KeyEvent

/** One person on the call favorites list: the name to show, the number to call and its kind (Mobile, Work). */
data class SpeedDialEntry(val name: String, val number: String, val label: String?)

/** The rules of the call favorites list, kept apart from where it is stored and shown. */
object SpeedDial {
    const val SLOTS = 9

    /** The slot a keypad key stands for: 1 is the first, 9 the last; null for every other key. */
    fun slotForKey(keyCode: Int): Int? {
        return if (keyCode in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9) keyCode - KeyEvent.KEYCODE_1 else null
    }

    /** Where slot [index] lands when moved one place up (-1) or down (1); null at either end. */
    fun moveTarget(index: Int, direction: Int): Int? = (index + direction).takeIf { it in 0 until SLOTS && index in 0 until SLOTS }

    /** [slots] with the entries at [index] and its neighbour in [direction] swapped; unchanged at either end. */
    fun moved(slots: List<SpeedDialEntry?>, index: Int, direction: Int): List<SpeedDialEntry?> {
        val target = moveTarget(index, direction) ?: return slots
        return slots.toMutableList().also {
            it[index] = slots[target]
            it[target] = slots[index]
        }
    }
}
