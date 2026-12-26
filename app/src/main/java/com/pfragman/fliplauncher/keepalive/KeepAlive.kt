package com.pfragman.fliplauncher.keepalive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.pfragman.fliplauncher.data.AppChanges

/**
 * Starts the apps the user picked again after they die. Some phones even bar an app that died in the
 * background from starting itself, so its notifications stop until it is opened.
 *
 * Runs while the notification listener is connected, because that is what keeps the launcher's own
 * process up. Main thread only.
 */
object KeepAlive {
    private val handler = Handler(Looper.getMainLooper())
    private val watches = mutableMapOf<String, AppWatch>()
    private var appContext: Context? = null

    init {
        // An update ends the app and its connection, and may bring or remove its way in.
        AppChanges.addListener { packageName -> handler.post { watches[packageName]?.start() } }
    }

    fun start(context: Context) {
        if (appContext != null) {
            return
        }
        val app = context.applicationContext
        appContext = app
        AppChanges.watch(app)
        val stopped = IntentFilter(Intent.ACTION_PACKAGE_RESTARTED).apply { addDataScheme("package") }
        ContextCompat.registerReceiver(app, stoppedReceiver, stopped, ContextCompat.RECEIVER_EXPORTED)
        refresh()
    }

    fun stop() {
        val app = appContext ?: return
        appContext = null
        app.unregisterReceiver(stoppedReceiver)
        watches.values.forEach(AppWatch::stop)
        watches.clear()
    }

    /** Follows the user's list after a change to it. */
    fun refresh() {
        val app = appContext ?: return
        val store = KeepAliveStore(app)
        val wanted = store.packages()
        (watches.keys - wanted).forEach { watches.remove(it)?.stop() }
        wanted.forEach { packageName ->
            watches.getOrPut(packageName) { AppWatch(app, packageName, store, handler) }.start()
        }
    }

    fun onGapChanged() = watches.values.forEach(AppWatch::onGapChanged)

    /** Despite its name, sent when an app was force-stopped, by the user or by the phone. */
    private val stoppedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            watches[intent?.data?.schemeSpecificPart]?.onDied()
        }
    }
}
