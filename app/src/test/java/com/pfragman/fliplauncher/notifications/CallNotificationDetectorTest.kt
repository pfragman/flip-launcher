package com.pfragman.fliplauncher.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallNotificationDetectorTest {

    @Test
    fun isCall_trueForCategoryCall() {
        assertTrue(
            CallNotificationDetector.isCall(
                packageName = "com.example.phone",
                category = CATEGORY_CALL,
                isOngoing = false,
                actions = emptyList(),
                title = "",
                body = ""
            )
        )
    }

    @Test
    fun isCall_trueForOngoingNotificationWithCallButtons() {
        assertTrue(isCallWithButtons(isOngoing = true))
    }

    @Test
    fun isCall_falseForAnInvitationWithTheSameButtons() {
        assertFalse(isCallWithButtons(isOngoing = false))
    }

    private fun isCallWithButtons(isOngoing: Boolean): Boolean = CallNotificationDetector.isCall(
        packageName = "com.unknown.app",
        category = null,
        isOngoing = isOngoing,
        actions = listOf(
            NotificationActionInfo("Accept", NotificationActionType.ANSWER, 0),
            NotificationActionInfo("Decline", NotificationActionType.DECLINE, 1)
        ),
        title = "Someone",
        body = ""
    )

    @Test
    fun isCall_trueForOngoingVoipPackageWithCallText() {
        assertTrue(
            CallNotificationDetector.isCall(
                packageName = "com.whatsapp",
                category = null,
                isOngoing = true,
                actions = emptyList(),
                title = "Alice",
                body = "Incoming voice call"
            )
        )
    }

    @Test
    fun isCall_falseForRegularWhatsAppMessage() {
        assertFalse(
            CallNotificationDetector.isCall(
                packageName = "com.whatsapp",
                category = null,
                isOngoing = false,
                actions = emptyList(),
                title = "Alice",
                body = "Hey there"
            )
        )
    }

    @Test
    fun friendlyAppLabel_mapsKnownPackages() {
        assertEquals("WhatsApp", CallNotificationDetector.friendlyAppLabel("com.whatsapp"))
        assertEquals("Telegram", CallNotificationDetector.friendlyAppLabel("org.telegram.messenger"))
        assertEquals("Signal", CallNotificationDetector.friendlyAppLabel("org.thoughtcrime.securesms"))
    }

    private companion object {
        const val CATEGORY_CALL = "call"
    }
}
