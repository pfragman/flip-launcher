package com.pfragman.fliplauncher.timer

import com.pfragman.fliplauncher.timer.TimerState.Phase
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerStateTest {

    @Test
    fun pausing_keepsWhatIsLeft_howeverLongItTakes() {
        val running = TimerState.started(minutes = 5, nowMs = 1_000)
        assertEquals(240_000, running.leftMs(61_000))

        val paused = running.paused(61_000)
        assertEquals(Phase.PAUSED, paused.phase)
        assertEquals(240_000, paused.leftMs(9_000_000))

        val resumed = paused.resumed(9_000_000)
        assertEquals(Phase.RUNNING, resumed.phase)
        assertEquals(9_240_000, resumed.endsAtMs)
        assertEquals(0, resumed.leftMs(10_000_000))
    }

    @Test
    fun pauseAndResume_doNothingInTheWrongPhase() {
        val running = TimerState.started(5, 0)
        assertEquals(running, running.resumed(1_000))
        val paused = running.paused(1_000)
        assertEquals(paused, paused.paused(2_000))
    }

    @Test
    fun label_roundsUpAndAddsHours() {
        assertEquals("0:00", TimerState.label(0))
        assertEquals("0:01", TimerState.label(1))
        assertEquals("5:00", TimerState.label(299_500))
        assertEquals("59:59", TimerState.label(3_599_000))
        assertEquals("1:00:00", TimerState.label(3_600_000))
        assertEquals("166:39:00", TimerState.label(9999 * 60_000L))
    }
}
