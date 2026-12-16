package com.pfragman.fliplauncher.navigation

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigationPolicyTest {

    @Test
    fun mainTargetForKey_mapsMainDirections() {
        assertEquals(LauncherPageId.SETTINGS, NavigationPolicy.mainTargetForKey(KeyEvent.KEYCODE_DPAD_UP))
        assertNull(NavigationPolicy.mainTargetForKey(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(LauncherPageId.QUICK_TOGGLES, NavigationPolicy.mainTargetForKey(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(LauncherPageId.APP_DRAWER, NavigationPolicy.mainTargetForKey(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertNull(NavigationPolicy.mainTargetForKey(KeyEvent.KEYCODE_DPAD_CENTER))
    }

    @Test
    fun mainTargetForCenterKey_opensFavorites() {
        assertEquals(LauncherPageId.FAVORITES, NavigationPolicy.mainTargetForCenterKey())
    }

    @Test
    fun edgeFallbackForDirection_mapsSubPagesBackToMain() {
        assertEquals(
            LauncherPageId.MAIN,
            NavigationPolicy.edgeFallbackForDirection(LauncherPageId.SETTINGS, KeyEvent.KEYCODE_DPAD_DOWN)
        )
        assertEquals(
            LauncherPageId.MAIN,
            NavigationPolicy.edgeFallbackForDirection(LauncherPageId.FAVORITES, KeyEvent.KEYCODE_DPAD_UP)
        )
        assertEquals(
            LauncherPageId.MAIN,
            NavigationPolicy.edgeFallbackForDirection(LauncherPageId.QUICK_TOGGLES, KeyEvent.KEYCODE_DPAD_RIGHT)
        )
        assertEquals(
            LauncherPageId.MAIN,
            NavigationPolicy.edgeFallbackForDirection(LauncherPageId.APP_DRAWER, KeyEvent.KEYCODE_DPAD_LEFT)
        )
    }

    @Test
    fun edgeFallbackForDirection_returnsNullForNonFallbackDirection() {
        assertNull(
            NavigationPolicy.edgeFallbackForDirection(LauncherPageId.APP_DRAWER, KeyEvent.KEYCODE_DPAD_UP)
        )
        assertNull(
            NavigationPolicy.edgeFallbackForDirection(LauncherPageId.SETTINGS, KeyEvent.KEYCODE_DPAD_LEFT)
        )
    }
}
