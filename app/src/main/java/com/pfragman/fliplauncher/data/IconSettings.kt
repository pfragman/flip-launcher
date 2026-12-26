package com.pfragman.fliplauncher.data

import android.content.Context
import com.pfragman.fliplauncher.icons.IconOverride

/** The chosen icon pack and the icons picked for single apps. */
class IconSettings(context: Context) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Package of the icon pack in use; null shows every app's own icon. */
    var packPackage: String?
        get() = preferences.getString(KEY_PACK, null)
        set(value) = preferences.edit().putString(KEY_PACK, value).apply()

    /** Whether icons the pack has no drawable for get the pack's background, mask and overlay. */
    var shapeOtherIcons: Boolean
        get() = preferences.getBoolean(KEY_SHAPE_OTHERS, true)
        set(value) = preferences.edit().putBoolean(KEY_SHAPE_OTHERS, value).apply()

    /** The file name of one of the user's own packs, shown as the pack's name. */
    fun customPackName(packId: String): String? = preferences.getString(customNameKey(packId), null)

    fun setCustomPackName(packId: String, name: String?) = preferences.edit().putString(customNameKey(packId), name).apply()

    /** The first pack keeps the key from when there could be only one. */
    private fun customNameKey(packId: String): String =
        KEY_CUSTOM_PACK_NAME + packId.substringAfter("custom.file", "")

    fun overrideFor(componentKey: String): IconOverride? {
        return IconOverride.decode(preferences.getString(OVERRIDE_PREFIX + componentKey, null))
    }

    fun setOverride(componentKey: String, override: IconOverride?) {
        preferences.edit().putString(OVERRIDE_PREFIX + componentKey, override?.encode()).apply()
    }

    fun overrideCount(): Int = preferences.all.keys.count { it.startsWith(OVERRIDE_PREFIX) }

    fun clearOverrides() {
        val editor = preferences.edit()
        preferences.all.keys.filter { it.startsWith(OVERRIDE_PREFIX) }.forEach(editor::remove)
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "fliplauncher_icons"
        private const val KEY_PACK = "icon_pack"
        private const val KEY_SHAPE_OTHERS = "shape_other_icons"
        private const val KEY_CUSTOM_PACK_NAME = "custom_pack_name"
        private const val OVERRIDE_PREFIX = "icon:"
    }
}
