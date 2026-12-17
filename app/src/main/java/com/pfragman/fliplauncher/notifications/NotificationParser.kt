package com.pfragman.fliplauncher.notifications

import android.app.Notification
import android.os.Bundle
import android.service.notification.StatusBarNotification

object NotificationParser {

    // Extras that hold structure or identity, never message content.
    private val NON_CONTENT_KEYS = setOf(
        Notification.EXTRA_TITLE,
        Notification.EXTRA_TEMPLATE,
        "android.substName",
        "android.selfDisplayName"
    )

    fun fromStatusBarNotification(sbn: StatusBarNotification): NotificationSnapshot {
        val notification = sbn.notification
        val text = textExtras(notification.extras ?: Bundle.EMPTY)
        val title = extractTitle(text)
        val body = extractBody(text, title)
        val actions = extractActions(notification)
        val category = notification.category
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isCall = CallNotificationDetector.isCall(
            packageName = sbn.packageName,
            category = category,
            isOngoing = isOngoing,
            actions = actions,
            title = title,
            body = body
        )

        return NotificationSnapshot(
            packageName = sbn.packageName,
            title = title,
            body = body,
            category = category,
            isOngoing = isOngoing,
            postTime = sbn.postTime,
            isCall = isCall,
            actions = actions,
            notificationKey = buildNotificationKey(sbn),
            systemKey = sbn.key,
            isClearable = sbn.isClearable,
            isMedia = isMedia(notification)
        )
    }

    private fun isMedia(notification: Notification): Boolean {
        return notification.category == Notification.CATEGORY_TRANSPORT ||
            notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
    }

    fun extractTitle(extras: Map<String, CharSequence?>): String {
        return firstNonEmpty(extras, listOf(Notification.EXTRA_TITLE))
    }

    fun extractBody(extras: Map<String, CharSequence?>, title: String): String {
        val body = firstNonEmpty(
            extras,
            listOf(
                Notification.EXTRA_TEXT,
                Notification.EXTRA_BIG_TEXT,
                Notification.EXTRA_SUB_TEXT,
                Notification.EXTRA_INFO_TEXT,
                Notification.EXTRA_SUMMARY_TEXT
            )
        )
        if (body.isNotBlank()) {
            return body
        }
        return fallbackBody(extras, title)
    }

    /**
     * Text-valued extras only. A typed read like getCharSequence on a non-text extra (Boolean,
     * Icon, ApplicationInfo, ...) makes Android 10 build and log an exception with a stack trace,
     * so values are read untyped and filtered here.
     */
    @Suppress("DEPRECATION")
    private fun textExtras(extras: Bundle): Map<String, CharSequence?> {
        return extras.keySet().associateWith { extras.get(it) as? CharSequence }
    }

    private fun firstNonEmpty(extras: Map<String, CharSequence?>, keys: List<String>): String {
        for (key in keys) {
            val value = extras[key]?.toString()?.trim().orEmpty()
            if (value.isNotEmpty()) {
                return value
            }
        }
        return ""
    }

    private fun fallbackBody(extras: Map<String, CharSequence?>, title: String): String {
        for ((key, value) in extras) {
            if (key in NON_CONTENT_KEYS) {
                continue
            }
            val text = value?.toString()?.trim().orEmpty()
            if (text.isNotEmpty() && text != title) {
                return text
            }
        }
        return ""
    }

    private fun extractActions(notification: Notification): List<NotificationActionInfo> {
        val actions = notification.actions ?: return emptyList()
        return actions.mapIndexed { index, action ->
            val label = action.title?.toString().orEmpty()
            NotificationActionInfo(
                label = label,
                type = classifyActionLabel(label),
                actionIndex = index
            )
        }
    }

    private fun classifyActionLabel(label: String): NotificationActionType {
        val normalized = label.lowercase()
        return when {
            normalized.contains("answer") ||
                normalized.contains("accept") ||
                normalized.contains("pick up") -> NotificationActionType.ANSWER
            normalized.contains("decline") ||
                normalized.contains("reject") ||
                normalized.contains("hang up") ||
                normalized.contains("end call") -> NotificationActionType.DECLINE
            else -> NotificationActionType.OTHER
        }
    }

    fun buildNotificationKey(sbn: StatusBarNotification): String {
        return "${sbn.packageName}:${sbn.id}:${sbn.tag.orEmpty()}"
    }
}
