package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.view.View
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.clock.ClockSettings
import com.pfragman.fliplauncher.clock.ClockTypefaces
import com.pfragman.fliplauncher.clock.TimeFormat
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.ui.ClockFontPicker
import com.pfragman.fliplauncher.ui.ClockView
import com.pfragman.fliplauncher.ui.SettingsItemView

class ClockSettingsSection(
    override val root: View,
    private val settings: SettingsRepository,
    private val fontPicker: ClockFontPicker
) : SettingsSection {
    private val context = root.context
    private val preview: ClockView = root.findViewById(R.id.setting_clock_preview)
    private val enabledRow: SettingsItemView = root.findViewById(R.id.setting_clock_enabled)
    private val sizeRow: SettingsItemView = root.findViewById(R.id.setting_clock_size)
    private val formatRow: SettingsItemView = root.findViewById(R.id.setting_clock_format)
    private val dateRow: SettingsItemView = root.findViewById(R.id.setting_clock_date)
    private val fontRow: SettingsItemView = root.findViewById(R.id.setting_clock_font)
    private val fontFileRow: SettingsItemView = root.findViewById(R.id.setting_clock_font_file)

    init {
        enabledRow.setOnClickListener { update { it.copy(enabled = !it.enabled) } }
        sizeRow.setSlider(ClockSettings.MIN_TIME_SP, ClockSettings.MAX_TIME_SP, step = 1) { sp -> update { it.copy(timeSp = sp) } }
        formatRow.setOnStep { direction -> update { it.copy(timeFormat = stepped(it.timeFormat, direction) { format -> format.next() }) } }
        dateRow.setOnClickListener { update { it.copy(showDate = !it.showDate) } }
        fontRow.setOnStep(::cycleFont)
        fontFileRow.setOnClickListener { fontPicker.pick() }
    }

    override fun firstRow(): View = enabledRow

    override fun render() {
        val clock = settings.getClockSettings()
        preview.apply(clock)
        enabledRow.setChecked(clock.enabled)
        sizeRow.setSliderValue(clock.timeSp)
        formatRow.setValue(context.getString(formatLabel(clock.timeFormat)))
        dateRow.setChecked(clock.showDate)
        fontRow.setValue(fontLabel(clock))
        fontFileRow.setValue(fontPicker.currentFileName())

        val detailVisibility = if (clock.enabled) View.VISIBLE else View.GONE
        listOf(sizeRow, formatRow, dateRow, fontRow, fontFileRow).forEach { it.visibility = detailVisibility }
    }

    private fun update(change: (ClockSettings) -> ClockSettings) {
        settings.setClockSettings(change(settings.getClockSettings()))
        render()
    }

    private fun cycleFont(direction: Int) {
        update { current ->
            val hasFile = ClockTypefaces.loadFile(current.customFontPath) != null
            current.copy(fontFamily = stepped(current.fontFamily, direction) { ClockTypefaces.nextFamily(it, hasFile) })
        }
    }

    private fun formatLabel(format: TimeFormat): Int = when (format) {
        TimeFormat.SYSTEM -> R.string.settings_clock_format_system
        TimeFormat.HOURS_12 -> R.string.settings_clock_format_12
        TimeFormat.HOURS_24 -> R.string.settings_clock_format_24
    }

    private fun fontLabel(clock: ClockSettings): String {
        if (clock.fontFamily == ClockTypefaces.CUSTOM) {
            return fontPicker.currentFileName() ?: context.getString(R.string.settings_wallpaper_not_set)
        }
        val labelRes = when (clock.fontFamily) {
            "sans-serif-light" -> R.string.settings_clock_font_light
            "sans-serif-thin" -> R.string.settings_clock_font_thin
            "sans-serif-condensed" -> R.string.settings_clock_font_condensed
            "serif" -> R.string.settings_clock_font_serif
            "monospace" -> R.string.settings_clock_font_mono
            ClockTypefaces.PIXEL -> R.string.settings_clock_font_pixel
            else -> R.string.settings_clock_font_sans
        }
        return context.getString(labelRes)
    }

    companion object {
        fun summary(context: Context, settings: SettingsRepository): String = context.onOff(settings.getClockSettings().enabled)
    }
}
