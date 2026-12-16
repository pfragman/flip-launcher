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

        val notifications = eligible
            .filter { !it.isCall && it.hasDisplayText() }
            .sortedByDescending { it.postTime }

        return NotificationState(
            activeCall = activeCall,
            latestNotification = notifications.firstOrNull(),
            notifications = notifications
        )
    }
}
