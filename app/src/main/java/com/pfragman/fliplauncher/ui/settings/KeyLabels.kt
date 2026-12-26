package com.pfragman.fliplauncher.ui.settings

import android.content.ComponentName
import android.content.Context
import android.view.KeyEvent
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.keys.KeyAction
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.KeyMappings
import com.pfragman.fliplauncher.keys.KeyNames
import com.pfragman.fliplauncher.keys.ModifierKey
import com.pfragman.fliplauncher.keys.ModifierKeyCodes
import com.pfragman.fliplauncher.keys.ModifierKeyMap
import com.pfragman.fliplauncher.navigation.LauncherPageId

/** The words the Keys page uses for keys and for what they do. */
class KeyLabels(private val context: Context, private val store: KeyMappingStore, private val modifierKeys: () -> ModifierKeyMap) {

    /** Android knows what is printed on a key only for digits, * and #; the rest get a usual name the user can change. */
    fun name(keyCode: Int): String = store.nameOf(keyCode) ?: standardName(keyCode)

    fun standardName(keyCode: Int): String {
        (KeyMappings.builtInDigit(keyCode))?.let { return it }
        val fixed = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> R.string.key_name_up
            KeyEvent.KEYCODE_DPAD_DOWN -> R.string.key_name_down
            KeyEvent.KEYCODE_DPAD_LEFT -> R.string.key_name_left
            KeyEvent.KEYCODE_DPAD_RIGHT -> R.string.key_name_right
            KeyEvent.KEYCODE_DPAD_CENTER -> R.string.key_name_center
            KeyEvent.KEYCODE_CALL -> R.string.key_name_call
            KeyEvent.KEYCODE_APP_SWITCH -> R.string.key_name_recents
            else -> when (ModifierKeyCodes.modifierKeyFor(keyCode, modifierKeys())) {
                ModifierKey.LEFT -> R.string.key_name_modifier_left
                ModifierKey.RIGHT -> R.string.key_name_modifier_right
                null -> return unprintedName(keyCode)
            }
        }
        return context.getString(fixed)
    }

    /** F3 and the like are Android's numbering, not what the button says, so they are called "Button F3". */
    private fun unprintedName(keyCode: Int): String {
        val name = KeyNames.of(keyCode)
        return if (keyCode in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12) context.getString(R.string.key_name_button, name) else name
    }

    /** Digits and arrows say what they are; every other key may be printed with something else. */
    fun canRename(keyCode: Int): Boolean {
        return KeyMappings.builtInDigit(keyCode) == null && keyCode !in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER
    }

    fun action(action: KeyAction?): String = when (action) {
        null, KeyAction.Nothing -> context.getString(R.string.key_action_nothing)
        is KeyAction.App -> appName(action.componentKey)
        is KeyAction.Page -> page(action.page)
        is KeyAction.Call -> action.name
        is KeyAction.Dial -> context.getString(R.string.key_action_dial)
        KeyAction.Contacts -> context.getString(R.string.key_action_contacts)
        KeyAction.Camera -> context.getString(R.string.key_action_camera)
    }

    fun page(page: LauncherPageId): String = context.getString(
        when (page) {
            LauncherPageId.MAIN -> R.string.page_main
            LauncherPageId.SETTINGS -> R.string.key_page_settings
            LauncherPageId.FAVORITES -> R.string.key_page_favorites
            LauncherPageId.QUICK_TOGGLES -> R.string.key_page_quick_settings
            LauncherPageId.APP_DRAWER -> R.string.key_page_app_list
            LauncherPageId.SPEED_DIAL -> R.string.key_page_call_favorites
            LauncherPageId.SETUP -> R.string.settings_section_setup
        }
    )

    private fun appName(componentKey: String): String {
        val component = ComponentName.unflattenFromString(componentKey)
        val packages = context.packageManager
        return runCatching { packages.getActivityInfo(component!!, 0).loadLabel(packages).toString() }
            .getOrDefault(context.getString(R.string.key_action_app_missing))
    }
}
