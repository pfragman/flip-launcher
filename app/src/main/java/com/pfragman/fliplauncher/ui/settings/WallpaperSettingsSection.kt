package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.ui.SettingsItemView
import com.pfragman.fliplauncher.ui.WallpaperSourcePicker
import com.pfragman.fliplauncher.ui.launcher
import com.pfragman.fliplauncher.wallpaper.WallpaperFit
import com.pfragman.fliplauncher.wallpaper.WallpaperFolderScanner
import com.pfragman.fliplauncher.wallpaper.WallpaperOptions
import com.pfragman.fliplauncher.wallpaper.WallpaperOrder
import com.pfragman.fliplauncher.wallpaper.WallpaperRotator
import com.pfragman.fliplauncher.wallpaper.WallpaperSource
import com.pfragman.fliplauncher.wallpaper.WallpaperSourceLabeler
import com.pfragman.fliplauncher.wallpaper.WallpaperWorker

class WallpaperSettingsSection(
    override val root: View,
    private val settings: SettingsRepository,
    private val picker: WallpaperSourcePicker
) : SettingsSection {
    private val context = root.context
    private val labeler = WallpaperSourceLabeler(context)
    private val scanner = WallpaperFolderScanner(context.contentResolver)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val imageRow: SettingsItemView = root.findViewById(R.id.setting_wallpaper_image)
    private val folderRow: SettingsItemView = root.findViewById(R.id.setting_wallpaper_folder)
    private val clearRow: SettingsItemView = root.findViewById(R.id.setting_wallpaper_clear)
    private val rotationSeparator: View = root.findViewById(R.id.setting_wallpaper_rotation_separator)
    private val intervalRow: SettingsItemView = root.findViewById(R.id.setting_wallpaper_interval)
    private val orderRow: SettingsItemView = root.findViewById(R.id.setting_wallpaper_order)
    private val nextRow: SettingsItemView = root.findViewById(R.id.setting_wallpaper_next)
    private val lookSeparator: View = root.findViewById(R.id.setting_wallpaper_look_separator)
    private val fitRow: SettingsItemView = root.findViewById(R.id.setting_wallpaper_fit)
    private val dimRow: SettingsItemView = root.findViewById(R.id.setting_wallpaper_dim)

    /** The picture or folder [sourceName] belongs to. */
    private var namedSource: WallpaperSource? = null
    private var sourceName: String? = null

    init {
        imageRow.setOnClickListener { picker.pickImage() }
        folderRow.setOnClickListener { picker.pickFolder() }
        clearRow.setOnClickListener { picker.clear() }
        intervalRow.setOnStep { direction ->
            updateOptions { it.copy(intervalMinutes = stepped(it.intervalMinutes, direction, WallpaperOptions::nextInterval)) }
        }
        orderRow.setOnStep { direction -> updateOptions { it.copy(order = stepped(it.order, direction) { order -> order.next() }) } }
        nextRow.setOnClickListener { showNextPicture() }
        fitRow.setOnStep { direction -> updateOptions { it.copy(fit = stepped(it.fit, direction) { fit -> fit.next() }) } }
        dimRow.setSlider(0, WallpaperOptions.MAX_DIM_PERCENT, WallpaperOptions.DIM_STEP_PERCENT) { percent ->
            updateOptions { it.copy(dimPercent = percent) }
        }
    }

    override fun firstRow(): View = imageRow

    override fun render() {
        val source = settings.getWallpaperSource()
        val options = settings.getWallpaperOptions()
        renderSource(source)
        renderOptions(source, options)
    }

    private fun renderSource(source: WallpaperSource) {
        val notSet = context.getString(R.string.settings_wallpaper_not_set)
        // The name comes from another app, too slow to ask for at every step of the dim slider.
        if (source != namedSource) {
            namedSource = source
            sourceName = when (source) {
                WallpaperSource.None -> null
                is WallpaperSource.SingleImage -> labeler.imageName(source.uri)
                is WallpaperSource.Folder -> labeler.folderName(source)
            }
        }
        imageRow.setValue(sourceName.takeIf { source is WallpaperSource.SingleImage } ?: notSet)
        folderRow.setValue(sourceName.takeIf { source is WallpaperSource.Folder } ?: notSet)
        clearRow.visibility = visibleWhen(source != WallpaperSource.None)
    }

    private fun renderOptions(source: WallpaperSource, options: WallpaperOptions) {
        val isFolder = source is WallpaperSource.Folder
        val hasPicture = source != WallpaperSource.None

        intervalRow.setValue(intervalLabel(options.intervalMinutes))
        orderRow.setValue(context.getString(orderLabel(options.order)))
        fitRow.setValue(context.getString(fitLabel(options.fit)))
        dimRow.setSliderValue(options.dimPercent)

        // Rotation only means something for a folder, and the look only for a picture.
        listOf(rotationSeparator, intervalRow, orderRow, nextRow).forEach { it.visibility = visibleWhen(isFolder) }
        listOf(lookSeparator, fitRow, dimRow).forEach { it.visibility = visibleWhen(hasPicture) }
    }

    private fun updateOptions(change: (WallpaperOptions) -> WallpaperOptions) {
        settings.setWallpaperOptions(change(settings.getWallpaperOptions()))
        render()
        showOnScreen()
    }

    private fun showNextPicture() {
        val folder = settings.getWallpaperSource() as? WallpaperSource.Folder ?: return
        // On the wallpaper thread, so it cannot race a change the home screen is making.
        WallpaperWorker.execute {
            WallpaperRotator(settings).advance(scanner.listImages(folder), System.currentTimeMillis())
            mainHandler.post {
                if (root.isAttachedToWindow) {
                    render()
                    showOnScreen()
                }
            }
        }
    }

    /** The wallpaper is visible behind the settings, so a change shows right away. */
    private fun showOnScreen() {
        context.launcher?.refreshWallpaper()
    }

    private fun intervalLabel(minutes: Int): String = when {
        minutes == WallpaperOptions.NEVER -> context.getString(R.string.settings_interval_never)
        minutes == WallpaperOptions.ON_HOME_OPEN -> context.getString(R.string.settings_interval_home_open)
        minutes < 60 -> context.getString(R.string.settings_interval_minutes, minutes)
        minutes < 1440 -> context.getString(R.string.settings_interval_hours, minutes / 60)
        else -> context.getString(R.string.settings_interval_day)
    }

    private fun orderLabel(order: WallpaperOrder): Int = when (order) {
        WallpaperOrder.IN_ORDER -> R.string.settings_wallpaper_order_in_order
        WallpaperOrder.SHUFFLE -> R.string.settings_wallpaper_order_shuffle
    }

    private fun fitLabel(fit: WallpaperFit): Int = when (fit) {
        WallpaperFit.FILL -> R.string.settings_wallpaper_fit_fill
        WallpaperFit.FIT -> R.string.settings_wallpaper_fit_whole
    }

    private fun visibleWhen(visible: Boolean): Int = if (visible) View.VISIBLE else View.GONE

    companion object {
        fun summary(context: Context, settings: SettingsRepository): String = when (settings.getWallpaperSource()) {
            WallpaperSource.None -> R.string.settings_wallpaper_summary_none
            is WallpaperSource.SingleImage -> R.string.settings_wallpaper_summary_image
            is WallpaperSource.Folder -> R.string.settings_wallpaper_summary_folder
        }.let(context::getString)
    }
}
