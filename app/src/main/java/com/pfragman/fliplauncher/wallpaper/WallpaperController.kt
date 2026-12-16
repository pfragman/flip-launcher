package com.pfragman.fliplauncher.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import com.pfragman.fliplauncher.data.SettingsRepository
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Keeps the launcher background in sync with the wallpaper settings and rotates folder
 * wallpapers while the launcher is in the foreground. No background work when it is not.
 */
class WallpaperController(
    context: Context,
    private val target: ImageView,
    private val settings: SettingsRepository,
    /** What the window should draw behind the launcher's pages. */
    private val onBackdrop: (WallpaperBackdrop) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val scanner = WallpaperFolderScanner(appContext.contentResolver)
    private val loader = WallpaperLoader(appContext.contentResolver)
    private val rotator = WallpaperRotator(settings)
    private val systemWallpaper = SystemWallpaper(appContext)

    /** The phone draws the wallpaper itself where it can; otherwise the launcher shows the picture in [target]. */
    private var useSystem = systemWallpaper.isUsable()
    private var pendingSystemKey: String? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val rotationTick = Runnable { refresh() }

    private var active = false
    private var pageScrimColor: Int? = null
    private var shownUri: Uri? = null
    private var requestGeneration = 0

    /** [homeOpened] is true when the user just arrived on the home screen, which can rotate the picture. */
    fun start(homeOpened: Boolean) {
        active = true
        refresh(homeOpened)
    }

    fun stop() {
        active = false
        mainHandler.removeCallbacks(rotationTick)
    }

    /** Pages other than home darken the wallpaper further; [color] is null on home. */
    fun setPageScrim(color: Int?) {
        pageScrimColor = color
        updateOverlay(settings.getWallpaperOptions())
    }

    fun refresh(homeOpened: Boolean = false) {
        mainHandler.removeCallbacks(rotationTick)
        val options = settings.getWallpaperOptions()
        applyStyle(options)
        when (val source = settings.getWallpaperSource()) {
            WallpaperSource.None -> show(null)
            is WallpaperSource.SingleImage -> show(source.uri)
            is WallpaperSource.Folder -> {
                if (!useSystem) {
                    showLastWhileScanning()
                }
                refreshFolder(source, homeOpened && options.rotatesOnHomeOpen)
            }
        }
    }

    private fun refreshFolder(source: WallpaperSource.Folder, forceAdvance: Boolean) {
        val generation = ++requestGeneration
        executor.execute {
            val images = scanner.listImages(source)
            val picked = rotator.pick(images, System.currentTimeMillis(), forceAdvance)
            mainHandler.post {
                if (active && generation == requestGeneration) {
                    show(picked)
                    scheduleNextRotation()
                }
            }
        }
    }

    private fun scheduleNextRotation() {
        val delay = WallpaperRotationPolicy.delayUntilDue(
            settings.getWallpaperLastChangeMs(),
            System.currentTimeMillis(),
            settings.getWallpaperOptions().intervalMinutes
        ) ?: return
        mainHandler.postDelayed(rotationTick, delay)
    }

    private fun applyStyle(options: WallpaperOptions) {
        target.scaleType = scaleTypeFor(options.fit)
        updateOverlay(options)
    }

    /** The wallpaper dim and the page scrim are drawn as one foreground color on the wallpaper view. */
    private fun updateOverlay(options: WallpaperOptions) {
        val hasPicture = if (useSystem) settings.getWallpaperSource() != WallpaperSource.None else target.drawable != null
        val dim = scrimFor(options.dim)?.color?.takeIf { hasPicture }
        target.foreground = ScrimColors.over(pageScrimColor, dim)?.let(::ColorDrawable)
        onBackdrop(
            when {
                !hasPicture -> WallpaperBackdrop.PLAIN
                useSystem -> WallpaperBackdrop.SYSTEM_WALLPAPER
                options.fit == WallpaperFit.FILL -> WallpaperBackdrop.COVERED
                else -> WallpaperBackdrop.PLAIN
            }
        )
    }

    /** Sets [uri] as the phone's wallpaper unless it already is; the launcher itself keeps no picture. */
    private fun showOnSystem(uri: Uri?) {
        shownUri = uri
        val options = settings.getWallpaperOptions()
        updateOverlay(options)
        if (uri == null) {
            // Forget what was set, so picking the same picture again later sets it again.
            if (settings.getWallpaperAppliedKey() != null) {
                settings.setWallpaperAppliedKey(null)
            }
            return
        }
        val key = systemWallpaper.keyFor(uri, options.fit)
        if (key == settings.getWallpaperAppliedKey() || key == pendingSystemKey) {
            return
        }
        pendingSystemKey = key
        executor.execute {
            val applied = systemWallpaper.apply(loader, uri, options.fit)
            mainHandler.post {
                if (pendingSystemKey == key) {
                    pendingSystemKey = null
                }
                if (applied) {
                    settings.setWallpaperAppliedKey(key)
                } else if (useSystem) {
                    // The phone refused; show the picture inside the launcher instead.
                    useSystem = false
                    shownUri = null
                    refresh()
                }
            }
        }
    }

    /** Listing a folder takes a moment; until it is done, a fresh launcher shows the picture it had last. */
    private fun showLastWhileScanning() {
        if (shownUri != null) {
            return
        }
        val last = WallpaperCache.latest(appContext) ?: return
        shownUri = last.uri
        target.setImageBitmap(last.bitmap)
        updateOverlay(settings.getWallpaperOptions())
    }

    private fun show(uri: Uri?) {
        if (useSystem) {
            showOnSystem(uri)
            return
        }
        if (uri == shownUri) {
            return
        }
        shownUri = uri
        if (uri == null) {
            target.setImageDrawable(null)
            updateOverlay(settings.getWallpaperOptions())
            return
        }
        val cached = WallpaperCache.get(appContext, uri)
        if (cached != null) {
            target.setImageBitmap(cached)
            updateOverlay(settings.getWallpaperOptions())
            return
        }
        loadInBackground(uri)
    }

    private fun loadInBackground(uri: Uri) {
        // The wallpaper view fills the whole screen, status bar included; before layout, use the display size.
        val metrics = appContext.resources.displayMetrics
        val width = target.width.takeIf { it > 0 } ?: metrics.widthPixels
        val height = target.height.takeIf { it > 0 } ?: metrics.heightPixels
        executor.execute {
            val bitmap = loader.load(uri, width, height)
            mainHandler.post { applyLoaded(uri, bitmap) }
        }
    }

    private fun applyLoaded(uri: Uri, bitmap: Bitmap?) {
        // A newer request may have replaced this one while decoding.
        if (uri != shownUri) {
            bitmap?.recycle()
            return
        }
        target.setImageBitmap(bitmap)
        updateOverlay(settings.getWallpaperOptions())
        if (bitmap != null) {
            WallpaperCache.remember(uri, bitmap)
            executor.execute { WallpaperCache.persist(appContext, uri, bitmap) }
        }
    }

    companion object {
        fun scaleTypeFor(fit: WallpaperFit): ImageView.ScaleType = when (fit) {
            WallpaperFit.FILL -> ImageView.ScaleType.CENTER_CROP
            WallpaperFit.FIT -> ImageView.ScaleType.FIT_CENTER
        }

        fun scrimFor(dim: WallpaperDim): ColorDrawable? {
            return if (dim == WallpaperDim.OFF) null else ColorDrawable(dim.scrimColor)
        }
    }
}
