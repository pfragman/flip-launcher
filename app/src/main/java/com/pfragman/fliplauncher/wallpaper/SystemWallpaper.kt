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

    /** Slow (decodes and writes the picture); call off the main thread. */
    fun apply(loader: WallpaperLoader, uri: Uri, fit: WallpaperFit): Boolean {
        val manager = manager ?: return false
        val (width, height) = screenSize()
        val picture = loader.load(uri, width, height, Bitmap.Config.ARGB_8888) ?: return false
        return runCatching {
            val framed = frame(picture, width, height, fit)
            try {
                manager.setBitmap(framed, null, true, WallpaperManager.FLAG_SYSTEM) != 0
            } finally {
                framed.recycle()
            }
        }.getOrDefault(false).also { picture.recycle() }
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
}
