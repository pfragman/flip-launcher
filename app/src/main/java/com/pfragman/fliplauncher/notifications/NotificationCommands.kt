package com.pfragman.fliplauncher.notifications

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.lang.ref.WeakReference

/**
 * Opens or clears notifications through the connected listener service.
 * Every call returns false when notification access is missing, so callers can fall back.
 */
object NotificationCommands {
    @Volatile
    private var listener: WeakReference<NotificationListenerService>? = null

    fun attach(service: NotificationListenerService) {
        listener = WeakReference(service)
    }

    fun detach(service: NotificationListenerService) {
        if (listener?.get() === service) {
            listener = null
        }
    }

    /** Fires the notification's own tap action, so Android opens exactly what the app intended. */
    fun open(systemKey: String): Boolean {
        val service = listener?.get() ?: return false
        val sbn = findActive(service, systemKey) ?: return false
        val contentIntent = sbn.notification.contentIntent ?: return false
        if (!send(contentIntent)) {
            return false
        }
        // The system shade removes auto-cancel notifications on tap; do the same here.
        if (sbn.notification.flags and Notification.FLAG_AUTO_CANCEL != 0) {
            runCatching { service.cancelNotification(sbn.key) }
        }
        return true
    }

    /** Clears one notification, as a swipe in the system shade would. */
    fun clear(systemKey: String): Boolean {
        val service = listener?.get() ?: return false
        val sbn = findActive(service, systemKey) ?: return false
        return runCatching { service.cancelNotification(sbn.key) }.isSuccess
    }

    /** Clears everything the user could swipe away; ongoing ones (calls, music) stay. */
    fun clearAll(): Boolean {
        val service = listener?.get() ?: return false
        return runCatching { service.cancelAllNotifications() }.isSuccess
    }

    private fun send(intent: PendingIntent): Boolean {
        return runCatching { intent.send() }.isSuccess
    }

    private fun findActive(service: NotificationListenerService, systemKey: String): StatusBarNotification? {
        if (systemKey.isBlank()) {
            return null
        }
        return runCatching { service.activeNotifications?.firstOrNull { it.key == systemKey } }.getOrNull()
    }
}
