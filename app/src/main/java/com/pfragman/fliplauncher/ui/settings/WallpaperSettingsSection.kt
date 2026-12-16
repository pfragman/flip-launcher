package com.pfragman.fliplauncher.ui.settings

import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.ui.SettingRowView
import com.pfragman.fliplauncher.ui.WallpaperPreviewBinder
import com.pfragman.fliplauncher.ui.WallpaperSourcePicker
import com.pfragman.fliplauncher.wallpaper.WallpaperDim
import com.pfragman.fliplauncher.wallpaper.WallpaperFit
import com.pfragman.fliplauncher.wallpaper.WallpaperFolderScanner
import com.pfragman.fliplauncher.wallpaper.WallpaperOptions
import com.pfragman.fliplauncher.wallpaper.WallpaperOrder
import com.pfragman.fliplauncher.wallpaper.WallpaperRotator
import com.pfragman.fliplauncher.wallpaper.WallpaperSource
import com.pfragman.fliplauncher.wallpaper.WallpaperSourceLabeler

class WallpaperSettingsSection(
    override val root: View,
    private val settings: SettingsRepository,
    private val picker: WallpaperSourcePicker
) : SettingsSection {
    private val context = root.context
    private val labeler = WallpaperSourceLabeler(context)
    private val scanner = WallpaperFolderScanner(context.contentResolver)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val preview = WallpaperPreviewBinder(
        root.findViewById<ImageView>(R.id.setting_wallpaper_preview).apply { clipToOutline = true },
        settings
    )

    private val imageRow: SettingRowView = root.findViewById(R.id.setting_wallpaper_image)
    private val folderRow: SettingRowView = root.findViewById(R.id.setting_wallpaper_folder)
    private val clearRow: SettingRowView = root.findViewById(R.id.setting_wallpaper_clear)
    private val rotationHint: View = root.findViewById(R.id.setting_wallpaper_rotation_hint)
    private val intervalRow: SettingRowView = root.findViewById(R.id.setting_wallpaper_interval)
    private val orderRow: SettingRowView = root.findViewById(R.id.setting_wallpaper_order)
    private val nextRow: SettingRowView = root.findViewById(R.id.setting_wallpaper_next)
    private val lookHeader: View = root.findViewById(R.id.setting_wallpaper_look_header)
    private val fitRow: SettingRowView = root.findViewById(R.id.setting_wallpaper_fit)
    private val dimRow: SettingRowView = root.findViewById(R.id.setting_wallpaper_dim)

    init {
        imageRow.setOnClickListener { picker.pickImage() }
        folderRow.setOnClickListener { picker.pickFolder() }
        clearRow.setOnClickListener { picker.clear() }
        intervalRow.setOnClickListener { updateOptions { it.copy(intervalMinutes = WallpaperOptions.nextInterval(it.intervalMinutes)) } }
        orderRow.setOnClickListener { updateOptions { it.copy(order = it.order.next()) } }
        nextRow.setOnClickListener { showNextPicture() }
        fitRow.setOnClickListener { updateOptions { it.copy(fit = it.fit.next()) } }
        dimRow.setOnClickListener { updateOptions { it.copy(dim = it.dim.next()) } }
    }

    override fun firstRow(): View = imageRow

    override fun summary(): String = when (val source = settings.getWallpaperSource()) {
        WallpaperSource.None -> context.getString(R.string.settings_wallpaper_summary_none)
        is WallpaperSource.SingleImage -> context.getString(R.string.settings_wallpaper_summary_image, labeler.imageName(source.uri))
        is WallpaperSource.Folder -> context.getString(
            R.string.settings_wallpaper_summary_folder,
            labeler.folderName(source),
            intervalLabel(settings.getWallpaperOptions().intervalMinutes)
        )
    }

    override fun render() {
        val source = settings.getWallpaperSource()
        val options = settings.getWallpaperOptions()
        renderSource(source)
        renderOptions(source, options)
    }

    private fun renderSource(source: WallpaperSource) {
        val notSet = context.getString(R.string.settings_wallpaper_not_set)
        val imageName = (source as? WallpaperSource.SingleImage)?.let { labeler.imageName(it.uri) }
        val folderName = (source as? WallpaperSource.Folder)?.let { labeler.folderName(it) }

        imageRow.setValue(imageName?.let(::inUse) ?: notSet)
        folderRow.setValue(folderName?.let(::inUse) ?: notSet)
        clearRow.visibility = visibleWhen(source != WallpaperSource.None)

        preview.bind(source, settings.getWallpaperOptions()) { count ->
            folderName?.let { folderRow.setValue(inUse(context.getString(R.string.settings_wallpaper_folder_count, it, count))) }
        }
    }

    private fun renderOptions(source: WallpaperSource, options: WallpaperOptions) {
        val isFolder = source is WallpaperSource.Folder
        val hasPicture = source != WallpaperSource.None

        intervalRow.setValue(intervalLabel(options.intervalMinutes))
        orderRow.setValue(context.getString(orderLabel(options.order)))
        fitRow.setValue(context.getString(fitLabel(options.fit)))
        dimRow.setValue(context.getString(dimLabel(options.dim)))

        rotationHint.visibility = visibleWhen(!isFolder)
        nextRow.visibility = visibleWhen(isFolder)
        listOf(lookHeader, fitRow, dimRow).forEach { it.visibility = visibleWhen(hasPicture) }
    }

    private fun updateOptions(change: (WallpaperOptions) -> WallpaperOptions) {
        settings.setWallpaperOptions(change(settings.getWallpaperOptions()))
        render()
    }

    private fun showNextPicture() {
        val folder = settings.getWallpaperSource() as? WallpaperSource.Folder ?: return
        Thread {
            WallpaperRotator(settings).advance(scanner.listImages(folder), System.currentTimeMillis())
            mainHandler.post { if (root.isAttachedToWindow) render() }
        }.start()
    }

    private fun intervalLabel(minutes: Int): String = when {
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

    private fun dimLabel(dim: WallpaperDim): Int = when (dim) {
        WallpaperDim.OFF -> R.string.settings_off
        WallpaperDim.LIGHT -> R.string.settings_dim_light
        WallpaperDim.MEDIUM -> R.string.settings_dim_medium
        WallpaperDim.STRONG -> R.string.settings_dim_strong
    }

    private fun inUse(name: String): String = context.getString(R.string.settings_wallpaper_in_use, name)

    private fun visibleWhen(visible: Boolean): Int = if (visible) View.VISIBLE else View.GONE
}
