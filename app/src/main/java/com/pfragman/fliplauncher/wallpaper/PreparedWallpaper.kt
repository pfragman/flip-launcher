package com.pfragman.fliplauncher.wallpaper

import android.content.Context
import java.io.File

/**
 * The upcoming folder picture, already cropped to the screen and saved as a small JPEG, so
 * changing the wallpaper to it is a file copy instead of decoding the original photo.
 * Only touched from [WallpaperWorker], so it needs no locking.
 */
object PreparedWallpaper {
    private const val IMAGE_FILE = "wallpaper_next.jpg"
    private const val KEY_FILE = "wallpaper_next.key"

    /** The saved picture if it was made for [key] (picture, fit and screen size), otherwise null. */
    fun fileFor(context: Context, key: String): File? = runCatching {
        val keyFile = File(context.filesDir, KEY_FILE)
        val image = File(context.filesDir, IMAGE_FILE)
        image.takeIf { keyFile.exists() && it.exists() && keyFile.readText() == key }
    }.getOrNull()

    fun save(context: Context, key: String, jpeg: ByteArray) {
        val keyFile = File(context.filesDir, KEY_FILE)
        val image = File(context.filesDir, IMAGE_FILE)
        val temp = File(context.filesDir, "$IMAGE_FILE.tmp")
        runCatching {
            temp.writeBytes(jpeg)
            // No key while the image is being swapped, so a crash here cannot pair them wrongly.
            keyFile.delete()
            if (temp.renameTo(image)) {
                keyFile.writeText(key)
            }
        }
    }
}
