package com.pfragman.fliplauncher.ui

import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.wallpaper.WallpaperController
import com.pfragman.fliplauncher.wallpaper.WallpaperFolderScanner
import com.pfragman.fliplauncher.wallpaper.WallpaperLoader
import com.pfragman.fliplauncher.wallpaper.WallpaperOptions
import com.pfragman.fliplauncher.wallpaper.WallpaperRotationPolicy
import com.pfragman.fliplauncher.wallpaper.WallpaperSource

/** Shows a phone-shaped preview of the current wallpaper, with its fit and dim, decoded off the main thread. */
class WallpaperPreviewBinder(
    private val preview: ImageView,
    private val settings: SettingsRepository
) {
    private val resolver = preview.context.applicationContext.contentResolver
    private val loader = WallpaperLoader(resolver)
    private val scanner = WallpaperFolderScanner(resolver)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var generation = 0

    /** Reports the number of pictures found when the source is a folder. */
    fun bind(source: WallpaperSource, options: WallpaperOptions, onFolderCount: (Int) -> Unit) {
        val requestId = ++generation
        preview.scaleType = WallpaperController.scaleTypeFor(options.fit)
        preview.foreground = WallpaperController.scrimFor(options.dim)
        if (source == WallpaperSource.None) {
            preview.setImageDrawable(null)
            preview.visibility = View.GONE
            return
        }
        Thread {
            val images = (source as? WallpaperSource.Folder)?.let { scanner.listImages(it) }
            val uri = pickPreviewUri(source, images)
            val bitmap = uri?.let { loader.load(it, preview.width.coerceAtLeast(PREVIEW_MIN_PX), preview.height.coerceAtLeast(PREVIEW_MIN_PX)) }
            mainHandler.post { if (requestId == generation) apply(bitmap, images?.size, onFolderCount) }
        }.start()
    }

    private fun pickPreviewUri(source: WallpaperSource, images: List<Uri>?): Uri? {
        return when (source) {
            is WallpaperSource.SingleImage -> source.uri
            is WallpaperSource.Folder -> WallpaperRotationPolicy.shownPicture(images.orEmpty(), settings.getWallpaperCurrentUri())
            WallpaperSource.None -> null
        }
    }

    private fun apply(bitmap: Bitmap?, folderCount: Int?, onFolderCount: (Int) -> Unit) {
        preview.setImageBitmap(bitmap)
        preview.visibility = if (bitmap == null) View.GONE else View.VISIBLE
        folderCount?.let(onFolderCount)
    }

    companion object {
        private const val PREVIEW_MIN_PX = 160
    }
}
