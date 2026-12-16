package com.pfragman.fliplauncher.notifications

enum class NotificationActionType {
    ANSWER,
    DECLINE,
    OTHER
}

data class NotificationActionInfo(
    val label: String,
    val type: NotificationActionType,
    val actionIndex: Int
)
