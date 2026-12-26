package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import com.pfragman.fliplauncher.keys.ModifierKey
import com.pfragman.fliplauncher.keys.ModifierKeyCodes
import com.pfragman.fliplauncher.keys.ModifierKeyMap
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
    fun phoneModifierKeysMapToLeftAndRight() {
        assertEquals(ModifierKey.LEFT, ModifierKeyCodes.modifierKeyFor(KeyEvent.KEYCODE_F1))
        assertEquals(ModifierKey.RIGHT, ModifierKeyCodes.modifierKeyFor(KeyEvent.KEYCODE_F2))
        assertEquals(ModifierKey.LEFT, ModifierKeyCodes.modifierKeyFor(KeyEvent.KEYCODE_MENU))
        assertNull(ModifierKeyCodes.modifierKeyFor(KeyEvent.KEYCODE_DPAD_CENTER))
    }

    @Test
    fun chosenKeysReplaceTheGuesses_butStandardCodesStillCount() {
        val map = ModifierKeyMap(left = KeyEvent.KEYCODE_F5, center = KeyEvent.KEYCODE_SPACE)
        assertEquals(ModifierKey.LEFT, ModifierKeyCodes.modifierKeyFor(KeyEvent.KEYCODE_F5, map))
        assertNull(ModifierKeyCodes.modifierKeyFor(KeyEvent.KEYCODE_F1, map))
        assertEquals(ModifierKey.LEFT, ModifierKeyCodes.modifierKeyFor(KeyEvent.KEYCODE_SOFT_LEFT, map))
        assertEquals(ModifierKey.RIGHT, ModifierKeyCodes.modifierKeyFor(KeyEvent.KEYCODE_F2, map))
        assertEquals(true, ModifierKeyCodes.isRemappedCenter(KeyEvent.KEYCODE_SPACE, map))
        assertEquals(false, ModifierKeyCodes.isRemappedCenter(KeyEvent.KEYCODE_DPAD_CENTER, ModifierKeyMap(center = KeyEvent.KEYCODE_DPAD_CENTER)))
    }
}
