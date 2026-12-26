package com.pfragman.fliplauncher.notifications

/** Answers, declines or ends the call an app shows in its notification, by firing the app's own button. */
object CallCommands {
    /** What the call showing now offers; false for both when there is none. */
    fun canAnswer(): Boolean = offers(NotificationActionType.ANSWER)

    /** Also true while a call runs on, where declining hangs up. */
    fun canDecline(): Boolean = offers(NotificationActionType.DECLINE)

    fun isRinging(): Boolean = canAnswer() && canDecline()

    fun run(type: NotificationActionType): Boolean = ActiveCallHolder.executeAction(type)

    private fun offers(type: NotificationActionType): Boolean = NotificationBridge.getLastState().activeCall?.offers(type) == true
}
