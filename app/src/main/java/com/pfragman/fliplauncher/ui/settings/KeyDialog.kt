package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.View
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.keys.KeyAction
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.KeyMappings
import com.pfragman.fliplauncher.keys.KeyPress
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.keys.PhoneKeys
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.ui.RetroListDialog
import com.pfragman.fliplauncher.ui.SettingInfoDialog
import com.pfragman.fliplauncher.ui.SystemScreens

/**
 * The window for one key: what it does when tapped and when held, its name, and a test. A key the
 * phone answers itself gets the way to the phone's own key settings instead.
 */
class KeyDialog(
    private val context: Context,
    private val keyCode: Int,
    private val store: KeyMappingStore,
    private val labels: KeyLabels,
    private val host: Host
) {
    interface Host {
        /** The keys the launcher can act on, to make sure one of them still opens Settings. */
        fun usableKeys(): List<Int>
        fun pickApp(slot: KeySlot)
        fun pickContact(slot: KeySlot)
        fun testKey(keyCode: Int)
        fun onKeyChanged()
    }

    private val window = RetroListDialog(context)

    fun show() {
        render()
        window.show()
    }

    fun isFor(keyCode: Int): Boolean = keyCode == this.keyCode && window.dialog.isShowing

    fun dismiss() = window.dialog.dismiss()

    /** Also called while open, when the phone turns out to answer this key itself. */
    fun render() {
        window.setTitle(labels.name(keyCode))
        window.clearRows()
        val first = if (store.isPhoneKey(keyCode)) phoneKeyRows() else actionRows()
        if (labels.canRename(keyCode)) {
            window.addRow(context.getString(R.string.key_rename), onClick = ::chooseName)
        }
        window.addRow(context.getString(R.string.key_test)) {
            dismiss()
            host.testKey(keyCode)
        }
        first.requestFocus()
    }

    private fun phoneKeyRows(): View {
        window.setMessage(context.getString(R.string.key_phone_message))
        return window.addRow(context.getString(R.string.key_phone_settings)) {
            dismiss()
            openPhoneKeySettings(context)
        }
    }

    private fun actionRows(): View {
        window.setMessage(null)
        val mappings = store.load()
        val tap = KeySlot(keyCode, KeyPress.TAP)
        val hold = KeySlot(keyCode, KeyPress.HOLD)
        val first = window.addRow(context.getString(R.string.key_tap), labels.action(mappings.actionFor(tap))) { chooseAction(tap) }
        window.addRow(context.getString(R.string.key_hold), labels.action(mappings.actionFor(hold))) { chooseAction(hold) }
        return first
    }

    private fun chooseAction(slot: KeySlot) {
        val pressRes = if (slot.press == KeyPress.TAP) R.string.key_title_tap else R.string.key_title_hold
        val chooser = RetroListDialog(context)
        chooser.setTitle(context.getString(pressRes, labels.name(keyCode)))
        if (slot.press == KeyPress.TAP && KeyMappings.builtInDigit(keyCode) != null) {
            chooser.setMessage(context.getString(R.string.key_digit_message))
        }
        fun row(titleRes: Int, value: String? = null, action: () -> Unit) = chooser.addRow(context.getString(titleRes), value) {
            chooser.dialog.dismiss()
            action()
        }
        val builtIn = KeyMappings.builtIn(slot)
        val first = if (builtIn != null) {
            row(R.string.key_choose_default, labels.action(builtIn)) { save(slot, null) }
                .also { row(R.string.key_action_nothing) { save(slot, KeyAction.Nothing) } }
        } else {
            row(R.string.key_action_nothing) { save(slot, null) }
        }
        row(R.string.key_choose_app) { if (keepsSettings(slot, KeyAction.Nothing)) leaveFor { host.pickApp(slot) } }
        row(R.string.key_choose_page) { choosePage(slot) }
        row(R.string.key_choose_call) { if (keepsSettings(slot, KeyAction.Nothing)) leaveFor { host.pickContact(slot) } }
        chooser.show()
        first.requestFocus()
    }

    private fun leaveFor(picker: () -> Unit) {
        dismiss()
        picker()
    }

    private fun choosePage(slot: KeySlot) {
        val chooser = RetroListDialog(context)
        chooser.setTitle(context.getString(R.string.key_choose_page))
        LauncherPageId.entries.filter { it != LauncherPageId.MAIN }.forEach { page ->
            chooser.addRow(labels.page(page)) {
                chooser.dialog.dismiss()
                save(slot, KeyAction.Page(page))
            }
        }
        chooser.show()
    }

    private fun save(slot: KeySlot, action: KeyAction?) {
        if (!keepsSettings(slot, action)) {
            return
        }
        store.set(slot, action)
        render()
        host.onKeyChanged()
    }

    /** Refuses the change that would leave no key for Settings, and says why. */
    private fun keepsSettings(slot: KeySlot, action: KeyAction?): Boolean {
        val keys = host.usableKeys()
        val now = store.load()
        if (now.with(slot, action).canReachSettings(keys) || !now.canReachSettings(keys)) {
            return true
        }
        SettingInfoDialog.show(context, labels.name(slot.keyCode), context.getString(R.string.key_settings_unreachable))
        return false
    }

    /** Picked from a list: typing a name on a keypad would need a text field and its keyboard. */
    private fun chooseName() {
        val chooser = RetroListDialog(context)
        chooser.setTitle(context.getString(R.string.key_rename))
        fun row(name: String, stored: String?) = chooser.addRow(name) {
            chooser.dialog.dismiss()
            store.setName(keyCode, stored)
            render()
            host.onKeyChanged()
        }
        val standard = labels.standardName(keyCode)
        row(standard, null)
        context.resources.getStringArray(R.array.key_names).filter { it != standard }.forEach { row(it, it) }
        chooser.show()
    }

    companion object {
        /** The phone's own screen for its keys when it has one, else its settings. */
        fun openPhoneKeySettings(context: Context) {
            val screen = PhoneKeys.settingsScreen(context)
            val intents = listOfNotNull(
                screen?.let { Intent(Intent.ACTION_MAIN).setComponent(it) },
                Intent(Settings.ACTION_SETTINGS)
            )
            SystemScreens.open(context, *intents.toTypedArray())
        }
    }
}
