package com.pfragman.fliplauncher.notifications

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.pfragman.fliplauncher.service.FlipNotificationListenerService

object NotificationAccess {

    fun isEnabled(context: Context): Boolean {
        val listeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        val component = ComponentName(context, FlipNotificationListenerService::class.java)
        return listeners.contains(component.flattenToString())
    }
}
