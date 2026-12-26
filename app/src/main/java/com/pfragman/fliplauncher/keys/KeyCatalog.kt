package com.pfragman.fliplauncher.keys

import android.view.KeyEvent

/**
 * Which of a phone's keys the Keys page lists, and in what order. Nothing here is about one phone
 * model: these are the codes phones with a keypad are known to use. Some phones claim a whole
 * computer keyboard, so other codes are listed only once the user has really pressed them.
 */
object KeyCatalog {
    /** Keys that must always do their own job. Back also cancels learning a key. */
    private val FIXED = setOf(
        KeyEvent.KEYCODE_UNKNOWN, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_ENDCALL, KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_SLEEP, KeyEvent.KEYCODE_WAKEUP, KeyEvent.KEYCODE_HEADSETHOOK
    )

    private val DPAD = listOf(
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER
    )

    private val KEYPAD = (KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9).toList() +
        listOf(KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_POUND)

    private val SPECIAL = listOf(
        KeyEvent.KEYCODE_SOFT_LEFT, KeyEvent.KEYCODE_SOFT_RIGHT, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_CALL,
        KeyEvent.KEYCODE_ENVELOPE, KeyEvent.KEYCODE_EXPLORER, KeyEvent.KEYCODE_CONTACTS, KeyEvent.KEYCODE_CALENDAR,
        KeyEvent.KEYCODE_MUSIC, KeyEvent.KEYCODE_CALCULATOR, KeyEvent.KEYCODE_CAMERA, KeyEvent.KEYCODE_FOCUS,
        KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_ASSIST, KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_NOTIFICATION
    ) + (KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12) + KeyEvent.KEYCODE_APP_SWITCH

    private val ORDER = SPECIAL + DPAD + KEYPAD

    fun isFixed(keyCode: Int): Boolean = keyCode in FIXED

    /** [present] is what the phone claims to have, [pressed] what the user has pressed in Settings. */
    fun listed(present: Set<Int>, pressed: Set<Int>): List<Int> {
        val known = ORDER.filter { it in present || it in pressed }
        return known + pressed.filter { it !in ORDER && !isFixed(it) }.sorted()
    }

    /** Android never hands these to an app, on any phone. */
    fun isKeptByAndroid(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_APP_SWITCH || keyCode == KeyEvent.KEYCODE_HOME
}
