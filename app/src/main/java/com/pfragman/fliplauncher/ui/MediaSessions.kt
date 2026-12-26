package com.pfragman.fliplauncher.ui

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.pfragman.fliplauncher.service.FlipNotificationListenerService

/**
 * The players on the phone, by way of the notification access. [onChanged] is called on the main
 * thread when a player comes or goes, starts or stops, or changes its track; without access it never is.
 */
class MediaSessions(context: Context, private val onChanged: () -> Unit) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, FlipNotificationListenerService::class.java)
    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
        watch(sessions.orEmpty())
        onChanged()
    }
    private val sessionChanged = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = onChanged()
        override fun onMetadataChanged(metadata: MediaMetadata?) = onChanged()
    }

    /** The active sessions, the most important first. */
    var active: List<MediaController> = emptyList()
        private set

    fun start() {
        stop()
        // Refused without notification access.
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsChanged, listener)
            watch(manager.getActiveSessions(listener))
        }
    }

    fun stop() {
        manager.removeOnActiveSessionsChangedListener(sessionsChanged)
        watch(emptyList())
    }

    private fun watch(sessions: List<MediaController>) {
        active.forEach { it.unregisterCallback(sessionChanged) }
        active = sessions
        active.forEach { it.registerCallback(sessionChanged) }
    }
}
