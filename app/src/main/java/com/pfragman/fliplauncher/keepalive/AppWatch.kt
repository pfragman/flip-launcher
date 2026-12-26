package com.pfragman.fliplauncher.keepalive

import android.app.ActivityManager
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import kotlin.concurrent.thread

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
    private var memoryWaits = 0
    private var waiting = false
    private val restartAlarm = AlarmManager.OnAlarmListener(::onRestartDue)

    /** Connects without counting it as a restart; also starts the app if it is not running. */
    fun start() {
        if (connection == null && !waiting) {
            connect(isRestart = false)
        }
    }

    fun stop() {
        alarms.cancel(restartAlarm)
        waiting = false
        disconnect()
    }

    /** May be told of one death several times: by the connection and by the phone stopping the app. */
    fun onDied() {
        if (waiting) {
            return
        }
        disconnect()
        val now = SystemClock.elapsedRealtime()
        history = KeepAlivePolicy.afterDeath(history, now)
        memoryWaits = 0
        schedule(KeepAlivePolicy.restartAt(history, store.gapMinutes(), now))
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
        val entry = BackgroundEntry.find(context, packageName) ?: return
        val opened = Connection(isRestart)
        connection = opened
        val provider = entry.provider
        if (provider == null) {
            bind(opened, entry.service)
            return
        }
        // Waits for the app to come up, which takes seconds on a slow phone.
        thread(name = "keep-alive") {
            wakeThrough(provider)
            handler.post { bind(opened, entry.service) }
        }
    }

    /** Only asks for the provider and lets go again; nothing is read. Unstable, or its death would end the launcher too. */
    private fun wakeThrough(provider: String) {
        runCatching { context.contentResolver.acquireUnstableContentProviderClient(provider)?.close() }
    }

    private fun bind(opened: Connection, service: Intent) {
        if (connection !== opened) {
            return
        }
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
            if (isRestart) {
                isRestart = false
                store.setLastRestart(packageName, System.currentTimeMillis())
            }
        }

        /**
         * Some phones keep an app that crashed from starting until the user opens it. The connection
         * stays, so the app is watched again from then on.
         */
        fun checkConnected() {
            if (connection === this && !connected) {
                isRestart = false
                store.setBlocked(packageName, true)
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
        /** The app keeps its own low priority: the phone may still end it when memory runs out. */
        const val BIND_FLAGS = Context.BIND_AUTO_CREATE or Context.BIND_WAIVE_PRIORITY
        const val ALARM_TAG = "fliplauncher:keepalive"
        const val WAKE_LOCK_TAG = "fliplauncher:keepalive"
        const val AWAKE_MS = 20_000L
        const val START_TIMEOUT_MS = 30_000L
    }
}
