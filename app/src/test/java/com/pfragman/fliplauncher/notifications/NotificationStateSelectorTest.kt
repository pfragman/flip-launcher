package com.pfragman.fliplauncher.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationStateSelectorTest {

    @Test
    fun selectSnapshots_prioritizesCallOverNewerMessage() {
        val call = snapshot(
            packageName = "com.whatsapp",
            title = "Alice",
            body = "Incoming voice call",
            postTime = 100L,
            isCall = true
        )
        val message = snapshot(
            packageName = "com.whatsapp",
            title = "Bob",
            body = "New message",
            postTime = 200L,
            isCall = false
        )

        val state = NotificationStateSelector.selectSnapshots(listOf(message, call))

        assertEquals(call, state.activeCall)
        assertEquals(message, state.latestNotification)
    }

    @Test
    fun selectSnapshots_picksNewestCallWhenMultiple() {
        val olderCall = snapshot(
            packageName = "com.whatsapp",
            title = "Alice",
            body = "Call",
            postTime = 100L,
            isCall = true
        )
        val newerCall = snapshot(
            packageName = "org.telegram.messenger",
            title = "Bob",
            body = "Video call",
            postTime = 300L,
            isCall = true
        )

        val state = NotificationStateSelector.selectSnapshots(listOf(olderCall, newerCall))

        assertEquals(newerCall, state.activeCall)
        assertNull(state.latestNotification)
    }

    @Test
    fun selectSnapshots_returnsEmptyWhenNoEligibleNotifications() {
        val state = NotificationStateSelector.selectSnapshots(emptyList())

        assertNull(state.activeCall)
        assertNull(state.latestNotification)
    }

    @Test
    fun selectSnapshots_listLeavesOutPlayersAndNoticesThatCannotBeCleared() {
        val message = snapshot("com.whatsapp", "Bob", "Hello", postTime = 1L, isCall = false)
        val player = snapshot("player", "Song", "Artist", postTime = 2L, isCall = false).copy(isMedia = true)
        val standing = snapshot("signal", "Signal", "Background connection enabled", postTime = 3L, isCall = false)
            .copy(isClearable = false)

        val state = NotificationStateSelector.selectSnapshots(listOf(message, player, standing))

        assertEquals(listOf(message), state.notifications)
        assertEquals(message, state.latestNotification)
    }

    private fun snapshot(
        packageName: String,
        title: String,
        body: String,
        postTime: Long,
        isCall: Boolean
    ): NotificationSnapshot {
        return NotificationSnapshot(
            packageName = packageName,
            title = title,
            body = body,
            category = null,
            isOngoing = isCall,
            postTime = postTime,
            isCall = isCall,
            actions = emptyList(),
            notificationKey = "$packageName:1:"
        )
    }
}
