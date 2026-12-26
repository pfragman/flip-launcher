package com.pfragman.fliplauncher.ui

import com.pfragman.fliplauncher.timer.TimerMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerMinutesTest {

    @Test
    fun initialValue_isKeptInRange() {
        assertEquals(TimerMinutes.MIN, TimerMinutes(0).value)
        assertEquals(TimerMinutes.MAX, TimerMinutes(50000).value)
        assertEquals(7, TimerMinutes(7).value)
    }

    @Test
    fun step_movesByOneAndStopsAtTheEnds() {
        val minutes = TimerMinutes(1)
        minutes.step(-1)
        assertEquals(1, minutes.value)
        minutes.step(1)
        assertEquals(2, minutes.value)

        val top = TimerMinutes(TimerMinutes.MAX)
        top.step(1)
        assertEquals(TimerMinutes.MAX, top.value)
    }

    @Test
    fun fives_jumpToTheNeighbouringMultipleOfFive() {
        val minutes = TimerMinutes(7)
        minutes.nextFive()
        assertEquals(10, minutes.value)
        minutes.nextFive()
        assertEquals(15, minutes.value)
        minutes.previousFive()
        assertEquals(10, minutes.value)
        minutes.previousFive()
        assertEquals(5, minutes.value)
        minutes.previousFive()
        assertEquals(1, minutes.value)
        minutes.previousFive()
        assertEquals(1, minutes.value)
    }

    @Test
    fun typing_firstDigitReplacesThenDigitsAppendUpToFour() {
        val minutes = TimerMinutes(5)
        minutes.type(2)
        assertEquals(2, minutes.value)
        minutes.type(5)
        assertEquals(25, minutes.value)
        minutes.type(0)
        assertEquals(250, minutes.value)
        minutes.type(9)
        assertEquals(2509, minutes.value)
        minutes.type(1)
        assertEquals(2509, minutes.value)
    }

    @Test
    fun typing_startsOverAfterAStep() {
        val minutes = TimerMinutes(5)
        minutes.type(3)
        minutes.step(1)
        minutes.type(8)
        assertEquals(8, minutes.value)
    }

    @Test
    fun typedZero_cannotStartUntilANonZeroValue() {
        val minutes = TimerMinutes(5)
        minutes.type(0)
        assertEquals(0, minutes.value)
        assertFalse(minutes.canStart)
        minutes.type(5)
        assertEquals(5, minutes.value)
        assertTrue(minutes.canStart)
    }
}
