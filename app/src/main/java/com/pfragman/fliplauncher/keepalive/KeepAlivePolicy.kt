package com.pfragman.fliplauncher.keepalive

import kotlin.math.abs

/** When an app was last started again, and how many times in a row it died soon after that. */
data class RestartHistory(val lastStartMs: Long? = null, val quickDeaths: Int = 0)

/**
 * Decides when an app that died is started again. The user's gap is the least time between two
 * restarts, so the first crash is always answered at once. An app that keeps dying waits longer
 * each time whatever the gap is, or it would drain the battery without ever staying up.
 */
object KeepAlivePolicy {
    const val RIGHT_AWAY = 0
    val GAP_CHOICES = listOf(RIGHT_AWAY, 5, 15, 30, 60)

    /** Lets the phone finish clearing the app away; it may stop it once more right after it died. */
    const val SETTLE_MS = 3_000L
    const val LOW_MEMORY_WAIT_MS = 60_000L
    private const val MAX_LOW_MEMORY_WAITS = 10
    private const val CLOSING_MS = 5_000L
    private const val MINUTE_MS = 60_000L
    private const val QUICK_DEATH_MS = 5 * MINUTE_MS
    private val BACKOFF_MINUTES = listOf(0, 1, 5, 15, 30)

    fun nextGap(current: Int): Int = GAP_CHOICES[(GAP_CHOICES.indexOf(current) + 1) % GAP_CHOICES.size]

    fun afterDeath(history: RestartHistory, nowMs: Long): RestartHistory {
        val lastStart = history.lastStartMs ?: return history
        val quick = nowMs - lastStart < QUICK_DEATH_MS
        return history.copy(quickDeaths = if (quick) history.quickDeaths + 1 else 0)
    }

    /** Some phones end an app when the user closes its window, just before or after home shows. That is no crash. */
    fun isClosedByUser(diedMs: Long, homeShownMs: Long?): Boolean {
        return homeShownMs != null && abs(diedMs - homeShownMs) <= CLOSING_MS
    }

    /** The phone refused to start the app, so that was no restart, and the next death no quick one. */
    fun afterBarredStart(history: RestartHistory): RestartHistory = history.copy(lastStartMs = null)

    fun restartAt(history: RestartHistory, gapMinutes: Int, nowMs: Long): Long {
        val backoff = BACKOFF_MINUTES[history.quickDeaths.coerceIn(BACKOFF_MINUTES.indices)] * MINUTE_MS
        val gapEnd = history.lastStartMs?.let { it + gapMinutes * MINUTE_MS } ?: nowMs
        return maxOf(nowMs + SETTLE_MS, nowMs + backoff, gapEnd)
    }

    /** Starting an app while memory is critical gets it, or another one, killed again; but not forever. */
    fun shouldWaitForMemory(isLowMemory: Boolean, waits: Int): Boolean = isLowMemory && waits < MAX_LOW_MEMORY_WAITS
}
