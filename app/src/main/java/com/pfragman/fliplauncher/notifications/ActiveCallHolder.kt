package com.pfragman.fliplauncher.notifications

import android.app.Notification
import android.service.notification.StatusBarNotification

object ActiveCallHolder {
    @Volatile
    private var activeCallNotification: StatusBarNotification? = null

    fun update(activeCall: NotificationSnapshot?, source: StatusBarNotification?) {
        activeCallNotification = if (activeCall != null && source != null) source else null
    }

    fun clear() {
        activeCallNotification = null
    }

    fun executeAction(type: NotificationActionType): Boolean {
        val sbn = activeCallNotification ?: return false
        val actions = sbn.notification.actions ?: return false
        val snapshot = NotificationParser.fromStatusBarNotification(sbn)
        val targetIndex = snapshot.actions.firstOrNull { it.type == type }?.actionIndex ?: return false
        val action = actions.getOrNull(targetIndex) ?: return false
        return runCatching {
            action.actionIntent?.send()
            true
        }.getOrDefault(false)
    }
}
