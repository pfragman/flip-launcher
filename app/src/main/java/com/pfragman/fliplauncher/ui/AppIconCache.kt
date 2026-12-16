package com.pfragman.fliplauncher.ui

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.core.content.ContextCompat
import com.pfragman.fliplauncher.data.AppChanges
import com.pfragman.fliplauncher.data.LaunchableApp
import com.pfragman.fliplauncher.icons.IconPacks
import com.pfragman.fliplauncher.icons.ThemedIcons
import java.util.concurrent.Executors

/**
 * App icons drawn once at the size they are shown and kept for the whole process.
 * Loading an icon opens that app's APK and resource table; keeping only the small bitmap
 * lets those files close again, and a page visit no longer reloads every icon.
 * With an icon pack in use the bitmaps are the pack's icons; see [ThemedIcons].
 */
object AppIconCache {
    private const val MAX_BYTES = 3 * 1024 * 1024

    private val cache = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val prefetcher = Executors.newSingleThreadExecutor()

    /** Goes up on every [clear], so an icon drawn in the background with the old settings is not kept. */
    @Volatile
    private var generation = 0

    @Volatile
    private var watchingDate = false

    init {
        // An installed, updated or removed app drops its cached icons so the next visit shows the new ones.
        // An updated or removed icon pack changes every icon drawn from it.
        AppChanges.addListener { packageName ->
            when {
                packageName == null -> Unit
                IconPacks.isInUse(packageName) -> clear()
                else -> evictPackage(packageName)
            }
        }
    }

    /** Forgets every icon; called when the icon pack or its options change. */
    fun clear() {
        generation++
        cache.evictAll()
    }

    /** Forgets one app's icons; called when the user picks another icon for it. */
    fun evict(app: LaunchableApp) {
        generation++
        val prefix = "${app.componentKey}@"
        cache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { cache.remove(it) }
    }

    /** The icon at [sizePx], from the cache or loaded now on the calling thread. */
    fun get(context: Context, app: LaunchableApp, sizePx: Int): Bitmap? {
        AppChanges.watch(context)
        watchDate(context)
        val key = keyFor(app, sizePx)
        cache.get(key)?.let { return it }
        val startedAt = generation
        val bitmap = render(context, app, sizePx) ?: return null
        if (startedAt == generation) {
            cache.put(key, bitmap)
        }
        return bitmap
    }

    /** Packs give calendar apps an icon per day of the month, so a new day redraws pack icons. */
    private fun watchDate(context: Context) {
        if (watchingDate) {
            return
        }
        synchronized(this) {
            if (watchingDate) {
                return
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (IconPacks.anyInUse()) clear()
                }
            }
            ContextCompat.registerReceiver(context.applicationContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            watchingDate = true
        }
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
        val size = sizePx.coerceAtLeast(1)
        ThemedIcons.render(context, app, size) { loadDrawable(context, app) }?.let { return it }
        return ThemedIcons.draw(loadDrawable(context, app) ?: return null, size)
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
