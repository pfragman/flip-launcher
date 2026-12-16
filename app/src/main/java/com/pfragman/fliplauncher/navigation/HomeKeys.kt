package com.pfragman.fliplauncher.navigation

import android.view.KeyEvent

/** What the phone's dedicated keys mean on the launcher, apart from moving between pages. */
object HomeKeys {

    /** The character a keypad key starts a phone number with; null for every other key. */
    fun dialText(keyCode: Int): String? = when (keyCode) {
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> ('0' + (keyCode - KeyEvent.KEYCODE_0)).toString()
        KeyEvent.KEYCODE_STAR -> "*"
        KeyEvent.KEYCODE_POUND -> "#"
        else -> null
    }
}
