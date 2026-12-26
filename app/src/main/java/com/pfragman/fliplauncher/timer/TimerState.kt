package com.pfragman.fliplauncher.timer

/**
 * The one countdown the launcher runs. Times are since the phone started ([endsAtMs] on the clock
 * that also counts while it sleeps), so setting the phone's clock does not move the timer.
 */
data class TimerState(
    val phase: Phase,
    val minutes: Int,
    /** When it goes off; only while [Phase.RUNNING]. */
    val endsAtMs: Long = 0,
    /** What was left when it was paused; only while [Phase.PAUSED]. */
    val pausedLeftMs: Long = 0
) {
    enum class Phase { RUNNING, PAUSED, RINGING }

    fun leftMs(nowMs: Long): Long = when (phase) {
        Phase.RUNNING -> (endsAtMs - nowMs).coerceAtLeast(0)
        Phase.PAUSED -> pausedLeftMs
        Phase.RINGING -> 0
    }

    fun paused(nowMs: Long): TimerState =
        if (phase == Phase.RUNNING) copy(phase = Phase.PAUSED, pausedLeftMs = leftMs(nowMs), endsAtMs = 0) else this

    fun resumed(nowMs: Long): TimerState =
        if (phase == Phase.PAUSED) copy(phase = Phase.RUNNING, endsAtMs = nowMs + pausedLeftMs, pausedLeftMs = 0) else this

    companion object {
        fun started(minutes: Int, nowMs: Long) = TimerState(Phase.RUNNING, minutes, endsAtMs = nowMs + minutes * MS_PER_MINUTE)

        /** 4:09, 59:59 or 1:00:00. Rounded up, so a new 5 minute timer says 5:00 and 0:00 means it is over. */
        fun label(leftMs: Long): String {
            val seconds = (leftMs + 999) / 1000
            val hours = seconds / 3600
            val minutes = seconds / 60 % 60
            val rest = (seconds % 60).toString().padStart(2, '0')
            return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$rest" else "$minutes:$rest"
        }

        private const val MS_PER_MINUTE = 60_000L
    }
}
