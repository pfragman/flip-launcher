package com.pfragman.fliplauncher.ui.settings

import android.view.View
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.clock.ClockSettings
import com.pfragman.fliplauncher.clock.ClockSize
import com.pfragman.fliplauncher.clock.ClockTypefaces
import com.pfragman.fliplauncher.clock.TimeFormat
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.ui.ClockFontPicker
import com.pfragman.fliplauncher.ui.ClockView
import com.pfragman.fliplauncher.ui.SettingRowView

class ClockSettingsSection(
    override val root: View,
    private val settings: SettingsRepository,
    private val fontPicker: ClockFontPicker
) : SettingsSection {
    private val context = root.context
    private val preview: ClockView = root.findViewById(R.id.setting_clock_preview)
    private val enabledRow: SettingRowView = root.findViewById(R.id.setting_clock_enabled)
    private val sizeRow: SettingRowView = root.findViewById(R.id.setting_clock_size)
    private val formatRow: SettingRowView = root.findViewById(R.id.setting_clock_format)
    private val dateRow: SettingRowView = root.findViewById(R.id.setting_clock_date)
    private val fontRow: SettingRowView = root.findViewById(R.id.setting_clock_font)
    private val fontFileRow: SettingRowView = root.findViewById(R.id.setting_clock_font_file)

    init {
        enabledRow.setOnClickListener { update { it.copy(enabled = !it.enabled) } }
        sizeRow.setOnClickListener { update { it.copy(size = it.size.next()) } }
        formatRow.setOnClickListener { update { it.copy(timeFormat = it.timeFormat.next()) } }
        dateRow.setOnClickListener { update { it.copy(showDate = !it.showDate) } }
        fontRow.setOnClickListener { cycleFont() }
        fontFileRow.setOnClickListener { fontPicker.pick() }
    }

    override fun firstRow(): View = enabledRow

    override fun summary(): String {
        val clock = settings.getClockSettings()
        if (!clock.enabled) {
            return context.onOff(false)
        }
        return context.getString(R.string.settings_clock_summary, context.getString(sizeLabel(clock.size)), fontLabel(clock))
    }

    override fun render() {
        val clock = settings.getClockSettings()
        preview.apply(clock)
        enabledRow.setValue(context.onOff(clock.enabled))
        sizeRow.setValue(context.getString(sizeLabel(clock.size)))
        formatRow.setValue(context.getString(formatLabel(clock.timeFormat)))
        dateRow.setValue(context.onOff(clock.showDate))
        fontRow.setValue(fontLabel(clock))
        fontFileRow.setValue(fontPicker.currentFileName() ?: context.getString(R.string.settings_clock_font_file_value))

        val detailVisibility = if (clock.enabled) View.VISIBLE else View.GONE
        listOf(sizeRow, formatRow, dateRow, fontRow, fontFileRow).forEach { it.visibility = detailVisibility }
    }

    private fun update(change: (ClockSettings) -> ClockSettings) {
        settings.setClockSettings(change(settings.getClockSettings()))
        render()
    }

    private fun cycleFont() {
        update { current ->
            val hasFile = ClockTypefaces.loadFile(current.customFontPath) != null
            current.copy(fontFamily = ClockTypefaces.nextFamily(current.fontFamily, hasFile))
        }
    }

    private fun sizeLabel(size: ClockSize): Int = when (size) {
        ClockSize.SMALL -> R.string.settings_clock_size_small
        ClockSize.MEDIUM -> R.string.settings_clock_size_medium
        ClockSize.LARGE -> R.string.settings_clock_size_large
    }

    private fun formatLabel(format: TimeFormat): Int = when (format) {
        TimeFormat.SYSTEM -> R.string.settings_clock_format_system
        TimeFormat.HOURS_12 -> R.string.settings_clock_format_12
        TimeFormat.HOURS_24 -> R.string.settings_clock_format_24
    }

    private fun fontLabel(clock: ClockSettings): String {
        if (clock.fontFamily == ClockTypefaces.CUSTOM) {
            val name = fontPicker.currentFileName() ?: context.getString(R.string.settings_wallpaper_not_set)
            return context.getString(R.string.settings_clock_font_custom, name)
        }
        val labelRes = when (clock.fontFamily) {
            "sans-serif-light" -> R.string.settings_clock_font_light
            "sans-serif-thin" -> R.string.settings_clock_font_thin
            "sans-serif-condensed" -> R.string.settings_clock_font_condensed
            "serif" -> R.string.settings_clock_font_serif
            "monospace" -> R.string.settings_clock_font_mono
            else -> R.string.settings_clock_font_sans
        }
        return context.getString(labelRes)
    }
}
