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
import com.pfragman.fliplauncher.ui.ListWindow
import com.pfragman.fliplauncher.ui.SettingInfoDialog
import com.pfragman.fliplauncher.ui.SettingsItemView
import com.pfragman.fliplauncher.ui.SystemScreens

/**
 * The window for one key: what it does when tapped and when held, its name, and a test. A key the
 * phone answers itself gets the way to the phone's own key settings instead. Each choice opens on
 * top of the window before it, so Back always goes one step back; a finished choice closes them all
 * down to this one.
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

    private val window = ListWindow(context)
    private val choosers = mutableListOf<ListWindow>()

    fun show() {
        render()
        window.show()
    }

    /** Back from the app list without an app: the choice it was opened from, as if it had stayed open. */
    fun showChoice(slot: KeySlot) {
        show()
        chooseAction(slot, focusRes = R.string.key_choose_app)
    }

    fun isFor(keyCode: Int): Boolean = keyCode == this.keyCode && window.dialog.isShowing

    fun dismiss() {
        closeChoosers()
        window.dialog.dismiss()
    }

    /** Something was chosen, here or in the phone book: back to this window with the new value. */
    fun showResult() {
        closeChoosers()
        render()
        host.onKeyChanged()
    }

    /** Also called while open, when the phone turns out to answer this key itself. */
    fun render() {
        window.setTitle(labels.name(keyCode))
        val focused = window.focusedIndex()
        window.clearRows()
        val rows = (if (store.isPhoneKey(keyCode)) listOf(phoneKeyRow()) else actionRows()).toMutableList()
        if (labels.canRename(keyCode)) {
            rows += window.addRow(context.getString(R.string.key_rename)) {
                KeyNameDialog.show(context, store, labels, keyCode, ::showResult)
            }
        }
        rows += window.addRow(context.getString(R.string.key_test)) {
            dismiss()
            host.testKey(keyCode)
        }
        (rows.getOrNull(focused) ?: rows.first()).requestFocus()
    }

    private fun phoneKeyRow(): SettingsItemView {
        window.setMessage(context.getString(R.string.key_phone_message))
        return window.addRow(context.getString(R.string.key_phone_settings)) { openPhoneKeySettings(context) }
    }

    private fun actionRows(): List<SettingsItemView> {
        window.setMessage(null)
        val mappings = store.load()
        return listOf(KeyPress.TAP to R.string.key_tap, KeyPress.HOLD to R.string.key_hold).map { (press, titleRes) ->
            val slot = KeySlot(keyCode, press)
            window.addRow(context.getString(titleRes), labels.action(mappings.actionFor(slot))) { chooseAction(slot) }
        }
    }

    private fun openChooser(title: String): ListWindow = ListWindow(context).also {
        it.setTitle(title)
        choosers += it
    }

    private fun closeChoosers() {
        choosers.asReversed().forEach { it.dialog.dismiss() }
        choosers.clear()
    }

    private fun chooseAction(slot: KeySlot, focusRes: Int? = null) {
        val isTap = slot.press == KeyPress.TAP
        val chooser = openChooser(context.getString(if (isTap) R.string.key_title_tap else R.string.key_title_hold, labels.name(keyCode)))
        if (isTap && KeyMappings.builtInDigit(keyCode) != null) {
            chooser.setMessage(context.getString(R.string.key_digit_message))
        }
        var focus: View? = null
        fun row(titleRes: Int, value: String? = null, action: () -> Unit) {
            val row = chooser.addRow(context.getString(titleRes), value, action)
            if (focus == null || titleRes == focusRes) focus = row
        }
        val builtIn = KeyMappings.builtIn(slot)
        if (builtIn != null) {
            row(R.string.key_choose_default, labels.action(builtIn)) { save(slot, null) }
            row(R.string.key_action_nothing) { save(slot, KeyAction.Nothing) }
        } else {
            row(R.string.key_action_nothing) { save(slot, null) }
        }
        row(R.string.key_choose_app) {
            if (keepsSettings(slot, KeyAction.Nothing)) {
                // The app list is a page of its own; cancelling there comes back through showChoice.
                dismiss()
                host.pickApp(slot)
            }
        }
        row(R.string.key_choose_page) { choosePage(slot) }
        row(R.string.key_choose_call) { if (keepsSettings(slot, KeyAction.Nothing)) host.pickContact(slot) }
        chooser.show()
        focus?.requestFocus()
    }

    private fun choosePage(slot: KeySlot) {
        val chooser = openChooser(context.getString(R.string.key_choose_page))
        LauncherPageId.entries.filter { it != LauncherPageId.MAIN && it != LauncherPageId.SETUP }.forEach { page ->
            chooser.addRow(labels.page(page)) { save(slot, KeyAction.Page(page)) }
        }
        chooser.show()
    }

    private fun save(slot: KeySlot, action: KeyAction?) {
        if (keepsSettings(slot, action)) {
            store.set(slot, action)
            showResult()
        }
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
