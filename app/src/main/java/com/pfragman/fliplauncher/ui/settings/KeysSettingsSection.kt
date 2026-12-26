package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.KeyCatalog
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.KeyPress
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.keys.PhoneKeys
import com.pfragman.fliplauncher.ui.ListWindow
import com.pfragman.fliplauncher.ui.SettingInfoDialog
import com.pfragman.fliplauncher.ui.SettingsItemView
import com.pfragman.fliplauncher.ui.ModifierKey
import com.pfragman.fliplauncher.ui.ModifierKeyCodes
import com.pfragman.fliplauncher.ui.ModifierKeyMap
import com.pfragman.fliplauncher.ui.ModifierKeyRoles

/**
 * Lists the phone's own keys and what each does on home; "Press a button" goes straight to one.
 * Below them the user can teach the launcher which keys are the modifier keys and the center key.
 */
class KeysSettingsSection(
    override val root: View,
    private val settings: SettingsRepository,
    private val pickContact: (KeySlot) -> Unit
) : SettingsSection, KeyDialog.Host {
    private val context = root.context
    private val store = KeyMappingStore(context)
    private val labels = KeyLabels(context, store, settings::getModifierKeyMap)
    private val present = PhoneKeys.present()
    private val pressRow: SettingsItemView = root.findViewById(R.id.setting_key_find)
    private val checkRow: SettingsItemView = root.findViewById(R.id.setting_key_check)
    private val keysHeading: View = root.findViewById(R.id.keys_heading_home)
    private val leftRow: SettingsItemView = root.findViewById(R.id.setting_key_left)
    private val rightRow: SettingsItemView = root.findViewById(R.id.setting_key_right)
    private val centerRow: SettingsItemView = root.findViewById(R.id.setting_key_center)
    private val resetRow: SettingsItemView = root.findViewById(R.id.setting_keys_reset)
    private val resetSeparator: View = root.findViewById(R.id.setting_keys_reset_separator)
    private val keyRows = linkedMapOf<Int, SettingsItemView>()
    private var openDialog: KeyDialog? = null

    init {
        pressRow.setOnClickListener { findKey(pressRow, expected = null) }
        checkRow.setOnClickListener {
            (context as? MainActivity)?.let { ButtonCheck(it, settings, store, ::render).start() }
        }
        leftRow.setOnClickListener { capture(leftRow) { map, code -> ModifierKeyRoles.withModifierKey(map, ModifierKey.LEFT, code) } }
        rightRow.setOnClickListener { capture(rightRow) { map, code -> ModifierKeyRoles.withModifierKey(map, ModifierKey.RIGHT, code) } }
        centerRow.setOnClickListener { capture(centerRow) { map, code -> ModifierKeyRoles.withCenter(map, code) } }
        resetRow.setOnClickListener {
            store.resetActions()
            save(ModifierKeyMap())
        }
    }

    override fun firstRow(): View = pressRow

    fun rowOf(keyCode: Int): View? = keyRows[keyCode]

    override fun render() {
        pressRow.setValue(null)
        renderKeys()
        val map = settings.getModifierKeyMap()
        leftRow.setValue(labels.name(ModifierKeyCodes.codeFor(ModifierKey.LEFT, map, present)))
        rightRow.setValue(labels.name(ModifierKeyCodes.codeFor(ModifierKey.RIGHT, map, present)))
        centerRow.setValue(map.center?.let(labels::name) ?: context.getString(R.string.key_value_none))
        val hadFocus = resetRow.isFocused
        resetRow.visibility = if (isDefault(settings, store)) View.GONE else View.VISIBLE
        resetSeparator.visibility = resetRow.visibility
        if (hadFocus && resetRow.visibility == View.GONE) {
            pressRow.requestFocus()
        }
    }

    private fun renderKeys() {
        val listed = KeyCatalog.listed(present, store.pressedKeys())
        if (listed != keyRows.keys.toList()) {
            val list = root as ViewGroup
            keyRows.values.forEach(list::removeView)
            keyRows.clear()
            val firstIndex = list.indexOfChild(keysHeading) + 1
            listed.forEachIndexed { index, keyCode ->
                val row = SettingsItemView(context)
                row.setOnClickListener { open(keyCode) }
                // The same margins as the lines from the layout.
                list.addView(row, firstIndex + index, LinearLayout.LayoutParams(pressRow.layoutParams as LinearLayout.LayoutParams))
                keyRows[keyCode] = row
            }
        }
        val mappings = store.load()
        keyRows.forEach { (keyCode, row) ->
            row.setTitle(labels.name(keyCode))
            val hold = mappings.actionFor(KeySlot(keyCode, KeyPress.HOLD))
            val tap = labels.action(mappings.actionFor(KeySlot(keyCode, KeyPress.TAP)))
            row.setValue(
                when {
                    store.isPhoneKey(keyCode) -> context.getString(R.string.key_value_phone)
                    hold == null -> tap
                    else -> context.getString(R.string.key_value_tap_hold, tap, labels.action(hold))
                }
            )
        }
    }

    private fun open(keyCode: Int) {
        openDialog?.dismiss()
        openDialog = KeyDialog(context, keyCode, store, labels, this).also { it.show() }
    }

    /** After the app list: the key's window with its new app, or the choice the list was opened from. */
    fun reopen(slot: KeySlot, picked: Boolean) {
        openDialog?.dismiss()
        openDialog = KeyDialog(context, slot.keyCode, store, labels, this).also { if (picked) it.show() else it.showChoice(slot) }
    }

    fun onContactPicked() = openDialog?.showResult()

    override fun leftKeyLabel(row: SettingsItemView): String? {
        return context.getString(R.string.modifier_key_rename).takeIf { renamableKey(row) != null }
    }

    override fun onLeftKey(row: SettingsItemView) {
        val keyCode = renamableKey(row) ?: return
        KeyNameDialog.show(context, store, labels, keyCode, ::render)
    }

    private fun renamableKey(row: SettingsItemView): Int? {
        return keyRows.entries.firstOrNull { it.value === row }?.key?.takeIf(labels::canRename)
    }

    /**
     * Opens the window of the next key pressed. When the phone answers that key itself, the key is
     * remembered as the phone's; [expected] says which one it was if it never arrives here.
     */
    private fun findKey(row: SettingsItemView, expected: Int?) {
        val activity = context as? MainActivity ?: return
        row.setValue(context.getString(R.string.settings_key_press))
        activity.captureNextKey(onPhoneReacted = { onPhoneReacted(it ?: expected ?: store.keyKeptByAndroid(present)) }) { code ->
            if (code == null || KeyCatalog.isFixed(code)) {
                render()
                return@captureNextKey
            }
            // It arrived, so it is ours, unless the phone opens something in the next moment.
            store.setPhoneKey(code, false)
            render()
            keyRows[code]?.requestFocus()
            open(code)
        }
    }

    private fun onPhoneReacted(keyCode: Int?) {
        if (keyCode == null) {
            explainPhoneKey()
            render()
            return
        }
        store.setPhoneKey(keyCode, true)
        render()
        val dialog = openDialog
        // Pressed from this key's test, nothing is open yet; found by pressing, its window already is.
        if (dialog != null && dialog.isFor(keyCode)) dialog.render() else open(keyCode)
    }

    private fun explainPhoneKey() {
        val window = ListWindow(context)
        window.setTitle(context.getString(R.string.key_phone_title))
        window.setMessage(context.getString(R.string.key_phone_message))
        window.addRow(context.getString(R.string.key_phone_settings)) {
            window.dialog.dismiss()
            KeyDialog.openPhoneKeySettings(context)
        }
        window.show()
    }

    override fun usableKeys(): List<Int> = keyRows.keys.filterNot(store::isPhoneKey)

    override fun pickApp(slot: KeySlot) {
        (context as? MainActivity)?.pickAppForKey(slot)
    }

    override fun pickContact(slot: KeySlot) {
        (context as? MainActivity)?.cancelKeyCapture()
        pickContact.invoke(slot)
    }

    override fun testKey(keyCode: Int) {
        findKey(keyRows[keyCode] ?: pressRow, expected = keyCode)
    }

    override fun onKeyChanged() = render()

    /** The next key pressed anywhere becomes this row's key; Back leaves the row as it was. */
    private fun capture(row: SettingsItemView, assign: (ModifierKeyMap, Int) -> ModifierKeyMap?) {
        val activity = context as? MainActivity ?: return
        row.setValue(context.getString(R.string.settings_key_press))
        activity.captureNextKey { code ->
            val map = code?.let { assign(settings.getModifierKeyMap(), it) }
            if (map != null) save(map) else render()
            if (code != null && map == null) {
                SettingInfoDialog.show(context, row.title, context.getString(R.string.check_refused))
            }
        }
    }

    private fun save(map: ModifierKeyMap) {
        settings.setModifierKeyMap(map)
        render()
        (context as? MainActivity)?.refreshModifierKeys()
    }

    companion object {
        fun summary(context: Context, settings: SettingsRepository): String {
            val isDefault = isDefault(settings, KeyMappingStore(context))
            return context.getString(if (isDefault) R.string.settings_keys_summary_default else R.string.settings_keys_summary_custom)
        }

        private fun isDefault(settings: SettingsRepository, store: KeyMappingStore): Boolean {
            return settings.getModifierKeyMap().isDefault && store.load().chosen.isEmpty()
        }
    }
}
