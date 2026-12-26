package com.pfragman.fliplauncher.setup

import androidx.annotation.StringRes
import com.pfragman.fliplauncher.R

/** What setup says to people who press the wrong key on purpose, and how it says goodbye. */
object SetupJokes {
    /** This many wrong presses are enough: setup goes on by itself. */
    const val NICE = 69
    const val WAIT_MS = 60_000L

    /** How long the answer to number [NICE] stays before setup goes on. */
    const val NICE_MS = 3_000L
    private const val FIRST_DOTS = 5

    /** The answer to the wrong press number [count]. */
    @StringRes
    fun answer(count: Int): Int = when {
        count <= 1 -> R.string.setup_wrong_1
        count == 2 -> R.string.setup_wrong_2
        count == 3 -> R.string.setup_wrong_3
        count == 4 -> R.string.setup_wrong_4
        count < NICE -> R.string.setup_wrong_dots
        else -> R.string.setup_wrong_nice
    }

    fun hasSeenDots(count: Int): Boolean = count >= FIRST_DOTS

    @StringRes
    fun goodbye(hour: Int): Int = when (hour) {
        in 4..6 -> R.string.setup_bye_morning
        in 7..17 -> R.string.setup_bye_day
        in 18..19 -> R.string.setup_bye_evening
        else -> R.string.setup_bye_night
    }
}
