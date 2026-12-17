package com.pfragman.fliplauncher.ui

import android.content.res.ColorStateList
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.pfragman.fliplauncher.R

/**
 * The home page's media window: the player's name and elapsed time in the title bar, a play or
 * pause keycap, title and artist in a white field, and a progress trough. Display only.
 */
class MediaWindow(private val card: View, private val appLabels: AppLabels) {
    private val appView: TextView = card.findViewById(R.id.media_app)
    private val timeView: TextView = card.findViewById(R.id.media_time)
    private val stateIcon: ImageView = card.findViewById(R.id.media_state_icon)
    private val titleView: TextView = card.findViewById(R.id.media_title)
    private val artistView: TextView = card.findViewById(R.id.media_artist)
    private val progress: ProgressBar = card.findViewById(R.id.media_progress)

    init {
        card.findViewById<View>(R.id.media_title_stripes).background =
            StripesDrawable(card.resources.displayMetrics.density)
        // The keycap is as tall as the text field beside it, whatever the font size; keep it square.
        stateIcon.addOnLayoutChangeListener { icon, left, top, right, bottom, _, _, _, _ ->
            val height = bottom - top
            if (height > 0 && right - left != height) {
                icon.post {
                    icon.layoutParams = icon.layoutParams.apply { width = height }
                }
            }
        }
    }

    fun hide() {
        card.visibility = View.GONE
    }

    /** Shows the session that is playing, else a paused one that names its track; hides without either. */
    fun show(sessions: List<MediaController>) {
        val playing = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val controller = playing ?: sessions.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED && nowPlaying(it).title.isNotEmpty()
        }
        if (controller == null) {
            hide()
            return
        }
        render(controller, isPlaying = playing != null)
    }

    private fun render(controller: MediaController, isPlaying: Boolean) {
        val appName = appLabels.labelFor(controller.packageName)
        val track = nowPlaying(controller)
        appView.text = appName
        titleView.text = track.title.ifEmpty { appName }
        artistView.text = track.artist
        artistView.visibility = if (track.artist.isEmpty()) View.GONE else View.VISIBLE

        val textColor = if (isPlaying) COLOR_ACTIVE_TEXT else COLOR_PAUSED
        titleView.setTextColor(textColor)
        artistView.setTextColor(textColor)
        stateIcon.setImageResource(if (isPlaying) R.drawable.ic_media_play else R.drawable.ic_media_pause)

        val position = currentPosition(controller.playbackState, isPlaying)
        val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        timeView.text = if (position >= 0) NowPlayingText.clock(position) else ""
        if (position >= 0 && duration > 0) {
            progress.progress = (position.coerceAtMost(duration) * progress.max / duration).toInt()
            progress.progressTintList = ColorStateList.valueOf(if (isPlaying) COLOR_PROGRESS else COLOR_PAUSED)
            progress.visibility = View.VISIBLE
        } else {
            progress.visibility = View.GONE
        }
        card.visibility = View.VISIBLE
    }

    private fun nowPlaying(controller: MediaController): NowPlaying {
        val metadata = controller.metadata ?: return NowPlaying("", "")
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        return NowPlayingText.from(title, artist)
    }

    /** The reported position is as of its last update, so a playing session is carried forward to now. */
    private fun currentPosition(state: PlaybackState?, isPlaying: Boolean): Long {
        if (state == null || state.position < 0) {
            return -1
        }
        if (!isPlaying || state.lastPositionUpdateTime <= 0) {
            return state.position
        }
        val sinceUpdate = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
        return state.position + (sinceUpdate * state.playbackSpeed).toLong()
    }

    private companion object {
        const val COLOR_ACTIVE_TEXT = 0xFF000000.toInt()
        const val COLOR_PAUSED = 0xFF808080.toInt()
        const val COLOR_PROGRESS = 0xFF000080.toInt()
    }
}
