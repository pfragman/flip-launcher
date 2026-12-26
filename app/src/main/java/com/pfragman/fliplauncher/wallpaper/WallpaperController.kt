package com.pfragman.fliplauncher.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import com.pfragman.fliplauncher.data.SettingsRepository

/**
 * Keeps the launcher background in sync with the wallpaper settings and rotates folder
 * wallpapers. Timed changes happen while the launcher is in the foreground; "On open" changes
 * happen just after it goes out of sight, so coming back already shows the new picture.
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
    private val rotationTick = Runnable { refresh() }
    private val awayChange = Runnable { changeWhileAway() }

    private var active = false

    /** True while the launcher is out of sight; read on the wallpaper thread too. */
    @Volatile
    private var hidden = false
    private var pageScrimColor: Int? = null
    private var shownUri: Uri? = null
    private var requestGeneration = 0

    fun start() {
        active = true
        hidden = false
        mainHandler.removeCallbacks(awayChange)
        refresh()
    }

    fun stop() {
        active = false
        mainHandler.removeCallbacks(rotationTick)
    }

    /**
     * The launcher went out of sight: an app opened or the screen went off. With "On open", the
     * next picture goes up now, unseen. After an app opens, wait a moment so the change does not
     * compete with it starting; with the screen off there is nothing to wait for.
     */
    fun onHidden(screenOff: Boolean) {
        hidden = true
        mainHandler.removeCallbacks(awayChange)
        if (settings.getWallpaperSource() is WallpaperSource.Folder && settings.getWallpaperOptions().rotatesOnHomeOpen) {
            mainHandler.postDelayed(awayChange, if (screenOff) 0L else AWAY_CHANGE_DELAY_MS)
        }
    }

    /** The activity is going away; a change it scheduled must not land on the one that replaces it. */
    fun release() {
        hidden = false
        active = false
        mainHandler.removeCallbacks(awayChange)
        mainHandler.removeCallbacks(rotationTick)
    }

    /** Pages other than home darken the wallpaper further; [color] is null on home. */
    fun setPageScrim(color: Int?) {
        pageScrimColor = color
        updateOverlay(settings.getWallpaperOptions())
    }

    /**
     * Shows what the settings ask for. The folder is only listed again when that can change
     * something; [relist] forces it, for when the settings themselves changed.
     */
    fun refresh(relist: Boolean = false) {
        mainHandler.removeCallbacks(rotationTick)
        val options = settings.getWallpaperOptions()
        applyStyle(options)
        when (val source = settings.getWallpaperSource()) {
            WallpaperSource.None -> show(null)
            is WallpaperSource.SingleImage -> show(source.uri)
            is WallpaperSource.Folder -> {
                if (!relist && keepCurrent(options)) {
                    return
                }
                if (!useSystem) {
                    showLastWhileScanning()
                }
                refreshFolder(source)
            }
        }
    }

    /**
     * Coming back with no change due: keeps the picture that is already up without listing the
     * folder. False when the folder has to be read after all. A picture deleted from the folder
     * is noticed at the next change.
     */
    private fun keepCurrent(options: WallpaperOptions): Boolean {
        val current = rotator.currentUnlessDue(System.currentTimeMillis()) ?: return false
        if (!useSystem) {
            if (WallpaperCache.get(appContext, current) == null) {
                return false
            }
        } else {
            val upcoming = settings.getWallpaperUpcomingUri()
            if (upcoming == null || systemWallpaper.keyFor(current, options.fit) != settings.getWallpaperAppliedKey()) {
                return false
            }
            // Normally ready already; this only does work if the app was stopped before it was.
            if (upcoming != current) {
                WallpaperWorker.execute { systemWallpaper.prepare(loader, upcoming, options.fit) }
            }
        }
        show(current)
        // The timer must only ever run while the launcher is on screen.
        if (active) {
            scheduleNextRotation()
        }
        return true
    }

    private fun refreshFolder(source: WallpaperSource.Folder) {
        val generation = ++requestGeneration
        WallpaperWorker.execute {
            val images = scanner.listImages(source)
            val picked = rotator.pick(images, System.currentTimeMillis())
            mainHandler.post {
                if (active && generation == requestGeneration) {
                    show(picked)
                    scheduleNextRotation()
                    // Queued after the picture itself is set, so making the next one ready never delays it.
                    if (useSystem) {
                        val fit = settings.getWallpaperOptions().fit
                        WallpaperWorker.execute { prepareUpcoming(images, fit) }
                    }
                }
            }
        }
    }

    private fun changeWhileAway() {
        val source = settings.getWallpaperSource() as? WallpaperSource.Folder ?: return
        val fit = settings.getWallpaperOptions().fit
        val onSystem = useSystem
        WallpaperWorker.execute {
            if (!hidden) {
                return@execute
            }
            val images = scanner.listImages(source)
            val next = rotator.advance(images, System.currentTimeMillis()) ?: return@execute
            if (!onSystem) {
                // The launcher draws the picture itself; load it into the hidden view now.
                mainHandler.post { show(next) }
                return@execute
            }
            if (systemWallpaper.apply(loader, next, fit)) {
                settings.setWallpaperAppliedKey(systemWallpaper.keyFor(next, fit))
            }
            prepareUpcoming(images, fit)
        }
    }

    /** Wallpaper thread: makes the picture after the current one ready, so the next change is only a file copy. */
    private fun prepareUpcoming(images: List<Uri>, fit: WallpaperFit) {
        val upcoming = rotator.upcoming(images) ?: return
        if (upcoming != settings.getWallpaperCurrentUri()) {
            systemWallpaper.prepare(loader, upcoming, fit)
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
        val dim = options.dimColor?.takeIf { hasPicture }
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
        WallpaperWorker.execute {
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
        WallpaperWorker.execute {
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
            WallpaperWorker.execute { WallpaperCache.persist(appContext, uri, bitmap) }
        }
    }

    companion object {
        /** How long after an app opens before the wallpaper changes behind it. */
        private const val AWAY_CHANGE_DELAY_MS = 1_000L

        fun scaleTypeFor(fit: WallpaperFit): ImageView.ScaleType = when (fit) {
            WallpaperFit.FILL -> ImageView.ScaleType.CENTER_CROP
            WallpaperFit.FIT -> ImageView.ScaleType.FIT_CENTER
        }
    }
}
