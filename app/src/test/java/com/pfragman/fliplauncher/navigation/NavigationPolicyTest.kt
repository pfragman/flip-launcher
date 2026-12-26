package com.pfragman.fliplauncher.navigation

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationPolicyTest {

    @Test
    fun leadsHome_onlyBackTheWayThePageWasEntered() {
        val wayHome = mapOf(
            LauncherPageId.SETTINGS to KeyEvent.KEYCODE_DPAD_DOWN,
            LauncherPageId.FAVORITES to KeyEvent.KEYCODE_DPAD_UP,
            LauncherPageId.QUICK_TOGGLES to KeyEvent.KEYCODE_DPAD_RIGHT,
            LauncherPageId.APP_DRAWER to KeyEvent.KEYCODE_DPAD_LEFT
        )
        val arrows = KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT
        LauncherPageId.entries.forEach { page ->
            arrows.forEach { key -> assertEquals("$page $key", wayHome[page] == key, NavigationPolicy.leadsHome(page, key)) }
        }
    }
}
