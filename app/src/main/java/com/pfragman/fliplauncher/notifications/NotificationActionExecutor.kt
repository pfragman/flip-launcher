package com.pfragman.fliplauncher.notifications

object NotificationActionExecutor {

    fun execute(type: NotificationActionType): Boolean {
        return ActiveCallHolder.executeAction(type)
    }
}
