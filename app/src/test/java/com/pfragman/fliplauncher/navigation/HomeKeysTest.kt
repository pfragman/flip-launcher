package com.pfragman.fliplauncher.navigation

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeKeysTest {

    @Test
    fun dialText_coversTheKeypad() {
        assertEquals("0", HomeKeys.dialText(KeyEvent.KEYCODE_0))
        assertEquals("7", HomeKeys.dialText(KeyEvent.KEYCODE_7))
        assertEquals("9", HomeKeys.dialText(KeyEvent.KEYCODE_9))
        assertEquals("*", HomeKeys.dialText(KeyEvent.KEYCODE_STAR))
        assertEquals("#", HomeKeys.dialText(KeyEvent.KEYCODE_POUND))
    }

    @Test
    fun dialText_ignoresOtherKeys() {
        assertNull(HomeKeys.dialText(KeyEvent.KEYCODE_DPAD_CENTER))
        assertNull(HomeKeys.dialText(KeyEvent.KEYCODE_CALL))
        assertNull(HomeKeys.dialText(KeyEvent.KEYCODE_A))
    }
}
