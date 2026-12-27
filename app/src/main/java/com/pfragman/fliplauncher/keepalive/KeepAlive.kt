package com.pfragman.fliplauncher.keepalive

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.pfragman.fliplauncher.data.AppChanges

/**
 * Keeps the apps the user picked from being ended first when memory runs out, and starts them again after
 * they die. Some phones bar an app that died with a low priority, so its notifications stop until it is
 * opened; an app the launcher holds up is not barred.
 *
 * Runs while the notification listener is connected, because that is what keeps the launcher's own
 * process up. Main thread only.
 */
object KeepAlive {
    private val handler = Handler(Looper.getMainLooper())
    private val watches = mutableMapOf<String, AppWatch>()
    private var host: Service? = null

    init {
        // An update ends the app and its connection, and may bring or remove its way in.
        AppChanges.addListener { packageName -> handler.post { watches[packageName]?.start() } }
    }

    fun start(service: Service) {
        if (host != null) {
            return
        }
        host = service
        val app = service.applicationContext
        AppChanges.watch(app)
        val stopped = IntentFilter(Intent.ACTION_PACKAGE_RESTARTED).apply { addDataScheme("package") }
        ContextCompat.registerReceiver(app, stoppedReceiver, stopped, ContextCompat.RECEIVER_EXPORTED)
        refresh()
    }

    fun stop() {
        val service = host ?: return
        host = null
        service.applicationContext.unregisterReceiver(stoppedReceiver)
        watches.values.forEach(AppWatch::stop)
        watches.clear()
        KeepAliveNotices.releasePriority(service)
    }

    /** Follows the user's list after a change to it. */
    fun refresh() {
        val service = host ?: return
        val app = service.applicationContext
        val store = KeepAliveStore(app)
        val wanted = store.packages()
        // First, so that no app is connected while the launcher itself still has a low priority.
        if (wanted.isEmpty()) KeepAliveNotices.releasePriority(service) else KeepAliveNotices.holdPriority(service)
        (watches.keys - wanted).forEach { watches.remove(it)?.stop() }
        wanted.forEach { packageName ->
            watches.getOrPut(packageName) { AppWatch(app, packageName, store, handler) }.start()
        }
    }

    fun onHomeShown() = watches.values.forEach(AppWatch::onHomeShown)

    /** The app posted something, so it runs, whoever started it. */
    fun onAppSeen(packageName: String) {
        watches[packageName]?.onSeenRunning()
    }

    fun onGapChanged() = watches.values.forEach(AppWatch::onGapChanged)

    /** Despite its name, sent when an app was force-stopped, by the user or by the phone. */
    private val stoppedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            watches[intent?.data?.schemeSpecificPart]?.onDied()
        }
    }
}
