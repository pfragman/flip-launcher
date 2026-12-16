package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteKeysTest {

    @Test
    fun slotsFollowTheKeypadLayout() {
        assertEquals(0, FavoriteKeys.slotForKey(KeyEvent.KEYCODE_1))
        assertEquals(8, FavoriteKeys.slotForKey(KeyEvent.KEYCODE_9))
        assertEquals(9, FavoriteKeys.slotForKey(KeyEvent.KEYCODE_STAR))
        assertEquals(10, FavoriteKeys.slotForKey(KeyEvent.KEYCODE_0))
        assertEquals(11, FavoriteKeys.slotForKey(KeyEvent.KEYCODE_POUND))
        assertNull(FavoriteKeys.slotForKey(KeyEvent.KEYCODE_DPAD_UP))
    }

    @Test
    fun labelsMatchTheKeys_andStopAfterTwelve() {
        assertEquals("1", FavoriteKeys.labelFor(0))
        assertEquals("*", FavoriteKeys.labelFor(9))
        assertEquals("0", FavoriteKeys.labelFor(10))
        assertEquals("#", FavoriteKeys.labelFor(11))
        assertNull(FavoriteKeys.labelFor(12))
    }

    @Test
    fun phoneSoftKeysMapToLeftAndRight() {
        assertEquals(SoftKey.LEFT, SoftKeyCodes.softKeyFor(KeyEvent.KEYCODE_F1))
        assertEquals(SoftKey.RIGHT, SoftKeyCodes.softKeyFor(KeyEvent.KEYCODE_F2))
        assertEquals(SoftKey.LEFT, SoftKeyCodes.softKeyFor(KeyEvent.KEYCODE_MENU))
        assertNull(SoftKeyCodes.softKeyFor(KeyEvent.KEYCODE_DPAD_CENTER))
    }

    @Test
    fun chosenKeysReplaceTheGuesses_butStandardCodesStillCount() {
        val map = SoftKeyMap(left = KeyEvent.KEYCODE_F5, center = KeyEvent.KEYCODE_SPACE)
        assertEquals(SoftKey.LEFT, SoftKeyCodes.softKeyFor(KeyEvent.KEYCODE_F5, map))
        assertNull(SoftKeyCodes.softKeyFor(KeyEvent.KEYCODE_F1, map))
        assertEquals(SoftKey.LEFT, SoftKeyCodes.softKeyFor(KeyEvent.KEYCODE_SOFT_LEFT, map))
        assertEquals(SoftKey.RIGHT, SoftKeyCodes.softKeyFor(KeyEvent.KEYCODE_F2, map))
        assertEquals(true, SoftKeyCodes.isRemappedCenter(KeyEvent.KEYCODE_SPACE, map))
        assertEquals(false, SoftKeyCodes.isRemappedCenter(KeyEvent.KEYCODE_DPAD_CENTER, SoftKeyMap(center = KeyEvent.KEYCODE_DPAD_CENTER)))
    }
}
