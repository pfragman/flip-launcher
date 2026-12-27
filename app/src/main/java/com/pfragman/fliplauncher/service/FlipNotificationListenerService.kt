package com.pfragman.fliplauncher.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.pfragman.fliplauncher.keepalive.KeepAlive
import com.pfragman.fliplauncher.notifications.ActiveCallHolder
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationCommands
import com.pfragman.fliplauncher.notifications.NotificationDebugLogger
import com.pfragman.fliplauncher.notifications.NotificationParser
import com.pfragman.fliplauncher.notifications.NotificationSnapshot
import com.pfragman.fliplauncher.notifications.NotificationState
import com.pfragman.fliplauncher.notifications.NotificationStateSelector

class FlipNotificationListenerService : NotificationListenerService() {

    /**
     * Parsed notifications by system key, so a post or removal parses only the one that changed
     * instead of fetching and parsing every active notification again. Main thread only.
     */
    private val snapshots = LinkedHashMap<String, NotificationSnapshot>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationCommands.attach(this)
        reloadAll()
        KeepAlive.start(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        KeepAlive.stop()
        NotificationCommands.detach(this)
        snapshots.clear()
        ActiveCallHolder.clear()
        NotificationBridge.sendStateUpdate(NotificationState(activeCall = null, latestNotification = null))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) {
            reloadAll()
            return
        }
        NotificationDebugLogger.logPosted(sbn)
        if (isOwnOngoing(sbn)) {
            return
        }
        KeepAlive.onAppSeen(sbn.packageName)
        snapshots[sbn.key] = NotificationParser.fromStatusBarNotification(sbn)
        dispatchState()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn == null) {
            reloadAll()
            return
        }
        snapshots.remove(sbn.key)
        dispatchState()
    }

    override fun onDestroy() {
        KeepAlive.stop()
        NotificationCommands.detach(this)
        super.onDestroy()
    }

    private fun reloadAll() {
        snapshots.clear()
        activeNotifications?.filterNot(::isOwnOngoing)?.forEach { snapshots[it.key] = NotificationParser.fromStatusBarNotification(it) }
        dispatchState()
    }

    /** The ringing timer has a window of its own under the controls, and Keep alive's notice only satisfies Android. */
    private fun isOwnOngoing(sbn: StatusBarNotification): Boolean = sbn.packageName == packageName && sbn.isOngoing

    private fun dispatchState() {
        val state = NotificationStateSelector.selectSnapshots(snapshots.values.toList())
        ActiveCallHolder.update(state.activeCall, findSource(state.activeCall))
        NotificationBridge.sendStateUpdate(state)
    }

    /** The live notification behind a call card, fetched by key only while a call is showing. */
    private fun findSource(snapshot: NotificationSnapshot?): StatusBarNotification? {
        if (snapshot == null) {
            return null
        }
        return runCatching { getActiveNotifications(arrayOf(snapshot.systemKey)) }.getOrNull()?.firstOrNull()
    }
}
