package com.pfragman.fliplauncher.notifications

import android.service.notification.StatusBarNotification

object NotificationStateSelector {

    fun select(notifications: Array<StatusBarNotification>?): NotificationState {
        if (notifications.isNullOrEmpty()) {
            return NotificationState(activeCall = null, latestNotification = null)
        }

        val snapshots = notifications.map { NotificationParser.fromStatusBarNotification(it) }
        return selectSnapshots(snapshots)
    }

    fun selectSnapshots(snapshots: List<NotificationSnapshot>): NotificationState {
        val eligible = snapshots.filter { it.hasDisplayText() || it.isCall }

        val activeCall = eligible
            .filter { it.isCall }
            .maxByOrNull { it.postTime }

        // The list holds what the user can act on and dismiss. Players have the media window, and
        // standing notices that Android lets nobody clear (a background service, USB debugging)
        // would sit in the list for good.
        val notifications = eligible
            .filter { !it.isCall && it.hasDisplayText() && it.isClearable && !it.isMedia }
            .sortedByDescending { it.postTime }

        return NotificationState(
            activeCall = activeCall,
            latestNotification = notifications.firstOrNull(),
            notifications = notifications
        )
    }
}
