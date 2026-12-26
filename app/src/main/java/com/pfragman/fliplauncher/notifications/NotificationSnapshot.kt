package com.pfragman.fliplauncher.notifications

data class NotificationSnapshot(
    val packageName: String,
    val title: String,
    val body: String,
    val category: String?,
    val isOngoing: Boolean,
    val postTime: Long,
    val isCall: Boolean,
    val actions: List<NotificationActionInfo>,
    val notificationKey: String,
    /** The system's own key, used to open or clear this notification through the listener. */
    val systemKey: String = "",
    val isClearable: Boolean = true,
    /** A player's own notification; the home page's media window shows it instead. */
    val isMedia: Boolean = false
) {
    fun offers(type: NotificationActionType): Boolean = actions.any { it.type == type }

    fun hasDisplayText(): Boolean {
        return title.isNotBlank() || body.isNotBlank()
    }
}
