package com.pfragman.fliplauncher.data

import android.content.Context

/** Remembers the apps hidden from the app list, by [LaunchableApp.componentKey]. */
class HiddenAppsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // A copy: the set SharedPreferences hands out must not be changed.
    fun keys(): Set<String> = prefs.getStringSet(KEY_HIDDEN, null)?.toSet() ?: emptySet()

    fun hide(componentKey: String) = save(keys() + componentKey)

    fun show(componentKey: String) = save(keys() - componentKey)

    fun clear() = save(emptySet())

    private fun save(keys: Set<String>) = prefs.edit().putStringSet(KEY_HIDDEN, keys).apply()

    private companion object {
        const val PREFS_NAME = "hidden_apps"
        const val KEY_HIDDEN = "hidden"
    }
}
