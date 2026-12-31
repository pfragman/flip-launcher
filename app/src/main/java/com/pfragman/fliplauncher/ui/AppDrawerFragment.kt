package com.pfragman.fliplauncher.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppChanges
import com.pfragman.fliplauncher.data.AppLauncher
import com.pfragman.fliplauncher.data.AppRepository
import com.pfragman.fliplauncher.data.FavoritesRepository
import com.pfragman.fliplauncher.data.HiddenApps
import com.pfragman.fliplauncher.data.HiddenAppsStore
import com.pfragman.fliplauncher.data.IconSettings
import com.pfragman.fliplauncher.data.LaunchableApp
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.icons.IconOverride
import com.pfragman.fliplauncher.icons.IconPackInfo
import com.pfragman.fliplauncher.icons.IconPacks
import com.pfragman.fliplauncher.keys.ModifierKey

/**
 * All apps as a list over the dimmed wallpaper, with a letter rail on the right that lists only
 * letters some app starts with. RIGHT goes to the rail, LEFT from the rail comes back,
 * LEFT from the list returns home. UP on the first row goes to the last one and DOWN on the last
 * row to the first, in the list and in the rail. 2-9 jump by letter. Left modifier key: View options.
 * Right modifier key: another icon, App info, Hide and Uninstall for the focused app. A hidden app
 * leaves this list only; the View options bring it back.
 * Opened from a favorites cell, center puts the app into that cell instead of launching it,
 * the right modifier key empties the cell and the left one cancels. Opened from Settings > Keys, center
 * makes the app what that key opens.
 */
