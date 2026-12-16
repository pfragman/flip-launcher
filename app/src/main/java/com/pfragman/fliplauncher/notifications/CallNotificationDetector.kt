package com.pfragman.fliplauncher.notifications

import android.app.Notification

object CallNotificationDetector {

    private val VOIP_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.thoughtcrime.securesms"
    )

    private val CALL_TEXT_HINTS = listOf(
        "incoming call",
        "voice call",
        "video call",
        "calling",
        "ringing"
    )

    fun isCall(
        packageName: String,
        category: String?,
        isOngoing: Boolean,
        actions: List<NotificationActionInfo>,
        title: String,
        body: String
    ): Boolean {
        if (category == Notification.CATEGORY_CALL) {
            return true
        }

        val hasCallAction = actions.any {
            it.type == NotificationActionType.ANSWER || it.type == NotificationActionType.DECLINE
        }
        if (hasCallAction) {
            return true
        }

        if (!isOngoing || packageName !in VOIP_PACKAGES) {
            return false
        }

        val combined = "$title $body".lowercase()
        return CALL_TEXT_HINTS.any { combined.contains(it) }
    }

    fun isVoipPackage(packageName: String): Boolean {
        return packageName in VOIP_PACKAGES
    }

    fun friendlyAppLabel(packageName: String): String {
        return when (packageName) {
            "com.whatsapp", "com.whatsapp.w4b" -> "WhatsApp"
            "org.telegram.messenger" -> "Telegram"
            "org.thoughtcrime.securesms" -> "Signal"
            else -> packageName
        }
    }
}
