package com.pfragman.fliplauncher.ui

import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppLauncher
import com.pfragman.fliplauncher.data.AppRepository
import com.pfragman.fliplauncher.data.FavoriteSlots
import com.pfragman.fliplauncher.data.FavoritesOptions
import com.pfragman.fliplauncher.data.FavoritesRepository
import com.pfragman.fliplauncher.data.LaunchableApp
import com.pfragman.fliplauncher.data.SettingsRepository

/**
 * Favorites as an icon grid (3 x 4 by default, like the keypad). Every cell takes D-pad focus;
 * a direction key at an edge wraps to the opposite side of the same row or column;
 * center opens the app, or on an empty cell picks one. Keys 1-9, *, 0, # open the matching cell.
 * Soft keys: View options and Edit. In edit mode center replaces, adds or removes the cell's app
 * (through the app list), left moves an app and swaps it with the cell it is placed on,
 * right (or Back) is Done.
 */
class FavoritesFragment : Fragment(R.layout.fragment_favorites), SoftKeyPage, PageNavigationHandler {
    private val appRepository = AppRepository()
    private lateinit var favoritesRepository: FavoritesRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var grid: GridLayout
    private var slots: List<LaunchableApp?> = emptyList()
    private var editing = false

    /** The cell whose app is being moved, while a move is in progress. */
    private var movingFrom: Int? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        favoritesRepository = FavoritesRepository(requireContext())
        settingsRepository = SettingsRepository(requireContext())
        grid = view.findViewById(R.id.favorites_grid)
    }

    override fun onResume() {
        super.onResume()
        if (launcher()?.takeFavoriteReturnToEdit() == true) {
            editing = true
        }
        loadFavorites(focusSlot = launcher()?.takeFavoriteFocusSlot() ?: focusedSlot())
    }

    /** Keypad keys open the matching cell from anywhere on this page. */
    fun handleNumberKey(keyCode: Int): Boolean {
        if (editing) {
            return false
        }
        val slot = FavoriteKeys.slotForKey(keyCode)?.takeIf { it in slots.indices } ?: return false
        openSlot(slot)
        return true
    }

    override fun softKeys(): SoftKeys {
        if (!isAdded) {
            return SoftKeys()
        }
        if (!editing) {
            return SoftKeys(left = getString(R.string.soft_key_view), right = getString(R.string.soft_key_edit))
        }
        val left = when {
            movingFrom != null -> getString(R.string.soft_key_place)
            focusedSlot()?.let { slots[it] } != null -> getString(R.string.soft_key_move)
            else -> null
        }
        return SoftKeys(left = left, right = getString(R.string.soft_key_done))
    }

    override fun onSoftKey(key: SoftKey): Boolean {
        return when {
            !editing && key == SoftKey.LEFT -> openPageSettings().let { true }
            !editing -> setEditing(true).let { true }
            key == SoftKey.RIGHT -> setEditing(false).let { true }
            else -> moveOrPlace()
        }
    }

    /** BACK leaves a move first, then edit mode, before leaving the page. */
    override fun handleBack(): Boolean {
        when {
            movingFrom != null -> cancelMove()
            editing -> setEditing(false)
            else -> return false
        }
        return true
    }

    private fun setEditing(enabled: Boolean) {
        editing = enabled
        movingFrom = null
        loadFavorites(focusSlot = focusedSlot())
    }

    private fun moveOrPlace(): Boolean {
        val slot = focusedSlot() ?: return false
        val from = movingFrom
        if (from == null) {
            if (slots[slot] == null) {
                return false
            }
            movingFrom = slot
            renderMoveMarker()
            return true
        }
        placeMovedApp(from, slot)
        return true
    }

    private fun placeMovedApp(from: Int, to: Int) {
        movingFrom = null
        if (from != to) {
            favoritesRepository.swap(from, to)
        }
        loadFavorites(focusSlot = to)
    }

    private fun cancelMove() {
        movingFrom = null
        renderMoveMarker()
        launcher()?.refreshSoftKeys()
    }

    /** The app being moved is shown faded in its old cell until it is placed. */
    private fun renderMoveMarker() {
        for (index in 0 until grid.childCount) {
            grid.getChildAt(index).alpha = if (index == movingFrom) MOVING_ALPHA else 1f
        }
    }

    private fun openPageSettings() {
        val entries = listOf(
            PageSettingsDialog.Entry(getString(R.string.page_setting_columns), { options().columns.toString() }) {
                update(FavoritesOptions::withNextColumns)
            },
            PageSettingsDialog.Entry(getString(R.string.page_setting_rows), { options().rows.toString() }) {
                update(FavoritesOptions::withNextRows)
            },
            PageSettingsDialog.Entry(getString(R.string.page_setting_show), ::showLabel) {
                update { it.copy(showNames = !it.showNames) }
            },
            PageSettingsDialog.Entry(getString(R.string.page_setting_key_numbers), { onOff(options().showKeys) }) {
                update { it.copy(showKeys = !it.showKeys) }
            }
        )
        PageSettingsDialog(requireContext(), getString(R.string.page_settings_favorites), entries, onClosed = ::removeFavoritesThatNoLongerFit) {
            loadFavorites(focusSlot = focusedSlot())
        }.show()
    }

    private fun options(): FavoritesOptions = settingsRepository.getFavoritesOptions()

    /** Runs when the View popup closes, so stepping through a small size on the way does no harm. */
    private fun removeFavoritesThatNoLongerFit() {
        if (!isAdded) {
            return
        }
        val removed = favoritesRepository.trimTo(options().capacity)
        if (removed > 0) {
            val message = resources.getQuantityString(R.plurals.favorites_trimmed, removed, removed)
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun update(change: (FavoritesOptions) -> FavoritesOptions) {
        settingsRepository.setFavoritesOptions(change(options()))
    }

    private fun showLabel(): String {
        return getString(if (options().showNames) R.string.favorites_show_icons_names else R.string.favorites_show_icons)
    }

    private fun onOff(enabled: Boolean): String = getString(if (enabled) R.string.settings_on else R.string.settings_off)

    private fun loadFavorites(focusSlot: Int?) {
        val options = options()
        val stored = favoritesRepository.getSlots()
        val apps = if (stored.any { it != null }) appRepository.getLaunchableApps(requireContext()) else emptyList()
        slots = (0 until options.capacity).map { index -> stored.getOrNull(index)?.let { FavoriteSlots.resolve(it, apps) } }
        renderGrid(options, focusSlot)
    }

    private fun renderGrid(options: FavoritesOptions, focusSlot: Int?) {
        grid.removeAllViews()
        grid.columnCount = options.columns
        grid.rowCount = options.rows
        val inflater = LayoutInflater.from(requireContext())
        val iconSize = resources.getDimensionPixelSize(iconSizeFor(options))
        slots.forEachIndexed { index, app ->
            val cell = inflater.inflate(R.layout.item_favorite_slot, grid, false)
            bindCell(cell, index, app, options, iconSize)
            grid.addView(cell, cellLayoutParams(index, options.columns))
        }
        val target = focusSlot?.takeIf { it in slots.indices } ?: slots.indexOfFirst { it != null }.coerceAtLeast(0)
        grid.post { grid.getChildAt(target)?.requestFocus() }
    }

    /** Denser grids get smaller icons so a cell never has to clip. */
    private fun iconSizeFor(options: FavoritesOptions): Int = when {
        options.rows >= 6 || (options.showNames && options.rows >= 5) -> R.dimen.grid_icon_size_small
        options.columns >= 4 || options.rows >= 5 -> R.dimen.grid_icon_size_compact
        else -> R.dimen.grid_icon_size
    }

    private fun cellLayoutParams(index: Int, columns: Int): GridLayout.LayoutParams {
        val params = GridLayout.LayoutParams(
            GridLayout.spec(index / columns, 1f),
            GridLayout.spec(index % columns, 1f)
        )
        params.width = 0
        params.height = 0
        val margin = resources.getDimensionPixelSize(R.dimen.favorite_slot_margin)
        params.setMargins(margin, margin, margin, margin)
        return params
    }

    private fun bindCell(cell: View, index: Int, app: LaunchableApp?, options: FavoritesOptions, iconSize: Int) {
        val number: TextView = cell.findViewById(R.id.slot_number)
        val keyLabel = FavoriteKeys.labelFor(index)?.takeIf { options.showKeys }
        number.text = keyLabel.orEmpty()
        number.visibility = if (keyLabel == null) View.GONE else View.VISIBLE
        cell.setOnKeyListener { view, keyCode, event -> handleCenter(view, keyCode, event) || handleEdge(index, keyCode, event) }
        cell.alpha = if (index == movingFrom) MOVING_ALPHA else 1f
        if (app == null) {
            bindEmptyCell(cell, number, keyLabel)
            cell.setOnClickListener { onCellCenter(index) }
            return
        }
        val label: TextView = cell.findViewById(R.id.slot_label)
        label.text = app.label
        label.visibility = if (options.showNames) View.VISIBLE else View.GONE
        val icon: ImageView = cell.findViewById(R.id.slot_icon)
        icon.layoutParams = icon.layoutParams.apply { width = iconSize; height = iconSize }
        icon.setImageBitmap(AppIconCache.get(requireContext(), app, iconSize))
        cell.setOnClickListener { onCellCenter(index) }
    }

    /** Center: open (or fill) normally; in edit mode place a moving app, or choose this cell's app. */
    private fun onCellCenter(index: Int) {
        val from = movingFrom
        when {
            from != null -> placeMovedApp(from, index)
            editing -> launcher()?.pickAppForFavoriteSlot(index, fromEditMode = true)
            else -> openSlot(index)
        }
    }

    /** An empty cell shows its key, or a faint plus when keys are hidden; it still takes focus. */
    private fun bindEmptyCell(cell: View, number: TextView, keyLabel: String?) {
        cell.findViewById<View>(R.id.slot_content).visibility = View.GONE
        number.text = keyLabel ?: getString(R.string.favorites_empty_marker)
        number.visibility = View.VISIBLE
        (number.layoutParams as FrameLayout.LayoutParams).gravity = Gravity.CENTER
        number.textSize = EMPTY_MARKER_SP
        number.alpha = EMPTY_MARKER_ALPHA
    }

    private fun handleCenter(view: View, keyCode: Int, event: KeyEvent): Boolean {
        val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
        if (event.action != KeyEvent.ACTION_DOWN || !isCenter) {
            return false
        }
        return view.performClick()
    }

    /** Past an edge, focus jumps to the opposite side. Holding the key down stops at the edge instead. */
    private fun handleEdge(index: Int, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) {
            return false
        }
        val target = WrapAround.gridTarget(index, grid.columnCount, slots.size, keyCode) ?: return false
        if (event.repeatCount == 0) {
            grid.getChildAt(target)?.requestFocus()
            launcher()?.refreshSoftKeys()
        }
        return true
    }

    private fun focusedSlot(): Int? {
        if (!::grid.isInitialized) {
            return null
        }
        val focused = view?.findFocus() ?: return null
        return grid.indexOfChild(focused).takeIf { it in slots.indices }
    }

    private fun openSlot(index: Int) {
        val app = slots.getOrNull(index) ?: return pickAppFor(index)
        if (!AppLauncher.launch(requireContext(), app)) {
            Toast.makeText(requireContext(), R.string.error_app_launch_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun pickAppFor(index: Int) {
        launcher()?.pickAppForFavoriteSlot(index)
    }

    private fun launcher(): MainActivity? = activity as? MainActivity

    companion object {
        private const val EMPTY_MARKER_SP = 22f
        private const val EMPTY_MARKER_ALPHA = 0.4f
        private const val MOVING_ALPHA = 0.35f
    }
}
