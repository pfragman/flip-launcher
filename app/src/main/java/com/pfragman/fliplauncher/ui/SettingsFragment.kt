package com.pfragman.fliplauncher.ui

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.icons.IconBitmaps
import com.pfragman.fliplauncher.ui.settings.ClockSettingsSection
import com.pfragman.fliplauncher.ui.settings.IconsSettingsSection
import com.pfragman.fliplauncher.ui.settings.KeysSettingsSection
import com.pfragman.fliplauncher.ui.settings.SettingsSection
import com.pfragman.fliplauncher.ui.settings.SetupSettingsSection
import com.pfragman.fliplauncher.ui.settings.WallpaperSettingsSection

/**
 * A top menu of sections; center opens one, Back closes it again before leaving the page.
 * The right soft key explains the focused line.
 */
class SettingsFragment : Fragment(R.layout.fragment_settings), PageNavigationHandler, SoftKeyPage {
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var wallpaperPicker: WallpaperSourcePicker
    private lateinit var clockFontPicker: ClockFontPicker
    private lateinit var iconPackPicker: IconPackFilePicker

    private lateinit var titleView: TextView
    private lateinit var titleIconView: ImageView
    private lateinit var scrollView: ScrollView
    private lateinit var menuView: View
    private var entries: List<MenuEntry> = emptyList()
    private var openEntry: MenuEntry? = null

    private class MenuEntry(
        val row: SettingsItemView,
        val section: SettingsSection,
        @StringRes val titleRes: Int,
        @DrawableRes val iconRes: Int
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsRepository = SettingsRepository(requireContext())
        // Activity result launchers must be registered before the fragment starts.
        wallpaperPicker = WallpaperSourcePicker(this, settingsRepository) {
            renderState()
            // The page is see-through, so the new picture shows behind it at once.
            (activity as? MainActivity)?.refreshWallpaper()
        }
        iconPackPicker = IconPackFilePicker(this) {
            AppIconCache.clear()
            renderState()
        }
        clockFontPicker = ClockFontPicker(this, settingsRepository, ::renderState)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        titleView = view.findViewById(R.id.page_title)
        titleIconView = view.findViewById(R.id.settings_title_icon)
        view.findViewById<View>(R.id.settings_title_stripes).background = StripesDrawable(resources.displayMetrics.density)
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
            R.string.settings_section_clock,
            R.drawable.retro_alarm
        ),
        MenuEntry(
            view.findViewById(R.id.menu_wallpaper),
            WallpaperSettingsSection(view.findViewById(R.id.section_wallpaper), settingsRepository, wallpaperPicker),
            R.string.settings_section_wallpaper,
            R.drawable.retro_picture
        ),
        MenuEntry(
            view.findViewById(R.id.menu_icons),
            IconsSettingsSection(view.findViewById(R.id.section_icons), iconPackPicker, ::renderState),
            R.string.settings_section_icons,
            R.drawable.retro_icons
        ),
        MenuEntry(
            view.findViewById(R.id.menu_keys),
            KeysSettingsSection(view.findViewById(R.id.section_keys), settingsRepository),
            R.string.settings_section_keys,
            R.drawable.retro_keyboard
        ),
        MenuEntry(
            view.findViewById(R.id.menu_setup),
            SetupSettingsSection(view.findViewById(R.id.section_setup)),
            R.string.settings_section_setup,
            R.drawable.retro_computer
        )
    )

    private fun openSection(entry: MenuEntry) {
        openEntry = entry
        menuView.visibility = View.GONE
        entries.forEach { it.section.root.visibility = if (it === entry) View.VISIBLE else View.GONE }
        showTitle(entry.titleRes, entry.iconRes)
        entry.section.render()
        entry.section.firstRow().requestFocus()
        scrollToTop()
    }

    private fun showMenu(focusRow: View) {
        openEntry = null
        entries.forEach { it.section.root.visibility = View.GONE }
        menuView.visibility = View.VISIBLE
        showTitle(R.string.page_settings, R.drawable.retro_settings)
        renderMenu()
        focusRow.requestFocus()
        scrollToTop()
    }

    private fun showTitle(@StringRes titleRes: Int, @DrawableRes iconRes: Int) {
        titleView.setText(titleRes)
        val size = resources.getDimensionPixelSize(R.dimen.settings_title_icon_size)
        titleIconView.setImageBitmap(IconBitmaps.pixelArt(resources, iconRes, size))
    }

    override fun softKeys(): SoftKeys {
        val hasInfo = isAdded && !focusedItem()?.info.isNullOrEmpty()
        return SoftKeys(right = if (hasInfo) getString(R.string.soft_key_info) else null)
    }

    override fun onSoftKey(key: SoftKey): Boolean {
        val item = focusedItem()
        val info = item?.info
        if (key != SoftKey.RIGHT || item == null || info.isNullOrEmpty()) {
            return false
        }
        SettingInfoDialog.show(requireContext(), item.title, info)
        return true
    }

    private fun focusedItem(): SettingsItemView? = view?.findFocus() as? SettingsItemView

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
