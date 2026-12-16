package com.pfragman.fliplauncher.ui

import android.os.Bundle
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.ui.settings.ClockSettingsSection
import com.pfragman.fliplauncher.ui.settings.IconsSettingsSection
import com.pfragman.fliplauncher.ui.settings.KeysSettingsSection
import com.pfragman.fliplauncher.ui.settings.NotificationSettingsSection
import com.pfragman.fliplauncher.ui.settings.SettingsSection
import com.pfragman.fliplauncher.ui.settings.WallpaperSettingsSection

/** A top menu of sections; center opens one, Back closes it again before leaving the page. */
class SettingsFragment : Fragment(R.layout.fragment_settings), PageNavigationHandler {
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var wallpaperPicker: WallpaperSourcePicker
    private lateinit var clockFontPicker: ClockFontPicker

    private lateinit var hintView: TextView
    private lateinit var scrollView: ScrollView
    private lateinit var menuView: View
    private var entries: List<MenuEntry> = emptyList()
    private var openEntry: MenuEntry? = null

    private class MenuEntry(val row: SettingRowView, val section: SettingsSection, @StringRes val titleRes: Int)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsRepository = SettingsRepository(requireContext())
        // Activity result launchers must be registered before the fragment starts.
        wallpaperPicker = WallpaperSourcePicker(this, settingsRepository, ::renderState)
        clockFontPicker = ClockFontPicker(this, settingsRepository, ::renderState)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        hintView = view.findViewById(R.id.settings_hint)
        scrollView = view.findViewById(R.id.settings_scroll)
        menuView = view.findViewById(R.id.settings_menu)
        entries = buildEntries(view)
        entries.forEach { entry -> entry.row.setOnClickListener { openSection(entry) } }

        val restored = savedInstanceState?.getInt(KEY_OPEN_SECTION, -1)?.let(entries::getOrNull)
        if (restored != null) openSection(restored) else showMenu(entries.first().row)
        // The first focus request can land before the page is attached; repeat it once laid out.
        view.post { focusTarget()?.requestFocus() }
    }

    override fun onResume() {
        super.onResume()
        renderState()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        openEntry?.let { outState.putInt(KEY_OPEN_SECTION, entries.indexOf(it)) }
    }

    override fun onPause() {
        (activity as? MainActivity)?.cancelKeyCapture()
        super.onPause()
    }

    override fun onDestroyView() {
        openEntry = null
        entries = emptyList()
        super.onDestroyView()
    }

    override fun handleBack(): Boolean {
        val entry = openEntry ?: return false
        showMenu(entry.row)
        return true
    }

    override fun allowsEdgeExit(): Boolean = openEntry == null

    private fun buildEntries(view: View): List<MenuEntry> = listOf(
        MenuEntry(
            view.findViewById(R.id.menu_clock),
            ClockSettingsSection(view.findViewById(R.id.section_clock), settingsRepository, clockFontPicker),
            R.string.settings_section_clock
        ),
        MenuEntry(
            view.findViewById(R.id.menu_wallpaper),
            WallpaperSettingsSection(view.findViewById(R.id.section_wallpaper), settingsRepository, wallpaperPicker),
            R.string.settings_section_wallpaper
        ),
        MenuEntry(
            view.findViewById(R.id.menu_icons),
            IconsSettingsSection(view.findViewById(R.id.section_icons), ::renderState),
            R.string.settings_section_icons
        ),
        MenuEntry(
            view.findViewById(R.id.menu_notifications),
            NotificationSettingsSection(view.findViewById(R.id.section_notifications)),
            R.string.settings_section_notifications
        ),
        MenuEntry(
            view.findViewById(R.id.menu_keys),
            KeysSettingsSection(view.findViewById(R.id.section_keys), settingsRepository),
            R.string.settings_section_keys
        )
    )

    private fun openSection(entry: MenuEntry) {
        openEntry = entry
        menuView.visibility = View.GONE
        entries.forEach { it.section.root.visibility = if (it === entry) View.VISIBLE else View.GONE }
        hintView.text = getString(R.string.settings_section_hint, getString(entry.titleRes))
        entry.section.render()
        entry.section.firstRow().requestFocus()
        scrollToTop()
    }

    private fun showMenu(focusRow: View) {
        openEntry = null
        entries.forEach { it.section.root.visibility = View.GONE }
        menuView.visibility = View.VISIBLE
        hintView.setText(R.string.settings_hint)
        renderMenu()
        focusRow.requestFocus()
        scrollToTop()
    }

    private fun focusTarget(): View? = openEntry?.section?.firstRow() ?: entries.firstOrNull()?.row

    private fun scrollToTop() {
        scrollView.post { scrollView.scrollTo(0, 0) }
    }

    private fun renderState() {
        if (view == null) {
            return
        }
        openEntry?.section?.render()
        renderMenu()
    }

    private fun renderMenu() {
        entries.forEach { it.row.setValue(it.section.summary()) }
    }

    companion object {
        private const val KEY_OPEN_SECTION = "open_settings_section"
    }
}
