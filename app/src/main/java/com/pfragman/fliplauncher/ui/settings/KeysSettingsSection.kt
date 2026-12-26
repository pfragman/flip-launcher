package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.view.KeyEvent
import android.view.View
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.ui.KeyNames
import com.pfragman.fliplauncher.ui.SettingsItemView
import com.pfragman.fliplauncher.ui.SoftKeyMap

/** Lets the user teach the launcher which keys are the soft keys and the center key. */
class KeysSettingsSection(
    override val root: View,
    private val settings: SettingsRepository
) : SettingsSection {
    private val context = root.context
    private val leftRow: SettingsItemView = root.findViewById(R.id.setting_key_left)
    private val rightRow: SettingsItemView = root.findViewById(R.id.setting_key_right)
    private val centerRow: SettingsItemView = root.findViewById(R.id.setting_key_center)
    private val resetRow: SettingsItemView = root.findViewById(R.id.setting_keys_reset)

    init {
        leftRow.setOnClickListener { capture(leftRow) { map, code -> map.copy(left = code) } }
        rightRow.setOnClickListener { capture(rightRow) { map, code -> map.copy(right = code) } }
        centerRow.setOnClickListener { capture(centerRow) { map, code -> map.copy(center = code) } }
        resetRow.setOnClickListener { save(SoftKeyMap()) }
    }

    override fun firstRow(): View = leftRow

    override fun render() {
        val map = settings.getSoftKeyMap()
        leftRow.setValue(label(map.left, KeyEvent.KEYCODE_F1))
        rightRow.setValue(label(map.right, KeyEvent.KEYCODE_F2))
        centerRow.setValue(label(map.center, KeyEvent.KEYCODE_DPAD_CENTER))
        resetRow.visibility = if (map.isDefault) View.GONE else View.VISIBLE
    }

    private fun label(chosen: Int?, default: Int): String {
        return KeyNames.of(chosen ?: default)
    }

    /** The next key pressed anywhere becomes this row's key; Back leaves the row as it was. */
    private fun capture(row: SettingsItemView, assign: (SoftKeyMap, Int) -> SoftKeyMap) {
        val activity = context as? MainActivity ?: return
        row.setValue(context.getString(R.string.settings_key_press))
        activity.captureNextKey { code ->
            if (code == null) render() else save(assign(settings.getSoftKeyMap(), code))
        }
    }

    private fun save(map: SoftKeyMap) {
        settings.setSoftKeyMap(map)
        render()
        (context as? MainActivity)?.refreshSoftKeys()
    }

    companion object {
        fun summary(context: Context, settings: SettingsRepository): String {
            val summaryRes = if (settings.getSoftKeyMap().isDefault) R.string.settings_keys_summary_default else R.string.settings_keys_summary_custom
            return context.getString(summaryRes)
        }
    }
}
