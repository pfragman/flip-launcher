package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeypadJumpTest {
    private val labels = listOf("Calendar", "Camera", "Chrome", "Drive", "Files", "Gmail", "Maps")

    @Test
    fun lettersForKey_followsThePhoneKeypad() {
        assertEquals("ABC", KeypadJump.lettersForKey(KeyEvent.KEYCODE_2))
        assertEquals("PQRS", KeypadJump.lettersForKey(KeyEvent.KEYCODE_7))
        assertEquals("WXYZ", KeypadJump.lettersForKey(KeyEvent.KEYCODE_NUMPAD_9))
        assertNull(KeypadJump.lettersForKey(KeyEvent.KEYCODE_0))
        assertNull(KeypadJump.lettersForKey(KeyEvent.KEYCODE_1))
    }

    @Test
    fun nextMatch_walksThroughMatchesAndWraps() {
        assertEquals(1, KeypadJump.nextMatch(labels, 0, "ABC"))
        assertEquals(2, KeypadJump.nextMatch(labels, 1, "ABC"))
        assertEquals(0, KeypadJump.nextMatch(labels, 2, "ABC"))
        assertEquals(3, KeypadJump.nextMatch(labels, 0, "DEF"))
        assertEquals(6, KeypadJump.nextMatch(labels, 6, "MNO"))
    }

    @Test
    fun nextMatch_withoutMatchesIsNull() {
        assertNull(KeypadJump.nextMatch(labels, 0, "WXYZ"))
        assertNull(KeypadJump.nextMatch(emptyList(), 0, "ABC"))
    }
}
