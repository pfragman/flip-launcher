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

object NavigationPolicy {

    /** The center key on an otherwise idle home screen opens the favorites grid. */
    fun mainTargetForCenterKey(): LauncherPageId = LauncherPageId.FAVORITES

    fun mainTargetForKey(keyCode: Int): LauncherPageId? {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> LauncherPageId.SETTINGS
            KeyEvent.KEYCODE_DPAD_LEFT -> LauncherPageId.QUICK_TOGGLES
            KeyEvent.KEYCODE_DPAD_RIGHT -> LauncherPageId.APP_DRAWER
            else -> null
        }
    }

    fun edgeFallbackForDirection(currentPage: LauncherPageId, keyCode: Int): LauncherPageId? {
        if (currentPage == LauncherPageId.MAIN) {
            return mainTargetForKey(keyCode)
        }

        return when (currentPage) {
            LauncherPageId.SETTINGS -> if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) LauncherPageId.MAIN else null
            LauncherPageId.FAVORITES -> if (keyCode == KeyEvent.KEYCODE_DPAD_UP) LauncherPageId.MAIN else null
            LauncherPageId.QUICK_TOGGLES -> if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) LauncherPageId.MAIN else null
            LauncherPageId.APP_DRAWER -> if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) LauncherPageId.MAIN else null
            LauncherPageId.SPEED_DIAL -> null
            LauncherPageId.MAIN, LauncherPageId.SETUP -> null
        }
    }
}
