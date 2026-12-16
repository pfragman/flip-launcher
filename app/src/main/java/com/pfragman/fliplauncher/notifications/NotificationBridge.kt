package com.pfragman.fliplauncher.notifications

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList

/** Hands notification state from the listener service to the home page, in process and on the main thread. */
object NotificationBridge {

    @Volatile
    private var lastState: NotificationState = NotificationState(activeCall = null, latestNotification = null)

    fun getLastState(): NotificationState = lastState

    private val listeners = CopyOnWriteArrayList<(NotificationState) -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun addListener(listener: (NotificationState) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (NotificationState) -> Unit) {
        listeners.remove(listener)
    }

    /** Updates that change nothing the home page shows (e.g. a progress tick) are dropped here. */
    fun sendStateUpdate(state: NotificationState) {
        if (state == lastState) {
            return
        }
        lastState = state
        mainHandler.post { listeners.forEach { it(state) } }
    }
}
