package com.pfragman.fliplauncher.ui

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.pfragman.fliplauncher.data.AppChanges
import com.pfragman.fliplauncher.data.LaunchableApp
import java.util.concurrent.Executors

/**
 * App icons drawn once at the size they are shown and kept for the whole process.
 * Loading an icon opens that app's APK and resource table; keeping only the small bitmap
 * lets those files close again, and a page visit no longer reloads every icon.
 */
object AppIconCache {
    private const val MAX_BYTES = 3 * 1024 * 1024

    private val cache = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val prefetcher = Executors.newSingleThreadExecutor()

    init {
        // An installed, updated or removed app drops its cached icons so the next visit shows the new ones.
        AppChanges.addListener { packageName -> packageName?.let(::evictPackage) }
    }

    /** The icon at [sizePx], from the cache or loaded now on the calling thread. */
    fun get(context: Context, app: LaunchableApp, sizePx: Int): Bitmap? {
        AppChanges.watch(context)
        val key = keyFor(app, sizePx)
        cache.get(key)?.let { return it }
        val bitmap = render(context, app, sizePx) ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    /** Loads icons that are not cached yet on a background thread, so scrolling finds them ready. */
    fun prefetch(context: Context, apps: List<LaunchableApp>, sizePx: Int) {
        val appContext = context.applicationContext
        val missing = apps.filter { cache.get(keyFor(it, sizePx)) == null }
        if (missing.isEmpty()) {
            return
        }
        prefetcher.execute { missing.forEach { get(appContext, it, sizePx) } }
    }

    private fun keyFor(app: LaunchableApp, sizePx: Int) = "${app.packageName}/${app.className}@$sizePx"

    private fun render(context: Context, app: LaunchableApp, sizePx: Int): Bitmap? {
        val drawable = loadDrawable(context, app) ?: return null
        val size = sizePx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private fun loadDrawable(context: Context, app: LaunchableApp): Drawable? {
        val packageManager = context.packageManager
        return runCatching { packageManager.getActivityIcon(ComponentName(app.packageName, app.className)) }
            .recoverCatching { packageManager.getApplicationIcon(app.packageName) }
            .getOrElse { packageManager.defaultActivityIcon }
    }

    private fun evictPackage(packageName: String) {
        cache.snapshot().keys.filter { it.startsWith("$packageName/") }.forEach { cache.remove(it) }
    }
}
