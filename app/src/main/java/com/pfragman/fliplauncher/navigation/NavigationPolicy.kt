package com.pfragman.fliplauncher.navigation

import android.view.KeyEvent

enum class LauncherPageId {
    MAIN,
    SETTINGS,
    FAVORITES,
    QUICK_TOGGLES,
    APP_DRAWER,
    SPEED_DIAL,

    /** The first-start setup; it stands in for home until it is finished. */
    SETUP
}

/** What an arrow key does at the edge of a page. What it does on home is in KeyMappings. */
object NavigationPolicy {

    /** True when [keyCode], pressed with nothing further that way, goes back to home: the way the page was entered. */
    fun leadsHome(page: LauncherPageId, keyCode: Int): Boolean = when (page) {
        LauncherPageId.SETTINGS -> keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        LauncherPageId.FAVORITES -> keyCode == KeyEvent.KEYCODE_DPAD_UP
        LauncherPageId.QUICK_TOGGLES -> keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        LauncherPageId.APP_DRAWER -> keyCode == KeyEvent.KEYCODE_DPAD_LEFT
        LauncherPageId.MAIN, LauncherPageId.SPEED_DIAL, LauncherPageId.SETUP -> false
    }
}
