package com.pfragman.fliplauncher.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.pfragman.fliplauncher.timer.TimerState.Phase

/**
 * Starts, pauses and cancels the launcher's own countdown. The launcher runs it itself because
 * Android lets an app start a timer in the clock app but not read, pause or cancel it.
 * Android's alarm wakes the phone at the end, so nothing runs in between. Main thread only.
 */
object LauncherTimer {
    private val listeners = LinkedHashSet<() -> Unit>()

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    /** Null without a timer. */
    fun state(context: Context): TimerState? = TimerStore(context).load()

    /** Takes the place of a timer that is still there. */
    fun start(context: Context, minutes: Int) {
        stopRinging(context)
        change(context, TimerState.started(minutes, now()))
    }

    fun pause(context: Context) = change(context, state(context)?.paused(now()))

    fun resume(context: Context) = change(context, state(context)?.resumed(now()))

    /** Ends the timer, or its ringing. */
    fun cancel(context: Context) {
        stopRinging(context)
        change(context, null)
    }

    /** The end came: the alarm calls this, and so does [restore] for a timer that ended while the phone was off. */
    internal fun ring(context: Context) {
        val state = state(context)?.takeIf { it.phase == Phase.RUNNING } ?: return
        if (state.leftMs(now()) > EARLY_MS) {
            schedule(context, state) // An alarm of a timer that was changed since.
            return
        }
        change(context, state.copy(phase = Phase.RINGING))
        ContextCompat.startForegroundService(context, Intent(context, TimerRingService::class.java))
    }

    /** Sets the alarm again after the phone or the launcher was restarted, which can lose it. */
    fun restore(context: Context) {
        val state = state(context) ?: return
        when {
            state.phase == Phase.RUNNING && state.leftMs(now()) > 0 -> schedule(context, state)
            state.phase == Phase.RUNNING && now() - state.endsAtMs > TOO_LATE_MS -> {
                change(context, null)
                TimerRingService.notifyMissed(context, state.minutes)
            }
            state.phase == Phase.RUNNING -> ring(context)
            state.phase == Phase.RINGING && !TimerRingService.isRunning -> change(context, null)
        }
    }

    private fun change(context: Context, state: TimerState?) {
        TimerStore(context).save(state)
        if (state?.phase == Phase.RUNNING) schedule(context, state) else alarms(context).cancel(alarmIntent(context))
        listeners.toList().forEach { it() }
    }

    private fun schedule(context: Context, state: TimerState) {
        val alarms = alarms(context)
        val type = AlarmManager.ELAPSED_REALTIME_WAKEUP
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(type, state.endsAtMs, alarmIntent(context))
        } else {
            alarms.setAndAllowWhileIdle(type, state.endsAtMs, alarmIntent(context))
        }
    }

    private fun stopRinging(context: Context) {
        context.stopService(Intent(context, TimerRingService::class.java))
    }

    private fun alarms(context: Context): AlarmManager = context.getSystemService(AlarmManager::class.java)

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, TimerAlarmReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    internal fun now(): Long = SystemClock.elapsedRealtime()

    private const val EARLY_MS = 1000L

    /** A phone that was off at the end does not start ringing for something long past. */
    private const val TOO_LATE_MS = 10 * 60_000L
}

/** Keeps the timer when the launcher or the phone restarts. */
internal class TimerStore(private val context: Context) {
    private val preferences = context.getSharedPreferences("timer", Context.MODE_PRIVATE)

    fun save(state: TimerState?) {
        val editor = preferences.edit().clear()
        if (state != null) {
            editor.putString(KEY_PHASE, state.phase.name)
                .putInt(KEY_MINUTES, state.minutes)
                .putLong(KEY_ENDS_AT, state.endsAtMs)
                .putLong(KEY_ENDS_AT_CLOCK, System.currentTimeMillis() + state.endsAtMs - LauncherTimer.now())
                .putLong(KEY_LEFT, state.pausedLeftMs)
                .putInt(KEY_BOOT, bootCount())
        }
        editor.apply()
    }

    fun load(): TimerState? {
        val phase = preferences.getString(KEY_PHASE, null)?.let { name -> Phase.entries.firstOrNull { it.name == name } } ?: return null
        // The time since the start begins anew with each start of the phone; then only the clock knows.
        val endsAt = if (preferences.getInt(KEY_BOOT, 0) == bootCount()) {
            preferences.getLong(KEY_ENDS_AT, 0)
        } else {
            preferences.getLong(KEY_ENDS_AT_CLOCK, 0) - System.currentTimeMillis() + LauncherTimer.now()
        }
        return TimerState(phase, preferences.getInt(KEY_MINUTES, 0), if (phase == Phase.RUNNING) endsAt else 0, preferences.getLong(KEY_LEFT, 0))
    }

    private fun bootCount(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    private companion object {
        const val KEY_PHASE = "phase"
        const val KEY_MINUTES = "minutes"
        const val KEY_ENDS_AT = "ends_at"
        const val KEY_ENDS_AT_CLOCK = "ends_at_clock"
        const val KEY_LEFT = "left"
        const val KEY_BOOT = "boot"
    }
}
