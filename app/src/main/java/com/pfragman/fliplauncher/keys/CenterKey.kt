package com.pfragman.fliplauncher.keys

import android.view.KeyEvent

/** The key that selects; some keypads send Enter for it. */
fun isCenterKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
