package com.pfragman.fliplauncher.ui

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import com.pfragman.fliplauncher.icons.IconBitmaps
import java.lang.ref.WeakReference
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Puts the cover of the album, song or podcast in [view], or the player's icon when it shares none.
 * Covers a player only names by web address are not fetched: the launcher has no internet access.
 */
class MediaArt(private val view: ImageView) {
    private val context: Context = view.context
    private var shownTrack: String? = null

    /** Weak, so the full-size cover inside it can go once the player has moved on. */
    private var shownMetadata = WeakReference<MediaMetadata>(null)
    private var request = 0

    /** What to show once the view has a height: a window that was hidden is first laid out after it is filled. */
    private var waiting: (() -> Unit)? = null

    init {
        view.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            if (bottom > top) {
                waiting?.also { waiting = null }?.invoke()
            }
        }
    }

    /**
     * Called every time the window is filled; does something only when the player has sent something new.
     * [track] says when the song changed.
     */
    fun show(packageName: String, metadata: MediaMetadata?, track: String) {
        if (track == shownTrack && metadata === shownMetadata.get()) {
            return
        }
        val size = view.height
        if (size <= 0) {
            waiting = { show(packageName, metadata, track) }
            return
        }
        waiting = null
        val isNewTrack = track != shownTrack
        shownTrack = track
        shownMetadata = WeakReference(metadata)

        val bitmap = metadata?.let { BITMAP_KEYS.firstNotNullOfOrNull(it::getBitmap) }
        val uri = if (bitmap != null) null else metadata?.let(::coverOnPhone)
        // Players often send the title first and the cover a moment later: the same song without a cover keeps its picture.
        if (bitmap == null && uri == null && !isNewTrack) {
            return
        }
        val resolver = context.contentResolver
        val asked = ++request
        // Shrinking a cover and reading an icon both take a moment, so neither holds up the page.
        loader.execute {
            val cover = runCatching {
                when {
                    bitmap != null -> scaled(bitmap, size)
                    uri != null -> decode(resolver, uri, size)
                    else -> null
                }
            }.getOrNull()
            val icon = if (cover == null && isNewTrack) playerIcon(packageName) else null
            mainHandler.post {
                when {
                    asked != request -> Unit
                    cover != null -> view.setImageBitmap(cover)
                    isNewTrack -> view.setImageDrawable(icon)
                }
            }
        }
    }

    /** The window is hidden: lets go of the picture and of anything still on its way. */
    fun clear() {
        request++
        waiting = null
        shownTrack = null
        shownMetadata.clear()
        view.setImageDrawable(null)
    }

    private fun coverOnPhone(metadata: MediaMetadata): Uri? =
        URI_KEYS.firstNotNullOfOrNull { key -> metadata.getString(key)?.let(Uri::parse)?.takeIf { it.scheme in LOCAL_SCHEMES } }

    private fun playerIcon(packageName: String): Drawable? =
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()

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
