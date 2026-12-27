package com.pfragman.fliplauncher.keepalive

import android.app.ActivityManager
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock

/**
 * Watches one app through a connection to one of its services: Android reports when the app's
 * process dies, and connecting again starts it. Main thread only.
 */
internal class AppWatch(
    private val context: Context,
    private val packageName: String,
    private val store: KeepAliveStore,
    private val handler: Handler
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private var connection: Connection? = null
    private var history = RestartHistory()
    private var diedMs = 0L
    private var homeShownMs: Long? = null
    private var memoryWaits = 0
    private var waiting = false
    private val restartAlarm = AlarmManager.OnAlarmListener(::onRestartDue)

    /** Connects without counting it as a restart; also starts the app if it is not running. */
    fun start() {
        if (connection == null && !waiting) {
            store.setBlocked(packageName, false)
            connect(isRestart = false)
        }
    }

    /**
     * The user may have opened a barred app, which lifts the bar; Android does not tell. Trying does no
     * harm while it is still barred: the phone just refuses again.
     */
    fun onHomeShown() {
        homeShownMs = SystemClock.elapsedRealtime()
        if (store.isBlocked(packageName)) {
            reconnect()
        } else if (waiting && KeepAlivePolicy.isClosedByUser(diedMs, homeShownMs)) {
            scheduleAfterDeath()
        }
    }

    /** Without a connection a running app has no protection, so this does not wait for the next restart. */
    fun onSeenRunning() {
        if (connection == null || store.isBlocked(packageName)) {
            reconnect()
        }
    }

    private fun reconnect() {
        alarms.cancel(restartAlarm)
        waiting = false
        disconnect()
        connect(isRestart = false)
    }

    fun stop() {
        alarms.cancel(restartAlarm)
        waiting = false
        disconnect()
        KeepAliveNotices.hideStopped(context, packageName)
    }

    /** May be told of one death several times: by the connection and by the phone stopping the app. */
    fun onDied() {
        if (waiting) {
            return
        }
        disconnect()
        diedMs = SystemClock.elapsedRealtime()
        history = KeepAlivePolicy.afterDeath(history, diedMs)
        memoryWaits = 0
        scheduleAfterDeath()
    }

    private fun scheduleAfterDeath() {
        if (KeepAlivePolicy.isClosedByUser(diedMs, homeShownMs)) {
            history = RestartHistory()
        }
        schedule(KeepAlivePolicy.restartAt(history, store.gapMinutes(), diedMs))
    }

    /** The user picked another gap, so a restart that is still to come moves with it. */
    fun onGapChanged() {
        if (waiting) {
            schedule(KeepAlivePolicy.restartAt(history, store.gapMinutes(), SystemClock.elapsedRealtime()))
        }
    }

    private fun schedule(atMs: Long) {
        waiting = true
        alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, atMs, ALARM_TAG, restartAlarm, handler)
    }

    private fun onRestartDue() {
        if (!waiting) {
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (KeepAlivePolicy.shouldWaitForMemory(isLowMemory(), memoryWaits)) {
            memoryWaits++
            schedule(now + KeepAlivePolicy.LOW_MEMORY_WAIT_MS)
            return
        }
        waiting = false
        keepPhoneAwake()
        history = history.copy(lastStartMs = now)
        connect(isRestart = true)
    }

    /** Does nothing when the app is gone or no longer lets others in; it is tried again when the app changes. */
    private fun connect(isRestart: Boolean) {
        val service = BackgroundEntry.find(context, packageName) ?: return
        val opened = Connection(isRestart)
        connection = opened
        if (runCatching { context.bindService(service, opened, BIND_FLAGS) }.getOrDefault(false)) {
            handler.postDelayed({ opened.checkConnected() }, START_TIMEOUT_MS)
        } else {
            // Android keeps a refused connection registered until it is released.
            disconnect()
        }
    }

    private fun disconnect() {
        connection?.let { runCatching { context.unbindService(it) } }
        connection = null
    }

    private fun isLowMemory(): Boolean {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return info.lowMemory
    }

    /** With the phone closed it could fall asleep halfway through the app's start. */
    private fun keepPhoneAwake() {
        context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            .acquire(AWAKE_MS)
    }

    private inner class Connection(private var isRestart: Boolean) : ServiceConnection {
        private var connected = false

        override fun onServiceConnected(name: ComponentName?, service: IBinder?) = onUp()

        /** The app is up, it just has nothing to say to us. */
        override fun onNullBinding(name: ComponentName?) = onUp()

        override fun onServiceDisconnected(name: ComponentName?) = onLost()

        override fun onBindingDied(name: ComponentName?) = onLost()

        private fun onUp() {
            if (connection !== this) {
                return
            }
            connected = true
            store.setBlocked(packageName, false)
            KeepAliveNotices.hideStopped(context, packageName)
            if (isRestart) {
                isRestart = false
                store.setLastRestart(packageName, System.currentTimeMillis())
            }
        }

        /**
         * Some phones keep an app that crashed from starting until the user opens it. The user is told
         * once; a notice they cleared does not come back with every try.
         */
        fun checkConnected() {
            if (connection !== this || connected) {
                return
            }
            isRestart = false
            history = KeepAlivePolicy.afterBarredStart(history)
            if (!store.isBlocked(packageName)) {
                store.setBlocked(packageName, true)
                KeepAliveNotices.showStopped(context, packageName)
            }
        }

        /** A late word from a connection that was already replaced says nothing about the app now. */
        private fun onLost() {
            if (connection === this) {
                onDied()
            }
        }
    }

    private companion object {
        /**
         * Lends the app the launcher's priority (see [KeepAliveNotices.holdPriority]), but not its right to
         * use the network while the phone sleeps.
         */
        const val BIND_FLAGS = Context.BIND_AUTO_CREATE or Context.BIND_NOT_FOREGROUND
        const val ALARM_TAG = "fliplauncher:keepalive"
        const val WAKE_LOCK_TAG = "fliplauncher:keepalive"
        const val AWAKE_MS = 20_000L
        const val START_TIMEOUT_MS = 60_000L
    }
}
