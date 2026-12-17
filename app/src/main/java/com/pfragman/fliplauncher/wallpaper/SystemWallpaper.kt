package com.pfragman.fliplauncher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Hands the picked picture to Android as the phone's wallpaper. The system then draws it behind
 * the launcher's see-through window, so the launcher holds no bitmap and has nothing to load on open.
 */
class SystemWallpaper(private val context: Context) {
    private val manager: WallpaperManager? = runCatching { WallpaperManager.getInstance(context) }.getOrNull()

    /** False on devices that have no wallpaper service or do not let apps set it. */
    fun isUsable(): Boolean {
        val manager = manager ?: return false
        return runCatching { manager.isWallpaperSupported && manager.isSetWallpaperAllowed }.getOrDefault(false)
    }

    /** Identifies what [apply] would produce, so an unchanged wallpaper is not written again. */
    fun keyFor(uri: Uri, fit: WallpaperFit): String {
        val (width, height) = screenSize()
        return "$uri|${fit.name}|${width}x$height"
    }

    /**
     * Makes [uri] the phone's wallpaper. Quick when it was [prepare]d; otherwise slow, because the
     * original photo has to be decoded. Call off the main thread.
     */
    fun apply(loader: WallpaperLoader, uri: Uri, fit: WallpaperFit): Boolean {
        val manager = manager ?: return false
        val prepared = PreparedWallpaper.fileFor(context, keyFor(uri, fit))
        return runCatching {
            if (prepared != null) {
                prepared.inputStream().use { set(manager, it) }
            } else {
                val jpeg = render(loader, uri, fit) ?: return false
                set(manager, ByteArrayInputStream(jpeg))
            }
        }.getOrDefault(false)
    }

    /** Readies [uri] so a later [apply] of it is only a file copy. Slow; call off the main thread. */
    fun prepare(loader: WallpaperLoader, uri: Uri, fit: WallpaperFit) {
        val key = keyFor(uri, fit)
        if (PreparedWallpaper.fileFor(context, key) != null) {
            return
        }
        render(loader, uri, fit)?.let { PreparedWallpaper.save(context, key, it) }
    }

    private fun set(manager: WallpaperManager, picture: InputStream): Boolean {
        return manager.setStream(picture, null, true, WallpaperManager.FLAG_SYSTEM) != 0
    }

    /** The picture framed for the screen, as a JPEG: much quicker to write and read back than the PNG setBitmap makes. */
    private fun render(loader: WallpaperLoader, uri: Uri, fit: WallpaperFit): ByteArray? {
        val (width, height) = screenSize()
        val picture = loader.load(uri, width, height, Bitmap.Config.ARGB_8888) ?: return null
        return runCatching {
            val framed = frame(picture, width, height, fit)
            try {
                ByteArrayOutputStream().also { framed.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
            } finally {
                framed.recycle()
            }
        }.getOrNull().also { picture.recycle() }
    }

    /** A screen-sized copy: cropped to fill, or whole on black, so the system has nothing left to scale. */
    private fun frame(picture: Bitmap, width: Int, height: Int, fit: WallpaperFit): Bitmap {
        val scaleX = width.toFloat() / picture.width
        val scaleY = height.toFloat() / picture.height
        val scale = if (fit == WallpaperFit.FILL) maxOf(scaleX, scaleY) else minOf(scaleX, scaleY)
        val drawnWidth = picture.width * scale
        val drawnHeight = picture.height * scale
        val left = (width - drawnWidth) / 2f
        val top = (height - drawnHeight) / 2f
        val framed = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(framed).apply {
            drawColor(Color.BLACK)
            drawBitmap(picture, null, RectF(left, top, left + drawnWidth, top + drawnHeight), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return framed
    }

    @Suppress("DEPRECATION")
    private fun screenSize(): Pair<Int, Int> {
        val metrics = DisplayMetrics()
        (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        return metrics.widthPixels to metrics.heightPixels
    }

    private companion object {
        /** A screen-sized photo shows no JPEG artifacts at this quality. */
        const val JPEG_QUALITY = 95
    }
}
