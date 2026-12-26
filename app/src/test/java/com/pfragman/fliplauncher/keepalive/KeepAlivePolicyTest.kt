package com.pfragman.fliplauncher.keepalive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepAlivePolicyTest {
    private val minute = 60_000L
    private val now = 1_000 * minute

    @Test
    fun firstDeath_restartsAtOnce_whateverTheGap() {
        KeepAlivePolicy.GAP_CHOICES.forEach { gap ->
            assertEquals(now + KeepAlivePolicy.SETTLE_MS, KeepAlivePolicy.restartAt(RestartHistory(), gap, now))
        }
    }

    @Test
    fun deathWithinTheGap_waitsUntilTheGapIsOver() {
        val history = RestartHistory(lastStartMs = now - 10 * minute)
        assertEquals(now + 5 * minute, KeepAlivePolicy.restartAt(history, 15, now))
    }

    @Test
    fun deathAfterTheGap_restartsAtOnce() {
        val history = RestartHistory(lastStartMs = now - 20 * minute)
        assertEquals(now + KeepAlivePolicy.SETTLE_MS, KeepAlivePolicy.restartAt(history, 15, now))
    }

    @Test
    fun appThatKeepsDying_waitsLongerEachTime_evenRightAway() {
        var history = RestartHistory()
        var time = now
        val waits = (1..7).map {
            history = KeepAlivePolicy.afterDeath(history, time)
            val at = KeepAlivePolicy.restartAt(history, KeepAlivePolicy.RIGHT_AWAY, time)
            val wait = at - time
            history = history.copy(lastStartMs = at)
            time = at + minute
            wait
        }
        assertEquals(listOf(KeepAlivePolicy.SETTLE_MS, minute, 5 * minute, 15 * minute, 30 * minute, 30 * minute, 30 * minute), waits)
    }

    @Test
    fun appThatStayedUp_startsOverWithNoWait() {
        val history = KeepAlivePolicy.afterDeath(RestartHistory(lastStartMs = now - 6 * minute, quickDeaths = 3), now)
        assertEquals(0, history.quickDeaths)
        assertEquals(now + KeepAlivePolicy.SETTLE_MS, KeepAlivePolicy.restartAt(history, KeepAlivePolicy.RIGHT_AWAY, now))
    }

    @Test
    fun lowMemory_holdsARestartBackButNotForever() {
        assertTrue(KeepAlivePolicy.shouldWaitForMemory(isLowMemory = true, waits = 0))
        assertFalse(KeepAlivePolicy.shouldWaitForMemory(isLowMemory = true, waits = 10))
        assertFalse(KeepAlivePolicy.shouldWaitForMemory(isLowMemory = false, waits = 0))
    }

    @Test
    fun nextGap_goesRoundTheChoices() {
        assertEquals(5, KeepAlivePolicy.nextGap(KeepAlivePolicy.RIGHT_AWAY))
        assertEquals(KeepAlivePolicy.RIGHT_AWAY, KeepAlivePolicy.nextGap(60))
    }
}
