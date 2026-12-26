package com.pfragman.fliplauncher.ui

import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.theme.slotColor
import com.pfragman.fliplauncher.theme.slotColors

/**
 * The home page's media window: the player's name and the time left in the title bar, the cover
 * beside title and artist, and a play or pause sign in front of a progress trough. Display only.
 */
class MediaWindow(private val card: View, private val appLabels: AppLabels) {
    private val appView: TextView = card.findViewById(R.id.media_app)
    private val timeView: TextView = card.findViewById(R.id.media_time)
    private val stateIcon: ImageView = card.findViewById(R.id.media_state_icon)
    private val artView: ImageView = card.findViewById(R.id.media_art)
    private val art = MediaArt(artView)
    private val titleView: TextView = card.findViewById(R.id.media_title)
    private val artistView: TextView = card.findViewById(R.id.media_artist)
    private val progress: ProgressBar = card.findViewById(R.id.media_progress)

    init {
        // The cover is as tall as the text field beside it, whatever the font size; keep it square.
        artView.addOnLayoutChangeListener { cover, left, top, right, bottom, _, _, _, _ ->
            val height = bottom - top
            if (height > 0 && right - left != height) {
                cover.post {
                    cover.layoutParams = cover.layoutParams.apply { width = height }
                }
            }
        }
    }

    fun hide() {
        card.visibility = View.GONE
    }

    /**
     * Shows the session that is playing, else a paused one that names its track; hides without either.
     * True while the window has to be shown again in a second: the time runs, or the cover is still to come.
     */
    fun show(sessions: List<MediaController>): Boolean {
        val playing = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val controller = playing ?: sessions.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED && nowPlaying(it).title.isNotEmpty()
        }
        if (controller == null) {
            hide()
            return false
        }
        render(controller, isPlaying = playing != null)
        return playing != null || art.isWaiting
    }

    private fun render(controller: MediaController, isPlaying: Boolean) {
        val appName = appLabels.labelFor(controller.packageName)
        val track = nowPlaying(controller)
        appView.text = appName
        titleView.text = track.title.ifEmpty { appName }
        artistView.text = track.artist
        artistView.visibility = if (track.artist.isEmpty()) View.GONE else View.VISIBLE

        val textColor = card.context.slotColor(if (isPlaying) R.attr.themeWindowText else R.attr.themeProgressColorPaused)
        titleView.setTextColor(textColor)
        artistView.setTextColor(textColor)
        stateIcon.setImageResource(if (isPlaying) R.drawable.ic_media_play else R.drawable.ic_media_pause)

        val position = currentPosition(controller.playbackState, isPlaying)
        val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        timeView.text = NowPlayingText.timeLabel(position, duration)
        if (position >= 0 && duration > 0) {
            progress.progress = (position.coerceAtMost(duration) * progress.max / duration).toInt()
            progress.progressTintList = card.context.slotColors(if (isPlaying) R.attr.themeProgressColor else R.attr.themeProgressColorPaused)
            progress.visibility = View.VISIBLE
        } else {
            progress.visibility = View.GONE
        }
        card.visibility = View.VISIBLE
        art.show(controller, track = "${controller.packageName}\n${track.title}\n${track.artist}")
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
}
