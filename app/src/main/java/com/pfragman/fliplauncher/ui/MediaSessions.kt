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

    /** The active players, the most important first. */
    var active: List<Player> = emptyList()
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
        active.forEach(Player::forget)
        active = sessions.map { Player(it, onChanged) }
    }
}

/**
 * One player and what it last told. Asking it again is a trip to the system that brings the whole
 * cover along, so its track and state are asked for once and then kept as the player sends them.
 */
class Player(private val controller: MediaController, private val onChanged: () -> Unit) {
    private val changes = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            playbackState = state
            onChanged()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            this@Player.metadata = metadata
            onChanged()
        }
    }

    val packageName: String = controller.packageName

    var metadata: MediaMetadata?
        private set

    var playbackState: PlaybackState?
        private set

    init {
        // Listening before asking, so nothing sent in between is lost.
        controller.registerCallback(changes)
        metadata = controller.metadata
        playbackState = controller.playbackState
    }

    fun forget() = controller.unregisterCallback(changes)
}
