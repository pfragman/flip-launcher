package com.pfragman.fliplauncher.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.icons.IconBitmaps
import com.pfragman.fliplauncher.keys.KeyAction
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.KeyPress
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.ui.settings.ClockSettingsSection
import com.pfragman.fliplauncher.ui.settings.IconsSettingsSection
import com.pfragman.fliplauncher.ui.settings.KeepAliveSettingsSection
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

    /** The key a contact is being picked for; saved, because the phone may drop us behind its picker. */
    private var contactSlot: KeySlot? = null
    private val contactPicker = ContactNumberPicker(this) { entry ->
        val slot = contactSlot
        contactSlot = null
        if (entry != null && slot != null) {
            KeyMappingStore(requireContext()).set(slot, KeyAction.Call(entry.name, entry.number))
            (openEntry?.section as? KeysSettingsSection)?.onContactPicked()
            // Asked now rather than at the first call; without it the dialer opens with the number.
            if (requireContext().checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                askToCall.launch(Manifest.permission.CALL_PHONE)
            }
        }
    }
    private val askToCall = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private lateinit var titleView: TextView
    private lateinit var titleIconView: ImageView
    private lateinit var scrollView: ScrollView
    private lateinit var contentView: ViewGroup
    private lateinit var menuView: View
    private var entries: List<MenuEntry> = emptyList()
    private var openEntry: MenuEntry? = null

    private class MenuEntry(
        val row: SettingsItemView,
        @StringRes val titleRes: Int,
        @DrawableRes val iconRes: Int,
        @LayoutRes val layoutRes: Int,
        val summary: () -> String,
        val createSection: (View) -> SettingsSection
    ) {
        /** Null until the section is opened, so opening the page builds only the menu. */
        var section: SettingsSection? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsRepository = SettingsRepository(requireContext())
        contactSlot = savedInstanceState?.getString(KEY_CONTACT_SLOT)?.split(' ')?.let { (code, press) ->
            KeySlot(code.toInt(), KeyPress.valueOf(press))
        }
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
        contentView = view.findViewById(R.id.settings_content)
        menuView = view.findViewById(R.id.settings_menu)
        entries = buildEntries(view)
        entries.forEach { entry -> entry.row.setOnClickListener { openSection(entry) } }

        val keyPick = (activity as? MainActivity)?.takeEndedKeyPick()
        if (keyPick != null) {
            showKey(keyPick)
            return
        }
        val restored = savedInstanceState?.getInt(KEY_OPEN_SECTION, -1)?.let(entries::getOrNull)
        // onResume fills in the values, so they are read from the system only once per visit.
        if (restored != null) showSection(restored) else showMenu(entries.first().row)
        // The first focus request can land before the page is attached; repeat it once laid out.
        view.post { focusTarget()?.requestFocus() }
    }

    /** Back from choosing an app for a key: that key's window again, one step back when none was chosen. */
    private fun showKey(pick: MainActivity.EndedKeyPick) {
        showSection(entries.first { it.layoutRes == R.layout.settings_keys })
        scrollView.post {
            val section = openEntry?.section as? KeysSettingsSection ?: return@post
            val row = section.rowOf(pick.slot.keyCode) ?: return@post
            row.requestFocus()
            row.requestRectangleOnScreen(Rect(0, 0, row.width, row.height), true)
            section.reopen(pick.slot, pick.picked)
        }
    }

    override fun onResume() {
        super.onResume()
        renderState()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        openEntry?.let { outState.putInt(KEY_OPEN_SECTION, entries.indexOf(it)) }
        contactSlot?.let { outState.putString(KEY_CONTACT_SLOT, "${it.keyCode} ${it.press.name}") }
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
        renderMenu()
        showMenu(entry.row)
        return true
    }

    override fun allowsEdgeExit(): Boolean = openEntry == null

    private fun buildEntries(view: View): List<MenuEntry> {
        val context = requireContext()
        val settings = settingsRepository
        return listOf(
            MenuEntry(
                view.findViewById(R.id.menu_clock), R.string.settings_section_clock, R.drawable.retro_alarm, R.layout.settings_clock,
                summary = { ClockSettingsSection.summary(context, settings) },
                createSection = { ClockSettingsSection(it, settings, clockFontPicker) }
            ),
            MenuEntry(
                view.findViewById(R.id.menu_wallpaper), R.string.settings_section_wallpaper, R.drawable.retro_picture, R.layout.settings_wallpaper,
                summary = { WallpaperSettingsSection.summary(context, settings) },
                createSection = { WallpaperSettingsSection(it, settings, wallpaperPicker) }
            ),
            MenuEntry(
                view.findViewById(R.id.menu_icons), R.string.settings_section_icons, R.drawable.retro_icons, R.layout.settings_icons,
                summary = { IconsSettingsSection.summary(context) },
                createSection = { IconsSettingsSection(it, iconPackPicker, ::renderState) }
            ),
            MenuEntry(
                view.findViewById(R.id.menu_keys), R.string.settings_section_keys, R.drawable.retro_keyboard, R.layout.settings_keys,
                summary = { KeysSettingsSection.summary(context, settings) },
                createSection = {
                    KeysSettingsSection(it, settings) { slot ->
                        contactSlot = slot
                        contactPicker.pick()
                    }
                }
            ),
            MenuEntry(
                view.findViewById(R.id.menu_keep_alive), R.string.settings_section_keep_alive, R.drawable.retro_heart, R.layout.settings_keep_alive,
                summary = { KeepAliveSettingsSection.summary(context) },
                createSection = { KeepAliveSettingsSection(it) }
            ),
            MenuEntry(
                view.findViewById(R.id.menu_setup), R.string.settings_section_setup, R.drawable.retro_computer, R.layout.settings_setup,
                summary = { SetupSettingsSection.summary(context) },
                createSection = { SetupSettingsSection(it, settings) }
            )
        )
    }

    private fun openSection(entry: MenuEntry) {
        sectionOf(entry).render()
        showSection(entry)
    }

    /** The entry's section, its lines inflated into the page the first time it is needed. */
    private fun sectionOf(entry: MenuEntry): SettingsSection {
        return entry.section ?: run {
            val root = LayoutInflater.from(contentView.context).inflate(entry.layoutRes, contentView, false)
            contentView.addView(root)
            entry.createSection(root).also { entry.section = it }
        }
    }

    /** Only switches what is visible; the caller fills in the values. */
    private fun showSection(entry: MenuEntry) {
        openEntry = entry
        val section = sectionOf(entry)
        menuView.visibility = View.GONE
        entries.forEach { it.section?.root?.visibility = if (it === entry) View.VISIBLE else View.GONE }
        showTitle(entry.titleRes, entry.iconRes)
        section.firstRow().requestFocus()
        scrollToTop()
    }

    /** Only switches what is visible; the caller fills in the values. */
    private fun showMenu(focusRow: View) {
        openEntry = null
        entries.forEach { it.section?.root?.visibility = View.GONE }
        menuView.visibility = View.VISIBLE
        showTitle(R.string.page_settings, R.drawable.retro_settings)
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
        val left = if (isAdded) focusedItem()?.let { openEntry?.section?.leftKeyLabel(it) } else null
        return SoftKeys(left = left, right = if (hasInfo) getString(R.string.soft_key_info) else null)
    }

    override fun onSoftKey(key: SoftKey): Boolean {
        val item = focusedItem()
        if (key == SoftKey.LEFT && item != null) {
            openEntry?.section?.onLeftKey(item)
            return true
        }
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
        entries.forEach { it.row.setValue(it.summary()) }
    }

    companion object {
        private const val KEY_OPEN_SECTION = "open_settings_section"
        private const val KEY_CONTACT_SLOT = "key_contact_slot"
    }
}
