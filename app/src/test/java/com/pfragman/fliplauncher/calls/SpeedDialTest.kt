package com.pfragman.fliplauncher.calls

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class SpeedDialTest {

    private val mom = SpeedDialEntry("Mom", "111", "Mobile")
    private val lena = SpeedDialEntry("Lena", "222", null)
    private val slots = listOf(mom, lena) + List(SpeedDial.SLOTS - 2) { null }

    @Test
    fun slotForKey_mapsOneToNine() {
        assertEquals(0, SpeedDial.slotForKey(KeyEvent.KEYCODE_1))
        assertEquals(8, SpeedDial.slotForKey(KeyEvent.KEYCODE_9))
        assertNull(SpeedDial.slotForKey(KeyEvent.KEYCODE_0))
        assertNull(SpeedDial.slotForKey(KeyEvent.KEYCODE_POUND))
    }

    @Test
    fun moved_swapsWithTheNeighbour() {
        val down = SpeedDial.moved(slots, 1, 1)
        assertEquals(listOf(mom, null, lena), down.take(3))
        assertEquals(listOf(lena, mom), SpeedDial.moved(slots, 1, -1).take(2))
    }

    @Test
    fun moved_stopsAtEitherEnd() {
        assertSame(slots, SpeedDial.moved(slots, 0, -1))
        assertSame(slots, SpeedDial.moved(slots, SpeedDial.SLOTS - 1, 1))
        assertNull(SpeedDial.moveTarget(0, -1))
        assertEquals(1, SpeedDial.moveTarget(0, 1))
    }
}
