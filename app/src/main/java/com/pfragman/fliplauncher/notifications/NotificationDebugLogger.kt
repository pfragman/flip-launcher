package com.pfragman.fliplauncher.notifications

import android.app.Notification
import android.service.notification.StatusBarNotification
import android.util.Log
import com.pfragman.fliplauncher.BuildConfig

object NotificationDebugLogger {

    private const val TAG = "FlipNotifDebug"

    fun logPosted(sbn: StatusBarNotification) {
        if (!BuildConfig.DEBUG) {
            return
        }

        val notification = sbn.notification
        val extras = notification.extras ?: return
        val extraKeys = extras.keySet().joinToString(", ")
        val actionLabels = notification.actions
            ?.map { it.title?.toString().orEmpty() }
            ?.joinToString(", ")
            .orEmpty()

        Log.d(
            TAG,
            "posted pkg=${sbn.packageName} category=${notification.category} " +
                "flags=${notification.flags} postTime=${sbn.postTime} keys=[$extraKeys] " +
                "actions=[$actionLabels]"
        )
    }
}
