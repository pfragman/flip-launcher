package com.pfragman.fliplauncher.notifications

data class NotificationState(
    val activeCall: NotificationSnapshot?,
    val latestNotification: NotificationSnapshot?,
    /** All non-call notifications with text, newest first. Defaults to the latest one for callers that only know it. */
    val notifications: List<NotificationSnapshot> = listOfNotNull(latestNotification)
)
