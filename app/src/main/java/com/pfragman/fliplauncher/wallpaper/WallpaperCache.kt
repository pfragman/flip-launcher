package com.pfragman.fliplauncher.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/**
 * Remembers the last wallpaper as a screen-sized bitmap, in memory and on disk, so the launcher
 * can draw it in its first frame instead of decoding the original photo again every time the
 * activity or the process is recreated.
 */
object WallpaperCache {
    class Entry(val uri: Uri, val bitmap: Bitmap)

    private const val IMAGE_FILE = "wallpaper_cache.png"
    private const val KEY_FILE = "wallpaper_cache.key"

    private val lock = Any()
    private var memory: Entry? = null
    private var diskChecked = false

    /** The last wallpaper shown, read from disk the first time in a process. Fast: the file is screen-sized. */
    fun latest(context: Context): Entry? = synchronized(lock) {
        if (memory == null && !diskChecked) {
            diskChecked = true
            memory = readDisk(context)
        }
        memory
    }

    fun get(context: Context, uri: Uri): Bitmap? = latest(context)?.takeIf { it.uri == uri }?.bitmap

    /** Call on the main thread so the next activity sees it at once. */
    fun remember(uri: Uri, bitmap: Bitmap) = synchronized(lock) {
        diskChecked = true
        memory = Entry(uri, bitmap)
    }

    /** Call off the main thread. Skipped when a newer wallpaper has replaced [bitmap] meanwhile. */
    fun persist(context: Context, uri: Uri, bitmap: Bitmap) {
        val key = File(context.filesDir, KEY_FILE)
        val image = File(context.filesDir, IMAGE_FILE)
        val temp = File(context.filesDir, "$IMAGE_FILE.tmp")
        runCatching {
            temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            synchronized(lock) {
                if (memory?.bitmap !== bitmap) {
                    temp.delete()
                    return
                }
                // No key while the image is being swapped, so a crash here cannot pair them wrongly.
                key.delete()
                if (temp.renameTo(image)) {
                    key.writeText(uri.toString())
                }
            }
        }
    }

    fun clear(context: Context) = synchronized(lock) {
        diskChecked = true
        memory = null
        File(context.filesDir, KEY_FILE).delete()
        File(context.filesDir, IMAGE_FILE).delete()
    }

    private fun readDisk(context: Context): Entry? = runCatching {
        val key = File(context.filesDir, KEY_FILE)
        val image = File(context.filesDir, IMAGE_FILE)
        if (!key.exists() || !image.exists()) {
            return null
        }
        val uri = Uri.parse(key.readText())
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
        BitmapFactory.decodeFile(image.path, options)?.let { Entry(uri, it) }
    }.getOrNull()
}