class AppDrawerFragment : Fragment(R.layout.fragment_app_drawer), AppDrawerAdapter.Callbacks,
    ModifierKeyPage, PageNavigationHandler {
    private val appRepository = AppRepository()
    private val appAdapter = AppDrawerAdapter(this)
    private val railAdapter = AlphabetRailAdapter(
        onEntrySelected = ::applySection,
        onMoveLeftRequested = ::moveFocusToAppList,
        onVerticalKey = ::wrapAlphabetRail
    )
    private val favoritesRepository by lazy { FavoritesRepository(requireContext()) }
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var hiddenApps: HiddenAppsStore
    private lateinit var appList: RecyclerView
    private lateinit var alphabetRail: RecyclerView
    private lateinit var emptyText: TextView
    private var allApps: List<LaunchableApp> = emptyList()
    private var sections: List<AppSection> = emptyList()
    private var currentSection: AppSection = AppSection.All

    /** An update is reported as several changes in a row, so the list waits for the last one. */
    private val appsChangedListener: (String?) -> Unit = {
        appList.removeCallbacks(reloadApps)
        appList.postDelayed(reloadApps, RELOAD_DELAY_MS)
    }
    private val reloadApps = Runnable { reloadInBackground() }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        settingsRepository = SettingsRepository(requireContext())
        hiddenApps = HiddenAppsStore(requireContext())
        appList = view.findViewById(R.id.app_list)
        alphabetRail = view.findViewById(R.id.alphabet_rail)
        emptyText = view.findViewById(R.id.empty_text)
        showFromPool(appList, appAdapter)
        showFromPool(alphabetRail, railAdapter)
        loadApps()
        AppChanges.addListener(appsChangedListener)
    }

    override fun onDestroyView() {
        AppChanges.removeListener(appsChangedListener)
        appList.removeCallbacks(reloadApps)
        super.onDestroyView()
    }

    override fun onResume() {
        super.onResume()
        if (::settingsRepository.isInitialized) {
            appAdapter.updateShowIcons(settingsRepository.getAppDrawerShowIcons())
        }
    }

    /**
     * Takes row views left over from the last visit, and gives them back when the page goes away.
     * swapAdapter rather than the adapter property: setting the property empties the pool first.
     */
    private fun showFromPool(list: RecyclerView, adapter: RecyclerView.Adapter<*>) {
        list.layoutManager = LinearLayoutManager(requireContext()).apply { recycleChildrenOnDetach = true }
        launcher?.let { list.setRecycledViewPool(it.appListRows) }
        list.swapAdapter(adapter, false)
    }

    private fun visibleApps(context: Context): List<LaunchableApp> {
        return HiddenApps.visible(appRepository.getLaunchableApps(context), hiddenApps.keys())
    }

    private fun showListOrEmptyText() {
        val hasApps = allApps.isNotEmpty()
        appList.visibility = if (hasApps) View.VISIBLE else View.GONE
        alphabetRail.visibility = if (hasApps) View.VISIBLE else View.GONE
        emptyText.visibility = if (hasApps) View.GONE else View.VISIBLE
    }

    private fun loadApps() {
        allApps = visibleApps(requireContext())
        appAdapter.updateShowIcons(settingsRepository.getAppDrawerShowIcons())
        sections = AlphabetSections.sectionsFor(allApps.map { it.label })
        railAdapter.submitList(sections)

        showListOrEmptyText()
        currentSection = AppSection.All
        appAdapter.submitList(allApps) { focusAppAt(0) }
        if (settingsRepository.getAppDrawerShowIcons()) {
            AppIconCache.prefetch(requireContext(), allApps, resources.getDimensionPixelSize(R.dimen.list_icon_size))
        }
    }

    /** An app came or went while the list is open: the letter and the focused app stay as they are. */
    private fun reloadInBackground() {
        val appContext = requireContext().applicationContext
        Thread {
            val apps = visibleApps(appContext)
            appList.post { if (view != null) showChangedApps(apps) }
        }.start()
    }

    private fun showChangedApps(apps: List<LaunchableApp>) {
        val position = appList.focusedChild?.let(appList::getChildAdapterPosition) ?: RecyclerView.NO_POSITION
        val focused = appAdapter.currentList.getOrNull(position)
        // After the last app was hidden nothing holds the focus, so the first one to return takes it.
        val nothingFocused = view?.findFocus() == null
        allApps = apps
        showListOrEmptyText()
        sections = AlphabetSections.sectionsFor(apps.map { it.label })
        railAdapter.submitList(sections)
        if (currentSection !in sections) {
            currentSection = AppSection.All
        }
        val shown = apps.filter { AlphabetSections.matches(it.label, currentSection) }
        appAdapter.submitList(shown) {
            // Only a removed app takes the focus with it; its neighbour gets it.
            if (focused != null && focused !in shown) focusAppAt(position.coerceAtMost(shown.lastIndex))
            if (nothingFocused) focusAppAt(0)
        }
    }

    private fun applySection(section: AppSection) {
        currentSection = section
        appAdapter.submitList(allApps.filter { AlphabetSections.matches(it.label, section) })
    }

    override fun onAppSelected(app: LaunchableApp) {
        if (launcher?.keyPickSlot != null) {
            launcher?.endKeyPick(app.componentKey)
            return
        }
        val slot = launcher?.favoritePickSlot
        if (slot != null) {
            favoritesRepository.setSlot(slot, app.componentKey)
            ShortMessage.show(requireContext(), getString(R.string.favorite_added, app.label))
            launcher?.endFavoritePick()
            return
        }
        if (!AppLauncher.launch(requireContext(), app)) {
            ShortMessage.show(requireContext(), R.string.error_app_launch_failed)
        }
    }

    override fun modifierKeys(): ModifierKeys {
        if (!isAdded) {
            return ModifierKeys()
        }
        if (launcher?.keyPickSlot != null) {
            return ModifierKeys(left = getString(R.string.modifier_key_cancel))
        }
        val slot = launcher?.favoritePickSlot ?: return ModifierKeys(
            left = getString(R.string.modifier_key_view),
            right = getString(R.string.modifier_key_options).takeIf { focusedApp() != null }
        )
        val canEmpty = favoritesRepository.getSlots().getOrNull(slot) != null
        return ModifierKeys(left = getString(R.string.modifier_key_cancel), right = if (canEmpty) getString(R.string.modifier_key_remove) else null)
    }

    override fun onModifierKey(key: ModifierKey): Boolean {
        if (launcher?.keyPickSlot != null) {
            if (key == ModifierKey.LEFT) launcher?.endKeyPick(null)
            return key == ModifierKey.LEFT
        }
        val slot = launcher?.favoritePickSlot
        if (slot == null) {
            if (key == ModifierKey.LEFT) openPageSettings()
            return key == ModifierKey.LEFT || openAppMenu()
        }
        if (key == ModifierKey.RIGHT) {
            if (favoritesRepository.getSlots().getOrNull(slot) == null) {
                return false
            }
            favoritesRepository.setSlot(slot, null)
        }
        launcher?.endFavoritePick()
        return true
    }

    /** BACK while picking returns to the favorites grid or the Keys page instead of home. */
    override fun handleBack(): Boolean {
        if (launcher?.keyPickSlot != null) {
            launcher?.endKeyPick(null)
            return true
        }
        if (launcher?.favoritePickSlot == null) {
            return false
        }
        launcher?.endFavoritePick()
        return true
    }

    private fun openPageSettings() {
        val show = PageSettingsDialog.Switch(getString(R.string.page_setting_show_icons), settingsRepository::getAppDrawerShowIcons) {
            settingsRepository.setAppDrawerShowIcons(!settingsRepository.getAppDrawerShowIcons())
        }
        val hidden = PageSettingsDialog.Link(getString(R.string.hidden_apps_title), ::hiddenCount, ::openHiddenApps)
        PageSettingsDialog(requireContext(), getString(R.string.page_settings_app_list), listOf(show, hidden)) {
            appAdapter.updateShowIcons(settingsRepository.getAppDrawerShowIcons())
        }.show()
    }

    private fun hiddenNow(): List<LaunchableApp> {
        return HiddenApps.hidden(appRepository.getLaunchableApps(requireContext()), hiddenApps.keys())
    }

    private fun hiddenCount(): String {
        val count = if (isAdded) hiddenNow().size else 0
        return if (count == 0) getString(R.string.hidden_apps_none) else count.toString()
    }

    private fun openHiddenApps(onClosed: () -> Unit) {
        if (hiddenNow().isEmpty()) {
            ShortMessage.show(requireContext(), R.string.hidden_apps_empty, isLong = true)
            return
        }
        HiddenAppsDialog(requireContext(), hiddenApps) {
            if (view != null) showChangedApps(visibleApps(requireContext()))
            onClosed()
        }.show()
    }

    private fun hide(app: LaunchableApp) {
        hiddenApps.hide(app.componentKey)
        showChangedApps(visibleApps(requireContext()))
        ShortMessage.show(requireContext(), getString(R.string.app_hidden, app.label), isLong = true)
    }

    private fun focusedApp(): LaunchableApp? {
        if (!::appList.isInitialized) {
            return null
        }
        val row = appList.focusedChild ?: return null
        return appAdapter.currentList.getOrNull(appList.getChildAdapterPosition(row))
    }

    private fun openAppMenu(): Boolean {
        val app = focusedApp() ?: return false
        val window = ListWindow(requireContext())
        window.setTitle(app.label)
        fun row(title: Int, action: () -> Unit) = window.addRow(getString(title)) {
            window.dialog.dismiss()
            action()
        }
        row(R.string.app_menu_icon) { openIconPicker(app) }
        row(R.string.app_menu_info) { openForApp(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app) }
        row(R.string.app_menu_hide) { hide(app) }
        if (AppLauncher.canUninstall(requireContext(), app)) {
            row(R.string.app_menu_uninstall) { openForApp(Intent.ACTION_DELETE, app) }
        }
        window.show()
        return true
    }

    /** Android's own screen for [action] on this app; for uninstalling, it asks the user first. */
    private fun openForApp(action: String, app: LaunchableApp) {
        if (!SystemScreens.open(requireContext(), Intent(action, Uri.fromParts("package", app.packageName, null)))) {
            ShortMessage.show(requireContext(), R.string.settings_open_failed)
        }
    }

    /** One pack and nothing to undo goes straight to its icons; otherwise a short list comes first. */
    private fun openIconPicker(app: LaunchableApp) {
        val packs = IconPacks.forPicking(IconPacks.installed(requireContext()))
        val hasPickedIcon = IconSettings(requireContext()).overrideFor(app.componentKey) != null
        if (packs.size == 1 && !hasPickedIcon) {
            showIconGrid(app, packs.first())
            return
        }
        val window = ListWindow(requireContext())
        window.setTitle(app.label)
        fun row(title: String, icon: Int, action: () -> Unit) = window.addRow(title) {
            window.dialog.dismiss()
            action()
        }.setIcon(icon)
        packs.forEach { pack ->
            row(pack.label, if (pack.packageName == IconPacks.RETRO) R.attr.themeIconIcons else R.attr.themeIconPack) { showIconGrid(app, pack) }
        }
        if (hasPickedIcon) {
            row(getString(R.string.icon_picker_default), R.attr.themeIconRemove) { setIcon(app, null) }
        }
        window.show()
    }

    private fun showIconGrid(app: LaunchableApp, pack: IconPackInfo) {
        IconGridDialog(requireContext(), app, pack) { drawable -> setIcon(app, IconOverride(pack.packageName, drawable)) }.show()
    }

    private fun setIcon(app: LaunchableApp, icon: IconOverride?) {
        if (!isAdded) {
            return
        }
        IconSettings(requireContext()).setOverride(app.componentKey, icon)
        AppIconCache.evict(app)
        appAdapter.refreshIcon(app)
    }

    private fun wrapAlphabetRail(position: Int, keyCode: Int): Boolean {
        val target = WrapAround.listTarget(position, railAdapter.itemCount, keyCode) ?: return false
        return focusChild(alphabetRail, target)
    }

    override fun onCellKey(position: Int, keyCode: Int, repeated: Boolean): Boolean {
        if (position == RecyclerView.NO_POSITION) {
            return false
        }
        // Only a fresh press wraps, so holding the key down stops at the end of the list.
        if (!repeated) {
            WrapAround.listTarget(position, appAdapter.itemCount, keyCode)?.let { return focusAppAt(it) }
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            return moveFocusToAlphabetRail()
        }
        val letters = KeypadJump.lettersForKey(keyCode) ?: return false
        val labels = appAdapter.currentList.map { it.label }
        KeypadJump.nextMatch(labels, position, letters)?.let(::focusAppAt)
        return true
    }

    private fun moveFocusToAlphabetRail(): Boolean {
        val index = sections.indexOf(currentSection).coerceAtLeast(0)
        return focusChild(alphabetRail, index)
    }

    private fun moveFocusToAppList(): Boolean {
        val layoutManager = appList.layoutManager as LinearLayoutManager
        val firstVisible = layoutManager.findFirstVisibleItemPosition().coerceAtLeast(0)
        return focusAppAt(firstVisible)
    }

    private fun focusAppAt(position: Int): Boolean {
        if (position !in 0 until appAdapter.itemCount) {
            return false
        }
        return focusChild(appList, position)
    }

    /** Focuses a row, scrolling it into view first when it is not laid out yet. */
    private fun focusChild(list: RecyclerView, position: Int): Boolean {
        list.findViewHolderForAdapterPosition(position)?.itemView?.let { return it.requestFocus() }
        list.scrollToPosition(position)
        list.post { list.findViewHolderForAdapterPosition(position)?.itemView?.requestFocus() }
        return true
    }

    private companion object {
        const val RELOAD_DELAY_MS = 300L
    }
}
