package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WrapAroundTest {

    @Test
    fun list_wrapsOnlyAtItsEnds() {
        assertEquals(9, WrapAround.listTarget(0, 10, KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(0, WrapAround.listTarget(9, 10, KeyEvent.KEYCODE_DPAD_DOWN))
        assertNull(WrapAround.listTarget(0, 10, KeyEvent.KEYCODE_DPAD_DOWN))
        assertNull(WrapAround.listTarget(4, 10, KeyEvent.KEYCODE_DPAD_UP))
        assertNull(WrapAround.listTarget(0, 10, KeyEvent.KEYCODE_DPAD_LEFT))
    }

    @Test
    fun list_withOneRowOrBadPosition_doesNotWrap() {
        assertNull(WrapAround.listTarget(0, 1, KeyEvent.KEYCODE_DPAD_UP))
        assertNull(WrapAround.listTarget(-1, 10, KeyEvent.KEYCODE_DPAD_UP))
    }

    @Test
    fun grid_wrapsWithinTheRow() {
        // 3 x 4 grid: indices 3, 4, 5 are the second row.
        assertEquals(5, WrapAround.gridTarget(3, 3, 12, KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(3, WrapAround.gridTarget(5, 3, 12, KeyEvent.KEYCODE_DPAD_RIGHT))
        assertNull(WrapAround.gridTarget(4, 3, 12, KeyEvent.KEYCODE_DPAD_LEFT))
        assertNull(WrapAround.gridTarget(4, 3, 12, KeyEvent.KEYCODE_DPAD_RIGHT))
    }

    @Test
    fun grid_wrapsWithinTheColumn() {
        assertEquals(10, WrapAround.gridTarget(1, 3, 12, KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(1, WrapAround.gridTarget(10, 3, 12, KeyEvent.KEYCODE_DPAD_DOWN))
        assertNull(WrapAround.gridTarget(4, 3, 12, KeyEvent.KEYCODE_DPAD_UP))
        assertNull(WrapAround.gridTarget(4, 3, 12, KeyEvent.KEYCODE_DPAD_DOWN))
    }

    @Test
    fun grid_withASingleRowOrColumn_hasNowhereToWrapTo() {
        assertNull(WrapAround.gridTarget(1, 3, 3, KeyEvent.KEYCODE_DPAD_UP))
        assertNull(WrapAround.gridTarget(2, 1, 4, KeyEvent.KEYCODE_DPAD_LEFT))
    }
}
