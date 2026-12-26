package com.pfragman.fliplauncher.ui

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import com.pfragman.fliplauncher.icons.IconBitmaps
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Puts the cover of the album, song or podcast in [view], or the player's icon when it shares none.
 * Covers a player only names by web address are not fetched: the launcher has no internet access.
 */
class MediaArt(private val view: ImageView) {
    private val context: Context = view.context
    private var shownTrack: String? = null
    private var looksLeft = 0

    /** True while the cover may still come and [show] has to be called again. */
    val isWaiting: Boolean get() = looksLeft > 0

    /** Called every second while something plays; [track] says when the song changed. */
    fun show(controller: MediaController, track: String) {
        if (track != shownTrack) {
            shownTrack = track
            looksLeft = LOOKS_PER_TRACK
            showPlayerIcon(controller.packageName)
        }
        if (looksLeft == 0) {
            return
        }
        // Players often send the title first and the cover a moment later, so look a few times, then rest.
        looksLeft--
        val metadata = controller.metadata ?: return
        val size = view.height.takeIf { it > 0 } ?: return
        val bitmap = BITMAP_KEYS.firstNotNullOfOrNull(metadata::getBitmap)
        if (bitmap != null) {
            view.setImageBitmap(scaled(bitmap, size))
            return
        }
        val uri = URI_KEYS.firstNotNullOfOrNull { key -> metadata.getString(key)?.let(Uri::parse)?.takeIf(::isOnPhone) } ?: return
        looksLeft = 0
        load(uri, size, track)
    }

    private fun showPlayerIcon(packageName: String) {
        view.setImageDrawable(runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull())
    }

    private fun isOnPhone(uri: Uri): Boolean = uri.scheme in LOCAL_SCHEMES

    private fun load(uri: Uri, size: Int, track: String) {
        val resolver = context.contentResolver
        loader.execute {
            val bitmap = runCatching { decode(resolver, uri, size) }.getOrNull() ?: return@execute
            mainHandler.post {
                if (track == shownTrack) {
                    view.setImageBitmap(bitmap)
                }
            }
        }
    }

    private fun decode(resolver: ContentResolver, uri: Uri, size: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        options.inJustDecodeBounds = false
        options.inSampleSize = max(1, minOf(options.outWidth, options.outHeight) / (size * 2))
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }?.let { scaled(it, size) }
    }

    /** Smooth at the size it is shown: halved step by step, since one big step leaves jagged edges. */
    private fun scaled(source: Bitmap, size: Int): Bitmap {
        val software = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
        return IconBitmaps.shrunk(software, size)
    }

    private companion object {
        const val LOOKS_PER_TRACK = 6
        val BITMAP_KEYS = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON
        )
        val URI_KEYS = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI
        )
        val LOCAL_SCHEMES = setOf(ContentResolver.SCHEME_CONTENT, ContentResolver.SCHEME_FILE, ContentResolver.SCHEME_ANDROID_RESOURCE)
        val loader = Executors.newSingleThreadExecutor()
        val mainHandler = Handler(Looper.getMainLooper())
    }
}
