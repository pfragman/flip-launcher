package com.pfragman.fliplauncher.wallpaper

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlin.math.roundToInt

/** Decodes a content URI into a bitmap no larger than needed for the screen. */
class WallpaperLoader(private val contentResolver: ContentResolver) {

    fun load(uri: Uri, targetWidth: Int, targetHeight: Int, config: Bitmap.Config = Bitmap.Config.RGB_565): Bitmap? {
        val bounds = readBounds(uri) ?: return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, targetWidth, targetHeight)
            inPreferredConfig = config
        }
        val decoded = runCatching {
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull() ?: return null
        return scaledToCover(decoded, targetWidth, targetHeight)
    }

    /** Power-of-two sampling can leave a photo up to twice the screen size; scale the rest of the way. */
    private fun scaledToCover(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val (width, height) = coverSize(bitmap.width, bitmap.height, targetWidth, targetHeight) ?: return bitmap
        val scaled = runCatching { Bitmap.createScaledBitmap(bitmap, width, height, true) }.getOrNull() ?: return bitmap
        if (scaled !== bitmap) {
            bitmap.recycle()
        }
        return scaled
    }

    private fun readBounds(uri: Uri): BitmapFactory.Options? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // A bounds-only decode always returns null; the size lands in options.
        runCatching {
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return null
        }
        return options
    }

    companion object {
        /**
         * The smallest size at this aspect ratio that still covers [targetWidth] x [targetHeight],
         * or null when the picture is already no bigger than that.
         */
        fun coverSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Pair<Int, Int>? {
            if (width <= 0 || height <= 0 || targetWidth <= 0 || targetHeight <= 0) {
                return null
            }
            val scale = maxOf(targetWidth.toDouble() / width, targetHeight.toDouble() / height)
            if (scale >= 1.0) {
                return null
            }
            val scaledWidth = (width * scale).roundToInt().coerceIn(targetWidth, width)
            val scaledHeight = (height * scale).roundToInt().coerceIn(targetHeight, height)
            return scaledWidth to scaledHeight
        }
    }

    private fun sampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
        var sample = 1
        val safeWidth = targetWidth.coerceAtLeast(1)
        val safeHeight = targetHeight.coerceAtLeast(1)
        // Keep both dimensions at or above the target so center-crop never upscales.
        while (width / (sample * 2) >= safeWidth && height / (sample * 2) >= safeHeight) {
            sample *= 2
        }
        return sample
    }
}
